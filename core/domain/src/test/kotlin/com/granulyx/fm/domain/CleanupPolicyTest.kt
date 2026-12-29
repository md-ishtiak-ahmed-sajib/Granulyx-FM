package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import org.junit.Test
import org.junit.Assert.*

class CleanupPolicyTest {
    private val now = 100_000_000_000L
    private fun backup(id: String,date: Long?) = CleanupItem(id,CleanupCategory.BACKUP,id,100,date,"hash")
    @Test fun thirtyDayBoundaryIsExplicit() {
        assertFalse(CleanupPolicy.old(backup("equal",now-CleanupPolicy.OLD_AFTER_MS),now))
        assertTrue(CleanupPolicy.old(backup("old",now-CleanupPolicy.OLD_AFTER_MS-1),now))
        assertFalse(CleanupPolicy.old(backup("unknown",null),now))
    }
    @Test fun newestTiesUnknownAndFutureStayProtected() {
        val result = CleanupPolicy.retainNewest(listOf(backup("old",10),backup("new",20),backup("tie",20),backup("unknown",null),backup("future",now+1)),now)
        assertEquals(listOf("old"),result.filter { it.eligible }.map { it.id })
    }
    @Test fun selectedTotalsExcludeProtectedAndUnknownSize() {
        val items = listOf(backup("a",10),backup("b",20).copy(unavailableReason = "Protected"),backup("c",30).copy(bytes = null))
        assertEquals(100L,CleanupPolicy.selectedBytes(items,setOf("a","b","c")))
        assertEquals(0L,CleanupPolicy.selectedBytes(items,emptySet()))
    }
}
