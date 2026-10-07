package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import java.util.Locale
import kotlin.test.*

class ReportExporterTest {
    @Test fun retainsUnknownsUnitsVersionsAndSafeTextAcrossLocales() {
        val identity = listOf(1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0)
        val calibration = CalibrationResult(CalibrationProfile(printScaleVerified=true),emptyList(),identity,identity,10.0,10.0,.1,1.0,2970,2100,1800,1100)
        val distribution = GradationCalculator.fromMasses(DefaultCoarseConfiguration,listOf(.001,.002,.003,.004,null),Coverage.VISIBLE_COARSE_ONLY)
        val report = AnalysisResult("fixture","=sum(1,2)\n\"sample\"",CaptureMetadata(2970,2100,1,"fixture","fixture",1),calibration,emptyList(),emptyList(),distribution,
            GradationCalculator.rows(distribution),FinenessModulusCalculator().calculate(distribution),DiagnosticDistributions(emptyList(),emptyList(),emptyList()),QualityEvidence(99.0,100.0,.1,emptyList()),MassAssumptions())
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val csv = ReportExporter.csv(report)
            assertTrue(csv.contains("mass_kg,percent_retained,cumulative_retained_percent"))
            assertTrue(csv.contains("\"'=sum(1,2)\n\"\"sample\"\"\""))
            assertTrue(csv.contains(",12.5,0.002,20.0,30.0,70.0,"))
            assertTrue(csv.contains(",pan,,,,,,\"This configuration"))
            assertTrue(csv.contains("\"VISIBLE_COARSE_ONLY\",\"GEOMETRIC\""))
            assertTrue(csv.endsWith("\r\n"))
        } finally { Locale.setDefault(previous) }
    }
}
