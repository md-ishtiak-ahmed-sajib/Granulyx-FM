# Settings

Requirement: FR-10 in [PRD](../PRD.md). Work: [T10](../../TASKS.md#t10). Related: [Calibration](calibration.md), [Gradation](gradation.md), [Design](../DESIGN.md).

## Purpose and user flow

Let the user choose a supported sieve/calibration/model profile, inspect geometric assumptions and software versions, and enable developer diagnostics deliberately. The user opens settings, edits supported values, validates/saves, and starts a new analysis with a snapshot of those settings.

## Inputs and outputs

Inputs: sieve apertures and FM flags, material support, calibration marker/tray profile, density/thickness assumptions, model compatibility metadata, and debug preference. Outputs: validated settings for future analyses, validation errors, and version/provenance display.

Settings must not offer a bypass for invalid calibration/quality or an option that labels unvalidated fine aggregate as supported. Physical marker/tray dimensions must match the actual fixture, not an assumed print scale.

## Interfaces and ownership

`SettingsRepository` stores versioned calibration/mass/sieve profiles in Room and the developer debug flag in DataStore. `GranulyxViewModel.saveSettings` validates immutable model constructors and publishes saved state. Composables never access the database. The MVP edits background, physical print confirmation, density and thickness coefficient; its sieve series is fixed and fine/model deployment remains unavailable.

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

Settings is reachable from Home and persists background variant, measured print-scale confirmation, density, thickness coefficient, coarse profile and opt-in debug masks through Room/DataStore. Fine aggregate and regression selection stay visibly blocked until evidence/artifacts exist. Restart and invalid-edit tests remain pending.
