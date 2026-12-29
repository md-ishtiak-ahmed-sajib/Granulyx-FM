# Granulyx FM

**Can a phone photograph estimate how a sample of crushed stone would separate across sieves?** Granulyx FM is an offline Android research app for investigating that question with coarse aggregate approximately 4.75–20 mm across.

[Download Android APK](https://github.com/md-ishtiak-ahmed-sajib/Granulyx-FM/releases/download/v0.1.1/granulyx-fm-pilot-recovery-debug.apk) · [Release notes and checksum](https://github.com/md-ishtiak-ahmed-sajib/Granulyx-FM/releases/tag/v0.1.1) · [MIT License](LICENSE) · [User guide](docs/user-guide.md) · [Measurement method](docs/ALGORITHM.md) · [Test evidence](docs/VALIDATION.md)

<p>
  <img src="docs/screenshots/light-home.png" width="30%" alt="Home with new analysis and reference preparation guidance">
  <img src="docs/screenshots/light-capture.png" width="30%" alt="Capture setup with two methods and a physical sample identifier">
  <img src="docs/screenshots/dark-settings.png" width="30%" alt="Dark appearance and tray settings">
</p>

## What the image can tell us

A sieve test weighs material retained at each opening. A photograph shows outlines. Granulyx uses printed references to convert pixels into millimetres, separates visible particles with OpenCV and estimates mass from geometry, assumed thickness and density. It groups those estimates by sieve opening. Counting stones alone would give a small chip the same weight as a large stone.

**The result describes the visible coarse fraction.** Hidden particles, variable thickness and missing fines limit what can be inferred. Pan mass is unknown. Neither photo workflow reports fineness modulus (FM). Physical sieve measurements on the same specimens are needed to evaluate accuracy.

## Try it in two minutes

1. Install the debug APK on Android 10 or later. Compare its SHA-256 with the release checksum before installation.
2. Open **Home → Start tour**. Explore a sample report, comparison and export without taking a photo or writing a real record.
3. For a real specimen, choose a method below. Print at 100%, measure the scale and marker edges, and record the readings in Settings.
4. Spread dry stones in one layer with gaps. Enter a sample ID, capture the image and review the outlines and exclusions before saving.

| Method | Preparation | Tradeoff |
| --- | --- | --- |
| Controlled tray · default | [Dark tray](app/src/main/assets/trays/granulyx-tray-dark-v1.pdf) or [light tray](app/src/main/assets/trays/granulyx-tray-light-v1.pdf) with four markers | Fixed sample area and stronger geometric checks |
| [Quick photo](docs/features/quick-photo.md) · experimental | [Dark](app/src/main/assets/trays/granulyx-quick-reference-dark-v1.pdf) or [light](app/src/main/assets/trays/granulyx-quick-reference-light-v1.pdf) reference cards on opposite sides | Camera or JPEG import with manual area confirmation. More sensitive to placement and background |

An unmarked photograph cannot establish physical dimensions. Both methods require verified references on the same plane as the sample base.

## How to evaluate the project

- **Inspect a measurement.** Review the source image, particle overlay, estimated gradation, exclusions and recorded assumptions. Saved reports support CSV, JSON, PDF and ZIP export.
- **Test repeatability.** Photograph the same specimen again under its existing ID. [Repeatability](docs/features/repeatability.md) measures variation across distinct captures. Reprocessing one photograph does not create another independent observation.
- **Test accuracy separately.** Enter or import physical retained masses using the [laboratory workflow](docs/features/laboratory-comparison.md). Compare only compatible fractions and retain the complete laboratory distribution separately. The [dataset protocol](docs/DATASET.md) keeps photographs of one specimen together when splitting research data.
- **Review implementation evidence.** The [verification record](docs/VALIDATION.md#yellow-refresh-verification--2026-10-27) covers Pixel 8 Pro and Android 10 emulator tests, calibration fixtures and UI performance. Laboratory validation, outdoor readability and human screen-reader review remain open.

## Explore the code

| Module | Responsibility |
| --- | --- |
| [app](app/build.gradle.kts) | Kotlin, Jetpack Compose, CameraX, navigation and report export |
| [core:model](core/model/build.gradle.kts) | Measurement records, units and provenance |
| [core:cv](core/cv/build.gradle.kts) | Reference detection, planar correction and particle segmentation |
| [core:domain](core/domain/build.gradle.kts) | Pure Kotlin sizing, mass estimation, sieve calculations and comparisons |
| [core:data](core/data/build.gradle.kts) | Room persistence, recoverable sessions and backup |
| [ml](ml/README.md) | Python research tools for paired observations and calibration experiments |

## Build and test

The commands below use Windows PowerShell, Python 3.11, JDK 17 and Android SDK 35. Review Android SDK licenses before using the bootstrap script, which accepts them automatically. The optional bootstrap installs project-local tooling without changing system PATH. Android Studio is useful for editing/emulators, while the same project builds from CLI.

```powershell
python -m pip install -r ml/requirements.txt
python scripts/bootstrap.py
./scripts/build.ps1 :core:domain:test :app:assembleDebug :app:lintDebug
./scripts/test-device.ps1 -Serial YOUR_ADB_SERIAL
python -m unittest discover -s ml -p 'test_*.py' -v
python scripts/check_docs.py
python scripts/check_native.py app/build/outputs/apk/debug/app-debug.apk
```

Use `--offline` with build.ps1 or `-Offline` with test-device.ps1 after dependencies are cached. Select an authorized, unlocked device from `adb devices`; tests temporarily keep it awake and restore its previous power setting. The pinned stack is JDK 17, Gradle 8.9, AGP 8.7.2, Kotlin 2.1.21, Room 2.7.2 and OpenCV 4.12; minimum SDK 29 and compile/target 35. Android Studio should use JDK 17 for this project.

In Android Studio, open **Settings → Build, Execution, Deployment → Build Tools → Gradle**. Select `GRADLE_LOCAL_JAVA_HOME` and set its JDK path to the directory recorded in `.tools/jdk-home.txt`, then apply and sync the project. Studio stores this machine-local path in ignored `.gradle/config.properties`. A JDK 21 selection alone does not supply the JDK 17 toolchain required by `core:model` and `core:domain`; an undiscovered JDK 17 causes source-set and dependency-resolution failures during sync.

Build output: `app/build/outputs/apk/debug/app-debug.apk`. This is a debug-signed research APK. Install with `adb -s YOUR_ADB_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk`. The device script requests that APKs remain installed after tests, preserving app data; direct Gradle connected-test invocations should also use `-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true`. Reinstall with `-r` when delivering the latest build. For direct connected-test commands, set `$env:ANDROID_SERIAL = 'YOUR_ADB_SERIAL'` as well; the injected serial property alone may still discover other connected devices. The device script sets this environment variable.

## Documentation index

| Document | Purpose |
| --- | --- |
| [PRD](docs/PRD.md) | Users, scope, workflow, requirements and feature index |
| [Architecture](docs/ARCHITECTURE.md) | Flow, modules, interfaces, stack and source map |
| [Rules](docs/RULES.md) | Engineering/scientific safeguards, errors, privacy and tests |
| [Phases](docs/PHASES.md) | Implementation/software/physical milestones and exit gates |
| [Design](docs/DESIGN.md) | Material 3, typography, guidance, tables/charts and accessibility |
| [Memory](docs/MEMORY.md) | Actual state, evidence, limitations and next work |
| [User guide](docs/user-guide.md) | Short instructions, features, limitations and tour chapters |

Read [Tasks](TASKS.md) for remaining dependencies and [AGENTS.md](AGENTS.md) for agent guidance. Specialized documents: [Algorithm](docs/ALGORITHM.md), [Validation](docs/VALIDATION.md), [Dataset](docs/DATASET.md), [Decisions](docs/DECISIONS.md). Twenty-three feature specifications with 92 acceptance IDs are linked from the [feature index](docs/PRD.md#feature-index), including [Help and tour](docs/features/help-and-tour.md).

[UI verification](docs/ui-verification.md) · [Contextual guide checks](docs/screen-tour-verification.md) · [Offline interactive preview](design/yellow-preview.html) (download the HTML and open it locally).

## Research roadmap

The [12-week pilot plan](docs/research/plan.md) proposes ten independent specimens and two capture methods. The [blank field sheet](docs/research/field-sheet.md) and [engineering journal](docs/research/evidence-journal.md) support data collection. These are planned experiments. No new accuracy results are claimed.

## Research pilot

Open **History → Research pilot** to log attempts, preview worksheet masses and review coarse-fraction comparisons. [Restore a pilot or correct a link](docs/research/recovery.md) without deleting the original report. Store the library backup and private pilot JSON together.

- [Worked synthetic example](docs/research/practice-report.md) explains how a rejected attempt, missing repeat and unknown image pan affect interpretation.
- [Reproduction instructions](docs/research/pilot-build.md) and [verification record](docs/VALIDATION.md#pilot-recovery-verification) distinguish software checks from laboratory evidence.
- [Release history](CHANGELOG.md) lists the tested APK and known limitations. GitHub release v0.1.1 preserves the tested binary, so Android still displays 0.1.0.

## License

Copyright © 2026 Md Ishtiak Ahmed Sajib. Granulyx FM software and its documentation are available under the [MIT License](LICENSE). Retain the copyright and permission notice in copies or substantial portions. Third-party components retain their respective licenses. Private research records are excluded from this release.
