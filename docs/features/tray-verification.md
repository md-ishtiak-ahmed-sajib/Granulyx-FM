# Recorded tray verification

Work: [T25](../../TASKS.md#t25). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Settings → Tray wizard. Record physical print ID, scale and both edges of markers 0–3, then confirm. Optionally photograph a flat known-size object.

## Inputs and outputs

TrayVerification and ReferenceCheck; ruler readings, profile/background, timestamp, policy version and calibrated endpoints.

## Interfaces and ownership

TrayVerificationRepository and TrayReadiness; ReferenceMeasurement performs calibration/quality only.

## Failure states

Unconfirmed, missing/non-finite or outside ±1% readings block new capture; no automatic confirmation.

## Persistence impact

Immutable verification records and optional original reference photos; changing print profile/background requires matching evidence.

## Validation

- TRAY-1: Require ruler readings for the 100 mm scale and all eight marker edges.
- TRAY-2: Apply versioned provisional ±1% readiness without claiming laboratory accuracy.
- TRAY-3: Background/profile changes invalidate mismatched verification; old reports retain evidence.
- TRAY-4: Optional two-point reference checks record calibrated dimensions/error without publishing particle analysis.

## Current and future status

The ruler wizard requires physical tray ID, scale, all eight marker edge readings and deliberate confirmation, using provisional ±1% policy version 1. Optional reference capture performs calibration/quality only and saves original/two endpoints/error in a new immutable verification revision. Domain/CV/UI checks execute; no real printed tray or independent measured object has been validated here. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

## Quick-photo integration — T30

The wizard follows the selected protocol: controlled uses the scale plus eight marker-axis readings; quick uses the scale plus four readings for IDs 10/11 and a physical reference-set ID. Both retain the provisional ±1% gate and deliberate confirmation. The optional reference-object photo check remains controlled-tray only. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31), shared deliberate actions and readable status/evidence rows. Keep particle coordinates, measurements, reference evidence, scientific assumptions and existing acceptance IDs unchanged. [UI evidence](../ui-verification.md#yellow-refresh--t31) separates presentation verification from physical validation.
