# Delivery phases

Reviewed 2026-10-07. Every phase separates implementation, software execution and physical evidence. See [Tasks](../TASKS.md) and [Memory](MEMORY.md) for the current release record.

## 0. Foundation — implemented and built

**Entry:** approved offline, coarse-first Android scope.

**Present:** five modules, pinned toolchain, checksum-verified Gradle wrapper, local bootstrap/build scripts, domain contracts/tests and documentation. A debug APK builds and Android lint runs.

**Exit:** reproducible build and domain tests. This software gate has passed in this workspace; a clean-machine bootstrap still requires download access.

## 1. Capture and calibration — implemented; physical verification open

**Entry:** build works and a versioned board profile exists.

**Present:** CameraX preview/capture, frame cleanup, lifecycle permission recovery, EXIF normalization, four-marker subpixel ArUco calibration, held-out checks, native resolution evidence and dark/light A4 tray assets. Pixel 8 Pro tests execute synthetic fixtures and real native JPEG capture/rebind.

**Exit:** executed fixture tests plus a physical 100 mm ruler check and a real phone storing correctly oriented photographs with consistent reference dimensions. Emulator fixture tests cannot substitute for a printed tray/phone check.

## 2. Classical CV and calculation — synthetic checks passed; physical validation open

**Entry:** explicit calibrated pixel-to-physical boundary.

**Present:** OpenCV morphology/components/watershed/contours/Feret geometry, exclusion diagnostics, geometric mass, integer aperture intervals, pan/unknown coverage and pure Kotlin FM eligibility. Domain tests execute independently of CV; seven synthetic CV tests pass on the Pixel.

**Exit:** annotated and synthetic fixtures verify known geometry, segmentation failures and reproducibility. Numerical fixture tolerances must be recorded separately from laboratory acceptance thresholds. Source/device/lighting variability remains research work.

## 3. Laboratory calibration and validation — blocked on paired data

**Entry:** original photographs, exported reports and physical sieve masses for the same coarse specimen, stable sample IDs and sufficient independent data.

**Present:** importer audit, source hashes, sample-level 70/15/15 partitions, training-only scaling, nonnegative regularized regression, validation-only parameter selection, held-out/group/repeatability reports, plots and parity output. Synthetic workflow tests run; no candidate is deployed.

**Exit:** reviewed real-data artifact and [validation report](VALIDATION.md), sufficient independent samples, agreed error tolerances, dedicated group holdouts where supported and Kotlin/Python parity. Missing real data keeps this milestone open while engineering continues.

## 4. Research workflow and release — implemented; runtime checks in progress

**Entry:** stable result contract and functioning geometric pipeline.

**Present:** result/chart/overlay, Room complete records, migration-preserved legacy data, history/comparison, persisted profiles, CSV/JSON/ZIP/PDF and tray export. Automatic backup is disabled. Storage and app workflow tests pass on the Pixel; PDF pages are rendered for visual review.

**Exit:** capture-to-save/reopen/compare/export executes on supported devices; lifecycle, storage failure, accessibility, native ABI/16 KB and performance evidence are recorded with the APK. Current evidence covers one ARM64 phone with 4 KB runtime pages and static 16 KB binary/ZIP alignment. Printed-tray, broader lifecycle/accessibility/performance and 16 KB runtime checks remain open.

## 5. Fine aggregate and neural ML — deferred research

**Entry:** coarse workflow evaluated and measured limitations justify expansion.

Develop macro/tiled capture, fine-particle resolution protocols, independent datasets and labeled segmentation masks. Introduce LiteRT only after classical error analysis and mobile profiling demonstrate a useful improvement.

**Exit:** material-specific evidence, leakage-free evaluation, versioned artifacts and mobile performance tests. Software milestones never establish standards certification.
