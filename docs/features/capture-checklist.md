# Visual capture checklist

Work: [T21](../../TASKS.md#t21). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Camera draws actual marker outlines, independent preview evidence and optional supported exposure adjustment.

## Inputs and outputs

LiveGuidance observations/focus/exposure/time; buffer-to-preview transform.

## Interfaces and ownership

LiveQualityAnalyzer provides evidence; CameraX owns focus/exposure and one preview.

## Failure states

Missing/wrong markers, stale frames and unsupported exposure controls have explicit states.

## Persistence impact

Full-resolution calibration and coverage remain authoritative; no invented live overlap/resolution pass.

## Validation

- LIVE-1: Align marker outlines after rotation, cropping and preview sizing.
- LIVE-2: Show independent focus/light evidence and reset stale observations.
- LIVE-3: Supported exposure adjustment/reset uses CameraControl; unsupported controls are absent.
- LIVE-4: Retain permission recovery, focus, capture gates and native resource cleanup.

## Current and future status

Detected outlines use a shared laid-out CameraX viewport and cropped, unrotated analysis coordinates mapped into PreviewView. Independent provisional focus/exposure evidence, supported exposure adjustment/Reset and two-second staleness handling are implemented. Transform/CV/native-preview checks execute; printed-tray alignment across lenses/rotations and exposure range hardware review remain open. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

## Quick-photo integration — T30

Expected marker IDs/count come from the selected protocol: 0–3 for controlled, 10/11 for quick. Coordinates still use CameraX transformations, and stale observations become unknown. Full-resolution independent calibration and segmentation occur after capture and quick area confirmation. See [Quick photo](quick-photo.md).
