# Product and interaction design

This defines the research UX for [PRD](PRD.md). The implemented Material 3 workflow renders camera guidance, StateFlow progress, actual result tables/charts/overlays, history, comparison and settings. [Memory](MEMORY.md) records executed device checks and remaining accessibility verification.

## Material 3 visual language

| Role | Direction | Current evidence |
| --- | --- | --- |
| Primary | Black `#171813` actions on pale lemon `#F4F78B` backgrounds; lemon actions in dark mode | Current T31 Compose scheme |
| Accent | Mint selected containers and restrained lavender comparison accents | Explicit presentation roles and vector identity |
| Surface | White measurement surfaces with charcoal text; dark neutral equivalents | Opaque forms, tables, guides and camera guidance |
| Error/warning/success | Semantic Material roles with text and icons | Consistent status components pending |

Use shared semantic roles instead of isolated screen colors. Verify contrast for each foreground/background pair; the palette itself is not evidence of accessibility. Use the pinned palette and system fonts; dynamic color and custom font assets are outside this increment.

## Typography

- Use the platform sans-serif/Material 3 typography baseline; no custom font asset is currently bundled.
- Use headline styles for screen titles, body styles for instructions, and label styles for units/actions.
- Use a display style for the FM estimate, paired with method and research-only status. Display `—` plus a reason when unavailable, never `0.00` as a placeholder.
- Right-align numeric table cells and show units in headers. Display rounding must not alter stored calculations.

## Screen layout

- **Home/setup:** Home provides the primary New analysis action, tray readiness, resume and recent reports. Capture setup collects the sample ID and confirms the selected coarse configuration. Fine aggregate must be clearly unavailable for supported analysis until validated.
- **Capture:** show sample ROI and marker guide, readable quality checks, a capture action, and recovery guidance. Guides should not obscure particles. Accepted live framing still requires a full-resolution post-capture check.
- **Analysis:** show meaningful stage/progress state, cancellation, and a retry/recapture path; never show a fabricated percent complete.
- **Results:** prioritize the FM estimate or reason for absence, method, research-only status, calibration status, and confidence evidence. Provide table/chart and original/overlay views with matching particle coordinates.
- **History/comparison:** show date, sample/material, method/model version, and FM estimate if present. Explain incompatible sieve configurations instead of plotting apparently comparable curves.
- **Settings/export:** keep ordinary capture/result choices visible; place developer debug output separately. Export has a preview/format choice and an explicit save/share action.

## Capture and quality states

Represent each check as checking, accepted, failed, or unavailable using icon plus text. Capture guidance includes dry sample, matte contrast, separation, known-size marker, even light, and near-perpendicular camera.

Failures explain action: missing marker → include the full reference; blur → stabilize/refocus; glare → diffuse the light; poor resolution → change supported field of view. Do not offer “continue anyway” as an accepted scientific result.

## Help and tour

Home has How to use/Start tour and a non-blocking first-use card with Start tour/Skip. Settings has Help and tour. The full-screen guide leaves underlying work composed. Help uses nine expandable topic cards, short sentences and approximately 3–6 bullets per topic. Beginner copy says sample area; ROI appears only in the glossary. Limitations use the heading Limits of this app.

The tour shows Demo — example only and Step 1–7, a chapter chooser, Back, always-available Next, Skip tour, and final Finish. Controls wrap or scroll on narrow/large-text layouts; primary Back/Next controls stay below the scrolling chapter. Examples use the current Material 3 lemon/black/mint/lavender theme, schematic tray drawings, exact-value tables and text descriptions for chart/overlay meanings. Covered markers update polite guidance; examples state unknown pan/unavailable FM. Every page explains that demo actions stay inside the guide and real photos must pass measurement checks. Drawings cannot be exported as printable trays.

Text descriptions, selection semantics, expanded/collapsed states and 48 dp controls support accessibility. Automated 320 dp/200% text checks complement device screenshots; full TalkBack reading-order review remains a manual release check. See [Help and tour](features/help-and-tour.md) and [user instructions](user-guide.md).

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


## Premium system — T16

The historical T16 palette used blue/amber and is superseded by [T31](#yellow-refresh--t31). Platform fonts use 28 sp screen titles, 22 sp sections, 16 sp body and 14 sp labels. Use an 8 dp grid, 20 dp padding, 20–24 dp corners and 48 dp controls.

Static gradients/tints provide selective glass on introductory/navigation surfaces. Scientific forms/tables/camera guidance stay readable. Reduce transparency makes accents opaque. System theme is default; Light/Dark overrides persist separately. Main tabs switch immediately. Details fade out for 90 ms and then in for 130 ms; camera/processing are immediate. Deliberate panel expansion can opt into 180 ms animation. Data-driven resizing is immediate. Reduced motion removes these animations. CameraX previews are not duplicated/crossfaded. Scientific values are immediate.

Home leads with New analysis, tray readiness, resume and recent reports. Sample ID moves to Capture setup. Results use Summary/Gradation/Particles/Details and fixed Save/Export. Four labeled tabs or a rail at 600 dp provide navigation; camera/running analysis are focused flows. See [UI matrix](ui-verification.md), [T16](../TASKS.md#t16) and [preview](../design/premium-preview.html).

## Real-screen guides — T17

Settings and Capture have permanent guide buttons plus independent optional first-visit offers. Each step highlights the real control with a primary-color border and dims surrounding content. A solid, docked instruction panel reserves space rather than covering the target. It states **Real screen. Actions are optional.** with the phase/step number, short instructions and Back/Skip/Next or Finish.

In portrait the panel sits below the screen. On short wide layouts it sits beside the screen so the real camera preview retains usable height. Hide shell navigation while coaching in constrained space, and account for the keyboard before allocating space for 48 dp guide actions.

Explanations scroll when space or text scale requires it; primary navigation stays reachable. Only the highlighted target can be operated. Unrelated tabs and controls are disabled and excluded from accessibility; the target and panel remain available. Missing/disabled targets get an explanation and always-available Next. Use theme roles, 48 dp actions, polite step announcements and reduced-motion scrolling. Permission/file-picker and higher-priority dialogs pause presentation.

Settings teaches the order choose background → Save → export saved tray → print at 100% → ruler check → confirm → Save. The export step shows the saved variant and differing draft warning. Capture can finish before opening the camera or taking a photo. Focus stays on the single real preview and is labelled as a request. These guides are separate from the **Demo — example only** tour. See [contextual matrix](screen-tour-verification.md).

## Research-library screens

[Roadmap](FEATURE_ROADMAP.md). Keep Home/Capture/History/Settings. Home shows recovery; Capture offers new/repeated samples; History opens project/sample notes and reports. Settings opens a ruler wizard and offline backup. Saved Details links lab comparison, repeatability and versions. Particle inspection offers original/overlay and an accessible list. Show units, scope, unknowns and error explanations with text. Guided reading must never confirm the wizard, save/import/export or capture automatically.


The tray wizard resets its entry fields when the selected physical profile/background changes; readiness names the latest matching tray ID. Source/capture/run identifiers are visible in report Details, while beginner actions use New sample/Another photo. Laboratory panels distinguish full measured curves from normalized coarse errors and unknown pan. Restore previews list additions, duplicates and actual conflicts before enabling Merge. Recovery leaves History usable even when a private journal is unreadable.

## Storage cleaner flow

Settings → Storage opens a readable solid-surface list. Show protection guidance, known sizes, item count, folder actions, 30-day filter, expandable categories, individual/category checkboxes and selected totals. Keep 48 dp actions, lazy list rendering, theme/reduced-motion behavior and large-text scrolling. Review lists item names, category and irreversible draft/backup warnings. Cancel performs no deletion. Outcomes separate private bytes from document bytes and list failures/skips without claiming speed or exact free-space gains. Existing guides never invoke cleanup.

At font scales above 150%, compact navigation uses two rows with two labeled destinations each. Wide navigation reserves a font-scaled rail width, up to 176 dp, and scrolls vertically on short screens. Labels must remain whole words at 200% text; retaining all four destinations does not require squeezing their labels into the standard-width rail. Main selection changes immediately. Detail transitions and deliberate panel expansion retain their existing reduced-motion behavior.

The backup-age switch and its label form one accessible checkable target. Error messages use polite accessibility updates. Main tabs use normal rendering and immediate selection; avoid forced full-viewport textures on every replacement. Camera previews retain their native drawing path. Image-memory trimming must preserve what the user is viewing and their current selection.


## Quick-photo flow

Capture and Settings show labeled method chips; controlled tray is default. The quick flow uses an experimental badge, explicit preparation, camera/JPEG import, and one area-review screen with drag handles and accessible edge sliders. Keep all stones in the area and cards/rims outside. Region review has Resume/Discard recovery; guides never take actions automatically. Show protocol/reference-dimension evidence and unknown import acquisition metadata in results. [Specification](features/quick-photo.md).

At large text sizes, keep global messages bounded and scrollable with a separate reachable Dismiss action. A long success/error message must not consume the entire destination. Camera uses compact introductory chrome above 150% text so its preview retains space. Quick capture says Capture and review area; Details identifies two marker cards. Exported PDF paragraphs stay together when they fit on one page.

## Yellow refresh — T31

The user-selected reference on 2026-10-10 defines the current palette: pale lemon background `#F4F78B`, black primary action `#171813` with pale lemon text `#F7F9A1`, white measurement surfaces, charcoal body text, mint selected containers `#D5F1E5`, and restrained lavender `#EEDDFA`. In dark mode charcoal backgrounds remain, actions become lemon with charcoal text, and muted mint/lavender distinguish comparison data. Earlier T16 blue/amber values are historical.

The four Cs are consistency through shared roles/components, clarity through one prominent next action, content through short instructions and explicit scientific evidence, and color through brand emphasis separate from validation status. Yellow selection never means accepted calibration. Success, warning, error and unknown each use an icon plus the actual evidence text.

PrimaryAction owns prominent filled actions; Material primary remains a readable ink for ordinary links, focus and controls. StatusRow and EvidenceRow present evidence without moving calculation into Compose. Results/forms/guides use opaque surfaces. Home and navigation use static tints; Reduce transparency uses solid surfaces. Opaque Home gradient stops are contrast-audited along the entire interpolation. Comparison curves use mint/lavender inks with circles/solid and squares/dashes; saved diagnostic overlays keep their original pixels and legends.

Keep 28/22/16/14 sp platform typography, stronger screen-title weight, 8 dp spacing, 20 dp page padding and 48 dp targets. Compact report rows reduce card nesting; result Summary separates exclusions, method, calibration, coverage/model/confidence and FM availability. Main tabs remain immediate, details retain sequential fades, and reduced motion remains respected. Preserve one CameraX preview, guide IDs, draft ownership and native sample-area editing.

Recolor the existing vector stone/marker icon and platform launch backgrounds. Do not recolor printable calibration references, alter scientific exports, add a splash delay, enable dynamic wallpaper colors, or add runtime dependencies. [Offline preview](../design/yellow-preview.html), [verification matrix](ui-verification.md#yellow-refresh--t31).
