# Project memory

Last reviewed: 2026-10-07. This records implementation and executed software evidence, not scientific accuracy. Update this file, [Tasks](../TASKS.md), feature specifications and [Decisions](DECISIONS.md) after each implementation increment that changes state.

## Completed work

- Five-module offline Android application, API 29 minimum/35 compile-target, pinned JDK 17/Gradle 8.9/AGP 8.7.2/Kotlin 2.1.21/KSP/Room toolchain, checksum-verified wrapper and local build/bootstrap scripts.
- Separate pixel/physical geometry, integer micrometre bins, pan/unknown coverage, represented-mass consistency, geometric kg estimates, pure FM eligibility and locale-safe CSV.
- CameraX preview/analysis/capture, private staging, actual Camera2 ID, source SHA-256, EXIF orientation, cancellation and StateFlow screens.
- OpenCV 4.12 subpixel four-marker calibration, held-out checks, planar rectification, quality rejection, CLAHE/morphology/components/watershed/contours/Feret conversion, exclusions and overlays.
- Room v2 immutable reports/profiles, v1 legacy preservation, idempotent transaction/file publication, cancellation-safe cleanup, process-level startup recovery, history/detail/comparison and DataStore debug preference.
- Saved CSV/JSON/ZIP/PDF export and A4 dark/light tray export. PDF pages have been rendered and visually reviewed; full particle provenance remains in JSON/ZIP.
- Audited Python regression workflow and shared synthetic Kotlin/Python parity. No real dataset or reviewed model is deployed.
- Six governing documents, ten feature specifications and 40 acceptance IDs, retaining specialized scientific documents.
- Local version control uses branch `codex/research-mvp`; binary attributes protect PDF/JPEG/JAR files and preserve the shell wrapper's line endings.

## Status and remaining gates

| Subsystem | Present and exercised | Remaining |
| --- | --- | --- |
| Capture | Pixel native JPEG capture twice/rebind; callback cancellation | Printed-tray capture, rotation/permission/background/storage matrix |
| Calibration | Synthetic four-marker scale, known homography/rotation | Ruler/reference dimensions, print/repeatability/lens/height |
| CV | Known circles, touching light-background circles, clipping, blur/blank and artifacts | Annotated real stones, difficult overlap/glare/shadows, field thresholds |
| Gradation/FM | Units/intervals/mass/unknown/FM tests | Physical mass/sieve-proxy accuracy; coarse FM intentionally unavailable |
| Storage/history | Round trip, idempotence, missing files, partial-save rejection, recovery/migration/comparison | Process death/disk exhaustion/restart stress |
| UI/export/settings | Result/rejection/save/reopen/compare/exports; paginated readable PDF | Accessibility, large content, settings restart/failure/export errors |
| Regression | Audit/trainer/predictor parity | Actual pairs, reviewed artifact, Android selection/inference and claim review |
| Native/release | ARM64 OpenCV on Pixel; static ELF/ZIP 16 KB alignment | Minimum API/emulator, 16 KB runtime, measured memory/latency |

## Executed evidence

The user authorized their Pixel 8 Pro for testing. It runs Android 17/API 37, ARM64, with 4 KB runtime pages. Android Studio's `Granulyx_API_35` Pixel 7 AVD is configured; the current device checks use the phone.

- **15 domain tests:** units/bins/pan/FM/invalid values/represented-mass consistency, CSV locale/escaping and three shared Python regression vectors.
- **7 Pixel CV tests:** four-marker calibration, invalid reference rejection, known perspective plus rotation, light-background touching circles, blur/blank rejection, circle geometry/clipping and full pipeline artifacts.
- **3 Pixel repository tests:** complete/idempotent round trip/missing files, partial-save rejection/orphan recovery, v1 migration preserving legacy data without invented provenance.
- **5 Pixel app tests:** actual native JPEG/rebind, home/settings gating, fixture analysis → save → reopen → compare → CSV/ZIP/PDF, unreadable-image rejection and cancelled late callback. These verify software wiring, not physical sieve accuracy.
- **7 Python tests:** reproducible leakage-free splits/weighting, constrained normalized fit, feature order, audit/hash/missing-mass rejection and candidate output.
- Debug APK build/signature and zero-error lint. Pinned-dependency update notices remain. ARM64/x86_64 ELF PT_LOAD and APK ZIP alignment checks pass for 16 KB; runtime on a 16 KB OS remains untested. Packaging includes an adaptive launcher icon, readable light-theme system bars and explicit cloud/device-transfer exclusions.
- `scripts/check_docs.py` verifies 24 Markdown documents, 184 local links/anchors, seven required feature sections and all 40 acceptance IDs.

A later rerun found the phone asleep/locked, causing camera submission and missing Compose hierarchy failures. The device was subsequently unlocked at our request. Device tests require an unlocked display; the script wakes the phone, checks the keyguard and restores its previous stay-awake preference after execution. Record final verification in [Validation](VALIDATION.md).

## Commands and artifacts

```powershell
python scripts/bootstrap.py
./scripts/build.ps1 :core:domain:test :app:assembleDebug :app:lintDebug --offline
./scripts/test-device.ps1 -Serial YOUR_ADB_SERIAL -Offline
python -m unittest discover -s ml -p 'test_*.py' -v
python scripts/check_docs.py
python scripts/check_native.py app/build/outputs/apk/debug/app-debug.apk
```

Bootstrap/first build require network downloads; offline builds require cached dependencies. The APK is `app/build/outputs/apk/debug/app-debug.apk`, with deliverable copies under ignored `output/`. Tray assets are also tracked in `app/src/main/assets/trays/`. The exported synthetic PDF is a software example. Test camera photographs are deleted; fixture history cleanup targets only explicit test IDs/provenance.

## Limitations and external inputs

- No actual paired laboratory dataset is present. Require the same photographed physical specimen, original image hashes, full sieve/pan masses/units and stable identities. Candidates remain unreviewed and unselected.
- No printed tray has been measured here. Digital PDFs/fixtures exist; physical dimensions/repeatability still need a ruler/reference specimen.
- The first trainer rejects every report with exclusions. Synthetic JPEGs can contain tiny rejected noise contours; investigate real-fixture denoising/exclusion policy before changing this conservative audit, with a recorded rationale.
- Planar calibration does not correct particle height/unknown lens distortion. Density/thickness/Feret-to-sieve assumptions and quality thresholds remain provisional.
- Fine aggregate, neural inference, public-store release and certification are deferred. This APK uses debug signing for research installation.

## Current files and next tasks

Active verification touches `AnalysisPipeline.kt`, `Contracts.kt`, `GranulyxViewModel.kt`, `ResearchPdfExporter.kt`, instrumented tests and `scripts/test-device.ps1`; see the [source map](ARCHITECTURE.md#source-map).

1. Final unlocked-device verification passed and the research APK is installed on the Pixel. Keep the [validation evidence](VALIDATION.md#software-evidence--2026-10-07) synchronized with subsequent changes.
2. Execute T12's remaining lifecycle/accessibility/storage/performance/minimum-API/16 KB matrix.
3. Print/measure the tray and capture physical reference dimensions/annotated stones.
4. Locate/import paired laboratory files, audit exclusions/scope, evaluate and review any model before deployment.

## Decisions to preserve

Offline coarse-first scope; four 30 mm DICT_4X4_50 markers on A4 v1; separate segmentation/physical conversion/size/mass/gradation/FM; kg/mm/mm²/integer micrometre keys; unknown differs from zero; visible-specimen scope; no count/area-as-mass shortcut; immutable provenance; no fabricated confidence/certification.

## Governing documents

[AGENTS.md](../AGENTS.md) · [Tasks](../TASKS.md) · [PRD](PRD.md) · [Architecture](ARCHITECTURE.md) · [Rules](RULES.md) · [Phases](PHASES.md) · [Design](DESIGN.md) · [Decisions](DECISIONS.md) · [Algorithm](ALGORITHM.md) · [Dataset](DATASET.md) · [Validation](VALIDATION.md)
