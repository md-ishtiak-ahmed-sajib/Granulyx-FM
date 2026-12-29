# Settings

Requirement: FR-10 in [PRD](../PRD.md). Work: [T10](../../TASKS.md#t10). Related: [Calibration](calibration.md), [Gradation](gradation.md), [Design](../DESIGN.md).

## Purpose and user flow

Let the user choose a supported sieve/calibration/model profile, inspect geometric assumptions and software versions, and enable developer diagnostics deliberately. The user opens settings, edits supported values, validates/saves, and starts a new analysis with a snapshot of those settings.

## Inputs and outputs

Inputs: sieve apertures and FM flags, material support, calibration marker/tray profile, density/thickness assumptions, model compatibility metadata, and debug preference. Outputs: validated settings for future analyses, validation errors, and version/provenance display.

Settings must not offer a bypass for invalid calibration/quality or an option that labels unvalidated fine aggregate as supported. Physical marker/tray dimensions must match the actual fixture, not an assumed print scale.

## Interfaces and ownership

`SettingsRepository` stores versioned calibration/mass/sieve profiles in Room and the developer debug flag in DataStore. `GranulyxViewModel.saveSettings` validates immutable model constructors and publishes saved state. Composables never access the database. The MVP edits background, measured tray verification, density and thickness coefficient; its sieve series is fixed and fine/model deployment remains unavailable.

Validate positive finite dimensions/density/shape assumptions and unique descending apertures. Record configured FM flags explicitly. Changes affect new analyses; saved records retain snapshots. Unsupported models remain visible as unavailable with a reason.

## Failure states

Explain invalid dimensions, duplicate/unordered sieves, non-finite values, incompatible model/profile, failed setting save, and unavailable material support. Preserve the last valid settings when an edit fails; do not silently change the estimator or sieve series.

## Persistence impact

Save validated profiles/preferences locally and snapshot scientifically relevant values into each result. Debug output defaults off. Version changes to profile/setting schemas and migrate without changing historic result meaning.

## Validation

- SET-1: Valid edits persist across restart; invalid edits show field-specific errors and preserve the previous profile.
- SET-2: Changing profiles affects new tests only; history retains original settings and versions.
- SET-3: Unsupported fine/model selection cannot enable accepted measurement; debug images are off by default.
- SET-4: Settings is reachable by accessible navigation and handles save failures/large text correctly.

## Current and future status

Settings is reachable from Home and persists background variant, measured print-scale confirmation, density, thickness coefficient, coarse profile and opt-in debug masks through Room/DataStore. Fine aggregate and regression selection stay visibly blocked until evidence/artifacts exist. Invalid values preserve the saved profile and form draft; broader restart/storage-failure checks remain in T12.

Help and tour opens the independent guide modal. Unsaved setting fields use `SettingsDraft` in `GranulyxViewModel` with primitive `SavedStateHandle` keys; guide closing, activity recreation and rotation preserve the draft without saving it. [Guide acceptance](help-and-tour.md#validation) verifies this boundary. The invitation flag uses a separate DataStore and is not a scientific profile.


### Appearance and draft state

Appearance uses a separate DataStore for System/Light/Dark and reduced motion/transparency. Atomic per-key edits prevent lost quick changes. Scientific settings require Save. Application ViewModel form state retains drafts across tabs/recreation and navigation-layout changes. See [UI verification](../ui-verification.md).

### Settings guide

The permanent Settings guide and optional first-visit Start/Skip offer teach ten actual controls. Background → Save → export → physical print measurement → confirmation is explicit. Export uses the saved background and displays a warning when the draft differs. Density requires a positive finite material value; thickness is above 0 and at most 1. The guide neither invents values nor automatically saves/checks/exports. Existing reports retain assumptions. Failed validation keeps drafts/previous saved settings; recreation restores step and draft. See [contextual matrix](../screen-tour-verification.md) and [T17](../../TASKS.md#t17).

Settings includes a Storage group linking the [selectable cleaner](storage-cleaner.md). Guided browsing never opens deletion confirmation or performs cleanup automatically. The four-tab shell and settings drafts stay composed.

T29 groups Settings and wizard/reference/cleaner children in one navigation graph. Switching tabs preserves its child and scientific draft; selected-tab taps do nothing. Explicit Settings commands return to the form.

The 2026-10-09 follow-up exercises the real Settings guide entry and Next/Back/Skip through connected TalkBack, preserves invalid scientific edits, and restores accessibility preferences. Compact 200% navigation uses two rows; short wide screens use a scrollable font-scaled rail. These changes do not save scientific edits automatically.

## Quick-photo integration — T30

Controlled and quick profiles retain independent background choices and matching physical verification records. Saving scientific edits is deliberate; export uses the saved selected profile. Quick verification needs the scale plus four axis readings for IDs 10/11. Applying an imported snapshot remains explicit and preserves any absent legacy quick profile. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
