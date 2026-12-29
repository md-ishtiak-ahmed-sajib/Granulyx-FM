package com.granulyx.fm.domain

import com.granulyx.fm.model.*

data class PilotMerge(val base: PilotBook, val incoming: PilotBook, val result: PilotBook,
    val additions: Int, val duplicates: Int, val conflicts: List<String>)

object PilotRecovery {
    private fun validateActive(rows: List<PilotAttempt>) {
        val closed = mutableSetOf<Triple<String,CaptureProtocol,Int>>()
        val captures = mutableSetOf<String>()
        val reports = mutableSetOf<String>()
        val hashes = mutableSetOf<String>()
        for (row in rows) {
            PilotStudy.append(PilotBook(),row)
            val slot = Triple(row.sample,row.protocol,row.repeat)
            require(slot !in closed) { "Attempt follows a closed repeat." }
            if (row.reportId != null) {
                closed.add(slot)
                require(captures.add(row.captureId!!) && reports.add(row.reportId!!) && hashes.add(row.hash!!)) {
                    "A photograph was linked more than once."
                }
            }
        }
    }

    fun correct(book: PilotBook, before: PilotAttempt, after: PilotAttempt?, id: String,
                time: Long, reason: String): PilotBook {
        val rows = book.attempts.toMutableList()
        val pos = rows.indexOf(before)
        require(pos >= 0) { "This attempt changed. Reopen the pilot." }
        val correction = PilotCorrection(id, time, reason.trim(), before, after,
            rows.take(pos).count { it.sample == before.sample }, rows.count { it.sample == before.sample })
        if (after == null) rows.removeAt(pos) else rows[pos] = after
        return book.copy(version = 2, attempts = rows, corrections = book.corrections + correction)
            .also(::validate)
    }

    fun validate(book: PilotBook) {
        require(book.version == 2 || (book.version == 1 && book.corrections.isEmpty())) {
            "Unsupported pilot version."
        }
        val ids = mutableSetOf<String>()
        fun unique(id: String) = require(id.isNotBlank() && ids.add(id)) { "Duplicate or missing record ID." }
        book.sheets.forEach { unique(it.id); PilotStudy.balance(it) }
        book.attempts.forEach { unique(it.id) }
        validateActive(book.attempts)
        val bySample = book.attempts.groupBy { it.sample }.mapValues { it.value.toMutableList() }.toMutableMap()
        for (c in book.corrections.asReversed()) {
            unique(c.id)
            val a = c.before
            require(c.reason.isNotBlank() && c.timestamp > 0 && a.reportId != null)
            val rows = bySample.getOrPut(a.sample) { mutableListOf() }
            val b = c.after
            if (b == null) {
                unique(a.id)
                require(c.position in 0..rows.size)
                rows.add(c.position, a)
            } else {
                require(rows.getOrNull(c.position) == b && b.reportId != null && b.reportId != a.reportId &&
                    a.copy(reportId=b.reportId,captureId=b.captureId,hash=b.hash,cohort=b.cohort,
                        fractions=b.fractions,blocked=b.blocked) == b) { "Invalid correction chain." }
                rows[c.position] = a
            }
            require(c.position in 0 until c.priorCount && c.priorCount <= rows.size)
            validateActive(rows.take(c.priorCount))
        }
    }

    // Merge only compatible prefixes per specimen. A divergent worksheet or audit
    // history requires manual reconciliation, never last-writer-wins.
    fun merge(base: PilotBook, incoming: PilotBook): PilotMerge {
        validate(base)
        validate(incoming)
        val conflicts = mutableListOf<String>()
        var duplicates = 0
        var additions = 0
        fun <T> combine(local: List<T>, other: List<T>, label: String, key: (T) -> String): List<T> {
            val groups = local.groupBy(key)
            val result = local.toMutableList()
            for ((sample, records) in other.groupBy(key)) {
                val existing = groups[sample].orEmpty()
                val overlap = minOf(existing.size, records.size)
                if (existing.take(overlap) != records.take(overlap)) {
                    conflicts += "$label differs for specimen $sample"
                } else {
                    duplicates += overlap
                    result.addAll(records.drop(overlap))
                    additions += records.size - overlap
                }
            }
            return result
        }
        // An older export cannot resurrect a corrected link, even after a repeat was reopened.
        val sheets = combine(base.sheets, incoming.sheets, "Worksheet") { it.sample }
        val changes = combine(base.corrections, incoming.corrections, "Correction history") { it.before.sample }
        val attempts = combine(base.attempts, incoming.attempts, "Attempt history") { it.sample }
        val candidate = PilotBook(maxOf(base.version,incoming.version), sheets, attempts, changes)
        if (conflicts.isEmpty()) try { validate(candidate) }
        catch (e: IllegalArgumentException) { conflicts += "Conflicting IDs, photograph or correction history." }
        return PilotMerge(base,incoming,if (conflicts.isEmpty()) candidate else base,
            additions,duplicates,conflicts)
    }
}
