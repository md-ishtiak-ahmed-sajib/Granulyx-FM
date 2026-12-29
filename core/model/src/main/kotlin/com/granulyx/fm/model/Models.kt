package com.granulyx.fm.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val ReportJson = Json { encodeDefaults = true; ignoreUnknownKeys = false }
const val ALGORITHM_VERSION = "coarse-classical-1.0"
const val REPORT_SCHEMA = 4
const val QUICK_ALGORITHM_VERSION = "quick-coarse-classical-1.0"
@Serializable enum class CaptureProtocol { CONTROLLED_TRAY, QUICK_REFERENCE }
@Serializable enum class AcquisitionSource { CAMERA, IMPORT }

/** Coordinates refer to the oriented, native source, never a screen or thumbnail. */
@Serializable data class SampleRegion(val left: Double, val top: Double, val right: Double, val bottom: Double, val sourceWidth: Int, val sourceHeight: Int) {
    init {
        require(sourceWidth > 0 && sourceHeight > 0)
        require(listOf(left, top, right, bottom).all { it.isFinite() })
        require(left >= 0 && top >= 0 && right <= sourceWidth && bottom <= sourceHeight && right > left && bottom > top)
    }
}

@Serializable enum class MaterialType { COARSE_AGGREGATE, FINE_AGGREGATE, CUSTOM }
@Serializable enum class Background { DARK, LIGHT }
@Serializable enum class Coverage { COMPLETE, VISIBLE_COARSE_ONLY, INCOMPLETE }
@Serializable enum class MassMethod { GEOMETRIC, REGRESSION }
@Serializable data class Point2(val x: Double, val y: Double)
@Serializable data class RectangleMm(val x: Double, val y: Double, val width: Double, val height: Double)

@Serializable data class SieveDefinition(val apertureUm: Int, val includedInFm: Boolean = false) {
    init { require(apertureUm > 0) { "Sieve aperture must be positive" } }
    val apertureMm: Double get() = apertureUm / 1000.0
}
@Serializable data class SieveConfiguration(val id: String, val name: String, val sieves: List<SieveDefinition>, val version: Int = 1) {
    init {
        require(id.isNotBlank() && version > 0)
        require(sieves.isNotEmpty() && sieves.zipWithNext().all { (a, b) -> a.apertureUm > b.apertureUm }) { "Sieves must be unique and descending" }
    }
}
val DefaultCoarseConfiguration = SieveConfiguration("coarse-4750-20000", "Coarse research PSD", listOf(19000, 12500, 9500, 4750).map { SieveDefinition(it) })
val DefaultFineConfiguration = SieveConfiguration("fine-fm", "Fine FM calculation only", listOf(4750, 2360, 1180, 600, 300, 150).map { SieveDefinition(it, true) })

@Serializable data class CalibrationProfile(
    val id: String = "a4-four-marker-v1",
    val version: Int = 1,
    val dictionary: String = "DICT_4X4_50",
    val markerSizeMm: Double = 30.0,
    val markerOrigins: List<Point2> = listOf(Point2(10.0, 10.0), Point2(257.0, 10.0), Point2(257.0, 170.0), Point2(10.0, 170.0)),
    val roi: RectangleMm? = RectangleMm(58.5, 50.0, 180.0, 110.0),
    val background: Background = Background.DARK,
    val printScaleVerified: Boolean = false,
    val minimumPixelsPerMm: Double = 8.0,
    val maximumHeldOutErrorPx: Double = 4.0,
    val maximumPerspectiveRatio: Double = 1.4,
    val minimumFocusVariance: Double = 50.0,
    val protocol: CaptureProtocol = CaptureProtocol.CONTROLLED_TRAY,
    val maximumReferenceDimensionError: Double = .02
) {
    init {
        require(id.isNotBlank() && version > 0)
        require(dictionary == "DICT_4X4_50")
        if(protocol == CaptureProtocol.QUICK_REFERENCE) require(id == "quick-two-marker-v1" && version == 1 && markerSizeMm == 30.0 && minimumPixelsPerMm >= 8.0 && maximumReferenceDimensionError <= .02 && maximumPerspectiveRatio <= 1.4) { "Unsupported or weakened quick-reference profile." }
        require(if (protocol == CaptureProtocol.CONTROLLED_TRAY) markerOrigins.size == 4 && roi != null else markerOrigins.isEmpty() && roi == null)
        require(listOf(markerSizeMm, minimumPixelsPerMm, maximumHeldOutErrorPx, maximumPerspectiveRatio, minimumFocusVariance, maximumReferenceDimensionError).all { it.isFinite() && it > 0 })
        roi?.let { require(it.width.isFinite() && it.width > 0 && it.height.isFinite() && it.height > 0) }
        require(markerOrigins.all { it.x.isFinite() && it.y.isFinite() })
    }
}
fun quickReferenceProfile(background: Background = Background.LIGHT) = CalibrationProfile(id = "quick-two-marker-v1", markerOrigins = emptyList(), roi = null, background = background, protocol = CaptureProtocol.QUICK_REFERENCE)
@Serializable data class MarkerObservation(val id: Int, val corners: List<Point2>)
@Serializable data class CalibrationResult(
    val profile: CalibrationProfile,
    val observations: List<MarkerObservation>,
    val imageToBoard: List<Double>,
    val imageToRoi: List<Double>,
    val pixelsPerMm: Double,
    val nativePixelsPerMm: Double,
    val heldOutErrorPx: Double?,
    val perspectiveRatio: Double,
    val decodedWidth: Int,
    val decodedHeight: Int,
    val roiWidth: Int,
    val roiHeight: Int,
    val limitations: List<String> = listOf("Planar scale does not correct particle height or unknown lens distortion.", "Quality thresholds are experimental, not laboratory accuracy evidence."),
    val referenceDimensionError: Double? = null,
    val sampleRegion: SampleRegion? = null,
    val samplePolygonRoiPx: List<Point2> = emptyList()
) {
    init {
        require(pixelsPerMm.isFinite() && pixelsPerMm > 0 && nativePixelsPerMm.isFinite() && nativePixelsPerMm >= pixelsPerMm)
        require(imageToBoard.size == 9 && imageToRoi.size == 9 && (imageToBoard + imageToRoi).all { it.isFinite() })
    }
}

/** Pixel geometry is never accepted by a mass or sieve estimator. */
data class PixelParticleMeasurement(
    val id: Long, val contour: List<Point2>, val areaPx2: Double, val perimeterPx: Double,
    val majorAxisPx: Double, val minorAxisPx: Double, val feretMaxPx: Double, val feretMinPx: Double,
    val circularity: Double, val solidity: Double
)
@Serializable data class ParticleMeasurement(
    val id: Long, val contourRoiPx: List<Point2>, val areaMm2: Double, val perimeterMm: Double,
    val majorAxisMm: Double, val minorAxisMm: Double, val feretMaxMm: Double, val feretMinMm: Double,
    val equivalentDiameterMm: Double, val circularity: Double, val solidity: Double, val aspectRatio: Double
) {
    init {
        require(listOf(areaMm2, perimeterMm, majorAxisMm, minorAxisMm, feretMaxMm, feretMinMm, equivalentDiameterMm, aspectRatio).all { it.isFinite() && it > 0 })
        require(circularity.isFinite() && circularity in 0.0..1.0 && solidity.isFinite() && solidity in 0.0..1.0)
    }
}
@Serializable data class ParticleExclusion(val id: Long, val reason: String, val contourRoiPx: List<Point2>, val areaPx2: Double)
@Serializable data class MassAssumptions(val densityKgPerM3: Double = 2650.0, val thicknessFactor: Double = 0.65) {
    init { require(densityKgPerM3.isFinite() && densityKgPerM3 > 0 && thicknessFactor.isFinite() && thicknessFactor > 0 && thicknessFactor <= 1) }
}
@Serializable data class MassBin(val apertureUm: Int?, val massKg: Double?, val fraction: Double?) {
    init {
        require(apertureUm == null || apertureUm > 0)
        require(massKg == null || massKg.isFinite() && massKg >= 0)
        require(fraction == null || fraction.isFinite() && fraction in 0.0..1.000000001)
    }
}
@Serializable data class MassDistribution(
    val configuration: SieveConfiguration, val bins: List<MassBin>, val totalEstimatedMassKg: Double?,
    val coverage: Coverage, val method: MassMethod, val scopeLabel: String, val warnings: List<String> = emptyList()
)
@Serializable data class SieveResult(val apertureUm: Int?, val estimatedMassKg: Double?, val percentRetained: Double?, val cumulativePercentRetained: Double?, val percentPassing: Double?)
@Serializable data class FinenessModulusResult(val fm: Double?, val unavailableReason: String?)
@Serializable data class DiagnosticDistributions(val countFractions: List<Double>, val areaFractions: List<Double>, val volumeFractions: List<Double>)
@Serializable data class QualityEvidence(val focusVariance: Double, val meanLuminance: Double, val foregroundFraction: Double, val warnings: List<String>)
@Serializable data class ModelMetadata(val name: String, val version: String, val datasetVersion: String, val datasetHash: String, val validationStatus: String)
@Serializable data class CaptureMetadata(val nativeWidth: Int, val nativeHeight: Int, val exifOrientation: Int, val cameraId: String, val device: String, val createdAtEpochMs: Long, val sourceSha256: String? = null,
    val acquisitionSource: AcquisitionSource = AcquisitionSource.CAMERA, val acquisitionTimeKnown: Boolean = true)
@Serializable data class AnalysisResult(
    val id: String, val sampleId: String, val capture: CaptureMetadata, val calibration: CalibrationResult,
    val particles: List<ParticleMeasurement>, val exclusions: List<ParticleExclusion>, val distribution: MassDistribution,
    val sieves: List<SieveResult>, val fm: FinenessModulusResult, val diagnostics: DiagnosticDistributions,
    val quality: QualityEvidence, val assumptions: MassAssumptions, val model: ModelMetadata? = null,
    val algorithmVersion: String = ALGORITHM_VERSION, val schemaVersion: Int = REPORT_SCHEMA,
    val researchStatus: String = "Uncalibrated geometric estimate. Physical sieve analysis remains the ground truth.",
    val imageFiles: List<String> = listOf("original.jpg", "rectified.jpg", "overlay.jpg"),
    val provenance: RunProvenance? = null,
    val flatSurfaceConfirmed: Boolean = false
)
data class AnalysisSummary(val id: String, val sampleId: String, val createdAtEpochMs: Long, val particleCount: Int, val fm: Double?, val method: String, val legacy: Boolean = false)
data class StoredAnalysis(val summary: AnalysisSummary, val report: AnalysisResult?, val unavailableReason: String? = null)
@Serializable data class AnalysisRequest(val id: String, val sampleId: String, val stagedDirectory: String, val device: String, val cameraId: String, val createdAtEpochMs: Long, val profile: CalibrationProfile, val configuration: SieveConfiguration, val assumptions: MassAssumptions, val debug: Boolean = false, val provenance: RunProvenance? = null, val originalCapture: CaptureMetadata? = null,
    val sampleRegion: SampleRegion? = null, val flatSurfaceConfirmed: Boolean = false)
enum class AnalysisStage { DECODE, CALIBRATE, RECTIFY, QUALITY, SEGMENT, MEASURE, GRADATION, REPORT }
enum class FailureCode { IMAGE, MARKER, CALIBRATION, RESOLUTION, FOCUS, EXPOSURE, OVERLAP, NO_PARTICLES, UNSUPPORTED, MODEL, STORAGE }
class AnalysisFailure(val code: FailureCode, message: String, val action: String) : Exception(message)
sealed interface AnalysisState {
    data object Idle : AnalysisState
    data object Capturing : AnalysisState
    data object Checking : AnalysisState
    data class Processing(val stage: AnalysisStage) : AnalysisState
    data class Rejected(val code: FailureCode, val message: String, val action: String) : AnalysisState
    data class Failed(val message: String) : AnalysisState
    data object Cancelled : AnalysisState
    data class Completed(val result: AnalysisResult) : AnalysisState
}

@Serializable data class RegressionArtifact(
    val schemaVersion: Int = 1, val modelName: String, val modelVersion: String, val datasetVersion: String,
    val datasetHash: String, val validationStatus: String, val reviewedForDeployment: Boolean = false,
    val featureSchema: List<String>, val scales: List<Double>, val coefficients: List<List<Double>>,
    val intercepts: List<Double>, val sieveAperturesUm: List<Int>, val coverage: Coverage = Coverage.VISIBLE_COARSE_ONLY,
    val metrics: Map<String, Double>, val trainingSampleIds: List<String>, val validationSampleIds: List<String>, val testSampleIds: List<String>, val captureProtocol: CaptureProtocol = CaptureProtocol.CONTROLLED_TRAY
)
