# Image analysis

Requirement: FR-03 in [PRD](../PRD.md). Work: [T03](../../TASKS.md#t03). Related: [Algorithm](../ALGORITHM.md), [Calibration](calibration.md), [Results](results.md).

## Purpose and user flow

Coordinate an auditable capture-to-result process. After capture, show quality validation and processing stages, permit cancellation, and present either a research result or an actionable error. Expensive work runs after capture, outside Composables and the UI thread.

## Inputs and outputs

Inputs are the full-resolution image, orientation, material, sieve/calibration/model profiles, device, and timestamp. Outputs are an `AnalysisResult` with provenance and diagnostics, optional debug artifacts, or a typed stage failure/cancellation. Rejected captures never become saved successful results.

## Interfaces and ownership

Boundaries: `ImageQualityAnalyzer`, `CalibrationEngine`, `ParticleSegmenter`, `SieveSizeEstimator`, `MassEstimationModel`, `DistributionPredictor` and `FinenessModulusCalculator`. Suspending `AnalysisPipeline.analyze(request, onStage)` runs on `Dispatchers.Default`; coroutine checkpoints support cancellation and `AnalysisFailure` supplies a code and recapture action.

Target sequence: normalize orientation → marker/calibration → rectify/crop ROI → quality/resolution decision → illumination normalization → segmentation/separation → physical features and exclusions → size/mass estimation → gradation/FM → confidence/provenance. Live preview can provide early guidance but cannot replace captured-image validation.

`GranulyxViewModel` exposes observable stage state while calculations remain independently testable. Confidence reports quality evidence and uncalibrated statistical uncertainty; there is no fixed probability score.

The nested Capture analysis route hides primary navigation while busy. Android Back offers Keep running or Stop analysis; cancellation/rejection shows a recapture action. Stage names are real pipeline events, with no invented percentage. Reduced motion removes the decorative indeterminate indicator. The broader processing-Back/lifecycle matrix remains open in [UI verification](../ui-verification.md).

## Failure states

Distinguish invalid input, unreadable image, failed quality/calibration, unsupported material/model, no valid particles, incomplete distribution, memory exhaustion, cancellation, and persistence errors. Include stage and corrective action; avoid raw exception strings as the sole user explanation.

## Persistence impact

Preserve accepted result provenance, rejected contour reasons, quality diagnostics, and model/configuration snapshots. Debug images are opt-in and identifiable by stage/version. A failed/cancelled run must not leave an apparently accepted result or overwrite a prior analysis.

## Validation

- PIPE-1: A failed gate prevents downstream estimation and accepted-result saving.
- PIPE-2: Recorded stage order ensures calibration/physical-unit conversion precedes domain estimation.
- PIPE-3: Empty/invalid buffers, zero valid particles, incompatible models, and cancellation return recoverable states without fabricated results.
- PIPE-4: Fixed fixtures and versions reproduce results; memory remains bounded and resources close on success/failure/cancel.

## Current and future status

Implemented and executed on the Pixel 8 Pro and API 29 emulator using synthetic fixture analysis and actionable unreadable-image rejection. State order and late-callback cancellation are tested. Annotated real-particle golden images and physical validation remain open.

## Quick-photo integration — T30

Quick region confirmation precedes the existing staged pipeline. The whole oriented source is used for marker detection; only then is the selected polygon rectified and masked. Blank/unmarked/corrupt or insufficient-resolution photos reject explicitly. REGION_PENDING is recoverable without inference; processing time is recorded when analysis begins. See [Quick photo](quick-photo.md).
