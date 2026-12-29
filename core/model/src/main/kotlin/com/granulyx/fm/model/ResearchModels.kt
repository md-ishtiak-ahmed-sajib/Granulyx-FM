package com.granulyx.fm.model

import kotlinx.serialization.Serializable

@Serializable data class SpecimenNotes(val source: String = "", val operator: String = "", val lighting: String = "", val preparation: String = "", val text: String = "")
@Serializable data class ProjectRecord(val id: String, val name: String, val createdAtEpochMs: Long)
@Serializable data class SampleRecord(val id: String, val projectId: String, val label: String, val createdAtEpochMs: Long, val locked: Boolean = false, val notes: SpecimenNotes = SpecimenNotes())
@Serializable data class SourceCaptureRecord(val id: String, val sampleUuid: String, val metadata: CaptureMetadata, val notes: SpecimenNotes)
@Serializable data class RunProvenance(val sampleUuid: String, val projectId: String, val captureId: String, val processedAtEpochMs: Long, val processingDevice: String, val notes: SpecimenNotes = SpecimenNotes(), val verificationId: String? = null, val parentRunId: String? = null)
@Serializable enum class DraftPhase { CAPTURE_PENDING, CAPTURED, REGION_PENDING, PROCESSING, COMPLETED, INTERRUPTED }
@Serializable data class DraftSession(val id: String, val request: AnalysisRequest, val phase: DraftPhase, val result: AnalysisResult? = null, val explanation: String? = null)
@Serializable data class LaboratoryRecord(val id: String, val sampleUuid: String, val configuration: SieveConfiguration, val massesKg: List<Double>, val createdAtEpochMs: Long, val source: String, val sameSpecimenConfirmed: Boolean, val parentRevisionId: String? = null)
@Serializable data class ReferenceCheck(val knownLengthMm: Double, val measuredLengthMm: Double, val imagePath: String, val calibration: CalibrationResult, val capture: CaptureMetadata, val first: Point2, val second: Point2) {
    val errorMm get() = measuredLengthMm - knownLengthMm
}
@Serializable data class TrayVerification(val id: String, val trayId: String, val profile: CalibrationProfile, val createdAtEpochMs: Long, val scaleMm: Double, val markerEdgesMm: List<Double>, val confirmed: Boolean, val policyVersion: Int = 1, val reference: ReferenceCheck? = null)
data class ComparisonRow(val apertureUm: Int?, val laboratoryPercent: Double, val imagePercent: Double?, val differencePp: Double?, val laboratoryCumulativePercent: Double? = null, val imageCumulativePercent: Double? = null, val cumulativeDifferencePp: Double? = null)
data class LaboratoryComparison(val fullLaboratoryRows: List<SieveResult>, val commonCoarseRows: List<ComparisonRow>, val unavailableReason: String?, val scope: String = "Common coarse subset, normalized separately. Pan is excluded; full-specimen accuracy is not established.")
data class RepeatabilityRow(val apertureUm: Int?, val metric: String, val count: Int, val mean: Double, val standardDeviation: Double, val minimum: Double, val maximum: Double)
data class RepeatabilityResult(val count: Int, val rows: List<RepeatabilityRow>, val reportIds: List<String>)
