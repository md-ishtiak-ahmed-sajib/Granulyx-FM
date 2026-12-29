package com.granulyx.fm.domain

import com.granulyx.fm.model.*
import kotlinx.coroutines.flow.Flow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt

interface CalibrationEngine<T> { fun calibrate(image: T, profile: CalibrationProfile, nativeScale: Double, region: SampleRegion? = null): CalibrationResult }
interface ImageQualityAnalyzer<T> { fun assess(image: T, calibration: CalibrationResult): QualityEvidence }
interface ParticleSegmenter<T> { fun segment(image: T, calibration: CalibrationResult): SegmentationResult }
data class SegmentationResult(val particles: List<PixelParticleMeasurement>, val exclusions: List<ParticleExclusion>, val foregroundFraction: Double)
interface SieveSizeEstimator { fun estimate(particle: ParticleMeasurement): Double }
class FeretMinSieveSizeEstimator : SieveSizeEstimator { override fun estimate(particle: ParticleMeasurement) = particle.feretMinMm }
interface MassEstimationModel { fun estimateMassKg(particle: ParticleMeasurement): Double }
interface AnalysisRepository {
    suspend fun save(result: AnalysisResult, stagedDirectory: String)
    suspend fun get(id: String): StoredAnalysis?
    fun observeHistory(): Flow<List<AnalysisSummary>>
}
interface DistributionPredictor { fun predict(features: List<Double>, configuration: SieveConfiguration, coverage: Coverage, protocol: CaptureProtocol = CaptureProtocol.CONTROLLED_TRAY): MassDistribution }

object PhysicalMeasurements {
    fun convert(pixel: PixelParticleMeasurement, pixelsPerMm: Double): ParticleMeasurement {
        require(pixelsPerMm.isFinite() && pixelsPerMm > 0) { "Valid calibration is required" }
        val area = pixel.areaPx2 / (pixelsPerMm * pixelsPerMm)
        return ParticleMeasurement(pixel.id, pixel.contour, area, pixel.perimeterPx / pixelsPerMm,
            pixel.majorAxisPx / pixelsPerMm, pixel.minorAxisPx / pixelsPerMm,
            pixel.feretMaxPx / pixelsPerMm, pixel.feretMinPx / pixelsPerMm,
            sqrt(4.0 * area / PI), pixel.circularity, pixel.solidity, pixel.majorAxisPx / pixel.minorAxisPx)
    }
}

class GeometricMassEstimator(val assumptions: MassAssumptions = MassAssumptions()) : MassEstimationModel {
    override fun estimateMassKg(particle: ParticleMeasurement): Double =
        particle.areaMm2 * particle.minorAxisMm * assumptions.thicknessFactor * assumptions.densityKgPerM3 / 1_000_000_000.0
}

object SieveBinning {
    /** Equal to an aperture is retained on that sieve; the final index is pan. */
    fun index(sizeMm: Double, configuration: SieveConfiguration): Int {
        require(sizeMm.isFinite() && sizeMm >= 0)
        val index = configuration.sieves.indexOfFirst { sizeMm * 1000.0 >= it.apertureUm }
        return if (index == -1) configuration.sieves.size else index
    }
    fun keys(configuration: SieveConfiguration): List<Int?> = configuration.sieves.map { it.apertureUm } + listOf(null)
}

object GradationCalculator {
    fun fromMasses(configuration: SieveConfiguration, massesKg: List<Double?>, coverage: Coverage, method: MassMethod = MassMethod.GEOMETRIC): MassDistribution {
        require(massesKg.size == configuration.sieves.size + 1) { "Every sieve and pan must be represented" }
        require(massesKg.all { it == null || it.isFinite() && it >= 0 }) { "Masses must be finite and non-negative" }
        require(coverage != Coverage.COMPLETE || massesKg.none { it == null }) { "Complete coverage cannot contain unknown fractions" }
        val total = massesKg.filterNotNull().sum()
        require(total.isFinite() && total > 0) { "No represented mass" }
        val bins = SieveBinning.keys(configuration).zip(massesKg).map { (key, mass) -> MassBin(key, mass, mass?.div(total)) }
        return MassDistribution(configuration, bins, total, coverage, method,
            if (coverage == Coverage.COMPLETE) "Photographed specimen" else "Detected visible coarse fraction only",
            if (coverage == Coverage.COMPLETE) emptyList() else listOf("Unobserved size fractions are unknown, not zero. Distribution is normalized only over represented particles."))
    }

    fun validate(distribution: MassDistribution) {
        require(distribution.bins.map { it.apertureUm } == SieveBinning.keys(distribution.configuration)) { "Sieve/pan keys do not match configuration" }
        val total = distribution.totalEstimatedMassKg
        require(total == null || total.isFinite() && total > 0)
        val fractions = distribution.bins.mapNotNull { it.fraction }
        require(fractions.isNotEmpty() && abs(fractions.sum() - 1.0) <= 1e-8) { "Represented fractions must sum to one" }
        if (distribution.coverage == Coverage.COMPLETE) require(distribution.bins.none { it.fraction == null }) { "Missing fractions" }
        if (total != null) {
            require(abs(distribution.bins.sumOf { it.massKg ?: 0.0 } - total) <= maxOf(1e-12, total * 1e-8)) { "Represented masses disagree with total" }
            distribution.bins.forEach {
                val fraction = it.fraction
                val mass = it.massKg
                require((fraction == null && mass == null) || (fraction != null && mass != null && abs(mass / total - fraction) <= 1e-8)) { "Mass and fraction disagree" }
            }
        } else require(distribution.bins.all { it.massKg == null }) { "Absolute mass requires total-mass provenance" }
    }

    fun rows(distribution: MassDistribution): List<SieveResult> {
        validate(distribution)
        var cumulative: Double? = 0.0
        return distribution.bins.map { bin ->
            val fraction = bin.fraction
            cumulative = if (cumulative == null || fraction == null) null else cumulative!! + fraction * 100.0
            SieveResult(bin.apertureUm, bin.massKg, bin.fraction?.times(100.0), cumulative?.coerceIn(0.0, 100.0), cumulative?.let { (100.0 - it).coerceIn(0.0, 100.0) })
        }
    }
}

class FinenessModulusCalculator {
    fun calculate(distribution: MassDistribution): FinenessModulusResult {
        GradationCalculator.validate(distribution)
        if (distribution.configuration.sieves.none { it.includedInFm }) return FinenessModulusResult(null, "This configuration defines coarse PSD only; no FM series is selected.")
        if (distribution.coverage != Coverage.COMPLETE || distribution.bins.any { it.fraction == null }) return FinenessModulusResult(null, "Required sample fractions are not covered; FM is unavailable.")
        val rows = GradationCalculator.rows(distribution)
        val sum = distribution.configuration.sieves.indices.filter { distribution.configuration.sieves[it].includedInFm }.sumOf { rows[it].cumulativePercentRetained!! }
        return FinenessModulusResult(sum / 100.0, null)
    }
}

object ParticleDistributions {
    fun diagnostics(particles: List<ParticleMeasurement>, configuration: SieveConfiguration, assumptions: MassAssumptions): DiagnosticDistributions {
        require(particles.isNotEmpty())
        val counts = DoubleArray(configuration.sieves.size + 1)
        val areas = DoubleArray(counts.size)
        val volumes = DoubleArray(counts.size)
        particles.forEach { p ->
            val bin = SieveBinning.index(p.feretMinMm, configuration)
            counts[bin]++; areas[bin] += p.areaMm2; volumes[bin] += p.areaMm2 * p.minorAxisMm * assumptions.thicknessFactor
        }
        fun normalize(a: DoubleArray): List<Double> { val total = a.sum(); require(total > 0); return a.map { it / total } }
        return DiagnosticDistributions(normalize(counts), normalize(areas), normalize(volumes))
    }
    fun masses(particles: List<ParticleMeasurement>, configuration: SieveConfiguration, assumptions: MassAssumptions): MassDistribution {
        val values = DoubleArray(configuration.sieves.size + 1)
        val estimator = GeometricMassEstimator(assumptions)
        particles.forEach { values[SieveBinning.index(it.feretMinMm, configuration)] += estimator.estimateMassKg(it) }
        val masses = values.mapIndexed { index, value -> if (index == values.lastIndex && value == 0.0) null else value }
        return GradationCalculator.fromMasses(configuration, masses, Coverage.VISIBLE_COARSE_ONLY)
    }
    fun featureNames(configuration: SieveConfiguration): List<String> = listOf("count", "area", "volume").flatMap { group -> SieveBinning.keys(configuration).map { "$group:${it ?: "pan"}" } } + listOf("meanAspectRatio", "meanSolidity")
    fun features(diagnostics: DiagnosticDistributions, particles: List<ParticleMeasurement>): List<Double> =
        diagnostics.countFractions + diagnostics.areaFractions + diagnostics.volumeFractions + listOf(particles.map { it.aspectRatio }.average(), particles.map { it.solidity }.average())
}

class RegressionPredictor(private val artifact: RegressionArtifact) : DistributionPredictor {
    init {
        require(artifact.schemaVersion == 1 && artifact.reviewedForDeployment && artifact.validationStatus == "evaluated") { "Model is untrained or not reviewed for deployment" }
        require(artifact.datasetHash.matches(Regex("[a-f0-9]{64}")) && artifact.modelVersion.isNotBlank())
        val splits = listOf(artifact.trainingSampleIds.toSet(), artifact.validationSampleIds.toSet(), artifact.testSampleIds.toSet())
        require(splits.all { it.isNotEmpty() } && splits[0].intersect(splits[1]).isEmpty() && splits[0].intersect(splits[2]).isEmpty() && splits[1].intersect(splits[2]).isEmpty()) { "Model sample splits are invalid" }
        require(artifact.metrics.isNotEmpty() && artifact.metrics.values.all { it.isFinite() && it >= 0 })
        require(artifact.scales.size == artifact.featureSchema.size && artifact.scales.all { it.isFinite() && it > 0 })
        require(artifact.coefficients.size == artifact.sieveAperturesUm.size + 1 && artifact.intercepts.size == artifact.coefficients.size)
        require(artifact.coefficients.all { row -> row.size == artifact.scales.size && row.all { it.isFinite() && it >= 0 } } && artifact.intercepts.all { it.isFinite() && it >= 0 })
    }
    override fun predict(features: List<Double>, configuration: SieveConfiguration, coverage: Coverage, protocol: CaptureProtocol): MassDistribution {
        require(configuration.sieves.map { it.apertureUm } == artifact.sieveAperturesUm && artifact.featureSchema == ParticleDistributions.featureNames(configuration)) { "Model sieve or feature schema mismatch" }
        require(features.size == artifact.scales.size && features.all { it.isFinite() && it >= 0 })
        require(protocol == artifact.captureProtocol) { "Model capture protocol mismatch" }
        require(coverage == artifact.coverage) { "Model scope mismatch" }
        val raw = artifact.coefficients.mapIndexed { index, row -> artifact.intercepts[index] + row.indices.sumOf { row[it] * features[it] / artifact.scales[it] } }
        val sum = raw.sum(); require(sum.isFinite() && sum > 0) { "Model predicts no mass" }
        val bins = SieveBinning.keys(configuration).mapIndexed { index, key -> MassBin(key, null, raw[index] / sum) }
        return MassDistribution(configuration, bins, null, coverage, MassMethod.REGRESSION, "Regression estimate for matched photographed specimen scope")
    }
    fun metadata() = ModelMetadata(artifact.modelName, artifact.modelVersion, artifact.datasetVersion, artifact.datasetHash, artifact.validationStatus)
}

object ReportExporter {
    private fun text(value: String): String {
        val safe = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'" + value else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    fun csv(report: AnalysisResult): String {
        val header = "schema,id,sample_id,created_at_epoch_ms,algorithm,model,dataset,calibration_profile,coverage,method,scope,research_status,sieve_mm,mass_kg,percent_retained,cumulative_retained_percent,percent_passing,fm,fm_unavailable_reason,physical_sample_uuid,project_id,source_capture_id,parent_run_id,processed_at_epoch_ms,processing_device,verification_id,source,operator,lighting,preparation,notes,capture_protocol,profile_version,reference_dimension_error,region_left_px,region_top_px,region_right_px,region_bottom_px,acquisition_source,acquisition_time_known,flat_surface_confirmed,source_sha256,native_width_px,native_height_px,exif_orientation,region_source_width_px,region_source_height_px"
        return header + "\r\n" + report.sieves.joinToString("\r\n") { row ->
            listOf(report.schemaVersion.toString(), text(report.id), text(report.sampleId), if(report.capture.acquisitionTimeKnown) report.capture.createdAtEpochMs.toString() else "",
                text(report.algorithmVersion), text(report.model?.version ?: "untrained-geometric"), text(report.model?.datasetVersion ?: ""), text(report.calibration.profile.id),
                text(report.distribution.coverage.name), text(report.distribution.method.name), text(report.distribution.scopeLabel), text(report.researchStatus),
                row.apertureUm?.let { (it / 1000.0).toString() } ?: "pan", row.estimatedMassKg?.toString() ?: "", row.percentRetained?.toString() ?: "",
                row.cumulativePercentRetained?.toString() ?: "", row.percentPassing?.toString() ?: "", report.fm.fm?.toString() ?: "", text(report.fm.unavailableReason ?: ""),
                text(report.provenance?.sampleUuid ?: ""),text(report.provenance?.projectId ?: ""),text(report.provenance?.captureId ?: ""),text(report.provenance?.parentRunId ?: ""),report.provenance?.processedAtEpochMs?.toString() ?: "",text(report.provenance?.processingDevice ?: ""),text(report.provenance?.verificationId ?: ""),text(report.provenance?.notes?.source ?: ""),text(report.provenance?.notes?.operator ?: ""),text(report.provenance?.notes?.lighting ?: ""),text(report.provenance?.notes?.preparation ?: ""),text(report.provenance?.notes?.text ?: ""),text(report.calibration.profile.protocol.name),report.calibration.profile.version.toString(),report.calibration.referenceDimensionError?.toString() ?: "",report.calibration.sampleRegion?.left?.toString() ?: "",report.calibration.sampleRegion?.top?.toString() ?: "",report.calibration.sampleRegion?.right?.toString() ?: "",report.calibration.sampleRegion?.bottom?.toString() ?: "",text(report.capture.acquisitionSource.name),report.capture.acquisitionTimeKnown.toString(),report.flatSurfaceConfirmed.toString(),text(report.capture.sourceSha256 ?: ""),report.capture.nativeWidth.toString(),report.capture.nativeHeight.toString(),report.capture.exifOrientation.toString(),report.calibration.sampleRegion?.sourceWidth?.toString() ?: "",report.calibration.sampleRegion?.sourceHeight?.toString() ?: "").joinToString(",")
        } + "\r\n"
    }
}
