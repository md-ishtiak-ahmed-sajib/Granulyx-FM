# Architecture

## App flow

`Coarse configuration/sample ID → Capture instructions → CameraX preview and quality gate → ImageCapture → Calibration/rectification → AnalysisPipeline → Results/overlay/chart → Room history/comparison → CSV/JSON/ZIP/PDF export`

This flow is wired in the research implementation. Executed checks and remaining device/laboratory gates are recorded in [Memory](MEMORY.md); implementation does not establish measurement accuracy.

## Modules

```text
app/             Compose screens, navigation, ViewModels, CameraX wiring
core/model/      Immutable scientific and persistence-neutral data models
core/domain/     Interfaces, use cases, FM arithmetic, mass/size policies
core/cv/         Calibration adapter, quality gate, segmentation, measurements
core/data/       Room database, file storage, repository implementations
ml/              Dataset tools, training scripts, model artifacts, reports
docs/            Product, engineering, scientific, and feature documentation
```

## Boundaries

- **UI** renders state and emits events; it does not calculate FM or access Room.
- **ViewModels/use cases** coordinate workflow, cancellation, errors, and repositories through immutable `AppState` and `StateFlow`. Recovery runs once per application process before captures are admitted.
- **Domain** owns `FinenessModulusCalculator`, `MassEstimationModel`, `SieveSizeEstimator`, and stable interfaces.
- **CV** owns OpenCV marker detection, homography, rectification, segmentation, contour features, and debug artifacts. Pixel measurements cross an explicit physical conversion boundary before estimation.
- **Data** owns Room v2 entities/DAOs, app-private images, legacy-preserving migration, transactions, complete result reconstruction and scientific profiles. DataStore stores the small debug preference.
- **Research tooling** consumes paired image features and physical sieve CSV data and produces reviewed versioned artifacts.

## Technology stack

JDK 17, Gradle 8.9, AGP 8.7.2, Kotlin/Compose compiler 2.1.21, KSP 2.1.21-2.0.2, Room 2.7.2, CameraX 1.4.1 and OpenCV 4.12.0 are pinned. API 29 is the minimum; compile/target is 35. `core:model` and `core:domain` are JVM modules; app, data and CV are Android modules. Python/NumPy/SciPy provide audited constrained regression; C++/NDK and neural inference remain deferred.

## Data flow

Implemented: `ImageCapture → staged original JPEG + EXIF → oriented Mat → four-marker calibration → rectified ROI → quality/segmentation → PixelParticleMeasurement[] → explicit pixels/mm conversion → ParticleMeasurement[] → geometric mass bins → SieveResult[] + eligible FM → AnalysisResult → Room/files`.

Research: `sample metadata + photographs + physical sieve masses → features → sample-level split → regression artifact + validation report → reviewed Android model`.

Pixel features must be converted to calibrated physical measurements before they enter the domain estimators. Model deployment must verify schema, units, sieve configuration, and validation status.

See [Algorithm](ALGORITHM.md), [Dataset](DATASET.md), [Rules](RULES.md), and the [feature index](PRD.md#feature-index).

## Source map

- Android entry/UI: `app/src/main/kotlin/com/granulyx/fm/MainActivity.kt`.
- Scientific models: `core/model/src/main/kotlin/com/granulyx/fm/model/Models.kt`.
- Domain contracts/calculator: `core/domain/src/main/kotlin/com/granulyx/fm/domain/Contracts.kt`.
- Capture adapter: `app/src/main/kotlin/com/granulyx/fm/CameraScreen.kt`.
- State/application composition: `app/src/main/kotlin/com/granulyx/fm/GranulyxViewModel.kt`.
- CV pipeline: `core/cv/src/main/kotlin/com/granulyx/fm/cv/AnalysisPipeline.kt`.
- Room mapping: `core/data/src/main/kotlin/com/granulyx/fm/data/Database.kt`.
- Research trainer: `ml/train.py`.
- PDF presentation: `app/src/main/kotlin/com/granulyx/fm/ResearchPdfExporter.kt`.
- Verification commands: `scripts/test-device.ps1`, `scripts/check_docs.py`, `scripts/check_native.py`.

## Dependency direction

`app → core:data/core:cv/core:domain/core:model`; `core:data → core:domain/core:model`; `core:cv → core:domain/core:model`; `core:domain → core:model`; `core:model → Kotlin/JVM, no other project modules`. Android and Room dependencies stay in Android-facing modules. The intended graph is acyclic; research Python never becomes an Android runtime dependency.

## Requirement ownership

These are target responsibilities, not feature-completion claims. Feature documents distinguish existing interfaces from proposed additions.

| PRD requirements | Responsible components |
| --- | --- |
| FR-01 camera | App camera adapter and ViewModel; quality checks delegated to CV |
| FR-02 calibration, FR-04 segmentation | CV adapters/geometry; immutable results in model |
| FR-03 analysis | Use-case orchestration through domain contracts; CV stages; observable app state |
| FR-05 gradation, FR-06 FM | Domain size/mass/binning/calculation; model types; research calibration in Python |
| FR-07 results | App result ViewModel and Compose report/visualizations |
| FR-08 history | Data repository/Room/files with app list/detail/comparison state |
| FR-09 export | Report serialization and Android destination handling; saved domain data |
| FR-10 settings | App editing, domain validation, local data profiles, model snapshots |
| NFR-01 reliability/provenance/offline | All boundaries; quality gates, versioned records, storage, and verification tasks |
