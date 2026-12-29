# Camera

T17 adds a permanent Capture guide on setup and camera, with an optional first-visit setup offer. Four setup steps explain sample identity, tray verification, placement and prerequisites. Five camera steps explain access, framing, real tap focus, actual live messages and capture. Finish takes no photo. Deliberate enabled Continue carries the guide into camera; enabled Capture closes it and invokes the normal workflow. A single real PreviewView remains bound. Missing permission/targets and disabled gates leave Next/Finish available without bypassing checks. See [user guide](../user-guide.md#capture-guide) and [contextual verification](../screen-tour-verification.md).

Requirement: FR-01 in [PRD](../PRD.md). Work: [T01](../../TASKS.md#t01). Related: [Calibration](calibration.md), [Image analysis](image-analysis.md), [Design](../DESIGN.md).

## Purpose and user flow

Capture a full-resolution photograph of dry, separated coarse aggregate and the calibration marker on a contrasting matte tray. The user selects a supported material/configuration, follows placement guidance, grants camera permission, frames the ROI, responds to quality feedback, captures, and reviews any post-capture rejection.

The Capture tab opens setup for the physical sample ID, selected tray and print verification. Continue opens a focused camera screen with primary navigation hidden. Camera Back returns to setup. A single rounded preview displays tap-to-focus feedback; guidance lists only actual live checks. See [premium UI verification](../ui-verification.md).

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

T29 follow-up tests verify sample-control bounds, rapid tab changes, actual landscape and 200% text, guide/keyboard placement and one preview across focus/recreation. Native API 29 permission denial is tested separately. The displayed checks and capture gates remain scientific workflow requirements; larger-font navigation does not enable an unavailable capture button.

T29 keeps one preview composed while guidance scrolls and Capture remains reachable on short screens. Project, sample buttons and repeated-photo explanation have separate vertical bounds; wrapping buttons retain 48 dp touch targets.

## Quick-photo integration — T30

Capture retains the controlled four-marker default and adds Quick photo — experimental. Quick camera guidance checks IDs 10/11, with the same single CameraX preview, focus/exposure controls and permission lifecycle. JPEG import uses OpenDocument and a bounded, durable copy. Acquisition source is explicit; imported device/time stay unknown. Both paths stop at area review before quick inference. Flat preparation and measured print evidence cannot be bypassed. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
