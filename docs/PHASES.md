# Delivery phases

Reviewed 2026-10-08. Every phase separates implementation, software execution and physical evidence. See [Tasks](../TASKS.md) and [Memory](MEMORY.md) for the current release record.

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

T15 adds offline Help and a seven-step interactive tour without changing measurements. Its software exit requires invitation/replay, navigation/interactions, isolation, recreation, large-text controls, regression tests, build/lint and the 44-ID documentation check. See [Help and tour](features/help-and-tour.md); TalkBack review remains part of the broader release gate.

T16 adds a clickable offline design preview, four labeled navigation tabs/wide rail, system/light/dark appearance, selective glass, four result tabs and guarded draft replacement. Pixel/API 29 UI/workflow tests and screenshots pass; [UI verification](ui-verification.md) distinguishes executed checks from the remaining manual release audit. Scientific contracts and Room schema remain unchanged.

T17 adds separate real-screen Settings (ten steps) and Capture (four setup/five camera steps) guides. Targets are measured and scrolled into view; an opaque panel offers Back/Next/Skip/Finish without requiring an action. Independent invitations, saved-state restoration, normal permission/export callbacks and a single camera preview preserve the existing workflow. See [contextual verification](screen-tour-verification.md) for software evidence and remaining accessibility/physical gates.

**Exit:** capture-to-save/reopen/compare/export executes on supported devices; lifecycle, storage failure, accessibility, native ABI/16 KB and performance evidence are recorded with the APK. Current evidence covers an ARM64 Pixel with 4 KB runtime pages, API 29 x86_64 fixture/UI execution, debug tab profiling and static 16 KB binary/ZIP alignment. Printed-tray, broader lifecycle/accessibility/release-performance and 16 KB runtime checks remain open.

## 5. Fine aggregate and neural ML — deferred research

**Entry:** coarse workflow evaluated and measured limitations justify expansion.

Develop macro/tiled capture, fine-particle resolution protocols, independent datasets and labeled segmentation masks. Introduce LiteRT only after classical error analysis and mobile profiling demonstrate a useful improvement.

**Exit:** material-specific evidence, leakage-free evaluation, versioned artifacts and mobile performance tests. Software milestones never establish standards certification.

## Features 1–10 phase gates

[Roadmap](FEATURE_ROADMAP.md#delivery-order). Current increment: software paths implemented; extended release and physical validation remain open. Foundations exit after migration/recovery/sample tests; capture exits after real evidence/alignment and print gates; research exits after laboratory/repeatability/lineage tests; portability exits after atomic round-trip/conflict/archive checks. Complete builds and executed test evidence are separate from external laboratory validation.


The T18–T27 software paths are implemented, with domain/Python/CV/Room/UI checks recorded in the [research matrix](research-features-verification.md). This exits the coding phase; the release/physical phase retains reboot, disk-exhaustion and interruption stress, manual TalkBack, physical tray/stone fixtures, actual paired laboratory records and 16 KB runtime evidence. Passing synthetic checks does not close those gates.

## T28 storage maintenance

Implemented and software-tested selective cleaner contracts, shared guards, streaming verifier and Settings UI. Pixel/API 29 suites, native-folder grant/delete, actual cleaner process/reboot recovery, provider failures and real bounded-filesystem ENOSPC pass. Connected TalkBack controls are exercised. Human speech/complete reading-order and arbitrary third-party providers remain broader T12 audits. Keep saved data protected and destructive actions explicit. Software verification is separate from physical/laboratory gates. [Specification](features/storage-cleaner.md) and [follow-up evidence](VALIDATION.md#remaining-plan-verification--2026-10-09).

## T29 UI stability

Implementation preserves the four tabs and scientific contracts while repairing Capture spacing, navigation lifetime, guide placement, insets and image viewing. Exit requires layout/state regressions, matched Pixel timing evidence, final device execution and documented APK delivery. The [UI matrix](ui-verification.md#ui-stability-repair--t29) records each gate separately; a build or screenshot alone does not establish smoother performance.

The 2026-10-09 software exit passes: final Pixel/API 29 regressions, actual large-font/landscape screenshots, memory trimming, connected TalkBack actions and a longer identically compiled debug benchmark with improved median missed frames. Short default-JIT profiles do not prove improvement; the broader cold-start/release/speech audit remains T12. See [matched conditions](ui-verification.md#completed-follow-up--2026-10-09). No physical accuracy claim follows.


## Quick-photo increment

T30 adds a second experimental protocol. Entry: buildable existing app and retained controlled-tray tests. Its software exit passes: quick camera/import/area review, compatible persistence and executed Pixel/API 29 regression checks, with packaged debug APK and printable cards. Physical printing, annotated real stones and paired laboratory validation remain separate open gates. Broader manual accessibility, arbitrary provider, release-performance and 16 KB runtime checks remain T12. [Task](../TASKS.md#t30), [evidence](VALIDATION.md#quick-photo-validation).

## Yellow presentation increment

T31 exits implementation and automated software verification on 2026-10-27: exact-color/contrast audits, native large-text and full device workflows, matched Pixel no-regression timing, connected accessibility controls and APK/checksum delivery pass. Outdoor readability and human TalkBack speech/complete order remain manual checks. [Task](../TASKS.md#t31), [design](DESIGN.md#yellow-refresh--t31), [evidence](VALIDATION.md#yellow-refresh-verification--2026-10-27). No physical/laboratory validation gate is closed by restyling.

## Planned research milestones

Weeks 1-3 cover design and practice, 4-7 paired observations and dashboard checks, 8-10 shape analysis and expansion decisions, 11-12 reproduction and a private release candidate. Advance only with evidence. [T32–T36 plan](research/plan.md).

## Research pilot build

T32–T36 have a private practice build. Physical collection, supervisor review and publication remain gated. [Pilot instructions](research/pilot-build.md).
