# Validation protocol

Status: software verification executes on the Pixel 8 Pro and an API 29 emulator; no paired laboratory validation dataset is present. The app remains research-only. The software evidence below is separate from the physical protocol.

## Software evidence — 2026-10-07

| Check | Result | Scope |
| --- | --- | --- |
| Debug build and lint | Pass; zero lint errors | Pinned toolchain, not numerical accuracy |
| Android Studio setup | JDK 17 sync and IDE `:app:assembleDebug` passed | Both JVM modules and `app` run configuration restored; Pixel 8 Pro selected |
| Domain | 15 passed | Units, intervals, pan, mass/fractions, FM eligibility, export, regression parity |
| Pixel OpenCV | 7 passed | Synthetic known geometry, homography/rotation, touching circles, blur/blank and pipeline |
| Pixel storage | 3 passed | Round trip/idempotence, partial save/recovery, legacy migration |
| Pixel app | 5 passed | Actual native JPEG/rebind, navigation/gating, fixture save/reopen/compare/export, rejection/cancellation |
| Python research tooling | 7 passed | Audit/hashes, sample split/weighting, nonnegative fitting and unreviewed outputs |
| Native | ARM64 loaded; static ELF/ZIP 16 KB alignment passed | Pixel runs with 4 KB pages; 16 KB runtime remains open |
| PDF report | Two pages rendered and visually inspected | Saved table/curve, provenance, unknown pan/FM and disclaimer; synthetic example only |

Device: Pixel 8 Pro, Android 17/API 37. Unlocking is a test precondition; a locked-phone rerun failed, then the complete run passed after unlock. Commands and remaining checks are in [Memory](MEMORY.md) and [Tasks](../TASKS.md). Build/test output lives under module `build/`; scripts can reproduce it. The 40 feature acceptance checks are a starting matrix, not a claim that every physical/UI edge case is complete.

Delivered debug APK: `output/apk/granulyx-fm-research-debug.apk`, installed and launched on the Pixel. SHA-256: `befcbf500c58fb690a99919f9fa28db6791b406cfe5f12f52b6672cece5692b0`. The merged APK declares camera and a package-signature receiver permission; no Internet permission is present. Lint reports zero errors and 13 warnings (pinned-dependency updates and a redundant resource qualifier). Home layout/system-bar contrast was visually checked on the phone after final packaging. The unused untrained model asset was removed; both printable tray PDFs remain bundled.

Synthetic circle tolerances are ±0.3 mm for separated contours, ±0.4 mm under the known homography/180° rotation and ±0.6 mm for the touching-circle fixture. Digital scale is approximately 10 pixels/mm with held-out marker error approximately 0.11 px after subpixel refinement. These fixture tolerances and errors are not field/laboratory thresholds.

## Physical laboratory protocol

The following physical protocol remains unchanged by the Help increment. Software guidance does not validate measurement accuracy.

Photograph a representative physical sample using the controlled tray, then sieve that same sample and record mass by aperture. Preserve sample/source/device/operator/lighting metadata. Split by physical sample ID, never by image or tile; hold out source/device groups when the dataset supports it.

Report FM absolute error and MAE, sieve-bin mass MAE, cumulative retained/passing MAE, calibration scale/reprojection error, particle-size error, segmentation precision/recall/IoU where masks exist, repeatability across repeated photos, and physical-versus-image gradation curves. Include denominators, missing/pan fractions, confidence method, artifact versions, and failure exclusions.

Acceptance thresholds are a project decision after baseline data collection, not an assumed standard. Results remain research estimates until supported evidence, review, and claim scope are recorded in [DECISIONS.md](DECISIONS.md) and [MEMORY.md](MEMORY.md).

## Help and tour evidence — 2026-10-08

| Check | Result | Scope |
| --- | --- | --- |
| Fresh domain execution | 15 passed | Scientific units/binning/FM/export/parity unchanged |
| Pixel OpenCV | 7 passed | Existing synthetic calibration/CV/pipeline fixtures |
| Pixel storage | 3 passed | Existing repository and migration behavior |
| Pixel app | 13 passed | Five existing checks plus eight guide/state checks |
| Help interactions | Pass | Nine topics, seven chapters, exercises, chapter selection, Back/Next/Skip/Finish and replay |
| Invitation/state | Pass | Start/Skip flag persists across fresh instances; failure leaves Help usable; primitive saved-state restoration |
| Isolation/recreation | Pass | Scientific state/settings/images/capture permissions unchanged; real unsaved report preserved; Android Back/recreation restores Settings draft |
| Accessibility layout | Pass for automated scope | Shared panel at 320 dp/200% text; navigation touch targets, diagram descriptions, topic/selection semantics; screenshots reviewed |
| APK/lint | Pass; zero errors, 13 existing warnings | No dependency/schema/permission/scientific calculation changes |
| Documentation | 26 documents, 44 acceptance IDs | Local links/anchors and eleven feature structures checked |

Device: Pixel 8 Pro, Android 17/API 37, ARM64, 4 KB pages. Commands: fresh domain rerun, `scripts/test-device.ps1`, then `scripts/build.ps1 :app:connectedDebugAndroidTest :app:assembleDebug :app:lintDebug --offline` with device selection and `-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true`. Domain reports and connected-test XML contain 38 passed tests in total, zero failures/errors/skips. Test snapshots/preferences are restored; retaining APKs protects installed app data.

Delivered and launched: `output/apk/granulyx-fm-help-tour-debug.apk`. SHA-256: `4630ce3589fff696c10d21f2af14f4d4dc61f62d61fe2de902a88feb519e811e`. Guide screenshots and aggregated test counts are in ignored `output/help-tour/`. Static native alignment checks still pass. Full manual TalkBack navigation, minimum-API/16 KB runtime, lifecycle/storage/performance matrices, physical tray measurements and laboratory calibration retain their separate open gates. Help examples are learning data only and never enter real reports.


## Premium UI evidence — 2026-10-08

| Check | Result | Scope |
| --- | --- | --- |
| Fresh domain | 15 passed | Calculation/CSV/parity remain unchanged |
| Pixel CV/storage/app | 7 / 3 / 19 passed | Synthetic pipeline, repository, native JPEG/rebind, navigation, four workflow, eight guide and five premium checks |
| API 29 CV/storage/app | 7 / 3 / 18 passed | x86_64 Android 10; physical-camera capture remains a Pixel check |
| Final navigation regression | Pass on both devices | Home after restored result, active unsaved report/tab across recreation, independent saved detail, Save before replacement, failure preservation and explicit Discard |
| Appearance/layout | Pass for automated scope | Atomic preferences, themes across recreation, scientific-setting isolation, 320 dp/200% setup/settings/guide and 640 dp rail |
| Preview | Pass | Offline navigation, themes, result panels, demo Save; 320/600 px overflow checks |
| APK/lint | Pass; 0 errors/17 warnings | Compatible pinned UI dependencies; update/custom-lint/resource notices remain |
| Native packaging | Pass | ARM64/x86_64 ELF and APK ZIP 16 KB alignment; actual 16 KB OS remains untested |
| Documentation | 27 documents; 44 feature IDs | Separate UI verification matrix; local links/anchors/feature structures |

Final Pixel app run: all 19 checks passed after the back-stack correction. Final API 29 app evidence contains 16 UI/workflow checks plus two independent guide-state checks. Earlier CV/storage XML and final UI evidence, screenshots, command summaries and profiling conditions are retained in ignored `output/premium-ui/`. Tests restore preferences/scientific settings and clean only fixture records/files. The initial restored-flow navigation failure and its correction are recorded in Memory; final passing runs supersede it.

The delivered Pixel debug APK recorded 2,266 frames over 32 warm main-tab switches, 56 janky frames (2.47%), p50 6 ms, p90 8 ms, p95 15 ms and p99 57 ms. This is diagnostic timing with ADB/debug/idle overhead, not a release performance claim. Home light/dark and actual synthetic result panels were visually reviewed; navigation labels/selection are present in the device accessibility tree. Full manual TalkBack, extended landscape/lifecycle/storage/CV performance and 16 KB runtime retain their open gates. API 29 fixture testing required correcting the AVD's initial 16 MB heap; its final running system reports 512 MB.

Delivered and launched on the Pixel without clearing saved data: `output/apk/granulyx-fm-premium-ui-debug.apk`. SHA-256: `f45cdfbce7cdcf2594929edc8ea33b859995ad95e25b63bf53b27d8182dd62af`. Signature/ZIP alignment pass. No Internet permission, Room migration or scientific calculation change was introduced. Printable-tray measurements, paired laboratory validation, fine aggregate and neural inference remain separate milestones. See [UI verification](ui-verification.md), [Memory](MEMORY.md) and [T16](../TASKS.md#t16).

## Screen guides evidence — 2026-10-08

| Check | Result | Scope |
| --- | --- | --- |
| Fresh domain | 15 passed | Existing scientific calculation/export/parity tests |
| Pixel CV/storage | 7 / 3 passed | Existing synthetic CV, repository and migration checks during T17 |
| Pixel app | 32 passed; 1 intentional skip | Existing native capture, navigation/workflow, demo/premium and thirteen contextual guide/state checks; denied-permission case belongs on the owned AVD |
| Final Pixel layout/navigation | 11 passed | Ten real-screen guide checks plus a deterministic unverified-tray navigation fixture after button-padding refinement |
| API 29 CV/storage/app | 7 / 3 / 31 passed | x86_64 Android 10 fixtures and granted-camera/UI workflow; thirteen contextual guide/state checks included |
| API 29 native permission denial | 1 passed | Browsing never requests permission; deliberate Allow opens the OS prompt; Deny resumes the same camera guide step |
| Rotation/keyboard/layout | Pass for automated scope | Real rotation retains density draft and guide step; activity recreation/IME, 320 dp/200%, short landscape, wide rail and both themes |
| Isolation/real actions | Pass | Reading preserves settings/files/history/unsaved result; deliberate edits use normal handlers; invalid Save retains draft; cancelled real tray picker resumes guidance |
| Build/lint/packaging | Pass; 0 errors/17 warnings | Existing dependency/custom-lint/resource warnings; debug signature, ZIP 16 KB alignment and ARM64/x86_64 ELF alignment pass |
| Documentation | 28 documents; 44 feature IDs + 11 contextual checks | Links/anchors/feature structure; separate [contextual matrix](screen-tour-verification.md) |

The final Pixel eleven-test run is a subset regression run, not eleven additional distinct checks. Earlier complete suites, later layout/navigation XML, screenshots and summary are retained under ignored `output/screen-tours/`. Initial failures remain separate. A real rotation exposed Settings edits resetting; moving form drafts to ViewModel/primitive saved-state keys corrected it. The older navigation fixture assumed an unverified installed profile; it now establishes that fixture and restores the original profile.

The API 29 AVD's cold boot intermittently started Zygote with a 16 MB heap even when a later property read reported 512 MB. For fixture verification, the owned AVD uses an explicit `qemu.dalvik.vm.heapsize=512m` boot property and a framework restart after property initialization; the full pipeline/UI suite then passes. No phone configuration or production heap flag changed. The owned emulator is stopped after testing. The Pixel's original stay-awake setting is restored.

Delivered and launched on the Pixel with `adb install -r`, retaining saved data: `output/apk/granulyx-fm-screen-tours-debug.apk`. SHA-256: `1bd04ba5955cd607af5502e314389a12f8a56e6177831560012520b04205c584`. No new runtime dependency, permission, Room migration or scientific calculation change. Manual TalkBack traversal, extended dialog/lifecycle interruption, permission grant/permanent-denial recovery, unavailable-camera injection and real marker-seen guided capture with a measured tray remain open. Broader T12 release checks, physical accuracy and laboratory validation retain their original gates.

## Features 1–10 verification

[Roadmap](FEATURE_ROADMAP.md). All ten software paths are implemented; forty new requirements extend the feature index to 84 acceptance IDs. The [research feature matrix](research-features-verification.md) identifies which checks executed and which manual/physical gates remain open. No automated check establishes laboratory agreement.

| Check | Final result | Scope |
| --- | --- | --- |
| Domain | 23 passed | Scientific calculations, comparison scope/units, repeatability, tray gates, reanalysis snapshots and particle selection |
| Python | 8 passed | Sample splitting, dataset audits, schema-2/3 sample/capture/run identities and regression fixtures |
| Pixel CV/storage | 10 / 13 passed | Synthetic geometry/calibration/reference/live checks; Room migration, journals and safe saved/legacy/reference backup |
| Pixel app | 39 passed; 2 intentional skips | Native capture/rebind, workflow/navigation/premium/demo/contextual guides, six research features checks and camera transform mapping |
| API 29 CV/storage/app | 10 / 13 / 38 passed | Android 10 x86_64; hardware high-resolution JPEG and process harness run separately |
| API 29 native permission denial | 1 passed | Deliberate permission request/denial resumes the guide; browsing does not prompt |
| Cross-process recovery | Three scenarios passed on each device | Completed journal, interrupted processing and partial photograph across force-stop/new process; seed/check invocations are paired |
| Build/lint | Pass; 0 errors/19 warnings | Pinned-dependency/custom-lint/resource/API notices remain non-blocking |
| Native/signature | Pass | Debug v2 signature, ZIP 16 KB alignment and ARM64/x86_64 ELF alignment; actual 16 KB runtime remains open |
| Documentation | 84 feature IDs + 11 contextual checks | Local links, feature sections and separate UI/research matrices |

Commands: `scripts/build.ps1` for domain/debug/lint; `python -m unittest discover -s ml -p 'test_*.py' -v`; `scripts/test-device.ps1` with the authorized unlocked serial; `scripts/test-draft-recovery.ps1 -Serial YOUR_AUTHORIZED_SERIAL` after installing app/test APKs; `scripts/check_docs.py` and `scripts/check_native.py`. Connected tests retain installed APKs/data. The Pixel camera grant is preserved; only the owned API 29 AVD runs permission revocation. Process probes seed, force-stop, launch, check and clean owned synthetic fixtures. Reboot and forced-storage-failure stress are separate.

Evidence is retained in ignored `output/research-features/`: final device XML, `pixel-app-verified.log`, `api29-app-release.log`, `api29-permission-final.log`, process-probe logs, Python/build/lint/native/signature reports and Pixel/API 29 screenshots. Pixel CV/storage's latest XML also resides under `api29-final/` because Gradle retains both device files. Earlier failures are retained separately. A keyboard-hidden Help action was corrected with IME padding; initial snapshots now load before readiness, and permission fixtures wait for the observed state. Screenshot measurements are synthetic examples.

Delivered debug APK: `output/apk/granulyx-fm-research-library-debug.apk`. SHA-256: `88cd65e2ca70f2c7086ab8a2051e75d37e769e945cc1181f835bc8077cf39cf4`. Reinstall with `adb install -r` to retain saved data.

Final delivery installed and cold-launched successfully on the Pixel without clearing data. No fatal AndroidRuntime exception followed launch. `pixel-delivery.json` and `release-evidence.json` record the commands/results and counts; the adjacent APK `.sha256` file records its checksum. The Pixel's original stay-awake value is restored and the owned emulator is stopped.

Open gates: reboot and every interrupted publication/restore boundary, disk exhaustion, full manual TalkBack/large-content/dense-particle/performance review, physical marker-overlay alignment/exposure/reference accuracy, actual ruler readings, annotated stones and same-specimen laboratory agreement. These keep T12 and physical/laboratory milestones open. Fine aggregate, deployed regression and neural models remain separate.

## Storage cleaner verification — 2026-10-08

T28 is implemented. Verification uses isolated private directories, synthetic archives and test-owned folders. No personal backup or saved research record is deleted. [Acceptance](features/storage-cleaner.md#validation) defines four requirements; indexing does not close every release gate.

| Check | Executed result | Scope |
| --- | --- | --- |
| Domain / Python | 26 / 8 passed | Calculations plus cleaner age/retention/totals; existing ingestion, identities, splits and regression |
| Pixel CV/storage | 10 / 24 passed | ARM64 OpenCV and existing synthetic/storage fixtures including cleaner protections |
| Pixel app | 44 passed; 2 intentional skips | Native camera, workflow/navigation/premium/demo/contextual guides and five cleaner checks; draft/permission probes are separate |
| API 29 CV/storage | 10 / 24 passed | x86_64 CV and existing 13 storage plus 11 cleaner/provider checks |
| API 29 app | 43 passed | Existing 38 plus five cleaner checks; native hardware capture/process/permission probes excluded |
| Native denied permission | 1 passed on owned AVD | No request while browsing; deliberate request/denial resumes guide |
| Native folder picker | 1 variant passed per device | Actual external-storage folder grant, explicit old-ZIP selection/review/deletion, newest-copy retention; existing picker test variant |
| Cross-process draft recovery | Three scenarios passed per device | Completed, processing and partial photograph across force-stop/relaunch; six invocations per device form three scenarios |
| Build/lint | Pass; 0 errors / 19 warnings | Existing dependency-update, older Navigation lint, Exif and qualifier notices; cleaner plurals corrected |
| Packaging/signature | Pass | Debug v2 signature and ELF/ZIP 16 KB alignment; actual 16 KB OS remains untested |
| Documentation | 88 feature IDs + 11 contextual checks | Local links, anchors and standard structure; existing UI/contextual matrices retained |

The final Pixel APK passes its five cleaner tests again. API 29's targeted six-test run rechecks those five plus one separate permission check. Subset reruns and native-provider variants do not add distinct counts. The Pixel also passed a shell-access protocol/retention variant; API 29 requires the real picker grant. Screenshots contain test-owned items. Composition-level 320 dp/200% checks are supplemented by a real 200% system-font dialog test on the owned AVD, with font scale restored afterward.

Reproduce with `scripts/build.ps1 :core:domain:test`, `python -m unittest discover -s ml -p 'test_*.py' -v`, `scripts/test-device.ps1 -Serial YOUR_AUTHORIZED_SERIAL -Offline`, and `scripts/test-draft-recovery.ps1`. Direct connected tasks require ANDROID_SERIAL, the injected serial property and leave-APKs flag. The emulator app suite excludes CameraCaptureInstrumentedTest, DraftProcessInstrumentedTest and ScreenTourPermissionInstrumentedTest. Denial runs only on the owned AVD; restore CAMERA permission and UID app-op. Preserve the phone permission. Native-folder probes create only a new `Download/Granulyx-Cleaner-Test-{UUID}` folder containing valid synthetic old.zip/new.zip at distinct dates, then run StorageCleanerInstrumentedTest#folderPickerUsesOnlyTestProviderAndPersistsGrant with cleanerNativeFolder set to its primary document ID. No production storage permission is added.

Final evidence is in ignored `output/cleaner/final-evidence/`, `pixel-release-final.log`, `pixel-cleaner-final-apk.log`, `pixel-draft-process-final.log`, `pixel-native-folder-final.log`, `pixel-native-picker-final.log`, `api29-app-release-final.log`, `api29-native-picker-final.log`, `api29-permission-and-screenshots.log`, `draft-process.log`, `python-tests.log`, final native/signature/alignment logs, screenshots and release/delivery JSON. Earlier failed runs are retained. Fixes use opaque IDs, picker path information and observed tray readiness. Rotation exposed a zero-height preview; side docking and IME-aware sizing fix actual layout. Native deletion exposed false failure reporting; a successful parent listing now confirms absence. An AVD camera failure was a leftover UID app-op denial, restored before the passing rerun. No quality gate is bypassed.

Delivered APK: `output/apk/granulyx-fm-storage-cleaner-debug.apk`. SHA-256: `f9e4077db0bb32258487a69fe8fd0aff719d80b7970c9a0a32a49a28aa3f3baa`. The adjacent checksum matches. Installed with `adb install -r` and cold-launched on the Pixel with saved data preserved, matching installed hash and no fatal AndroidRuntime exception. Device delivery JSON records results. Phone stay-awake and owned-AVD test settings are restored; only test fixtures/folders are removed.

Remaining: full TalkBack and extended wide/landscape/long-list review, additional providers, reboot/disk-exhaustion and every interruption/storage-failure boundary. Cancellation/new-service journal reconciliation is tested; arbitrary kills during provider deletion remain a stress gate. Static alignment does not prove 16 KB OS behavior. Physical tray, annotated stones and paired lab accuracy retain their gates. No scientific assumptions or Room/report/backup formats changed.

## UI stability verification — 2026-10-08

T29 implementation is complete; acceptance remains open for improved matched median missed-frame rate and manual release checks. [UI matrix](ui-verification.md#ui-stability-repair--t29) records scope. Presentation changes do not alter scientific calculations, report formats or Room schemas.

| Evidence | Result |
| --- | --- |
| Domain / Python | 26 domain tests and eight Python tests pass |
| CV / data | Ten CV and 24 data checks pass on each device; these modules are unchanged by T29 |
| API 29 final app | 55 cases: 51 passed/four intentional skips; separate denied-permission check passes |
| Pixel earlier complete suite | 55 cases: 53 passed/two intentional skips before final drawing optimizations |
| Pixel final checks | All 55 cases accounted for: 53 passed/two skipped across the full run and corrected guide rerun; native screenshots/rotation checks pass |
| Layout/state/images | Separate sample bounds; 320 dp/200% dark; immediate intermediate frames; immutable commands; Settings children; saved search/result tabs; one preview; 1,000 lazy particles; bounded display cache/EXIF/missing-file cases |
| Build / lint | Debug APK and test APK build; zero lint errors/19 non-blocking warnings |
| Packaging | Debug signature; ARM64/x86_64 ELF and ZIP 16 KB alignment pass; actual 16 KB runtime remains open |
| Documentation | 88 feature acceptance IDs and eleven contextual checks retained; links/feature structure pass |

The API 29 skipped cases require physical high-resolution capture, physical FrameMetrics timing, an opt-in native backup folder, or a missing permission that is exercised separately. Emulator preview/focus/navigation remain covered. Native evidence screenshots avoid recording the Compose draw tree on the test thread. Rotation tests wait for an attached display, and layout tests compare unclipped positions when rows are off-screen.

The matched intermediate Pixel benchmark fixes LIGHT theme, standard motion/transparency, 500 transient reports, two warm-up cycles and three runs of 32 native tab taps at 100 ms pauses. Before missed-frame rates: 1.015%, 0.358%, 0.673%; after: 1.178%, 0.173%, 2.185%. Median worsened from 0.673% to 1.178%; this does not pass the plan's improvement gate. Main input/animation/layout/draw sums stay below 6.3 ms, with no measured app main-work frame above 100 ms. Delayed-vsync/dispatch spikes are retained in raw data. Final rendering/theme optimizations need an isolated rerun. Earlier System-theme profiles changed appearance and cannot support a matched improvement claim.

APK: `output/apk/granulyx-fm-ui-stability-debug.apk`; SHA-256 `11af811736c42ba50b2301c6aef79ac446f6906e2e655de946db03450d74cb70`. It is installed with `adb install -r`; the installed hash matches and cold launch succeeds. Saved research data is preserved. Exact-ID/camera/hash-checked cleanup removed the interrupted synthetic fixture; print confirmation was already false and no scientific preferences were overwritten.

Reproduce with `./scripts/build.ps1 :core:domain:test --rerun-tasks --offline`, `python -m unittest discover -s ml -p 'test_*.py' -v`, `./scripts/test-device.ps1 -Serial YOUR_ADB_SERIAL -Offline`, `python scripts/check_docs.py`, and `python scripts/check_native.py output/apk/granulyx-fm-ui-stability-debug.apk`. Final targeted screenshot-harness runs use `adb shell am instrument -r -w com.granulyx.fm.test/androidx.test.runner.AndroidJUnitRunner`; the isolated Pixel benchmark adds `-e class com.granulyx.fm.UiTabBenchmarkInstrumentedTest -e uiProfileLabel YOUR_LABEL`. Keep its before/after workload constant and retain all three runs.

Logs/XML/raw profiles, before/after screenshots, native/signing checks and `release-evidence.json` are in ignored `output/ui-repair/`. Full manual TalkBack, extended memory-pressure/release profiling, physical tray accuracy and laboratory validation retain their existing gates.

### Final reconnected Pixel evidence

The full 55-case run had one camera-guide fixture race, corrected by waiting for the inserted verification record before Save; its targeted rerun passes. This gives 53 passed/two skipped unique cases across full run and rerun, not 56 distinct tests. Actual rotation, draft preservation, intermediate frames, bounds, images, dense particles and cleaner checks pass. Logs retain the original failed attempt.

Fresh matched before/after medians are 0.987% and 1.447%, using all three runs per APK (before 0.987/1.792/0.972%; after 1.597/1.447/1.272%). No measured main-work frame exceeds 100 ms; maximum 10.08 ms. The improvement gate remains open. Source changes are limited to presentation and test-harness fixes; no numerical or schema contracts change. Final delivery/cleanup/hash/screenshot evidence is in ignored output/ui-repair.

## Remaining-plan verification — 2026-10-09

This follow-up owns the remaining T28/T29 software checks. Earlier profiles and counts above are historical and remain retained. Tests delete only owned fixtures; saved research data and scientific preferences remain protected.

| Suite | Pixel 8 Pro, API 37 | Owned API 29 emulator |
| --- | --- | --- |
| App regression suite | 59 cases: 56 passed, 3 intentional probe skips | 59 cases: 54 passed, 5 intentional probe/hardware skips |
| Storage/provider/repository suite | 32 cases: 29 passed, 3 explicit-probe skips | 32 cases: 29 passed, 3 explicit-probe skips |
| Calibration/CV fixtures | 10 passed | 10 passed |
| Cleaner interruption probe | Test-package force-stop after removal/before outcome commit passes | Owned-AVD reboot at the same checkpoint passes |
| Real storage exhaustion | Phone storage is never filled | Two checks pass on an isolated full 64 KB filesystem |

The JVM domain suite has 26 tests and Python has eight. Explicit probes are recorded separately from regular-suite skips and repeated executions are not extra unique tests. Default probe skips avoid rebooting or filling storage during ordinary tests.

Cleaner provider fixtures cover absent metadata, read-only documents, corrupt ZIPs, nested directories, revoked access, deletion failure and losing the parent folder after removal. AtomicFile base/.new/.bak paths reject links across Android versions. A journal creation failure leaves selected files intact. Actual ENOSPC after removal preserves an UNKNOWN outcome with no claimed bytes. Process/reboot recovery never resumes deletion or reuses stale confirmation; newer backups and unprocessed files remain. The bounded mount is removed and SELinux restored after its tests.

UI stress covers twelve large display photographs and cache trimming, preserving visible bitmaps and an unsaved sample; a 1,000-particle lazy report preserves selection across result tabs and memory-pressure events. Large-text navigation now uses two compact rows or a font-scaled scrollable rail after screenshots exposed broken words in the old fixed-width rail. The actual camera preview remains outside static viewport layers.

The final rendering path removes the forced static layer and skips outgoing snapshots for immediate tabs. The regular final app suites pass after that change. Connected TalkBack operates tabs, the named cleaner switch and the real Settings guide entry/Next/Back/Skip, with seven focus events and original accessibility settings restored. The native API 29 permission-denial probe passes separately, with its camera grant/app-op restored.

Accepted final matched performance: both debug APKs use ART `speed`, 128 switches per run, 500 transient rows, two warm-up cycles and three runs each in alternating order. Median missed frames improve 1.880% → 1.708%; maximum after measured main work is 9.262 ms, with no frames above 100 ms. The third pair is worse and remains included. Short default-JIT profiles do not prove improvement: final normal rendering 1.109% → 1.151%; forced-layer candidate 1.002% → 1.333%. This is a scoped warm-workload result, not a cold-start/release guarantee. [Full conditions](ui-verification.md#completed-follow-up--2026-10-09).

Final debug build/lint pass with zero errors/nine existing app warnings. Signature and static ELF/ZIP 16 KB alignment pass. Delivery: `output/apk/granulyx-fm-cleaner-ui-verified-debug.apk`, SHA-256 `92d94ff73c640235fc0438058b1d582a3240d4b25506bac88623e8cea4c90ec4`. The Pixel is updated using `install -r` and cold-launch/hash evidence is recorded in ignored `output/remaining-verification/`.

Evidence and scripts: ignored `output/remaining-verification/`, `scripts/test-cleaner-interruption.ps1`, `scripts/test-cleaner-full-storage.ps1`, `scripts/test-talkback.ps1` and `scripts/profile-tabs-paired.ps1`. The latter alternates B1/A1/A2/B2/B3/A3, with three runs per APK, LIGHT theme, 500 transient reports and 100 ms pauses. Defaults reproduce 32-switch/JIT runs; `-Compilation speed -Cycles 32` reproduces the accepted longer workload. Failed/intermediate candidate profiles are retained. Final performance, accessible-control probe, delivery hash and screenshot status are recorded with [current memory](MEMORY.md) and the [UI matrix](ui-verification.md#ui-stability-repair--t29).

Broader T12 gates remain: human TalkBack speech/complete reading-order review, arbitrary third-party document providers, capture/CV release-build profiling and a 16 KB Android runtime. Static native alignment is separate from runtime evidence. Physical tray/stone and paired laboratory validation remain external scientific gates.


## Quick-photo validation

QUICK-1–QUICK-4 are implemented and software-tested separately from physical accuracy. [Feature](features/quick-photo.md), [task](../TASKS.md#t30), [current memory](MEMORY.md). Raw logs, intermediate failures, reviewed synthetic-example screenshots and packaging checks live in ignored `output/quick-photo/evidence/`.

| Evidence | Executed result |
| --- | --- |
| Pure domain | 30 tests pass, including interval/unknown-pan arithmetic, quick provenance and regression-protocol compatibility |
| Python | Nine tests pass, including schema-4 physical sample/capture/run identities, quick metadata and sample-level split audits |
| CV | 17 cases pass on each device: ten controlled-tray cases plus seven quick cases |
| Data/Room/provider | 34 cases per device: 31 passed/three intentional opt-in stress-probe skips |
| Pixel app suite plus targeted reruns | 63 unique cases accounted for: 60 passed/three intentional opt-in probe skips |
| Complete API 29 app suite | 63 cases: 58 passed/five intentional probe/physical-hardware skips |
| Final memory-budget change | Affected 17 CV and four quick workflow cases rerun on both devices; repeats are not extra unique cases |
| Build/lint | Debug/test APKs build; zero errors/ten warnings (nine existing, one platform-EXIF recommendation) |
| Packaging | Debug signature, ARM64/x86_64 ELF alignment and ZIP 16 KB alignment pass; actual 16 KB runtime remains open |
| Documentation | 92 feature acceptance IDs and eleven contextual-guide checks; local links and feature structure pass |

The new quick cases cover two-way reference dimensions, marker absence/incorrect printing, source and decoded resolution, reference/region placement, known homography/rotation, physical circle dimensions, complete pipeline rejection of all three supplied unmarked plate photographs, oversized regions, a rotated 27.72-megapixel JPEG with bounded decode, and corrupted input. Reference cards, dimensions and example reports in this evidence are synthetic. A valid fixture produces visible-coarse geometric mass fractions while pan and FM remain unavailable.

Four workflow tests per device cover camera-byte processing after explicit review, accessible region controls, activity recreation, guarded analysis, saving/reopening/PDF provenance, reanalysis, JPEG import with unknown acquisition metadata, durable review recovery, both adapted guides without automatic actions, and one real CameraX preview. Two new data tests cover report-4 round trips, version-1/2 streaming backup verification/restoration and pending-region journals. Existing cleaner, Help, contextual guides, navigation, storage and controlled-tray suites remain passing.

Testing also exposed and repaired a cancellation publication race: cancellation now stays busy until its interrupted journal is published, preventing a later write from resurrecting an already discarded fixture. Sample-ID placement remains reachable on small screens; guide checks wait for native keyboard animation while intermediate-frame tab checks remain strict. All test cleanup is restricted to owned identities and files. Real saved research records and scientific settings are preserved. No user photograph is modified.

The final Pixel full run retained two Espresso Back/window-focus failures; both pass in a separate six-case rerun and a subsequent 28-case affected-suite run. API 29's complete 63-case suite and 26 affected cases pass. These reruns account for existing cases rather than increasing unique counts. The actual 320 dp/200% probe reproduced a Settings-saved message filling the screen; a bounded scrollable banner and compact camera chrome repair that layout. All four quick cases pass after the repair at 320 dp/200% text, with reviewed light-theme screenshots and dark Pixel examples. The failed probe/screenshots remain beside the final evidence. Human TalkBack speech remains a separate audit.

Reproduce: `./scripts/build.ps1 :core:domain:test --rerun --offline --no-daemon`, `python -m unittest discover -s ml -p 'test_*.py'`, `./scripts/build.ps1 :app:assembleDebug :app:assembleDebugAndroidTest :core:cv:assembleDebugAndroidTest :core:data:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon`, then the installed AndroidJUnitRunner suites via `adb -s DEVICE shell am instrument -w PACKAGE/androidx.test.runner.AndroidJUnitRunner`. Packages are `com.granulyx.fm.test`, `com.granulyx.fm.cv.test` and `com.granulyx.fm.data.test`; use an authorized unlocked test device and `install -r`. Targeted quick UI runs add `-e class com.granulyx.fm.QuickPhotoWorkflowInstrumentedTest`. Run `python scripts/check_docs.py` and `python scripts/check_native.py output/apk/granulyx-fm-quick-photo-debug.apk` for static checks.

Collect the same specimen in both protocols plus physical sieve masses; evaluate dimensional, segmentation, sieve-bin and cumulative errors and repeatability separately by protocol/device/source/operator. Actual reference printing/ruler measurements, annotated real stones and paired laboratory validation remain required. Passing a 2% reference check is not a 2% particle-size or mass accuracy claim. Human TalkBack speech/full reading order, arbitrary document providers, release/camera/CV performance and a 16 KB Android runtime remain broader T12 verification; opt-in process/reboot/provider probes are not claimed rerun by this increment. No new regression model or uncertainty percentage is deployed.

## Yellow refresh verification — 2026-10-27

T31 is implemented and software-tested. The exact `#F4F78B` light background is verified from a native Pixel screenshot. Contrast audits pass 32 declared palette pairs (minimum audited text 6.65:1); device tests also check 21 interpolation points between the opaque glass gradient stops, separate status evidence, chart/control contrast and reachable large-text actions. The offline prototype passes both methods/themes, guide navigation, marker rejection, results/export examples and 320/600/1000 px checks without network requests.

Fresh 2026-10-27 evidence: 30 domain and nine Python tests pass. Each device passes 17 CV tests and 31 of 34 storage cases; three storage cases are explicit opt-in probes skipped in ordinary runs. Pixel has 66 app cases: 63 passed/three opt-in skips. API 29 has 66: 61 passed/five probe/physical-hardware skips. Twelve additional native 320 dp/200% app cases pass. Repeated runs are not additional unique cases. Both full suites exercise navigation, Back, recreation, settings drafts, unsaved-result isolation, capture/area-review recovery, camera focus, guide targets, history/inspection/comparison/exports and cleaner consent. Landscape, wide and reduced-motion checks remain included.

The corrected connected Pixel TalkBack check passes native accessibility focus/actions for tabs, cleaner filter and the Settings guide entry/Next/Back/Skip; it performs no scientific save, photograph or deletion. Its harness restores the original accessibility settings, including the pre-existing password-manager service. Human speech listening and complete reading-order review remain manual. The first failed native appearance check and first forward-only TalkBack search are retained; explicit viewport scrolling and bidirectional native accessibility scrolling repair the test helpers without bypassing app handlers.

Matched performance uses identical ART `speed` compilation, LIGHT theme, standard motion/transparency, 500 transient reports, two warm-up cycles and 128 switches per run with 100 ms pauses. Order: B1/A1/A2/B2/B3/A3. Before missed-frame rates: 1.938%, 2.269%, 2.988%; after: 2.000%, 1.578%, 1.909%. Medians: 2.269% → 1.909%. The first pair is worse and remains included. Maximum after measured main input/animation/layout/draw work: 10.190 ms; none above 100 ms. This passes the specified no-regression gate for this warm debug workload; it does not establish release/cold-start/camera/CV performance. Raw thermal, FrameMetrics, gfxinfo and all six runs remain under `output/remaining-verification/yellow-refresh-2026-10-27/`.

Debug build and lint pass with zero errors/ten non-blocking existing warnings. Debug signature and ARM64/x86_64 static ELF/ZIP 16 KB alignment pass. The Pixel runtime reports 4096-byte pages; an actual 16 KB runtime is still unverified. Final APK: `output/apk/granulyx-fm-yellow-refresh-debug.apk`, SHA-256 `0c137421fed73bc89e175dda74d2425c7657dd02e383e642bcc2354685a4bab0`, with adjacent checksum. Installed Pixel and API 29 APK hashes match. Source scientific calculations, schemas, printable references and persisted scientific assumptions are unchanged. Real sunlight readability, human speech/order review and physical/laboratory accuracy remain open.

Reproduce with `./scripts/build.ps1 :app:assembleDebug :app:assembleDebugAndroidTest :core:cv:assembleDebugAndroidTest :core:data:assembleDebugAndroidTest :app:lintDebug --offline --no-daemon`, `./scripts/build.ps1 :core:domain:test --rerun --offline --no-daemon`, `python -m unittest discover -s ml -p 'test_*.py'`, `python scripts/check_yellow_colors.py`, `python scripts/check_docs.py`, and `python scripts/check_native.py output/apk/granulyx-fm-yellow-refresh-debug.apk`. Use `scripts/test-device.ps1` for an unlocked connected device. The offline preview checker is `scripts/check_yellow_preview.cjs` with `GRANULYX_NODE_MODULES` pointing to the installed Playwright runtime. Native large-text checks use the owned API 29 AVD at 840 × 1867 pixels/420 dpi and font scale 2.0, restoring its original size/font afterward. TalkBack: `./scripts/test-talkback.ps1 -Serial DEVICE -EvidenceName yellow-refresh-2026-10-27`. Paired workload: `./scripts/profile-tabs-paired.ps1 -Serial DEVICE -EvidenceName yellow-refresh-2026-10-27 -Compilation speed -Cycles 32 -BeforeApk output/yellow-refresh/baseline.apk`.

Detailed release JSON, logs, screenshots and the retained earlier failures are in `output/yellow-refresh/`. The native screen examples verify presentation, not laboratory accuracy. [UI matrix](ui-verification.md#yellow-refresh--t31), [task](../TASKS.md#t31).

Final preservation evidence compares the actual preference-file fingerprints and research/draft file inventories before and after testing; they match, as do font scale, camera grant and stay-awake settings. The connected TalkBack harness restores the original accessibility service list. Final Pixel launch reports Status ok. Only the owned API 29 AVD is stopped after verification.

## Planned research milestones

Use paired specimen-level analysis, explicit eligibility and failure denominators. The ten-specimen feasibility pilot cannot establish accuracy for deployment. See the [blank sheet](research/field-sheet.md). [T32–T36 plan](research/plan.md).

## Research pilot build

The pilot build has synthetic parity evidence only. Skip counts, reproducible commands and checksum are recorded separately. [Pilot instructions](research/pilot-build.md).

## Pilot recovery verification

The [restore and correction build](research/recovery.md) has SHA-256 926e0781281d53394987896a5ca68e0fa2d638da9171f09397bab3f3e7c95124. The Pixel 8 Pro installation matched and cold-launched. The phone's original stay-awake setting was restored. No production pilot book was created by the isolated test. The APK still carries version name 0.1.0. Keep the checksum with the file.

Local evidence in output/pilot includes provider.log (four focused cases), recovery-full.log (65 passes, three skips and two failures), recovery-recheck.log (both passed separately) and recovery-final.log (67 passes, three skips, no failures). The first full run encountered a closed camera and a missing Compose hierarchy. The camera test now waits for CameraX OPEN before requesting a photo. The guide test now uses the Settings tab and waits for the density field. No production camera or navigation changes were made. The final full run includes the recovery tests. Do not sum repeated runs.

Run scripts/build.ps1 :core:domain:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug --offline with cached dependencies, and python -m unittest discover -s ml. JVM 38 passed and Python 19 passed. Lint recorded zero errors and ten warnings. APK v2 signature, static native segment and ZIP alignment checks passed. This increment did not repeat the separate CV, Room or API 29 suites. Hardware field accuracy, third-party provider behavior and human accessibility review remain open.
