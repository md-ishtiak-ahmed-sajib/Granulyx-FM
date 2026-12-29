package com.granulyx.fm.domain

import com.granulyx.fm.model.*

object CleanupPolicy {
    const val OLD_AFTER_MS = 30L * 24 * 60 * 60 * 1000
    fun validDate(date: Long?, now: Long) = date != null && date > 0 && date <= now
    fun old(item: CleanupItem, now: Long) = item.category != CleanupCategory.BACKUP || (validDate(item.modifiedAtEpochMs,now) && now - item.modifiedAtEpochMs!! > OLD_AFTER_MS)
    fun retainNewest(items: List<CleanupItem>, now: Long): List<CleanupItem> {
        val newest = items.filter { it.fingerprint.isNotEmpty() && validDate(it.modifiedAtEpochMs,now) }.maxOfOrNull { it.modifiedAtEpochMs!! }
        return items.map { item -> when {
            !item.eligible -> item
            !validDate(item.modifiedAtEpochMs,now) -> item.copy(unavailableReason = "Date is unknown. This backup stays protected.")
            item.modifiedAtEpochMs == newest -> item.copy(unavailableReason = "Newest verified backup. Keep this recovery copy.")
            else -> item
        } }
    }
    fun selectedBytes(items: List<CleanupItem>, ids: Set<String>): Long = items.filter { it.eligible && it.id in ids }.fold(0L) { sum,item -> Math.addExact(sum,item.bytes ?: 0) }
}
