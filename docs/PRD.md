# Product Requirements Document

## Product

Granulyx FM is an offline Android research application that estimates aggregate particle-size distribution and fineness modulus (FM) from calibrated smartphone photographs. The first product milestone targets coarse aggregate placed on a controlled tray; validation and claim level are still pending.

Every image-derived value is an **estimate** for research use, and any FM value is an **FM estimate**. Physical sieve analysis remains the ground truth. The product must never claim ASTM certification, laboratory equivalence, or replacement of physical testing without documented validation.

## Target users

- Civil-engineering students learning image-based aggregate analysis.
- Civil engineers conducting preliminary field or laboratory research.
- Concrete and materials laboratories collecting repeatable image/lab datasets.

## MVP workflow

1. Choose coarse aggregate and a sieve configuration.
2. Read the controlled-tray capture instructions.
3. Frame the sample and DICT_4X4_50 calibration marker in CameraX.
4. Receive live quality guidance for marker, blur, exposure, orientation, framing, overlap, and resolution.
5. Capture a full-resolution image.
6. Rectify and calibrate the image in millimetres.
7. Segment particles and inspect the detected-particle overlay.
8. Estimate sieve-bin mass fractions using the geometric baseline and reviewed regression artifact when available.
9. View retained mass, percent retained, cumulative retained, percent passing, gradation curve, FM estimate, confidence, and limitations.
10. Save the auditable result locally and export CSV.

## Requirements

The following IDs are the traceability anchors used by the feature specifications and [Tasks](../TASKS.md). A requirement is not complete until its implementation evidence and validation checks are recorded in [Memory](MEMORY.md).

| ID | Requirement | Feature/work | Validation |
| --- | --- | --- | --- |
| FR-01 | Capture a full-resolution, oriented image with controlled guidance and recoverable permission/lifecycle errors. | [Camera](features/camera.md) · [T01](../TASKS.md#t01) | CAM-1–CAM-4 |
| FR-02 | Detect the known marker, rectify the ROI, and validate pixels/mm before physical measurements. | [Calibration](features/calibration.md) · [T02](../TASKS.md#t02) | CAL-1–CAL-4 |
| FR-03 | Run an explicit cancellable quality/analysis pipeline with auditable stage failures. | [Image analysis](features/image-analysis.md) · [T03](../TASKS.md#t03) | PIPE-1–PIPE-4 |
| FR-04 | Segment particles and persist explainable measurements/exclusions. | [Segmentation](features/particle-segmentation.md) · [T04](../TASKS.md#t04) | SEG-1–SEG-4 |
| FR-05 | Convert supported calibrated particles into labeled sieve-bin mass fractions and gradation. | [Gradation](features/gradation.md) · [T05](../TASKS.md#t05) · [T11](../TASKS.md#t11) | GRAD-1–GRAD-4 |
| FR-06 | Calculate FM deterministically from configured cumulative retained mass. | [FM calculation](features/fm-calculation.md) · [T06](../TASKS.md#t06) | FM-1–FM-4 |
| FR-07 | Present results, confidence evidence, overlays, charts, limitations, and research-only status. | [Results](features/results.md) · [T07](../TASKS.md#t07) | RES-1–RES-4 |
| FR-08 | Save, reopen, and compare compatible auditable tests locally. | [History](features/history.md) · [T08](../TASKS.md#t08) | HIST-1–HIST-4 |
| FR-09 | Export a versioned CSV report and later a verified PDF report. | [Export](features/export.md) · [T09](../TASKS.md#t09) | EXP-1–EXP-4 |
| FR-10 | Validate and persist profiles, assumptions, model compatibility, and developer diagnostics. | [Settings](features/settings.md) · [T10](../TASKS.md#t10) | SET-1–SET-4 |
| NFR-01 | Remain offline, auditable, deterministic at domain boundaries, and fail closed for unreliable captures. | [Rules](RULES.md) · [T03](../TASKS.md#t03) · [T08](../TASKS.md#t08) · [T12](../TASKS.md#t12) | Rule/build/test review and cross-feature checks |

### User stories

- As a student, I want capture instructions and visible quality checks so I can collect a repeatable research image.
- As an engineer, I want a calibrated mass-based gradation table and FM estimate with method/version/confidence so I can judge whether further physical testing is needed.
- As a laboratory researcher, I want saved provenance and exportable records so an image can be compared with its physical sieve result.
- As a maintainer, I want explicit stage interfaces and rules so segmentation/model changes do not silently alter the FM calculation.

### Functional

- Support coarse aggregate selection, configurable sieve definitions, capture guidance, quality rejection, calibration, particle measurements, PSD calculation, FM calculation, results, local history, comparison, settings, and CSV export.
- Keep count-based, projected-area, geometric-mass, and calibrated-regression distributions distinguishable in results and research data.
- Store source image path, device, dimensions, marker calibration, quality diagnostics, algorithm/model versions, material, timestamp, particles, sieve results, confidence, and disclaimer state.
- Explain every rejected capture with the failed check and a concrete recapture instruction.
- Calculate FM only from cumulative retained mass on sieves explicitly marked as included in the selected configuration.

### Non-functional

- Work offline after installation.
- Keep domain calculations independent of Android and OpenCV.
- Use deterministic, testable processing stages and versioned calibration artifacts.
- Avoid silently dropping particles, invalid contours, calibration failures, or model warnings.
- Protect source images and results in app-controlled local storage.

## Out of scope for the coarse MVP

- Validated fine-sand FM from a normal wide-field photograph.
- Neural segmentation or LiteRT inference before a measured classical-CV weakness.
- ASTM certification or laboratory-equivalent claims.
- Cloud synchronization or remote processing.
- Automatic physical-sieve data collection inside the Android app; research CSV tooling is the initial path.

## Success criteria

- A user can complete capture-to-result without network access.
- Uncalibrated, blurry, poorly exposed, tilted, or insufficient-resolution images are blocked with actionable feedback.
- Results are reproducible for repeated captures under the controlled protocol.
- Paired laboratory validation reports FM error, sieve-bin error, cumulative error, calibration error, and repeatability by physical sample split.
- Every result is traceable to its algorithm, model, dataset, device, image, and calibration metadata.

## Known limitations

The geometric research workflow is wired and builds: capture, four-marker calibration, OpenCV segmentation, explicit physical conversion, mass-based gradation, report/history/comparison, settings and exports. The first implementation supports approximately 4.75-20 mm coarse particles with a fixed coarse PSD series. Domain/Python checks run; instrumented runtime and physical acceptance remain separately recorded in [Memory](MEMORY.md). No reviewed regression artifact or physical-sieve validation dataset is bundled. Fine aggregate remains unsupported, and FM is unavailable for incomplete coarse coverage.

No physical marker/tray dimensions, supported coarse sieve profile, or numerical acceptance thresholds have yet been validated in the workspace. Confidence labels and repeatability targets must be supported by the [validation protocol](VALIDATION.md) before any readiness claim.

## Feature index

- [Camera](features/camera.md) · [Calibration](features/calibration.md) · [Image analysis](features/image-analysis.md)
- [Particle segmentation](features/particle-segmentation.md) · [Gradation](features/gradation.md) · [FM calculation](features/fm-calculation.md)
- [Results](features/results.md) · [History](features/history.md) · [Export](features/export.md) · [Settings](features/settings.md)

Related technical documents: [Architecture](ARCHITECTURE.md), [Rules](RULES.md), [Algorithm](ALGORITHM.md), [Validation](VALIDATION.md), [Dataset](DATASET.md), [Phases](PHASES.md), and [Memory](MEMORY.md).
