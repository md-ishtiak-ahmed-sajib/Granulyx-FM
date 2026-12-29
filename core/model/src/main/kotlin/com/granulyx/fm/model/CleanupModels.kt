package com.granulyx.fm.model

import kotlinx.serialization.Serializable

@Serializable enum class CleanupCategory { TEMPORARY, STAGING, DRAFT, BACKUP }
@Serializable data class CleanupItem(val id: String, val category: CleanupCategory, val name: String, val bytes: Long?, val modifiedAtEpochMs: Long?, val fingerprint: String, val unavailableReason: String? = null) { val eligible get() = unavailableReason == null }
data class CleanupScan(val id: String, val items: List<CleanupItem>, val warnings: List<String> = emptyList())
data class CleanupSelection(val scanId: String, val itemIds: Set<String>)
@Serializable enum class CleanupDisposition { DELETED, SKIPPED, FAILED, UNKNOWN }
@Serializable data class CleanupOutcome(val itemId: String, val name: String, val category: CleanupCategory, val disposition: CleanupDisposition, val bytes: Long?, val explanation: String)
