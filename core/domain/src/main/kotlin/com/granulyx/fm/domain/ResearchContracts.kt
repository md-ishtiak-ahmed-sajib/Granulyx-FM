package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs
import kotlin.math.sqrt

interface SpecimenRepository {
    fun observeProjects(): Flow<List<ProjectRecord>>
    fun observeSamples(): Flow<List<SampleRecord>>
    suspend fun saveProject(project: ProjectRecord)
    suspend fun saveSample(sample: SampleRecord)
    suspend fun lockSample(id: String)
    suspend fun associate(reportId: String, sampleUuid: String)
}
interface DraftSessionRepository {
    suspend fun current(): DraftSession?
    suspend fun put(session: DraftSession)
    suspend fun discard(id: String)
}
interface LaboratoryRepository {
    fun observeLaboratory(): Flow<List<LaboratoryRecord>>
    suspend fun saveLaboratory(record: LaboratoryRecord)
}
interface TrayVerificationRepository {
    fun observeVerifications(): Flow<List<TrayVerification>>
    suspend fun saveVerification(record: TrayVerification)
}

object TrayReadiness {
    const val RELATIVE_TOLERANCE = .01
    fun valid(record: TrayVerification): Boolean = record.policyVersion == 1 && record.trayId.isNotBlank() && record.confirmed &&
        record.markerEdgesMm.size == (if (record.profile.protocol == CaptureProtocol.CONTROLLED_TRAY) 8 else 4) && within(record.scaleMm, 100.0) && record.markerEdgesMm.all { within(it, record.profile.markerSizeMm) }
    private fun within(value: Double, nominal: Double) = value.isFinite() && value > 0 && abs(value / nominal - 1) <= RELATIVE_TOLERANCE + 1e-10
    fun matches(record: TrayVerification, profile: CalibrationProfile) = valid(record) && record.profile.copy(printScaleVerified = false) == profile.copy(printScaleVerified = false)
}

object LaboratoryComparisonCalculator {
    fun validate(lab: LaboratoryRecord) {
        require(lab.sampleUuid.isNotBlank() && lab.sameSpecimenConfirmed) { "Confirm the same photographed physical specimen." }
        require(lab.massesKg.size == lab.configuration.sieves.size + 1) { "Every sieve and pan is required." }
        require(lab.massesKg.all { it.isFinite() && it >= 0 } && lab.massesKg.sum().let { it.isFinite() && it > 0 }) { "Mass must be finite, non-negative, and total greater than zero." }
    }
    fun compare(report: AnalysisResult, lab: LaboratoryRecord, associatedSampleUuid: String? = report.provenance?.sampleUuid): LaboratoryComparison {
        validate(lab)
        val physical = GradationCalculator.rows(GradationCalculator.fromMasses(lab.configuration, lab.massesKg, Coverage.COMPLETE))
        val reason = when {
            associatedSampleUuid != lab.sampleUuid -> "Link the report to this physical sample first."
            report.distribution.configuration != lab.configuration -> "Sieve configurations differ."
            report.exclusions.isNotEmpty() -> "Excluded contours prevent the initial numerical comparison."
            report.distribution.coverage == Coverage.INCOMPLETE -> "Image coverage is incomplete."
            report.distribution.bins.dropLast(1).any { it.fraction == null } -> "A coarse image fraction is unknown."
            lab.massesKg.dropLast(1).sum() <= 0 -> "No measured coarse mass."
            else -> null
        }
        if (reason != null) return LaboratoryComparison(physical, emptyList(), reason)
        val labTotal = lab.massesKg.dropLast(1).sum()
        val imageTotal = report.distribution.bins.dropLast(1).sumOf { it.fraction!! }
        require(imageTotal.isFinite() && imageTotal > 0)
        val rows = lab.configuration.sieves.mapIndexed { i, sieve ->
            val measured = lab.massesKg[i] / labTotal * 100
            val estimated = report.distribution.bins[i].fraction!! / imageTotal * 100
            val measuredCumulative = lab.massesKg.take(i+1).sum() / labTotal * 100
            val imageCumulative = report.distribution.bins.take(i+1).sumOf { it.fraction!! } / imageTotal * 100
            ComparisonRow(sieve.apertureUm, measured, estimated, estimated - measured, measuredCumulative, imageCumulative, imageCumulative - measuredCumulative)
        }
        return LaboratoryComparison(physical, rows, null)
    }
}

object RepeatabilityCalculator {
    fun compatible(a: AnalysisResult, b: AnalysisResult): Boolean = ReportCompatibility.compatible(a,b)
    fun calculate(reports: List<AnalysisResult>, associations: Map<String, String> = emptyMap()): RepeatabilityResult {
        require(reports.size >= 2) { "Choose at least two photographs." }
        val samples = reports.map { it.provenance?.sampleUuid ?: associations[it.id] }
        require(samples.none { it == null } && samples.distinct().size == 1) { "Reports must belong to one physical sample." }
        val hashes = reports.map { it.capture.sourceSha256 }
        require(hashes.none { it == null } && hashes.distinct().size == reports.size) { "Reanalysis of one photograph is not an independent repeat." }
        require(reports.map { it.provenance?.captureId ?: it.id }.distinct().size == reports.size)
        require(reports.all { compatible(reports.first(), it) }) { "Configurations, assumptions, methods and versions must match." }
        val rows = mutableListOf<RepeatabilityRow>()
        for (i in reports.first().sieves.indices) for (metric in listOf("Retained %", "Cumulative retained %")) {
            val values = reports.map { if (metric == "Retained %") it.sieves[i].percentRetained else it.sieves[i].cumulativePercentRetained }
            if (values.any { it == null }) continue
            val known = values.filterNotNull(); val mean = known.average()
            rows += RepeatabilityRow(reports.first().sieves[i].apertureUm, metric, known.size, mean, sqrt(known.sumOf { (it - mean) * (it - mean) } / (known.size - 1)), known.min(), known.max())
        }
        return RepeatabilityResult(reports.size, rows, reports.map { it.id })
    }
}

/** RFC4180-style quoted fields, explicit units, no partial imports or inferred zeros. */
object LaboratoryCsv {
    fun parse(text: String, configuration: SieveConfiguration): Map<String, List<Double>> {
        val rows = mutableListOf<List<String>>(); val row = mutableListOf<String>(); val field = StringBuilder(); var quoted = false; var i = 0
        fun endField() { row += field.toString(); field.clear() }
        fun endRow() { endField(); if (row.any { it.isNotBlank() }) rows += row.toList(); row.clear() }
        while (i < text.length) {
            val c = text[i++]
            if (c == '"') { if (quoted && i < text.length && text[i] == '"') { field.append('"'); i++ } else quoted = !quoted }
            else if (c == ',' && !quoted) endField()
            else if ((c == '\n' || c == '\r') && !quoted) { if (c == '\r' && i < text.length && text[i] == '\n') i++; endRow() }
            else field.append(c)
        }
        require(!quoted) { "CSV quote is not closed." }; if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        require(rows.size > 1) { "CSV is empty." }
        val header = rows.first().map { it.trim().removePrefix("\uFEFF") }
        require(header.distinct().size == header.size && header.containsAll(listOf("sample_id", "aperture_um", "mass", "unit"))) { "Required columns: sample_id, aperture_um, mass, unit." }
        val values = linkedMapOf<String, MutableMap<Int?, Double>>()
        rows.drop(1).forEach { cells ->
            require(cells.size == header.size) { "CSV row has the wrong number of columns." }
            fun cell(key: String) = cells[header.indexOf(key)].trim()
            val sample = cell("sample_id"); require(sample.isNotBlank())
            val key = if (cell("aperture_um") == "pan") null else cell("aperture_um").toIntOrNull() ?: error("Use integer micrometres or pan.")
            require(key in SieveBinning.keys(configuration)) { "Unknown sieve aperture." }
            val value = cell("mass").toDoubleOrNull() ?: error("Missing or invalid mass.")
            val kg = when(cell("unit")) { "g" -> value / 1000; "kg" -> value; else -> error("Mass unit must be g or kg.") }
            require(kg.isFinite() && kg >= 0)
            val bins = values.getOrPut(sample) { linkedMapOf() }; require(!bins.containsKey(key)) { "Duplicate sieve row." }; bins[key] = kg
        }
        return values.mapValues { (_, bins) -> SieveBinning.keys(configuration).map { key -> bins[key] ?: error("Every sieve and pan is required, including zero masses.") }.also { require(it.sum().let { sum -> sum.isFinite() && sum > 0 }) } }
    }
}
