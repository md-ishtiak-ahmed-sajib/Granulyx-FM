# Results

Requirement: FR-07 in [PRD](../PRD.md). Work: [T07](../../TASKS.md#t07). Related: [Design](../DESIGN.md), [Gradation](gradation.md), [History](history.md), [Export](export.md).

## Purpose and user flow

Present a small research report the user can inspect before saving or exporting. After successful analysis, show the FM estimate or absence reason, mass-based gradation, particle overlay, calibration status, method/version, confidence evidence, and research-only status. Allow original/segmentation views, save, export, and recapture/reanalysis.

## Inputs and outputs

Inputs: accepted `AnalysisResult`, source/derived image references and coordinate transforms, display units, and save state. Outputs are render state and explicit save/export/reanalysis events. Failed/rejected/cancelled analysis goes to a recovery state, not a populated success screen.

## Interfaces and ownership

`AnalysisResult` includes capture metadata, calibration, quality evidence, assumptions, model metadata, particles/exclusions, distribution, `SieveResult` rows and `FinenessModulusResult`. `GranulyxViewModel` exposes `AppState` via StateFlow. Composables format saved values and draw supplied ROI contours and chart points; they do not estimate measurements.

Target table columns and chart conventions are in [Design](../DESIGN.md#table-chart-and-overlay-conventions). Always label the mass method. Count/area diagnostics must be visually and semantically distinct from sieve-bin mass fractions. Do not show absolute mass when only fractions are supported.

## Failure states

Show explicit absence for FM, unavailable calibration/model evidence, no particles, missing images, failed save, or incompatible result schema. A model version alone cannot justify “high confidence.” Retry persistence without silently re-running analysis or duplicating saved records.

## Persistence impact

The saved report must contain the configuration, calibration/quality diagnostics, particle measurements, method/assumptions, image references, and model/dataset/algorithm versions needed to reopen it faithfully. A new analysis using changed settings is a separate versioned record.

## Validation

- RES-1: Known accepted records render the exact sieve values, units, optional FM, method, and disclaimer.
- RES-2: Missing FM/uncertainty/images and save errors are readable, recoverable, and never replaced by invented values.
- RES-3: Chart/table and overlay/original coordinates agree; counts and area diagnostics cannot be mistaken for mass.
- RES-4: Screen-reader access, large fonts, narrow/wide layouts, and long metadata remain usable.

## Current and future status

Compose workflow tests execute on the Pixel 8 Pro, including accepted and rejected results, save/reopen and comparison. Statistical confidence is not fabricated. Full screen-reader and large-text auditing remains open.


### Premium presentation

Summary/Gradation/Particles/Details render the same report. Save/Export remain reachable below scrolling content. Log ticks/units and comparison line patterns complement exact tables. Saved detail is separate from active measurement. See [UI matrix](../ui-verification.md) and [T16](../../TASKS.md#t16).

T29 preserves separate saveable state for each report tab. Compact layouts move the heading into scrollable content while keeping Save/Export reachable. Particle rows are lazy; Loading differs from missing/damaged images. Scientific values/provenance are unchanged.

Display-memory trimming evicts cache ownership without recycling an image still on screen. Pixel/API 29 regression fixtures cover 1,000 particles, selected-particle restoration, bounded decoding, missing images and large-text action reachability. Report data never enters the navigation bundle or the display cache.

## Quick-photo integration — T30

Schema-4 results show the capture protocol/profile, independent dimension discrepancy for quick references, confirmed area, source provenance and research limits. Imported acquisition device/time are unknown; processing provenance remains separate. Quick output has no FM or statistical confidence claim. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
