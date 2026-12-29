# Gradation and mass estimation

Requirement: FR-05 in [PRD](../PRD.md). Work: [T05](../../TASKS.md#t05) and [T11](../../TASKS.md#t11). Related: [FM calculation](fm-calculation.md), [Dataset](../DATASET.md), [Validation](../VALIDATION.md).

## Purpose and user flow

Convert physical particle measurements into a labeled research estimate of sieve-bin mass fractions and a gradation curve. The user selects a supported sieve/model configuration and can compare the geometric baseline with a reviewed regression calibration. Count and projected-area distributions remain diagnostic alternatives with explicit labels.

## Inputs and outputs

Inputs: calibrated measurements, sieve-size estimator, ordered sieve configuration, density/thickness assumptions, and optional compatible regression artifact. Outputs: mass or mass fractions per sieve interval, percent retained, cumulative retained percentage, percent passing, model/assumption metadata, and coverage limitations.

Actual mass units must be explicit. Regression fractions alone do not establish absolute grams; known sample mass or a supported mass estimate is needed to display absolute mass.

## Interfaces and ownership

Domain policies are `SieveSizeEstimator`, `FeretMinSieveSizeEstimator`, `MassEstimationModel` and `GeometricMassEstimator`. The mass formula is area (mm²) × minor axis (mm) × thickness factor × density (kg/m³) / 10^9, producing kg. Defaults 2650 and 0.65 are unvalidated assumptions.

`SieveBinning` assigns sizes at or above the top aperture to the top bin; subsequent intervals include their lower aperture and exclude the preceding aperture. Smaller sizes go to pan. Integer micrometre keys avoid floating-point map identity. Unknown pan remains null; represented masses supply the normalization denominator with visible-only scope explicitly recorded.

`RegressionPredictor` validates reviewed artifacts, ordered features, scaling, units/sieve scope, nonnegative coefficients, finite outputs and disjoint sample partitions. Shared Python/Kotlin synthetic fixtures prove numerical parity. Selection/deployment remains gated on a reviewed real-data artifact. Fraction-only predictions never invent absolute kg.

## Failure states

Reject invalid/non-finite/negative inputs, invalid scale, non-positive total mass, incompatible sieve/model profiles, untrained/empty artifacts, and incomplete coverage presented as a whole sample. Unsupported model selection must not silently change to count/area weighting. Explain when only diagnostic measurements can be reported.

## Persistence impact

Save sieve configuration including FM flags, pan/overflow policy, mass units, baseline assumptions, method/model/dataset versions, fractions, absolute-mass provenance if used, and diagnostics. Comparisons must retain original method/configuration context.

## Validation

- GRAD-1: Test sieve boundaries, pan/overflow, finite non-negative masses, mass conservation, total fractions, monotonic cumulative values, and passing plus retained = 100%.
- GRAD-2: Verify density/volume unit conversion and that count/area distributions cannot masquerade as mass.
- GRAD-3: Compare retained/cumulative curves and FM against physical sample-level held-out sieve data, including source/device groups where available.
- GRAD-4: Empty/untrained/incompatible artifacts fail clearly; reviewed Python/Android inference agrees on shared features and outputs.

## Current and future status

The coarse domain contract now uses integer-micrometre retaining intervals, explicit pan/unknown handling, calibrated mm/mm²/kg units, geometric mass, and diagnostic count/area/volume fractions. The Python workflow audits paired data, freezes physical-sample splits, fits nonnegative regularized outputs and writes held-out metrics/plots. A calibrated model still awaits the user’s paired data and review.

## Quick-photo integration — T30

Both capture protocols report the visible accepted coarse fraction using geometric mass. Quick pan remains unknown; normalization never substitutes zero for unobserved fines. Count/area remain diagnostics. Comparing different protocols is viewing only; numerical comparisons and repeatability require matching protocol/profile/settings. See [Quick photo](quick-photo.md).
