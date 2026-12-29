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
2. Choose Controlled tray (default) or Quick photo — experimental and read its instructions.
3. Frame the sample and DICT_4X4_50 calibration marker in CameraX.
4. Receive live marker visibility, preview focus and exposure guidance. Full-resolution geometry, blur, resolution and coverage checks run after capture.
5. Capture a full-resolution image, or import a JPEG in quick mode; explicitly confirm its sample area.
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
| FR-11 | Provide short offline Help and a seven-step safe demo tour with optional first-use invitation, manual replay, and preserved underlying work. | [Help and tour](features/help-and-tour.md) · [T15](../TASKS.md#t15) | HELP-1–HELP-4 |
| NFR-01 | Remain offline, auditable, deterministic at domain boundaries, and fail closed for unreliable captures. | [Rules](RULES.md) · [T03](../TASKS.md#t03) · [T08](../TASKS.md#t08) · [T12](../TASKS.md#t12) | Rule/build/test review and cross-feature checks |

### User stories

- As a student, I want capture instructions and visible quality checks so I can collect a repeatable research image.
- As a new user, I want short instructions and tappable examples so I can learn the workflow before taking a real photo.
- As an engineer, I want a calibrated mass-based gradation table and FM estimate with method/version/confidence so I can judge whether further physical testing is needed.
- As a laboratory researcher, I want saved provenance and exportable records so an image can be compared with its physical sieve result.
- As a maintainer, I want explicit stage interfaces and rules so segmentation/model changes do not silently alter the FM calculation.

### Functional

- Support coarse aggregate selection, configurable sieve definitions, capture guidance, quality rejection, calibration, particle measurements, PSD calculation, FM calculation, results, local history, comparison, settings, and CSV export.
- Keep count-based, projected-area, geometric-mass, and calibrated-regression distributions distinguishable in results and research data.
- Store source image path, device, dimensions, marker calibration, quality diagnostics, algorithm/model versions, material, timestamp, particles, sieve results, confidence, and disclaimer state.
- Explain every rejected capture with the failed check and a concrete recapture instruction.
- Calculate FM only from cumulative retained mass on sieves explicitly marked as included in the selected configuration.
- Offer How to use and Start tour on Home and Help and tour in Settings. Keep examples separate from scientific reports and preserve underlying drafts when the full-screen guide closes. See [plain-English instructions](user-guide.md).
- Offer separate Settings/Capture guides highlighting real controls. Optional reading never saves, exports, confirms print measurements, asks permission or captures. Deliberate actions use normal handlers/gates; retain drafts and the single real preview. [T17](../TASKS.md#t17) and the [contextual matrix](screen-tour-verification.md) extend FR-01/FR-10/FR-11 without changing the 44 acceptance IDs.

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
- [Quick photo](features/quick-photo.md) · [Storage cleaner](features/storage-cleaner.md)
- [Help and interactive tour](features/help-and-tour.md) · [User guide](user-guide.md)
- [Laboratory comparison](features/laboratory-comparison.md) · [Draft recovery](features/draft-recovery.md) · [Sample manager](features/sample-manager.md)
- [Capture checklist](features/capture-checklist.md) · [Particle inspector](features/particle-inspector.md) · [Repeatability](features/repeatability.md)
- [Backup/restore](features/backup-restore.md) · [Tray verification](features/tray-verification.md) · [Projects/notes](features/projects-notes.md) · [Reanalysis](features/reanalysis.md)

Related technical documents: [Architecture](ARCHITECTURE.md), [Rules](RULES.md), [Algorithm](ALGORITHM.md), [Validation](VALIDATION.md), [Dataset](DATASET.md), [Phases](PHASES.md), and [Memory](MEMORY.md).


## Premium research workflow

Four labeled destinations: Home dashboard, Capture setup, History, Settings. New analysis leads to sample preparation. Results use Summary/Gradation/Particles/Details. Saved detail cannot overwrite an active unsaved specimen; replacement uses Save/Discard/Cancel. Appearance supports system/light/dark and reduced motion/transparency without editing scientific profiles. [T16](../TASKS.md#t16) owns the redesign; [UI verification](ui-verification.md) adds checks alongside the existing 44 feature acceptance IDs. The [clickable preview](../design/premium-preview.html) contains demo values only.

## Features 1–10 requirements

The [roadmap](FEATURE_ROADMAP.md#feature-and-task-index) maps laboratory comparison, draft recovery, sample management, capture checklist, particle inspection, repeatability, backup, tray verification, projects/notes and reanalysis to T18–T27 and forty acceptance checks. Scope remains coarse-only, offline and research-only. Captured labels lock; source/capture/run identities remain distinct. No feature implies laboratory-equivalent mass or FM.


The ten new paths are implemented. The feature specifications link their automated evidence and remaining physical/manual checks through the [research verification matrix](research-features-verification.md). The documentation index contains 84 acceptance IDs; physical/laboratory claims still require independent evidence.

## Storage cleaner requirements

[T28](../TASKS.md#t28) adds [selectable storage cleanup](features/storage-cleaner.md): explicit consent for private temporary/staging files, recovered drafts and verified backups from a chosen folder. Nothing is selected automatically. Protect all saved research data, the open unsaved result, newest backup ties and unknown dates. Default backup age is over 30 days. No scheduled deletion or trash. [CLEAN-1–CLEAN-4](features/storage-cleaner.md#validation) extend the feature index to 88 IDs.

## UI stability requirements

[T29](../TASKS.md#t29) repairs Capture sample-control overlap and tab switching. Project text, sample actions and repeated-photo explanation must not overlap. Main tabs switch immediately and preserve drafts, search, scroll, inspection and independent unsaved/saved results. Selected-tab taps are no-ops; a late report-read request cannot override a newer tab choice. [UI verification](ui-verification.md#ui-stability-repair--t29) provides presentation checks alongside the unchanged 88 feature IDs.


## Quick-photo research extension

The current index has 23 feature specifications and 92 acceptance IDs, plus eleven contextual checks. FR-30 adds an experimental easier coarse workflow alongside the default controlled tray: two verified small references, plain flat matte preparation, camera/JPEG import and explicit sample-area confirmation. Quick output is geometric visible-coarse gradation, with unknown pan and unavailable FM. Traceability: [feature](features/quick-photo.md), [T30](../TASKS.md#t30), QUICK-1–QUICK-4. Accuracy requires separate paired physical sieve validation.

## Current visual direction — T31

Apply the 2026-10-10 reference-inspired lemon/black/mint/lavender design to Home, Capture, History, Settings and their existing research, storage and teaching screens. Improve visual hierarchy without changing supported specimen coverage, protocols or claims. Both themes, reduced motion/transparency, readable scientific values and preservation of unfinished work remain required. [Design](DESIGN.md#yellow-refresh--t31), [task](../TASKS.md#t31).

## Planned research milestones

Prioritize reproducible same-specimen experiments, a reviewed laboratory-only calculator and a validation dashboard. Retain the current four tabs. No photo FM or inferred pan mass. [T32–T36 plan](research/plan.md).

## Research pilot build

History → Research pilot provides a practice worksheet, attempt log and validation summary. No automatic yield inference, photo FM or procedure approval. [Pilot instructions](research/pilot-build.md).

## Pilot recovery

[Pilot recovery](research/recovery.md) must retain the original link, record the correction reason and require explicit confirmation. A restore conflict blocks the complete merge.
