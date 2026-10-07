# Granulyx FM agent guidance

Granulyx FM is an offline Android research application. Treat every image-derived result as an estimate until paired laboratory validation supports a documented claim.

## Non-negotiable scientific rules

- Never equate particle count or projected area percentages with mass percentages.
- Never calculate millimetres without a valid marker calibration.
- Keep segmentation, size estimation, mass estimation, gradation, and FM as separate stages.
- Record algorithm, model, dataset, device, calibration, and quality metadata for every result.
- Do not describe results as ASTM-certified or laboratory-equivalent.

## Engineering rules

- Keep domain calculation code free of Android and OpenCV dependencies.
- Keep image processing out of Composables; use ViewModels/use cases and StateFlow.
- Prefer deterministic, testable functions and explicit failure states.
- Update `docs/DECISIONS.md` when changing scientific assumptions or data contracts.
