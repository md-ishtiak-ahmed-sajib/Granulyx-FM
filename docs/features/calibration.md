# Calibration

Requirement: FR-02 in [PRD](../PRD.md). Work: [T02](../../TASKS.md#t02). Related: [Camera](camera.md), [Segmentation](particle-segmentation.md), [Rules](../RULES.md).

## Purpose and user flow

Establish physical scale and a rectified tray ROI before measuring particles. The user includes all four DICT_4X4_50 calibration markers on the controlled tray; the app checks their geometry and requests recapture when the reference is unsuitable.

## Inputs and outputs

- Inputs: oriented source image, marker dictionary/ID and measured dimensions, tray ROI/profile, and device/lens calibration information when available.
- Outputs: marker observations, homography/coordinate transforms, rectified ROI, pixels/mm, validation diagnostics, and validity state.
- The bundled A4 landscape tray has 30 mm markers, IDs 0–3 clockwise, at origins (10,10), (257,10), (257,170), (10,170) mm. Its ROI is 180 × 110 mm at (58.5,50) mm. Defaults are at least 8 processing pixels/mm, at most 4 px held-out error and perspective ratio 1.4. These provisional thresholds do not establish scientific accuracy.

## Interfaces and ownership

`CalibrationEngine<T>.calibrate(image, profile, nativeScale, region): CalibrationResult` accepts an explicit versioned physical profile and optional native-source sample region. `ArucoCalibrationEngine` implements it for OpenCV `Mat` and selects the protocol strategy. The immutable result records subpixel marker corners, plane/ROI homographies, processing/native pixels/mm, dimensions, protocol-specific diagnostics and limitations. Typed exceptions prevent an invalid result from reaching physical conversion.

The CV layer detects markers and rectifies pixels. The domain receives only calibrated physical features. Validate geometry using independent reference points/known lengths; fitting a homography to the same four corners is not an independent error check. Describe lens distortion and out-of-plane particle-height effects as limitations unless corrected and validated.

## Failure states

Reject missing/wrong/occluded markers, inconsistent profile dimensions, degenerate transforms, excessive angle/error, inadequate resolution, or an ROI outside the image. Never return valid physical scale from an invalid profile or mark perspective acceptable solely because a marker exists.

## Persistence impact

Store the actual profile/version, dimensions, marker identity, scale, transforms, and quality diagnostics with each analysis. New calibration settings must not retroactively change saved measurements. Preserve enough coordinates to reproduce overlays on the source and rectified images.

## Validation

- CAL-1: Known synthetic transforms and independent dimensions recover scale/ROI within documented fixture tolerances.
- CAL-2: Missing/wrong markers, implausible scale, excessive tilt, and degenerate geometry fail closed.
- CAL-3: Pixel lengths divide by pixels/mm and pixel areas by its square; no uncalibrated mm values reach estimators.
- CAL-4: Repeat captures of a physical reference on a real device establish reproducibility and a documented supported geometry.

## Current and future status

Implemented and executed on the Pixel 8 Pro with synthetic scale, homography and rotation fixtures. The profile stays invalid until the user verifies the printed 100 mm scale and marker size. Printed-tray and physical reference accuracy remain open; see [evidence](../MEMORY.md).

## Quick-photo integration — T30

`CalibrationEngine.calibrate(image, profile, nativeScale, region)` selects the unchanged controlled board or the quick two-reference strategy. Quick dimensions are checked independently in both directions; held-out board error is null rather than invented. The confirmed native-source region becomes a polygon in rectified coordinates; the entire 40 mm reference cards, including margins, must remain outside it. Versioned 2%/8 pixels/mm/1.4 gates are provisional. See [Quick photo](quick-photo.md).
