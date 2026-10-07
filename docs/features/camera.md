# Camera

Requirement: FR-01 in [PRD](../PRD.md). Work: [T01](../../TASKS.md#t01). Related: [Calibration](calibration.md), [Image analysis](image-analysis.md), [Design](../DESIGN.md).

## Purpose and user flow

Capture a full-resolution photograph of dry, separated coarse aggregate and the calibration marker on a contrasting matte tray. The user selects a supported material/configuration, follows placement guidance, grants camera permission, frames the ROI, responds to quality feedback, captures, and reviews any post-capture rejection.

## Inputs and outputs

- Inputs: camera permission/device, material and sieve configuration, tray/calibration profile, preview frames, and capture request.
- Outputs: orientation-aware source image in app-controlled storage; dimensions, camera/device metadata and timestamp; live quality state; accepted image handoff or a recoverable capture error.
- Live acceptance is advisory. Full-resolution quality and calibration must be checked again before reporting measurements.

## Interfaces and ownership

CameraX integration belongs to `app`; `GranulyxViewModel` coordinates capture requests and `StateFlow`. Preview and keep-only-latest ImageAnalysis provide advisory checks; max-quality ImageCapture saves the source JPEG. The CV pipeline normalizes EXIF orientation and applies `ImageQualityAnalyzer.assess` after rectification.

Permission and preview guidance are camera-local states; analysis states include Capturing, Checking, Processing, Rejected, Failed, Cancelled and Completed. Request IDs ignore stale callbacks. Every ImageProxy closes in `finally`; executors and use cases are released on lifecycle exit. Capture metadata stores the actual Camera2 ID and source hash.

## Failure states

Handle permission denied/permanently denied, unavailable camera, bind/capture failure, cancellation, insufficient storage, and image decoding/orientation errors. Quality failures direct the user to reposition the marker, refocus/stabilize, correct light, reduce overlap, or change a supported field of view. Fine aggregate must not enter an apparently supported analysis flow merely because it is selectable.

## Persistence impact

Save original pixels and acquisition metadata before analysis; retain the relationship between original and derived images. Publish a saved test only after accepted analysis and successful persistence. Cancelled/failed temporary captures need cleanup without deleting saved test images.

## Validation

- CAM-1: Permission denial/retry and leaving/reopening the camera do not crash or leak frames/executors.
- CAM-2: Capture produces a real readable image with correct orientation, dimensions, and metadata; navigation alone does not count as capture.
- CAM-3: Slow analysis does not queue unbounded preview frames; cancellation does not save an incomplete accepted test.
- CAM-4: Poor live framing and post-capture failures produce distinct recapture guidance; unsupported material analysis is gated.

## Current and future status

Pixel 8 Pro tests execute native CameraX JPEG capture twice, including a rebind after activity recreation. Fixture workflow tests cover cancellation and stale callbacks. Preview guidance and full-image calibration are implemented. Printed-tray capture, orientation variations, permission-denial/background recovery and wider device coverage remain open; macro/tiled fine aggregate is deferred.
