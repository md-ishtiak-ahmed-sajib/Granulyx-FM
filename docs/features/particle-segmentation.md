# Particle segmentation

Requirement: FR-04 in [PRD](../PRD.md). Work: [T04](../../TASKS.md#t04). Related: [Calibration](calibration.md), [Gradation](gradation.md), [Validation](../VALIDATION.md).

## Purpose and user flow

Separate visible coarse aggregate particles on the controlled tray and produce explainable geometry. The user spreads a thin, separated layer, captures it, and inspects an overlay showing accepted and rejected components. Excessive overlap requires recapture rather than invented boundaries.

## Inputs and outputs

- Inputs: rectified/cropped ROI, validated spatial calibration, background/segmentation settings and algorithm version.
- Outputs: mask/labels, contours and overlay geometry, rejection diagnostics, and physical `ParticleMeasurement` records for area, perimeter, axes, Feret measures, equivalent diameter, aspect ratio, circularity, and solidity.
- Explicitly distinguish pixel geometry from millimetre measurements; geometric approximations must be labeled as such.

## Interfaces and ownership

`ParticleSegmenter<T>.segment(image, calibration): SegmentationResult` returns pixel geometry, exclusions and foreground fraction. `PhysicalMeasurements.convert` creates physical measurements explicitly using pixels/mm. The interface permits future segmenters without changing gradation/FM.

Target classical process: illumination/background normalization, thresholding, morphology, connected components, distance transform/watershed for touching particles, contours/hulls, feature extraction, and invalid-component filtering. Each stage should expose deterministic fixture behavior and optional debug output.

## Failure states

Handle empty masks, clipped ROI-edge particles, unresolved touching/overlapping clusters, glare/shadow artifacts, invalid geometry, and very small components. Record exclusion reasons and their effect on representativeness. If exclusions prevent a defensible mass distribution, block it instead of renormalizing silently.

## Persistence impact

Persist physical measurements, ROI pixel contours, calibration transforms and exclusion reasons. Developer mode currently saves the accepted mask, is off by default, and does not promise every intermediate CV buffer. Normal overlays show accepted and excluded geometry.

## Validation

- SEG-1: Synthetic separated/touching components and annotated golden images verify segmentation and exclusion behavior.
- SEG-2: Known physical lengths/areas, rotation, and scale changes validate unit conversion and geometry.
- SEG-3: IoU/precision/recall are reported where annotated masks exist; counts alone are insufficient acceptance evidence.
- SEG-4: Clipped particles, unresolved overlap, shadows, and blank images produce diagnostics rather than confident complete distributions.

## Current and future status

OpenCV stages execute on the Pixel 8 Pro. Synthetic fixtures cover known circles, clipping, light-background touching particles, perspective/rotation, blur and blank ROIs. Annotated real-particle segmentation metrics and difficult overlap cases remain open; height and lens limitations stay visible.

## Quick-photo integration — T30

Quick segmentation receives a masked confirmed polygon on a plain matte background; whole reference cards remain outside. ROI-border and polygon-edge particles count as clipped exclusions. Size/mass stages remain separate, with the same excessive-exclusion rejection gate. Arbitrary plates, hidden/stacked stones and patterned backgrounds remain unsupported assumptions; see [Quick photo](quick-photo.md).
