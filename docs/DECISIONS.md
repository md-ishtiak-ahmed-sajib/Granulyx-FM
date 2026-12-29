# Decisions

These are implementation and research defaults, not evidence of laboratory accuracy. Changes require a rationale and synchronized [Memory](MEMORY.md), [Rules](RULES.md) and feature specifications.

## Release and scientific scope

- Offline Android 10/API 29+ research APK; compile/target SDK 35. Coarse particles with a minimum-Feret size proxy of approximately 4.75–20 mm are the first supported image workflow.
- Results estimate the detected visible coarse specimen. No extrapolation to a bulk sample, laboratory-equivalence claim or standards certification is supported.
- Geometric mass is the deployed baseline. Count/area/volume fractions are named diagnostic predictors, never substitutes for reported mass percentages. Density 2650 kg/m³ and thickness factor 0.65 are editable, unvalidated assumptions.
- Classical OpenCV precedes neural models; fine aggregate, macro/tiling and LiteRT require measured limitations and separate evidence.

## Tray and calibration

- A4 landscape 297 × 210 mm, four 30 mm DICT_4X4_50 markers: IDs 0–3 clockwise at (10,10), (257,10), (257,170), (10,170) mm. Centered sample ROI is 180 × 110 mm at (58.5,50) mm. Dark/light matte variants and a 100 mm scale check are bundled.
- Print at actual size/100%; a user must physically verify the scale and marker edges before capture is accepted. Uniform printer scaling cannot be inferred from a planar marker fit.
- All four markers are required. Homographies use known board coordinates and leave one marker out at a time for independent reprojection checks. Unknown lens distortion and stone height remain limitations.
- Processing scale is capped at 10 pixels/mm; native scale and dimensions remain explicit. Neither synthetic upsampling nor print confirmation alone establishes adequate image resolution.
- On 2026-10-07, digital fixtures exposed a 4.11 px held-out error with integer corner locations. Subpixel refinement reduced it to approximately 0.11 px while retaining the 4 px gate. This follows the [OpenCV detector API](https://docs.opencv.org/4.12.0/javadoc/org/opencv/objdetect/DetectorParameters.html). Provisional focus, contrast, perspective and resolution thresholds still need physical evidence.

## Measurement and distributions

- Pixel and physical particle models are distinct. Lengths divide by pixels/mm; areas divide by its square. Geometry uses mm/mm²; estimated mass uses kg, with explicit g conversion for laboratory import.
- Sieve identity uses integer micrometres: 19,000, 12,500, 9,500 and 4,750 plus pan. Top includes overflow; each subsequent retained interval includes its own aperture and excludes the preceding aperture. Equality belongs to the retaining sieve.
- Unknown fractions remain null, distinct from measured zero. Normalization describes represented mass only. Coarse image coverage is `VISIBLE_COARSE_ONLY`; missing fine/pan mass is not invented.
- FM requires an explicit summation series and complete coverage. Default coarse flags are disabled. The fine FM series remains available for pure calculation tests, not fine-image acceptance.

## Provenance, storage and export

- Room schema v2 stores the complete serialized report and scientific profiles. Original v1 rows are retained as incomplete legacy results; missing provenance is never fabricated.
- Files are synced in an app-private pending directory, renamed, then published by a Room transaction. Saves are idempotent by immutable report ID/content; cancellation-safe cleanup and startup orphan recovery protect interrupted publication.
- Report schema v2 adds an optional source SHA-256 field without invalidating older records. New captures hash original bytes; the paired-data importer rejects absent/mismatched hashes. Existing reports keep their actual configuration, assumptions and versions.
- DataStore holds the debug preference; immutable capture/mass/sieve profiles live in Room. Recovery runs once per application process before new captures, rather than on every ViewModel recreation.
- CSV is locale-independent UTF-8 with explicit units/versions/coverage/FM reason and formula-safe text. JSON and ZIP retain full provenance; PDF presents the same saved values with a research footer. All export is an explicit user action.

## Regression and test evidence

- Physical-sample 70/15/15 partitions keep repeated photographs together; repeated captures contribute equal sample weight. Training alone fits scaling, validation selects regularization, and test results are held out.
- Nonnegative L2-regularized predictions normalize to valid sieve-bin mass fractions. Candidates remain unreviewed; no real-data artifact is bundled or selected without review. Synthetic parity fixtures are test resources only.
- The unused scaffold artifact with empty coefficients and a mismatched fine-sieve list was removed from Android assets. Its presence must not be mistaken for a deployed coarse model.
- Android test dependencies were updated to JUnit extension 1.3.0, runner/rules 1.7.0 and Espresso 3.7.0 after the Pixel's API 37 exposed removed InputManager reflection. The fix is documented in [AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test#espresso-3.7.0); production SDK/toolchain pins stay unchanged.
- Software execution, native alignment, physical calibration and laboratory validation are separate gates. A successful APK/test suite cannot establish scientific accuracy.

## Help and tour — 2026-10-08

- Short-English offline Help and seven safe demo chapters teach the implemented coarse workflow. Example types are separate from AnalysisResult; pan remains unknown and FM unavailable. No scientific assumption, report schema, or calculation changes.
- A full-screen modal keeps the underlying screen composed. Independent guide Back handling preserves settings drafts, sample IDs, and unsaved reports. SavedStateHandle stores temporary guide choices; manual replay resets them.
- A separate `user_guide` DataStore stores only invitation handling. Read/write failures leave Help usable. No runtime dependency or permission is added.
- Demo handlers cannot access camera, pipeline, report persistence, scientific settings save, or real export. Save/export are in-guide state/previews. Tests preserve the device's invitation preference and scientific settings.
- Connected tests request that installed APKs remain in place, avoiding a post-test uninstall of user data. Device-test fixture cleanup remains limited to test IDs/provenance.


## Premium UI and navigation — 2026-10-08

- Material 3 engineering blue/amber; system/light/dark; static gradient glass accents and opaque scientific data/camera guidance. Appearance has a separate DataStore and atomic per-key edits to prevent rapid independent changes overwriting each other.
- Navigation Compose owns the back stack. Active measurement and saved detail are independent. Save/Discard/Cancel protects replacement; failed Save retains the draft. No scientific contract or Room migration changes.
- Navigation 2.8.9 and Compose BOM 2025.02.00 work with the current toolchain. Navigation 2.9.5 pulled Lifecycle 2.9.0 lint built against incompatible Kotlin analysis APIs and crashed AGP 8.7.2. Compatible pins avoid the crash; three older Navigation custom-lint version warnings remain. Project lint is not suppressed.
- Routes and document-picker callbacks retain report IDs. Appearance/formatting never changes saved values. Process-death recovery for accepted unsaved scientific results remains a separate gate.
- Home reuses its existing start entry without restoring a popped-flow alias. Capture/History commands establish their parent flow before child destinations; Resume reuses an already-restored result rather than replacing it. The activity-recreation workflow caught and now guards a Home tap reopening Capture. The shell uses the [Navigation save/restore APIs](https://developer.android.com/guide/navigation/backstack/multi-back-stacks); the application-specific Home/resume policy is established by device tests.

## Real-screen guidance — 2026-10-08

- T17 has separate Settings/setup/camera teaching state and invitation keys, retaining the original demo state/key. Stable step IDs are restored; geometry is always remeasured. No scientific assumptions or data contracts change.
- Real targets remain on the underlying screen with a docked opaque coach and input shields. Only deliberate target actions reach ordinary handlers; Next/Finish never perform I/O/confirmation/capture. Export uses saved settings, and differing unsaved drafts are explicit.
- The shell owns Back policy; NavHost's predictive callback has an isolated dispatcher to avoid bypassing guide/processing rules. External launch pauses keep the flow protected until the result callback resumes it.
- A single remembered PreviewView handles actual native focus taps and an accessible center-focus action. Focus feedback denotes a request. No blur, duplicate preview, dependency, permission or Room migration is added. Physical/laboratory gates remain unchanged.
- A real rotation regression exposed compositional Settings draft restoration resetting an edit. Form drafts now live in the application ViewModel with primitive saved-state keys, separately from persisted scientific settings. This UI ownership change does not apply or save edits automatically.

## 2026-10-08 — Research library and provenance

[Roadmap](FEATURE_ROADMAP.md). Use independent project/sample/capture/run/session identities, report/Room schema 3 with old payload preservation, durable private AtomicFile drafts and explicit legacy associations. Capture labels lock; notes snapshot at acquisition. Lab errors compare a separately normalized common coarse subset only with matched identity/configuration and no exclusions. Reanalysis retains recorded assumptions/acquisition provenance. Tray readiness requires ruler readings within provisional ±1% for scale and marker edges; optional planar reference error is recorded. Safe backup merge blocks conflicts and preserves active settings/drafts.


- Common-coarse comparison reports both retained and cumulative differences in percentage points; full laboratory curves retain the measured pan independently of unknown image pan.
- The installed CV algorithm accepts the fixed coarse configuration only. Pure fine-series arithmetic remains available for tests/laboratory data, without enabling fine image analysis. Unsupported reanalysis rejects and retains its parent.
- CSV confirmation uses the preview's frozen configuration/UUID resolution. Reanalysis/backup operations claim busy ownership before asynchronous work; unrelated failures cannot clear another operation's busy state.
- Camera marker coordinates originate in the actual viewport crop, before rotation. Preview transforms apply crop/rotation/scaling once. The shared viewport is bound after layout.
- The tray wizard's entry fields reset for a changed scientific profile/background. Capture readiness names the most recent matching physical tray record; a different physical print requires a new measured record.
- Backup includes incomplete legacy raw tables/photographs without fabricating calibration/coverage. Legacy numeric IDs conflict explicitly across libraries; they are never overwritten or silently remapped. Original metadata strings remain preserved; portable photos live in app-controlled folders.
- Damaged journals preserve draft files. Explicit discard can remove only checked private UUID directories. Source hashes are verified at recovery, Save, reanalysis and portable backup; imported lineage/reference metadata must match its original file hashes.
- The application becomes ready only after initial history/research snapshots are available; later observations remain reactive. This keeps safe-demo isolation comparisons deterministic on slower devices. Scrollable forms apply IME padding so keyboard-visible Help/actions remain reachable. These UI changes never save or confirm scientific inputs automatically.

## Storage cleaner — 2026-10-08

T28 uses private disposable-path allowlists, recovered-session discard and a user-selected SAF backup folder. All saved research data and the open unsaved session are protected. Explicit confirmation permits permanent deletion, with Stop between items and a journal for unconfirmed interruptions. Thirty-day age is a filter, not deletion authorization. Provider modification dates determine retention; undated/future-date backups and newest ties stay protected. Verified read-only copies participate in retention. Reuse streaming archive validation without extraction and shared path/operation guards. No scientific schema or archive format changes.

After provider deletion, verify absence through a successful listing of the granted direct-parent folder. The Pixel's external-storage provider returns no document record for a removed file, which alone cannot distinguish absence from unavailable access. A null/failed folder listing therefore remains an unconfirmed failure; no provider error is treated as success. Native-provider verification uses only newly created test folders and synthetic library ZIPs.

Verified backup sizes come from counted archive bytes, rather than trusting optional provider sizes. Fingerprints cover the complete input stream. Private paths support Android’s `/data/user/0` and `/data/data` aliases while rejecting child symlinks. Native capture/reference leases are keyed by capture identity so late callbacks cannot release a newer operation’s protection.

Startup recovery and cleaner classification share canonical reference checks, including legacy photos stored under disposable roots. Explicit draft discard uses the same symlink-safe traversal. Recovering a saved journal does not remove a photograph referenced by another preserved record.

CLI device selection uses ANDROID_SERIAL (set by test-device.ps1). Keep the injected serial and leave-APKs flags too, but do not assume the injected property alone restricts discovery when another device connects. Only the owned emulator receives font-scale/permission denial changes; restore its original font scale after the 200% native-dialog check.

The Pixel regression run exposed camera previews shrinking to zero height beneath a guide in landscape. The guide now docks beside its real screen on short wide layouts; portrait retains a bottom panel. Keyboard-aware shell sizing keeps 48 dp navigation actions available. Guide tests require a preview at least 48 dp high and await the native focus callback. Camera binding and measurement handlers remain unchanged.

## UI navigation and layout repair — 2026-10-08

Follow-up, 2026-10-09: canonical workflow state remains separate from presentation-only route observations. Static viewport layers are limited to Home/setup/History/Settings and must pass performance and memory checks; never wrap the CameraX preview or turn a screenshot into capture evidence. Display-date caching and image-cache trimming change presentation ownership only. Atomic cleaner journal paths, including platform-specific .new/.bak paths, use the same symlink/containment checks before consent or outcomes are written. Force-stop/reboot tests kill only a test package or reboot the owned AVD; storage exhaustion uses an isolated 64 KB mount rather than filling user storage.

The forced viewport-layer candidate was subsequently removed after its final matched profile failed the improvement gate and retained substantial GPU textures. Immediate main tabs also skip outgoing snapshot writes; only fading details need snapshots. Native 200% landscape screenshots require a font-scaled rail and compact two-row navigation to keep words readable. Retain candidate measurements rather than selecting a favorable single run.

T29 replaces screen/version navigation requests with immutable destination/report-ID commands acknowledged by ID. Screen observations cannot overwrite them. Main tabs, camera and processing switch immediately; details use sequential 90 ms out/130 ms in. Selected-tab taps do nothing. Settings uses a parent graph with existing leaf routes. Card expansion animation is opt-in.

SampleControls owns a vertical layout inside guide wrappers. Insets have one shell owner; adaptive guide placement preserves navigation/camera composition identity. Display copies use a bounded 16 MiB cache and GC-managed lifetime: eviction must not recycle a displayed bitmap. These presentation contracts change no scientific assumptions or schemas.


## Quick-photo protocol and compatibility — 2026-10-09

Add a separate experimental two-card protocol while preserving the four-marker tray. IDs 10/11 have verified 30 mm edges; free placement does not imply known inter-card distance. Use two-way dimension checks, user-confirmed planar preparation, explicit area review and versioned experimental gates (2% reference discrepancy, 8 pixels/mm, perspective 1.4). A 5 × 5 region grid samples usable scale. None proves laboratory accuracy or coplanarity. Quick calibration records dimension errors; board reprojection error is not applicable. Report schema 4/backup format 2 preserve older schema-2/3 reports and format-1 backups; Room stays schema 3. Imported originals are preserved byte-for-byte; unavailable acquisition time is represented as unknown, never processing time. JPEG is the initial supported import format. Reanalysis preserves area/protocol/preparation; numerical comparisons require matching protocols/profiles. Cross-method viewing uses separate labeled curves/tables with no numerical error claim. [Specification](features/quick-photo.md).

Quick image budgets are 16 million decoded source pixels and 4 million rectified-area pixels. The smaller area limit bounds watershed label/seed arrays on Android 10; oversized specimens reject with recapture guidance. Do not silently crop stones or reduce below 8 usable pixels/mm to pass the memory gate.

## Reference-inspired yellow identity — 2026-10-10

The user supplied a lemon-background/black-action/mint/lavender reference during implementation. This supersedes the earlier sunflower action fill. Keep primary actions black in light mode and lemon in dark mode; selected containers and chart inks have explicit separate roles. Treat this as presentation only: algorithms, physical dimensions, profiles, scientific assumptions, report/Room/backup formats and printable reference assets do not change. Preserve existing icon geometry and guide targets. Static tints replace blur and remain removable by Reduce transparency. [Design](DESIGN.md#yellow-refresh--t31).

## Planned research milestones

Plan three rearrangements per protocol for ten specimens from two sources if available. Check fit before splitting. Withhold incomplete composites and procedure-dependent lab FM. No change to existing calculation or schema contracts. [T32–T36 plan](research/plan.md).

## Research pilot build

Pilot v1 is a separate practice ledger with explicit export. No automatic attempts, no batch inference and no mass acceptance rule. Normalize measured worksheet percentages by recovered total for display only. Compare exact coarse configurations after excluding pan. Positive global shape and density factors cancel in normalized geometric shares. [Pilot instructions](research/pilot-build.md).

## Pilot recovery

Pilot correction v2 keeps the original attempt, replacement or reopening, position, specimen row count, timestamp and reason. V1 input remains readable. Divergent specimen histories stop the complete merge. Restoring an older file cannot silently reactivate an unlinked run. The original library schema and saved scientific reports are unchanged. [Contract](research/recovery.md).
