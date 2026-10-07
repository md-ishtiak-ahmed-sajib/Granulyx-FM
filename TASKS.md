# Granulyx FM task register

Reviewed 2026-10-07. Implementation, executed software checks and physical/laboratory validation are separate states. No image-derived mass model is laboratory-validated. Read [Memory](docs/MEMORY.md) for evidence and [PRD requirements](docs/PRD.md#requirements) for ownership.

## Status and dependencies

| Task | Depends on | Implemented | Software-tested | Remaining gate |
| --- | --- | --- | --- | --- |
| T00 documentation | Every increment | Complete set | Links/40-check index | Keep actual status synchronized |
| T12 baseline | T00 | Wrapper/toolchain/APK | Build/domain/lint | Broader release matrix |
| T05/T06 measurement | T12 | Units/intervals/pan/FM | 15 domain tests | Physical mass/sieve accuracy |
| T01 capture | T12 | CameraX capture/guidance | Pixel JPEG/rebind | Printed tray/lifecycle matrix |
| T02 calibration | T01/T05 | Four-marker homography | Synthetic transforms/rotation | Ruler/reference repeatability |
| T03/T04 CV | T02/T05 | Cancellable classical pipeline | 7 Pixel CV fixtures | Annotated real stones/lighting |
| T07 results | T03/T06 | Table/chart/overlay/evidence | Pixel workflow | Accessibility/performance |
| T08 storage/history | T07 | Room v2/files/comparison | 3 storage tests + workflow | Process death/disk exhaustion |
| T09 export | T08 | CSV/JSON/ZIP/PDF/tray | Locale/workflow/PDF render | Failure/long-layout matrix |
| T10 settings | T01/T05/T08 | Room/DataStore snapshots | Navigation/workflow save | Restart/invalid edits/failures |
| T11 regression | T02/T04/T09 + real data | Trainer/pure predictor | 7 Python tests + parity | Data/review/deployment |
| T13 fine aggregate | Coarse evaluation | Deferred | None | Macro/tiling + separate data |
| T14 neural ML | Measured CV weakness | Deferred | None | Labels/evidence/mobile profiling |

## Implementation tasks

- [x] <a id="t00"></a> **T00 — Documentation:** Six governing documents, ten feature specifications, specialized scientific documents and README/task links. Run `python scripts/check_docs.py` after changes.
- [x] <a id="t01"></a> **T01 — Capture:** ImageCapture, private staging, EXIF/native metadata/source hash, Camera2 ID, preview guidance and stale-callback cancellation. Pixel captures and rebind pass; remaining [CAM-1–CAM-4](docs/features/camera.md#validation) includes permission denial, background/rotation, low storage and printed-tray captures.
- [x] <a id="t02"></a> **T02 — Calibration:** Bundled A4 variants, four-marker subpixel corners, board/ROI transforms, held-out checks and scale gates. Physical ruler/print/lens/height/repeatability evidence remains open. Acceptance: [CAL-1–CAL-4](docs/features/calibration.md#validation).
- [x] <a id="t03"></a> **T03 — Pipeline:** Off-UI ordered stages, typed rejection/actions, cancellation checkpoints, resource cleanup and explicit completion. Expand cancellation/memory/storage stress. Acceptance: [PIPE-1–PIPE-4](docs/features/image-analysis.md#validation).
- [x] <a id="t04"></a> **T04 — Segmentation:** CLAHE/threshold/morphology/components/distance/watershed/contours/Feret conversion and overlays. Synthetic tests pass; annotated masks, difficult overlap/glare/shadow and field thresholds remain. Acceptance: [SEG-1–SEG-4](docs/features/particle-segmentation.md#validation).
- [x] <a id="t05"></a> **T05 — Gradation:** Integer micrometre intervals, equality/overflow/pan/unknown coverage, represented-mass consistency and mm/mm²/kg. Laboratory agreement remains open. Acceptance: [GRAD-1–GRAD-4](docs/features/gradation.md#validation).
- [x] <a id="t06"></a> **T06 — FM:** Pure arithmetic, summation flags and complete-coverage eligibility. Default coarse FM stays unavailable. Acceptance: [FM-1–FM-4](docs/features/fm-calculation.md#validation).
- [x] <a id="t07"></a> **T07 — Results:** StateFlow progress/rejection, table/log chart/overlay, quality/assumptions/versions and disclaimer. Screen-reader/large-font/long-content review remains. Acceptance: [RES-1–RES-4](docs/features/results.md#validation).
- [x] <a id="t08"></a> **T08 — History:** Idempotent transaction/file publication, cancellation-safe cleanup, startup recovery, legacy migration, detail and compatible comparison. Expand interruption/disk-failure checks. Acceptance: [HIST-1–HIST-4](docs/features/history.md#validation).
- [x] <a id="t09"></a> **T09 — Export:** Locale-safe CSV, full JSON, photograph/report ZIP, paginated saved-value PDF and tray PDF export. Cancellation/write failures and long/custom layouts remain. Acceptance: [EXP-1–EXP-4](docs/features/export.md#validation).
- [x] <a id="t10"></a> **T10 — Profiles:** Background/print confirmation/mass assumptions/debug persistence and immutable result snapshots. Fine/model selection stays gated. Expand restart/invalid-edit/failure checks. Acceptance: [SET-1–SET-4](docs/features/settings.md#validation).
- [ ] <a id="t11"></a> **T11 — Deploy laboratory calibration:** Import actual paired photos/sieve masses, audit identities/units/exclusions, freeze partitions, evaluate baseline/regression and groups/repeats. Review a candidate, verify real-artifact parity and wire compatible Android selection/inference. No placeholder may be deployed. See [Dataset](docs/DATASET.md) and [Validation](docs/VALIDATION.md).
- [ ] <a id="t12"></a> **T12 — Complete release verification:** Build/domain/Python/CV/Room/workflow/native camera checks execute on Pixel 8 Pro. Remaining: minimum API 29/emulator coverage, permission/background/rotation, process death/storage exhaustion, accessibility, memory/latency and a 16 KB runtime. ELF/ZIP alignment is checked separately; the Pixel uses 4 KB pages. Use `scripts/test-device.ps1` with an unlocked device.

## External and deferred work

- [ ] **Printed-tray gate:** Print at 100%, measure the scale/all marker edges, photograph independent reference dimensions and repeat captures. The settings checkbox is attestation, not physical accuracy evidence.
- [ ] <a id="t13"></a> **T13 — Fine aggregate:** Macro/tiled capture, resolution/overlap protocols and a separate physical-sample dataset after coarse evaluation.
- [ ] <a id="t14"></a> **T14 — ML/LiteRT:** Neural work follows measured classical weaknesses, representative labels, leakage-free evaluation and mobile performance evidence.
