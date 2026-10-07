# Product and interaction design

This defines the research UX for [PRD](PRD.md). The implemented light-theme workflow renders camera guidance, StateFlow progress, actual result tables/charts/overlays, history, comparison and settings. [Memory](MEMORY.md) records pending device/accessibility verification.

## Material 3 visual language

| Role | Direction | Current evidence |
| --- | --- | --- |
| Primary | Deep engineering blue, `#164B70`, for navigation and primary actions | Set in the Compose color scheme |
| Accent | Dark amber `#A76109` for secondary actions; lighter sand for launcher particles | Set in the Compose scheme and icon |
| Surface | Neutral `#F8F8F4` with readable separators and dark text | Explicit surface/background and dark system-bar icons |
| Error/warning/success | Semantic Material roles with text and icons | Consistent status components pending |

Use shared semantic roles instead of isolated screen colors. Verify contrast for each foreground/background pair; the palette itself is not evidence of accessibility. Do not introduce dynamic color or a custom font requirement in this documentation change.

## Typography

- Use the platform sans-serif/Material 3 typography baseline; no custom font asset is currently bundled.
- Use headline styles for screen titles, body styles for instructions, and label styles for units/actions.
- Use a display style for the FM estimate, paired with method and research-only status. Display `—` plus a reason when unavailable, never `0.00` as a placeholder.
- Right-align numeric table cells and show units in headers. Display rounding must not alter stored calculations.

## Screen layout

- **Start:** explain research purpose, select material/configuration, and provide one primary start action. Fine aggregate must be clearly unavailable for supported analysis until validated.
- **Capture:** show sample ROI and marker guide, readable quality checks, a capture action, and recovery guidance. Guides should not obscure particles. Accepted live framing still requires a full-resolution post-capture check.
- **Analysis:** show meaningful stage/progress state, cancellation, and a retry/recapture path; never show a fabricated percent complete.
- **Results:** prioritize the FM estimate or reason for absence, method, research-only status, calibration status, and confidence evidence. Provide table/chart and original/overlay views with matching particle coordinates.
- **History/comparison:** show date, sample/material, method/model version, and FM estimate if present. Explain incompatible sieve configurations instead of plotting apparently comparable curves.
- **Settings/export:** keep ordinary capture/result choices visible; place developer debug output separately. Export has a preview/format choice and an explicit save/share action.

## Capture and quality states

Represent each check as checking, accepted, failed, or unavailable using icon plus text. Capture guidance includes dry sample, matte contrast, separation, known-size marker, even light, and near-perpendicular camera.

Failures explain action: missing marker → include the full reference; blur → stabilize/refocus; glare → diffuse the light; poor resolution → change supported field of view. Do not offer “continue anyway” as an accepted scientific result.

## Table, chart, and overlay conventions

- Table columns: sieve aperture in mm, estimated mass with explicit unit (or unavailable), percent retained, cumulative retained percentage, and percent passing. Include pan/overflow accounting where applicable; do not invent grams from fractions alone.
- Gradation chart: sieve aperture in mm on a logarithmic horizontal axis, increasing left to right; percent passing on a fixed 0–100 vertical axis. A pan row has no positive aperture and is excluded from the log plot.
- Label image estimates, lab truth, and diagnostic distributions separately; use line styles/markers as well as colors. Show uncertainty only when backed by validation.
- Original/segmentation views share a coordinate transform and legend for accepted/rejected particles. Never label a bounding-box approximation as an exact particle measurement.

## Confidence and disclaimer

Use “Research estimate. Physical sieve analysis remains the ground truth.” with method and quality context. Confidence describes available evidence and limitations, not a probability unless calibrated as one. The implementation displays quality evidence and explicitly states that statistical uncertainty is uncalibrated.

## Accessibility and responsive behavior

- Target at least 48 dp interactive areas and supply content descriptions for non-text actions.
- Support screen readers, logical focus order, large text, and text explanations for every status/chart.
- Keep primary actions reachable on portrait phones; use scrolling rather than clipped instruction/result text. Wide layouts can place visualization beside results.
- Allow tables to scroll horizontally with visible headers and provide a readable text equivalent of chart data.
- Verify small/wide screens, large font scale, permission denial, errors, and long sample names. Do not rely on color alone for material, quality, or confidence.

Related: [Camera](features/camera.md), [Results](features/results.md), [History](features/history.md), [Settings](features/settings.md).
