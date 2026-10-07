# Granulyx FM

An offline Android research app for estimating the gradation of photographed coarse aggregate approximately 4.75–20 mm. Four calibrated DICT_4X4_50 markers on the A4 tray, CameraX and classical OpenCV supply geometry; an explicit geometric mass baseline supplies the reported estimate. Physical sieve analysis remains the ground truth.

Capture, calibration, analysis, result table/chart/overlay, saved history/comparison, settings and CSV/JSON/ZIP/PDF export are implemented. Software tests run on the Pixel 8 Pro. Printed-tray accuracy and paired laboratory calibration remain open. Default coarse coverage is visible-only and its configuration has no FM summation series, so FM is unavailable with an explanation. Fine aggregate and neural inference are deferred.

## Build and test

Requires Windows, Python and JDK 17/Android SDK. The optional bootstrap installs project-local tooling without changing system PATH. Android Studio is useful for editing/emulators, while the same project builds from CLI.

```powershell
python scripts/bootstrap.py
./scripts/build.ps1 :core:domain:test :app:assembleDebug :app:lintDebug
./scripts/test-device.ps1 -Serial YOUR_ADB_SERIAL
python -m unittest discover -s ml -p 'test_*.py' -v
python scripts/check_docs.py
python scripts/check_native.py app/build/outputs/apk/debug/app-debug.apk
```

Use `--offline` with build.ps1 or `-Offline` with test-device.ps1 after dependencies are cached. Select an authorized, unlocked device from `adb devices`; tests temporarily keep it awake and restore its previous power setting. The pinned stack is JDK 17, Gradle 8.9, AGP 8.7.2, Kotlin 2.1.21, Room 2.7.2 and OpenCV 4.12; minimum SDK 29 and compile/target 35. Android Studio should use JDK 17 for this project.

Build output: `app/build/outputs/apk/debug/app-debug.apk`. This is a debug-signed research APK. Install with `adb -s YOUR_ADB_SERIAL install -r ...`. Gradle connected tests may remove the tested APK afterward; reinstall the build when ready to use it.

## First physical capture

Open Settings and export a dark/light tray, print at actual size/100%, measure its 100 mm bar and 30 mm marker edges, then confirm physical print scale in Settings. Enter a physical sample ID, place dry separated coarse particles inside the ROI, include all four markers, focus and capture. Invalid images produce recapture guidance. Save accepted results before export. Every result retains its actual settings/provenance and research disclaimer.

No laboratory dataset or reviewed calibration model is bundled. Use the [dataset contract](docs/DATASET.md) and [research commands](ml/README.md) for actual photo/sieve pairs. Synthetic tests are not scientific validation.

## Documentation index

| Document | Purpose |
| --- | --- |
| [PRD](docs/PRD.md) | Users, scope, workflow, requirements and feature index |
| [Architecture](docs/ARCHITECTURE.md) | Flow, modules, interfaces, stack and source map |
| [Rules](docs/RULES.md) | Engineering/scientific safeguards, errors, privacy and tests |
| [Phases](docs/PHASES.md) | Implementation/software/physical milestones and exit gates |
| [Design](docs/DESIGN.md) | Material 3, typography, guidance, tables/charts and accessibility |
| [Memory](docs/MEMORY.md) | Actual state, evidence, limitations and next work |

Read [Tasks](TASKS.md) for remaining dependencies and [AGENTS.md](AGENTS.md) for agent guidance. Specialized documents: [Algorithm](docs/ALGORITHM.md), [Validation](docs/VALIDATION.md), [Dataset](docs/DATASET.md), [Decisions](docs/DECISIONS.md). Ten feature specifications are linked from the [feature index](docs/PRD.md#feature-index). The notebook's six headings provide organization; the approved coarse-first plan defines product scope.
