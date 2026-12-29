package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlinx.serialization.encodeToString
import org.junit.Test
import kotlin.test.*

class ResearchContractsTest {
    private fun report(id: String = "run-1", hash: String = "a".repeat(64)): AnalysisResult {
        val identity = listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration = CalibrationResult(CalibrationProfile(printScaleVerified = true),emptyList(),identity,identity,10.0,10.0,.1,1.0,2970,2100,1800,1100)
        val d = GradationCalculator.fromMasses(DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,null),Coverage.VISIBLE_COARSE_ONLY)
        return AnalysisResult(id,"Sample-01",CaptureMetadata(2970,2100,1,"camera","acquisition-device",123,hash),calibration,emptyList(),emptyList(),d,GradationCalculator.rows(d),FinenessModulusCalculator().calculate(d),DiagnosticDistributions(emptyList(),emptyList(),emptyList()),QualityEvidence(99.0,100.0,.1,emptyList()),MassAssumptions(),provenance = RunProvenance("sample","project",id,456,"processing-device"))
    }
    @Test fun pilotRequiresMatchingSourceAndPreservesExclusions() {
        val r = report()
        val a = PilotAttempt("attempt","sample",1,CaptureProtocol.CONTROLLED_TRAY,1,"")
        val linked = PilotStudy.link(a,r)
        assertEquals(4, linked.fractions!!.size)
        assertEquals(r.capture.sourceSha256, linked.hash)
        assertFails { PilotStudy.link(a.copy(sample="other"),r) }
        assertFails { PilotStudy.link(a.copy(protocol=CaptureProtocol.QUICK_REFERENCE),r) }
        val blocked = PilotStudy.link(a,r.copy(exclusions=listOf(ParticleExclusion(1,"edge",emptyList(),1.0))))
        assertNull(blocked.fractions)
        assertNotNull(blocked.blocked)
    }

    private fun lab() = LaboratoryRecord("lab","sample",DefaultCoarseConfiguration,listOf(.1,.2,.3,.4,.5),1000,"fixture",true)
    @Test fun laboratoryNormalizesCommonCoarseWithoutImputingPan() {
        val result = LaboratoryComparisonCalculator.compare(report(),lab())
        assertNull(result.unavailableReason); assertEquals(0.0,result.commonCoarseRows.sumOf { it.differencePp!! },1e-8)
        assertEquals(100.0/3,result.fullLaboratoryRows.last().percentRetained!!,1e-8)
        assertNull(report().sieves.last().percentRetained)
    }
    @Test fun laboratoryRejectsMismatchExclusionsAndInvalidMasses() {
        assertNotNull(LaboratoryComparisonCalculator.compare(report(),lab().copy(sampleUuid = "other")).unavailableReason)
        assertNotNull(LaboratoryComparisonCalculator.compare(report().copy(exclusions = listOf(ParticleExclusion(1,"clipped",emptyList(),1.0))),lab()).unavailableReason)
        for(values in listOf(listOf(.1),listOf(.1,.2,.3,.4,Double.NaN),listOf(0.0,0.0,0.0,0.0,0.0),listOf(.1,.2,.3,.4,-.1))) assertFailsWith<IllegalArgumentException> { LaboratoryComparisonCalculator.validate(lab().copy(massesKg = values)) }
        assertFailsWith<IllegalArgumentException> { LaboratoryComparisonCalculator.validate(lab().copy(sameSpecimenConfirmed = false)) }
    }
    @Test fun csvExplicitUnitsQuotedLabelsAndZeros() {
        val rows = "sample_id,aperture_um,mass,unit\r\n\"Sample, 01\",19000,100,g\r\n\"Sample, 01\",12500,0.2,kg\r\n\"Sample, 01\",9500,300,g\r\n\"Sample, 01\",4750,400,g\r\n\"Sample, 01\",pan,0,g\r\n"
        assertEquals(listOf(.1,.2,.3,.4,0.0),LaboratoryCsv.parse(rows,DefaultCoarseConfiguration).getValue("Sample, 01"))
        assertFails { LaboratoryCsv.parse(rows.replace(",400,g",",,g"),DefaultCoarseConfiguration) }
        assertFails { LaboratoryCsv.parse(rows + "\"Sample, 01\",pan,0,g",DefaultCoarseConfiguration) }
        assertFails { LaboratoryCsv.parse(rows.replace("pan,0,g","pan,NaN,g"),DefaultCoarseConfiguration) }
        assertFails { LaboratoryCsv.parse(rows.replace("pan,0,g","pan,1,ton"),DefaultCoarseConfiguration) }
    }
    @Test fun repeatabilityUsesSampleStandardDeviation() {
        val a = report(); val d = GradationCalculator.fromMasses(DefaultCoarseConfiguration,listOf(.2,.1,.3,.4,null),Coverage.VISIBLE_COARSE_ONLY)
        val b = report("run-2","b".repeat(64)).copy(distribution = d,sieves = GradationCalculator.rows(d))
        val result = RepeatabilityCalculator.calculate(listOf(a,b))
        val row = result.rows.first { it.apertureUm == 19000 && it.metric == "Retained %" }
        assertEquals(15.0,row.mean,1e-8); assertEquals(kotlin.math.sqrt(50.0),row.standardDeviation,1e-8)
        assertTrue(result.rows.none { it.apertureUm == null }); assertEquals(2,result.count)
    }
    @Test fun repeatabilityRejectsRerunsDifferentSamplesAndSettings() {
        val a = report(); val b = report("run-2")
        assertFails { RepeatabilityCalculator.calculate(listOf(a,b)) }
        assertFails { RepeatabilityCalculator.calculate(listOf(a,b.copy(capture = b.capture.copy(sourceSha256 = "b".repeat(64)),provenance = b.provenance!!.copy(sampleUuid = "other")))) }
        assertFails { RepeatabilityCalculator.calculate(listOf(a,b.copy(capture = b.capture.copy(sourceSha256 = "b".repeat(64)),assumptions = MassAssumptions(2500.0)))) }
    }
    @Test fun printReadinessHasEightEdgesAndVersionedBoundaries() {
        val v = TrayVerification("id","Tray-01",CalibrationProfile(),1,100.0,List(8) { 30.0 },true)
        assertTrue(TrayReadiness.valid(v)); assertTrue(TrayReadiness.valid(v.copy(scaleMm = 101.0,markerEdgesMm = List(8) { 30.3 })))
        assertFalse(TrayReadiness.valid(v.copy(scaleMm = 101.01))); assertFalse(TrayReadiness.valid(v.copy(markerEdgesMm = List(7) { 30.0 })))
        assertFalse(TrayReadiness.valid(v.copy(confirmed = false))); assertFalse(TrayReadiness.matches(v,CalibrationProfile(background = Background.LIGHT)))
    }
    @Test fun reanalysisRetainsAcquisitionAndScientificSnapshots() {
        val old = report(); val sample = SampleRecord("sample","project","Sample-01",1,true)
        val request = ReanalysisUseCase().request(old,sample,"/stage","new-run","new-device",999,old.capture.sourceSha256!!,false)
        assertEquals(old.capture,request.originalCapture); assertEquals(old.capture.device,request.device); assertEquals(old.capture.createdAtEpochMs,request.createdAtEpochMs)
        assertEquals(old.assumptions,request.assumptions); assertEquals(old.calibration.profile,request.profile)
        assertEquals(old.id,request.provenance!!.parentRunId); assertEquals(old.provenance!!.captureId,request.provenance!!.captureId)
        assertEquals("new-device",request.provenance!!.processingDevice)
        assertFails { ReanalysisUseCase().request(old,sample,"/stage","new-run","new-device",999,"wrong",false) }
    }
    @Test fun oldPayloadHasNoFabricatedProvenanceAndHitTestingIsDeterministic() {
        val r = report().copy(schemaVersion = 2,provenance = null)
        val json = ReportJson.encodeToString(r).replace(",\"provenance\":null", "")
        val restored = ReportJson.decodeFromString<AnalysisResult>(json)
        assertEquals(2,restored.schemaVersion); assertNull(restored.provenance)
        val square = listOf(Point2(0.0,0.0),Point2(10.0,0.0),Point2(10.0,10.0),Point2(0.0,10.0))
        assertTrue(ParticleSelection.contains(Point2(5.0,5.0),square)); assertFalse(ParticleSelection.contains(Point2(15.0,5.0),square))
        assertFalse(ParticleSelection.contains(Point2(5.0,5.0),emptyList()))
    }
}
