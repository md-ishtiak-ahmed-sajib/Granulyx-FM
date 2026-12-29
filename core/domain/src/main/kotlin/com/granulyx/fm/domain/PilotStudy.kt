package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlin.math.abs
import kotlin.math.sqrt

data class PracticeBalance(val recovered: Double, val difference: Double, val rows: List<SieveResult>)
data class PilotStats(
    val sample: String, val method: CaptureProtocol, val attempts: Int, val firstAccepted: Int,
    val started: Int, val accepted: Int, val usable: Int, val mae: Double?, val bias: List<Double>,
    val cumulativeMae: Double?, val sd: List<Double>, val blocked: String?, val cohort: String?
)

object PilotStudy {
    val apertures = DefaultCoarseConfiguration.sieves.map { it.apertureUm }

    fun balance(sheet: PilotSheet): PracticeBalance {
        require(sheet.aperturesUm == apertures && sheet.sampleConfirmed && sheet.sample.isNotBlank())
        require(sheet.reference.isNotBlank()) { "Enter the worksheet reference." }
        require(sheet.start.isFinite() && sheet.start > 0) { "Enter a positive starting mass." }
        val divisor = when (sheet.unit) { "g" -> 1000.0; "kg" -> 1.0; else -> throw IllegalArgumentException("Use g or kg.") }
        val recovered = sheet.retained.sum()
        require(recovered.isFinite() && recovered > 0) { "Recovered mass must be positive." }
        val distribution = GradationCalculator.fromMasses(DefaultCoarseConfiguration,
            sheet.retained.map { it / divisor }, Coverage.COMPLETE)
        return PracticeBalance(recovered, recovered - sheet.start, GradationCalculator.rows(distribution))
    }

    fun link(attempt: PilotAttempt, report: AnalysisResult): PilotAttempt {
        val p = requireNotNull(report.provenance) { "A recorded specimen and capture are required." }
        require(p.sampleUuid == attempt.sample && attempt.protocol == report.calibration.profile.protocol)
        val hash = requireNotNull(report.capture.sourceSha256)
        require(hash.matches(Regex("[a-fA-F0-9]{64}")) && p.captureId.isNotBlank())
        val d = report.distribution
        GradationCalculator.validate(d)
        val block = when {
            d.configuration != DefaultCoarseConfiguration -> "Different sieve configuration"
            report.exclusions.isNotEmpty() -> "Excluded particles"
            d.coverage != Coverage.VISIBLE_COARSE_ONLY || d.bins.last().fraction != null ||
                d.bins.dropLast(1).any { it.fraction == null } -> "Incompatible coverage"
            else -> null
        }
        val cohort = listOf(report.algorithmVersion, report.model, report.assumptions, d.method,
            report.calibration.profile.copy(printScaleVerified = false)).joinToString("|")
        return attempt.copy(reportId = report.id, hash = hash.lowercase(), captureId = p.captureId,
            fractions = if (block == null) d.bins.dropLast(1).map { it.fraction!! } else null,
            blocked = block, cohort = cohort)
    }

    fun append(book: PilotBook, a: PilotAttempt): PilotBook {
        require(a.repeat in 1..3 && a.sample.isNotBlank() && a.id.isNotBlank())
        require(listOfNotNull(a.setupSeconds, a.processingSeconds).all { it.isFinite() && it >= 0 })
        require(book.attempts.none { it.id == a.id })
        val prior = book.attempts.filter { it.sample == a.sample && it.protocol == a.protocol }
        require(prior.none { it.repeat == a.repeat && it.reportId != null }) { "Repeat already has a saved photo." }
        if (a.reportId == null) {
            require(a.reason.isNotBlank() && a.fractions == null && a.hash == null && a.captureId == null) {
                "Record why the attempt failed."
            }
        } else {
            require(!a.hash.isNullOrBlank() && !a.captureId.isNullOrBlank() && !a.cohort.isNullOrBlank())
            require(book.attempts.none { it.hash == a.hash || it.captureId == a.captureId || it.reportId == a.reportId }) {
                "This photo or its reanalysis is already linked."
            }
            val values = a.fractions
            if (values == null) require(!a.blocked.isNullOrBlank())
            else require(a.blocked == null && values.size == apertures.size &&
                values.all { it.isFinite() && it >= 0 } && abs(values.sum() - 1) < 1e-7)
        }
        return book.copy(attempts = book.attempts + a)
    }

    fun stats(book: PilotBook, sample: String, method: CaptureProtocol): PilotStats {
        val attempts = book.attempts.filter { it.sample == sample && it.protocol == method }
        val starts = attempts.distinctBy { it.repeat }
        val usable = attempts.filter { it.fractions != null }
        val cohort = usable.map { it.cohort }.distinct().singleOrNull()
        val sheet = book.sheets.lastOrNull { it.sample == sample }
        val observed = usable.map { it.fractions!! }
        val coarse = sheet?.retained?.dropLast(1)
        val block = when {
            observed.isEmpty() -> "No eligible photographs"
            cohort == null -> "Methods or assumptions differ"
            coarse == null -> "No practice worksheet"
            coarse.sum() <= 0 -> "No measured coarse mass"
            else -> null
        }
        val differences = if (block != null) emptyList() else observed.map { row ->
            val total = coarse!!.sum()
            row.indices.map { 100 * (row[it] - coarse[it] / total) }
        }
        val sd = if (cohort == null || observed.size < 2) emptyList() else apertures.indices.map { i ->
            val values = observed.map { it[i] * 100 }
            val mean = values.average()
            sqrt(values.sumOf { (it - mean) * (it - mean) } / (values.size - 1))
        }
        return PilotStats(sample, method, attempts.size, starts.count { it.reportId != null }, starts.size,
            attempts.count { it.reportId != null }, usable.size,
            differences.takeIf { it.isNotEmpty() }?.flatten()?.map { abs(it) }?.average(),
            if (block == null) apertures.indices.map { i -> differences.map { it[i] }.average() } else emptyList(),
            differences.takeIf { it.isNotEmpty() }?.flatMap { row ->
                row.runningFold(0.0, Double::plus).drop(1).map { abs(it) }
            }?.average(), sd, block, cohort)
    }

    fun meanMae(rows: List<PilotStats>): Double? {
        val eligible = rows.filter { it.mae != null }
        if (eligible.isEmpty() || eligible.map { it.cohort }.distinct().size != 1 ||
            eligible.distinctBy { it.sample }.size != eligible.size || eligible.distinctBy { it.method }.size != 1) return null
        return eligible.map { it.mae!! }.average()
    }
}
