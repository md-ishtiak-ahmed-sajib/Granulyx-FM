package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import java.util.UUID

class ReanalysisUseCase {
    fun request(report: AnalysisResult, sample: SampleRecord, stagedDirectory: String, runId: String, processingDevice: String, processedAtEpochMs: Long, verifiedOriginalHash: String, debug: Boolean): AnalysisRequest {
        require(report.capture.sourceSha256 != null && report.capture.sourceSha256 == verifiedOriginalHash) { "Original photograph checksum differs." }
        require(report.distribution.method == MassMethod.GEOMETRIC && report.model == null) { "The recorded estimator is unavailable in the installed pipeline." }
        val old = report.provenance
        require(old == null || old.sampleUuid == sample.id) { "Physical sample identity differs." }
        require(report.calibration.profile.printScaleVerified)
        val captureId = old?.captureId ?: UUID.nameUUIDFromBytes(("legacy-capture:"+report.id).toByteArray()).toString()
        val provenance = RunProvenance(sample.id,sample.projectId,captureId,processedAtEpochMs,processingDevice,old?.notes ?: SpecimenNotes(),old?.verificationId,report.id)
        return AnalysisRequest(runId,report.sampleId,stagedDirectory,report.capture.device,report.capture.cameraId,report.capture.createdAtEpochMs,report.calibration.profile,report.distribution.configuration,report.assumptions,debug,provenance,report.capture,report.calibration.sampleRegion,report.flatSurfaceConfirmed)
    }
}
