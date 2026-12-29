# Help and interactive demo tour

## Purpose and user flow

Teach the offline coarse workflow in short English. Home offers **How to use**, **Start tour**, and a non-blocking first-use invitation. Settings offers **Help and tour**. Help has nine expandable topics and a Start tour action. Seven chapters cover tray preparation, stones, capture, results, save/reopen, comparison, and export.

Every page says **Demo — example only**. Next is always available; exercises are optional. Back goes to the previous chapter, then the originating Help/app screen. Skip tour and Finish return to that origin. Manual replay starts at step 1. See the [user guide](../user-guide.md).

## Inputs and outputs

Inputs are topic/chapter choices and temporary background, separation, covered-marker, result-tab, save/reopen, comparison, and export-preview choices. Outputs are text, schematic Compose drawings, illustrative coarse tables/charts, and in-app format previews.

Example percentages describe only the illustrated coarse fraction. Pan remains unknown; FM remains unavailable. Examples are separate `DemoSieveRow` values, never scientific `AnalysisResult` records. A clear photograph is not evidence of mass accuracy.

## Interfaces and ownership

`app/guide` owns `GuideContent`, `GuideUiState`, `GuideViewModel`, and presentation. The ViewModel exposes immutable state through StateFlow and stores primitive guide choices in SavedStateHandle. `core:data/GuidePreferencesRepository` implements `GuidePreferences` using the separate `user_guide` DataStore file.

The full-screen Dialog keeps the originating Compose screen composed. Its Back handling is independent of the real measurement cancellation/Home handler. Settings drafts belong to the application ViewModel and saved-state handle. The demo guide has no CameraX, pipeline, scientific repository, settings-save, real-export, or document-picker references. User text lives in `guide_strings.xml`; no new runtime dependency, permission, database schema, or scientific calculation is introduced.

## Failure states

- Preference read/write failure shows a short explanation; Help and manual touring remain usable.
- A covered demo marker produces recapture guidance; Next still works.
- Example comparison requires both cards; unselected cards never trigger real report loading.
- Skipping/closing never saves a real report or cancels a real measurement.
- Example export/save perform no real I/O.

## Persistence impact

Only invitation handling persists in `user_guide.preferences_pb`: the original demo flag plus independent Settings/Capture guide flags added by T17. A failed preference read does not block Home. Guide progress and temporary choices survive activity recreation through SavedStateHandle. Starting another tour resets demo choices. Demo save never appears in real History. Scientific Room records, source images, settings snapshots, and export formats are unchanged.

## Validation

- HELP-1: Home/Settings Help and manual replay work offline. First-use Start/Skip hides the invitation and persists across a fresh guide instance; preference failure leaves Help usable.
- HELP-2: All nine topics and seven chapters render. Chapter selection, Android Back, Back/Next/Skip/Finish and every optional interaction work; Next never requires an exercise. Each page shows its demo label and step number.
- HELP-3: Demo capture/save/reopen/compare/export do not alter real settings, history, photos, sample IDs, or unsaved results and do not invoke permissions, camera, analysis, file pickers, or real exports. Activity recreation restores guide choices; closing preserves the original screen and settings draft.
- HELP-4: Scrollable small-screen/200% text layouts retain 48 dp controls, text alternatives and accessible selection states. Existing capture gating, result save/reopen/comparison/exports, domain tests, debug build, lint, and the 44-ID documentation check pass. Manual TalkBack reading order remains a separate review.

The automated guide suite covers persistence, all interactions, Android Back/recreation, draft preservation, file/settings/state isolation, failures, saved-state restoration, and 320 dp/200% text controls. [Memory](../MEMORY.md) and [Validation](../VALIDATION.md) record executed evidence and remaining manual checks.

## Current and future status

Implemented for the offline research APK; device verification is recorded separately. Content covers implemented capture, geometric analysis, History/comparison, settings, and CSV/PDF/JSON/ZIP exports. Future validated capture/model changes require the corresponding scientific gates to pass. Fine aggregate, laboratory-equivalent claims, and neural models remain outside this feature. Ownership: [FR-11](../PRD.md#requirements), [T15](../../TASKS.md#t15).

T16 applies the shared light/dark Material 3 palette and themed system bars to the guide. Its full-screen modal still preserves underlying work, and its example chart follows the selected palette while remaining separate from scientific reports. All eight guide checks pass on Pixel/API 29; full TalkBack review remains open. See [UI verification](../ui-verification.md).

T17 adds separate real-screen Settings/Capture guides. `ScreenTourViewModel` owns teaching state and stable target/step IDs; `ScreenTourUi` measures/highlights actual controls and docks a scrollable opaque panel. Next is optional reading; normal handlers own deliberate edits, Save, export, permission, focus and capture. Unrelated controls/navigation are blocked. Setup can finish without a photo, or its normal enabled Continue carries the guide into Camera. External pickers/prompts pause and resume the same step. See [user instructions](../user-guide.md#settings-guide) and the separate [contextual-tour matrix](../screen-tour-verification.md); HELP-1–HELP-4 retain their demo-tour meaning.

## Quick-photo integration — T30

Help explains both methods. The seven-step isolated demo retains its controlled-tray example; real Settings/Capture spotlight copy follows the selected protocol. Quick browsing never confirms printing or flat preparation, imports, exports, saves or captures. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
