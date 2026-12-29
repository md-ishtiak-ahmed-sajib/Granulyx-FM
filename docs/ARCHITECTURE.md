# Architecture

## App flow

`Coarse configuration/physical sample → Capture method/preparation → CameraX capture (or quick JPEG import) → Quick sample-area review when applicable → Protocol calibration/rectification → AnalysisPipeline → Results/overlay/chart → Room history/comparison → CSV/JSON/ZIP/PDF export`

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
- **Data** owns Room v3 entities/DAOs, app-private images, legacy-preserving migrations, transactions, complete result reconstruction and scientific profiles. DataStore stores small appearance/developer preferences; the separate `user_guide` file stores independent handled flags for the demo, Settings and Capture invitations.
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
- Help content/demo data, state and modal UI: `app/src/main/kotlin/com/granulyx/fm/guide/`; text: `app/src/main/res/values/guide_strings.xml`.
- Invitation preference: `core/data/src/main/kotlin/com/granulyx/fm/data/GuidePreferencesRepository.kt`.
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
| FR-11 help/tour | App guide ViewModel/SavedStateHandle/modal, independent demo types and separate DataStore invitation repository |
| NFR-01 reliability/provenance/offline | All boundaries; quality gates, versioned records, storage, and verification tasks |

## Navigation and presentation state

Navigation Compose 2.8.9 owns the back stack. Compose BOM 2025.02.00 aligns UI at 1.7.8; Lifecycle remains 2.8.6 for AGP 8.7.2 lint compatibility. Home, Capture setup, History and Settings use a bottom bar below 600 dp and a rail otherwise. Camera/analysis/results are nested Capture routes; saved detail/comparison are nested History routes. Primary navigation is hidden during camera/running analysis.

`GranulyxViewModel.go`/terminal events emit immutable destination/report-ID requests acknowledged once by the shell. `screenShown` mirrors actual destinations without emitting navigation. Routes carry report IDs. Active `result`/`saved`/staging and saved `detailReport`/`detailId` are independent. Save/Discard/Cancel protects replacement; failed Save retains the draft. Export captures its report ID before the document picker.

Home stays as the existing start entry; restoring its alias must not reopen the popped flow. Capture/History commands establish their parent route before opening a child. Resume restores Capture and reuses its result entry to retain the selected tab. Destination saveable state retains drafts/search/tab/scroll across navigation/recreation. The separate `appearance` DataStore stores only theme/motion/transparency; no Room migration is added. Screens are in `PremiumScreens.kt`, navigation in `AppNavigation.kt`, tokens in `ui/DesignSystem.kt`, and chart/table/images in `ReportComponents.kt`. See [UI verification](ui-verification.md).

## Guide boundary

Home/Settings → full-screen Help or Tour Dialog → original app screen. The original screen stays composed, and its real Back handler is disabled while the guide is open. Guide Back navigates within the tour or returns to Help/the origin; closing never invokes measurement cancellation. Settings drafts belong to the application ViewModel and saved-state handle. `GuideViewModel` owns immutable `GuideUiState` via StateFlow and primitive SavedStateHandle values for open topic, chapter and temporary choices. The application composition boundary supplies only `GuidePreferences` to it.

The invitation is a non-blocking Home card. Start or Skip marks it handled in the separate preference file. Preference errors leave Help usable. Example save/export affect only guide state; `DemoSieveRow` never crosses the scientific `AnalysisResult` boundary. No camera, pipeline, Room analysis, scientific settings save, real export callback, or Internet permission is added. See [feature contract](features/help-and-tour.md).

## Contextual Settings and Capture guides — T17

`ScreenTourViewModel` owns teaching state separately from `GuideViewModel` and scientific `GranulyxViewModel`. Immutable `ScreenTourUiState` exposes phase, stable step ID, invitation status and external pause via StateFlow; SavedStateHandle restores primitive phase/step/pause values. `ScreenTourPreferences` extends the existing repository with two versioned handled keys without altering the original demo invitation key.

`ScreenTourContent.kt` defines ten Settings, four setup and five camera steps with stable target IDs. `TourTarget` registers actual control bounds in window coordinates through `onGloballyPositioned`. `AppNavigation` measures the viewport in the same coordinate system and reserves a docked opaque coach panel below portrait screens or beside short wide screens. Keyboard-aware shell sizing preserves guide actions; landscape docking preserves real preview height. Targets are brought into view after the resized layout; reduced motion uses immediate scrolling. Bounds are recalculated after IME/recreation/layout changes and never persisted. Missing targets leave navigation available.

Four shield regions dim/block the area outside the current target. Ordinary handlers enable only that target during guidance; unrelated navigation/controls are disabled and hidden from accessibility. The panel exposes polite step announcements, scrollable explanations and fixed 48 dp Back/Skip/Next actions. It does not own scientific actions. Export presents the saved tray background and a warning for differing unsaved drafts. Finish/Next never save, export, confirm or capture.

The shell owns Android Back policy using its dispatcher; NavHost's default predictive-pop callback is isolated so it cannot pop a guided destination or bypass the processing stop dialog. Dialogs retain priority. Permission/file-picker launches pause the guide, and ActivityResult callbacks resume it. Lifecycle state and higher-priority dialogs suppress the coach. Leaving the guided flow closes it. Deliberate enabled Continue at setup step 4 enters camera step 1; normal Capture closes the guide before invoking the existing handler.

Camera keeps one remembered `PreviewView` and the original lifecycle binding. Touch input and the accessible center-focus action call the same real CameraX focus handler; the ring means a request, not confirmed sharpness. No preview screenshot/duplicate binding or fabricated live check is introduced. No dependency, permission, Room schema or scientific contract changes. See [screen-tour verification](screen-tour-verification.md) and [user instructions](user-guide.md#settings-guide).

Unsaved Settings fields belong to `GranulyxViewModel` as a `SettingsDraft` with primitive `SavedStateHandle` keys. They remain separate from the saved `UserSettings` profile. This preserves edits when rotation changes the navigation layout between bottom bar and rail; only ordinary Save validates and persists scientific values.

## Research-library extension

[Roadmap](FEATURE_ROADMAP.md). Pure model/domain contracts represent sample/project/capture/run identity, laboratory records, tray evidence and derived comparisons. Room schema 3 adds typed research payload records and indexed report associations without rewriting schema-2 reports; the separate AtomicFile draft journal lives under private files, outside cache. ResearchActions coordinates repositories/pipeline from ViewModel state. Camera evidence is measured off UI; optional reference processing performs calibration/quality only. Backup uses logical records/files rather than copying a live SQLite database.


Research UI routes stay under History and Settings. `ResearchScreens.kt` presents library/lab/repeat/version/tray/backup panels; `ParticleInspector.kt` owns bounded viewing gestures, while pure polygon tests and scientific measurements remain separate. `ResearchActions.kt` delegates I/O to the application-injected research store, durable drafts and backup service. `ReanalysisUseCase` freezes recorded assumptions before processing. CSV preview freezes its sample/configuration mapping; confirmation publishes all revisions in one transaction.

Legacy backup manifest version 1 contains schema-2/3 report payloads, typed research records/links, optional raw v1 tables and declared image hashes. Restored legacy photos use a canonical portable location while original metadata/path strings remain preserved. Startup removes unpublished report/reference/staging files and reconciles the draft only after report commits. An unreadable draft preserves files and gates capture while leaving saved history/help usable.

Camera analysis consumes the shared viewport crop without rotating its observations. CameraX `ImageProxyTransformFactory` represents those coordinates and `CoordinateTransform` maps to the live `PreviewView`. Bind after layout so Preview/Analysis/Capture share the viewport; full-resolution checks remain authoritative. See [CameraX transformation guidance](https://developer.android.com/media/camera/camerax/transform-output) and [SAF](https://developer.android.com/training/data-storage/shared/documents-files).

## Storage cleaner — T28

Settings owns `settings/cleaner` without a fifth tab. A separate StorageCleanerViewModel exposes immutable scan/selection/confirmation/outcome state. StorageCleanerService resolves opaque IDs, uses database/journal/active-path evidence and revalidates before removal. StorageOperationGuard prevents cleanup overlap with native capture, processing, save, export, reanalysis, backup, restore and reference operations. SafeStorage supplies shared startup/discard containment checks. BackupArchiveVerifier streams strict manifest/relationships/entry checksums for both restore and cleaner. Separate DataStore holds the selected SAF folder; AtomicFile holds interruption outcomes. Room/report/backup schemas remain unchanged. See [specification](features/storage-cleaner.md).

Cleaner selections store IDs and fingerprints, not deletion paths. Re-entering a ready screen re-scans; changed items lose selection. Native leases are keyed by capture ID/path until their callback finishes, including cancellation. Shared containment/reference checks also protect historical image paths during startup recovery. Verified archive size is counted from the stream. Permission-granted document operations stay within direct children of the selected local folder.

## UI stability repair — T29

GranulyxViewModel retains a canonical workflow StateFlow and a presentation StateFlow that suppresses observation-only screen/detail-ID changes. Navigation arguments and commands still select the report explicitly. Immediate main tabs do not create outgoing snapshots or forced offscreen textures; fading details alone retain their outgoing state. ReportDates caches at most 128 display strings keyed by timestamp/locale/timezone. DisplayImages releases cache ownership on memory-pressure callbacks, preserving displayed bitmap references. Cleaner list projections are remembered; its age switch is one labeled, checkable accessibility target.

NavigationCommand snapshots destination/report ID separately from the observed screen. The shell acknowledges only the consumed ID; an old acknowledgement cannot clear a newer command. Selected-tab taps are no-ops. Settings children belong to settingsFlow with unchanged leaf routes. Active results and saved detail retain independent ownership.

AdaptiveGuideLayout changes placement at one composition site, preserving NavHost and one CameraX preview. Scaffold padding is consumed; IME padding belongs to the shell. Dense particles use keyed lazy rows and separate saved state for each result tab. DisplayImages decodes display copies off-thread into a 16 MiB cache with Loading/Ready/Unavailable states and no recycling of visible bitmaps. Scientific/database/export schemas remain unchanged. See [T29](ui-verification.md#ui-stability-repair--t29).

At large text sizes, compact destinations form a two-by-two navigation grid; the wide rail scales its reserved width with font size and remains scrollable. This adapts presentation without changing route ownership, saveable state or the single camera binding.

Immediate outgoing destinations dispose a nested SaveableStateProvider, preserving registered search/tab/scroll state before the outer NavHost entry is removed. Stable updated-state holders keep graph construction independent of screen observations. A deliberate new main-tab selection cancels a superseded report-open/comparison request without cancelling measurement or saving.

Theme typography/shapes and static glass brushes are remembered. Solid panels use a color background. System animation-scale changes are observed through a lifecycle-scoped ContentObserver rather than read on every shell update. System-bar effects depend on the theme/window. These optimizations do not change scientific state.


## Two capture protocols

CaptureProtocol routes calibration to the controlled-board or free two-reference strategy; SampleRegion uses oriented native-source pixels. QuickPhotoActions stages camera/import bytes and a REGION_PENDING journal before analysis. QuickRegionScreen uses bounded display decoding and accessible rectangle controls. Settings keep independent scientific profiles/verification. ReportProtocolValidation and ReportCompatibility guard schema-4 quick provenance and comparisons. Report schema 2/3 decoding defaults only to the original controlled protocol; Room remains v3. Backup verifier accepts formats 1/2; new exports use 2. Python audits capture protocol before training. [Specification](features/quick-photo.md).

## Yellow presentation refresh — T31

The app UI package owns light/dark Material schemes plus immutable ResearchUiColors provided by PremiumTheme. PrimaryAction isolates the reference-inspired filled action color from Material’s ordinary control ink. StatusRow presents existing evidence with semantic icons/colors; EvidenceRow adapts label/value layout at narrow widths and large font scales. Chart renderers consume explicit estimate/comparison roles, not unrelated primary/secondary UI roles.

ViewModels, saved-state ownership, navigation routes, guide targets and scientific repositories remain unchanged. Theme and launch-resource updates reuse the existing appearance store, with no Room/report/backup migration. Static gradients are remembered and replaced with opaque surfaces when requested. Guide window effects depend on window/theme changes. [Design](DESIGN.md#yellow-refresh--t31), [UI checks](ui-verification.md#yellow-refresh--t31).

## Planned research milestones

Extend existing lab revisions and pure calculators behind a procedure eligibility check. Plan a separate attempt ledger because saved reports omit failed captures. Review backup compatibility before any persistence change. [T32–T36 plan](research/plan.md).

## Research pilot build

PilotViewModel uses a guarded application-scoped PilotStore with private atomic JSON and a separate PilotBook v1. Existing Room, analysis, library backup and scientific schemas remain unchanged. [Pilot instructions](research/pilot-build.md).

## Pilot recovery

[PilotRecovery](../core/domain/src/main/kotlin/com/granulyx/fm/domain/PilotRecovery.kt) validates active entries and prior correction sequences. The ViewModel checks local sample IDs and reconstructs report links before preview and confirmation. The atomic store compares the reviewed base with the current book before writing. The provider picker has no broad storage permission.
