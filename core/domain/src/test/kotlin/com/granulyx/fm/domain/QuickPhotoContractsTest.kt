package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Test
import kotlin.test.*

class QuickPhotoContractsTest {
    private fun report(): AnalysisResult {
        val h=listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val region=SampleRegion(500.0,200.0,1700.0,1200.0,2200,1400)
        val calibration=CalibrationResult(quickReferenceProfile().copy(printScaleVerified=true),listOf(10,11).map { MarkerObservation(it,listOf(Point2(10.0,10.0),Point2(310.0,10.0),Point2(310.0,310.0),Point2(10.0,310.0))) },h,h,10.0,10.0,null,1.0,2200,1400,1200,1000,referenceDimensionError=.001,sampleRegion=region,samplePolygonRoiPx=listOf(Point2(0.0,0.0),Point2(1200.0,0.0),Point2(1200.0,1000.0),Point2(0.0,1000.0)))
        val distribution=GradationCalculator.fromMasses(DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,null),Coverage.VISIBLE_COARSE_ONLY)
        return AnalysisResult("run","sample",CaptureMetadata(2200,1400,1,"import","Unknown",0,"a".repeat(64),AcquisitionSource.IMPORT,false),calibration,emptyList(),emptyList(),distribution,GradationCalculator.rows(distribution),FinenessModulusCalculator().calculate(distribution),DiagnosticDistributions(emptyList(),emptyList(),emptyList()),QualityEvidence(100.0,120.0,.1,emptyList()),MassAssumptions(),algorithmVersion=QUICK_ALGORITHM_VERSION,provenance=RunProvenance("sample","project","capture",123,"processing-device"),flatSurfaceConfirmed=true)
    }
    @Test fun quickVerificationRequiresFourMeasuredEdgesAndMatchingProfile() {
        val reference=TrayVerification("id","cards",quickReferenceProfile(),1,100.0,List(4){30.0},true)
        assertTrue(TrayReadiness.valid(reference))
        assertFalse(TrayReadiness.valid(reference.copy(markerEdgesMm=List(8){30.0})))
        assertFalse(TrayReadiness.matches(reference,CalibrationProfile()))
        assertFalse(TrayReadiness.valid(reference.copy(markerEdgesMm=listOf(30.0,30.0,30.0,30.31))))
    }
    @Test fun quickReportPreservesUnknownPanFmAndAcquisition() {
        val r=report(); ReportProtocolValidation.validate(r)
        assertNull(r.distribution.bins.last().fraction); assertNull(r.fm.fm)
        val csv=ReportExporter.csv(r)
        assertTrue(csv.contains("capture_protocol")); assertTrue(csv.contains("QUICK_REFERENCE")); assertTrue(csv.contains("acquisition_time_known"))
        assertFails { ReportProtocolValidation.validate(r.copy(flatSurfaceConfirmed=false)) }
        assertFails { ReportProtocolValidation.validate(r.copy(schemaVersion=3)) }
        assertFails { ReportProtocolValidation.validate(r.copy(capture=r.capture.copy(createdAtEpochMs=123))) }
        assertFails { ReportProtocolValidation.validate(r.copy(calibration=r.calibration.copy(referenceDimensionError=.03))) }
    }
    @Test fun regionValidationRejectsInvalidNumbersBoundsAndEmptyAreas() {
        assertFails { quickReferenceProfile().copy(markerSizeMm=40.0) }
        assertFails { quickReferenceProfile().copy(minimumPixelsPerMm=1.0) }
        assertFails { quickReferenceProfile().copy(maximumReferenceDimensionError=.5) }
        assertFails { SampleRegion(Double.NaN,0.0,100.0,100.0,100,100) }
        assertFails { SampleRegion(0.0,0.0,101.0,100.0,100,100) }
        assertFails { SampleRegion(10.0,10.0,10.0,100.0,100,100) }
        assertFails { SampleRegion(-1.0,0.0,100.0,100.0,100,100) }
    }
    @Test fun legacyProfileDecodesAndQuickReanalysisRetainsArea() {
        val profile=ReportJson.encodeToJsonElement(CalibrationProfile()) as JsonObject
        val legacy=JsonObject(profile.filterKeys { it !in setOf("protocol","maximumReferenceDimensionError") })
        val decoded=ReportJson.decodeFromJsonElement<CalibrationProfile>(legacy)
        assertEquals(CaptureProtocol.CONTROLLED_TRAY,decoded.protocol); assertEquals(4,decoded.markerOrigins.size)
        val r=report(); val request=ReanalysisUseCase().request(r,SampleRecord("sample","project","sample",1),"stage","next","new-device",456,r.capture.sourceSha256!!,false)
        assertEquals(r.calibration.sampleRegion,request.sampleRegion); assertTrue(request.flatSurfaceConfirmed)
        assertEquals(r.capture,request.originalCapture)
        val controlled=r.copy(calibration=r.calibration.copy(profile=CalibrationProfile()),algorithmVersion=ALGORITHM_VERSION)
        assertFalse(ReportCompatibility.compatible(r,controlled)); assertTrue(ReportCompatibility.compatible(r,r))
    }
}
