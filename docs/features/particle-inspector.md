# Interactive particle inspector

Work: [T22](../../TASKS.md#t22). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Results → Particles. Switch Original/Overlay, zoom/pan, tap an outline or choose from the particle list.

## Inputs and outputs

Saved images, ROI contours, calibrated dimensions, exclusions and assumption snapshot.

## Interfaces and ownership

ParticleSelection is pure; bounded bitmap decoding/presentation stays separate from measurement.

## Failure states

Missing files are explained; excluded contours have no invented physical mass or geometry.

## Persistence impact

Inspection does not modify particles or saved results.

## Validation

- PART-1: Select the correct ROI contour under zoom/pan.
- PART-2: Original and rectified coordinates never mix.
- PART-3: Display recorded dimensions and geometric kg mass; regression does not fabricate per-particle mass.
- PART-4: Accessible list and bounded image decoding remain usable with missing images.

## Current and future status

Bounded 2048-pixel decode, EXIF-aware Original mode, rectified overlay selection, 1–6× zoom/pan, calibrated details, exclusion reasons and an accessible list are implemented. Geometry/UI checks execute. Full TalkBack and pinch-selection performance on dense real specimens remain open. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

T29 adds keyed lazy rows, preserved result-tab inspection state and a bounded 16 MiB display cache. Loading differs from unavailable images. Visible bitmaps are not recycled on tab disposal. Display decoding remains bounded at 2048 pixels and never feeds measurement.

Memory-pressure verification loads twelve large test-owned display photographs, checks the cache bound, trims cache references and confirms the visible bitmap remains valid. A 1,000-particle report retains selection across result tabs and a trim event on Pixel/API 29. Dense real-stone selection and human TalkBack speech review remain broader release checks.

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31), shared deliberate actions and readable status/evidence rows. Keep particle coordinates, measurements, reference evidence, scientific assumptions and existing acceptance IDs unchanged. [UI evidence](../ui-verification.md#yellow-refresh--t31) separates presentation verification from physical validation.
