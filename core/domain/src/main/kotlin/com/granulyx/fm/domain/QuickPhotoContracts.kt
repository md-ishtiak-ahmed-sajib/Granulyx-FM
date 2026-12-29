package com.granulyx.fm.domain

import com.granulyx.fm.model.*

object ReportProtocolValidation {
    fun validate(report: AnalysisResult) {
        require(report.schemaVersion in 2..REPORT_SCHEMA) { "Unsupported report schema." }
        val calibration = report.calibration
        if (calibration.profile.protocol == CaptureProtocol.QUICK_REFERENCE) {
            require(report.schemaVersion >= 4 && report.flatSurfaceConfirmed) { "Quick surface preparation is missing." }
            require(calibration.profile.printScaleVerified && calibration.observations.map { it.id }.sorted() == listOf(10,11))
            require(calibration.observations.all { it.corners.size == 4 && it.corners.all { p -> p.x.isFinite() && p.y.isFinite() } })
            require(calibration.samplePolygonRoiPx.all { it.x.isFinite() && it.y.isFinite() })
            require(calibration.sampleRegion != null && calibration.samplePolygonRoiPx.size == 4)
            require(calibration.heldOutErrorPx == null) { "Quick checks are dimensions, not board reprojection errors." }
            require(calibration.referenceDimensionError?.let { it.isFinite() && it >= 0 && it <= calibration.profile.maximumReferenceDimensionError } == true)
            require(calibration.nativePixelsPerMm >= calibration.profile.minimumPixelsPerMm && calibration.pixelsPerMm >= calibration.profile.minimumPixelsPerMm)
            require(calibration.perspectiveRatio.isFinite() && calibration.perspectiveRatio in 1.0..calibration.profile.maximumPerspectiveRatio)
            require(report.distribution.configuration == DefaultCoarseConfiguration && report.distribution.coverage == Coverage.VISIBLE_COARSE_ONLY && report.fm.fm == null)
            val region = requireNotNull(calibration.sampleRegion)
            val rotated = report.capture.exifOrientation in 5..8
            require(region.sourceWidth == if(rotated) report.capture.nativeHeight else report.capture.nativeWidth)
            require(region.sourceHeight == if(rotated) report.capture.nativeWidth else report.capture.nativeHeight)
        }
        if (!report.capture.acquisitionTimeKnown) require(report.capture.createdAtEpochMs == 0L) { "Unknown acquisition time must not be invented." }
    }
}

object ReportCompatibility {
    fun compatible(a: AnalysisResult, b: AnalysisResult) = a.distribution.configuration == b.distribution.configuration &&
        a.distribution.coverage == b.distribution.coverage && a.distribution.method == b.distribution.method && a.assumptions == b.assumptions &&
        a.algorithmVersion == b.algorithmVersion && a.model == b.model &&
        a.calibration.profile.copy(printScaleVerified = false) == b.calibration.profile.copy(printScaleVerified = false)
}
