# FM calculation

Requirement: FR-06 in [PRD](../PRD.md). Work: [T06](../../TASKS.md#t06). Related: [Gradation](gradation.md), [Rules](../RULES.md), [Results](results.md).

## Purpose and user flow

Calculate FM deterministically from an accepted mass distribution. After selecting a sieve configuration and running analysis, the user sees an FM estimate only when that configuration includes an explicit FM summation series. Otherwise results show PSD and a reason FM is unavailable.

## Inputs and outputs

- Inputs: complete non-negative represented mass by retained interval, ordered sieve definitions, and `includedInFm` flags.
- Outputs: percent retained, cumulative retained percentage, percent passing, and `FinenessModulusResult` with optional FM/reason.
- FM = sum of cumulative retained percentages at included sieves / 100. Round for display/export presentation only; retain underlying precision.

## Interfaces and ownership

`FinenessModulusCalculator.calculate(distribution: MassDistribution)` lives in pure Kotlin and knows nothing about CameraX, Android Context, images or OpenCV. `GradationCalculator.rows` supplies cumulative percentages from the same validated bin/pan contract.

The default fine configuration includes 4.75, 2.36, 1.18, 0.600, 0.300, and 0.150 mm and excludes 0.075 mm from the FM sum. This default does not establish coarse/fine image coverage or a standards claim. Configured coarse or custom series must be identified in results.

Pan contributes to total represented mass but never to the FM summation. Top-sieve overflow is retained in the top bin. Any unknown fraction or non-complete coverage withholds FM. Domain tests cover this explicit convention.

## Failure states

Handle empty/zero total mass, negative/non-finite inputs, invalid/duplicate/unordered sieves, unsupported mass keys, incomplete coverage, and no selected FM series. Missing FM is distinct from a legitimate numerical zero. Block an invalid distribution rather than returning an apparently exact result.

## Persistence impact

Store calculation version, full sieve configuration and FM flags, original fractions/masses with units, cumulative values, FM or its absence reason, and method provenance. Reopening a saved result must not recalculate it with changed defaults without a separate explicit reanalysis record.

## Validation

- FM-1: For retained masses 1, 2, 7 on three included descending sieves, retained percentages are 10, 20, 70; cumulative values 10, 30, 100; FM is 1.4.
- FM-2: No included sieves returns unavailable FM and a reason while retaining valid PSD; zero mass never becomes FM 0.
- FM-3: Invalid values, duplicates, unknown bins, pan/overflow, and custom FM flags are tested independently of CV.
- FM-4: Display rounding does not change stored FM or cumulative calculations; CSV values match the saved record.

## Current and future status

The pure Kotlin calculator validates finite distributions, sieve/pan identity, monotonic cumulative retained percentages, FM flags and complete coverage. Domain tests pass. Default coarse flags and visible-only coverage intentionally return an unavailable FM reason; valid arithmetic does not validate image-derived mass.

## Quick-photo integration — T30

Quick photo does not supply missing sieve fractions. Its initial coarse configuration disables FM, and coverage remains VISIBLE_COARSE_ONLY with unknown pan. The pure FM engine and fine calculation fixtures are unchanged. See [Quick photo](quick-photo.md).

## Planned research milestones

T33 will gate laboratory calculations on an approved profile, worksheet parity and mass balance. Existing complete-distribution unit tests do not authorize a lab result. [T32–T36 plan](../research/plan.md).

## Research pilot build

No pilot FM value is produced. A signed mass difference is displayed without an acceptance verdict. [Pilot instructions](../research/pilot-build.md).
