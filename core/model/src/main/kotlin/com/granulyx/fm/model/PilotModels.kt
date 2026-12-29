package com.granulyx.fm.model

import kotlinx.serialization.Serializable

/** Separate local practice records. No production lab or report schema changes. */
@Serializable data class PilotSheet(
    val id: String, val sample: String, val timestamp: Long, val unit: String,
    val start: Double, val retained: List<Double>, val reference: String,
    val aperturesUm: List<Int>, val sampleConfirmed: Boolean
)

@Serializable data class PilotAttempt(
    val id: String, val sample: String, val timestamp: Long, val protocol: CaptureProtocol,
    val repeat: Int, val reason: String, val reportId: String? = null,
    val captureId: String? = null, val hash: String? = null,
    val setupSeconds: Double? = null, val processingSeconds: Double? = null,
    val fractions: List<Double>? = null, val blocked: String? = null,
    val cohort: String? = null
)

@Serializable data class PilotCorrection(
    val id: String, val timestamp: Long, val reason: String,
    val before: PilotAttempt, val after: PilotAttempt?, val position: Int, val priorCount: Int
)

@Serializable data class PilotBook(
    val version: Int = 1, val sheets: List<PilotSheet> = emptyList(),
    val attempts: List<PilotAttempt> = emptyList(),
    val corrections: List<PilotCorrection> = emptyList()
)
