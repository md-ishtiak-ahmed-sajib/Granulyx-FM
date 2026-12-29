# Granulyx FM task register

Reviewed 2026-10-09. Implementation, executed software checks and physical/laboratory validation are separate states. No image-derived mass model is laboratory-validated. Read [Memory](docs/MEMORY.md) for evidence and [PRD requirements](docs/PRD.md#requirements) for ownership.

## Status and dependencies

| Task | Depends on | Implemented | Software-tested | Remaining gate |
| --- | --- | --- | --- | --- |
| T00 documentation | Every increment | Complete set/user guide | Links/88-check index | Keep actual status synchronized |
| T12 baseline | T00 | Wrapper/toolchain/APK | Studio sync/app configuration, build/domain/lint | Broader release matrix |
| T05/T06 measurement | T12 | Units/intervals/pan/FM | 26 domain tests including research/cleanup policies | Physical mass/sieve accuracy |
| T01 capture | T12 | CameraX capture/guidance | Pixel JPEG/rebind | Printed tray/lifecycle matrix |
| T02 calibration | T01/T05 | Four-marker homography | Synthetic transforms/rotation | Ruler/reference repeatability |
| T03/T04 CV | T02/T05 | Cancellable classical pipeline | 10 synthetic CV fixtures | Annotated real stones/lighting |
| T07 results | T03/T06 | Table/chart/overlay/evidence | Pixel workflow | Accessibility/performance |
| T08 storage/history | T07 | Room v3/files/research relationships | 13 storage tests + workflow | Process death/disk exhaustion |
| T09 export | T08 | CSV/JSON/ZIP/PDF/tray | Locale/workflow/PDF render | Failure/long-layout matrix |
| T10 settings | T01/T05/T08 | Room/DataStore snapshots | Navigation/workflow save | Restart/invalid edits/failures |
| T11 regression | T02/T04/T09 + real data | Trainer/pure predictor | 8 Python tests + parity | Data/review/deployment |
| T13 fine aggregate | Coarse evaluation | Deferred | None | Macro/tiling + separate data |
| T14 neural ML | Measured CV weakness | Deferred | None | Labels/evidence/mobile profiling |
| T15 help/tour | T07/T08/T09/T10 | Nine topics/seven demos/modal | 8 guide checks on Pixel/API 29 + workflow, APK/lint/docs | Manual TalkBack and release matrix |
| T16 premium UI | T15/T07/T08/T10 | Preview/design system/navigation/themes/screens | Pixel/API 29 UI/workflow; screenshots; debug frame profile | Full TalkBack/landscape/release profiling in T12 |
| T17 screen guides | T15/T16/T01/T10 | Settings 10/setup 4/camera 5; real targets/state/offers | Pixel/API 29 guide/state/layout/rotation, native denied permission, build/lint/docs | Full TalkBack, extended interruptions, printed tray and T12 matrix |
| T18 | T20/T26/T07 | Manual/CSV lab revisions and scoped errors | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T19 | T20/T26/T08 | Durable journal and explicit recovery | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T20 | T08 | Samples/UUIDs/locked capture labels | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T21 | T25/T01 | Marker overlay/focus/light/exposure | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T22 | T07 | Zoom/pan/original/selection/list | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T23 | T20/T07 | Compatible distinct-photo statistics | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T24 | T18–T23/T25–T27 | Saved/legacy/reference ZIP + merge | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T25 | T10/T02 | Ruler wizard/optional planar reference | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T26 | T20/T08 | Projects/notes/snapshots/filtering | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T27 | T19/T20/T07 | Hash-checked reanalysis/lineage | See [research matrix](docs/research-features-verification.md) | Manual/stress checks; no laboratory claim |
| T28 | T19/T24/T16/T17 | Selectable cleaner, private guards, folder retention and outcome journal | Pixel/API 29 provider/UI regressions, actual process/reboot/ENOSPC and connected TalkBack controls; [evidence](docs/VALIDATION.md#remaining-plan-verification--2026-10-09) | Broader human speech/provider release audit in T12; scientific status unchanged |
| T29 | T16/T17/T22 | Spaced capture controls, instant tabs, stable guides, large-font navigation, bounded display images | Pixel/API 29 regressions, trim/landscape/TalkBack controls and matched compiled 128-switch median improvement; [evidence](docs/ui-verification.md#completed-follow-up--2026-10-09) | Short-JIT/cold-start/release performance and human speech audit in T12 |

## Implementation tasks

- [x] <a id="t00"></a> **T00 — Documentation:** Six governing documents, twenty-two feature specifications, the user guide, specialized scientific documents and README/task links. Run `python scripts/check_docs.py` after changes.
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
- [ ] <a id="t12"></a> **T12 — Complete release verification:** Build/domain/Python/CV/Room/workflow/native camera checks execute on Pixel 8 Pro. Minimum API 29 fixture/UI coverage now passes. Remaining: broader permission/background/rotation, process death/storage exhaustion, full accessibility, capture/CV memory/latency and a 16 KB runtime. ELF/ZIP alignment is checked separately; the Pixel uses 4 KB pages. Use `scripts/test-device.ps1` with an unlocked device.

- [x] <a id="t15"></a> **T15 — Help and interactive tour:** Home/Settings entries, optional invitation, nine short-English topics, seven interactive chapters, independent demo values, SavedStateHandle restoration and separate DataStore flag. Implemented and software-tested on the Pixel: eight guide checks plus the existing workflow, including preserved drafts/unsaved reports and 320 dp/200% text controls. APK/build/lint and the 44-ID documentation check pass. Manual TalkBack review remains in T12. Evidence: [Memory](docs/MEMORY.md#help-increment--2026-10-08). Acceptance: [HELP-1–HELP-4](docs/features/help-and-tour.md#validation).

- [x] <a id="t16"></a> **T16 — Premium UI/UX and navigation:** Offline clickable light/dark preview, Material 3 design system, four tabs/wide rail, focused camera/analysis, separate appearance preferences, dashboard/setup/four report tabs/history/comparison/settings/guide redesign. Saved detail is separate from active measurement; Save/Discard/Cancel protects replacement. Pixel/API 29 UI/workflow checks, APK/build/lint, screenshots, debug frame profiling and documentation checks execute; full TalkBack/extended landscape/release-performance work remains in T12. See [UI matrix](docs/ui-verification.md) and [Memory](docs/MEMORY.md). Physical/laboratory gates remain unchanged.

- [x] <a id="t17"></a> **T17 — Screen-specific interactive guides:** Separate real-screen Settings/Capture guidance, optional actions/invitations, stable steps/targets, measured shield and docked coach, preserved drafts, normal handlers/gates and single preview. No automatic Save/export/confirmation/permission/photo. Thirteen guide/state checks pass on Pixel/API 29, including real focus, rotation, keyboard/recreation, large text and a cancelled tray picker; the separate API 29 native permission-denial check passes. Invalid Save retains the form; ViewModel/saved-state ownership fixes rotation resetting Settings edits. Existing workflow/navigation/help/premium/CV/storage/domain checks remain passing. Build/lint/docs and APK evidence are in [Memory](docs/MEMORY.md#screen-guides-increment--2026-10-08); the existing 44 feature IDs and eleven [contextual checks](docs/screen-tour-verification.md) remain separate from manual TalkBack, extended interruption and physical gates.

## External and deferred work

- [ ] **Printed-tray gate:** Print at 100%, measure the scale/all marker edges, photograph independent reference dimensions and repeat captures. The ruler wizard records deliberate measurements; its provisional ±1% gate is not physical accuracy evidence.
- [ ] <a id="t13"></a> **T13 — Fine aggregate:** Macro/tiled capture, resolution/overlap protocols and a separate physical-sample dataset after coarse evaluation.
- [ ] <a id="t14"></a> **T14 — ML/LiteRT:** Neural work follows measured classical weaknesses, representative labels, leakage-free evaluation and mobile performance evidence.

## Features 1–10 increment

See [roadmap](docs/FEATURE_ROADMAP.md). Status: all ten software paths are implemented. Automated evidence and open device/storage/physical gates are recorded in the [research matrix](docs/research-features-verification.md). No laboratory validation is complete.

- [x] <a id="t18"></a> **T18 — Laboratory comparison:** Depends on T20/T26/T07. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [LAB-1–LAB-4](docs/features/laboratory-comparison.md#validation).
- [x] <a id="t19"></a> **T19 — Durable draft recovery:** Depends on T20/T26/T08. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [DRAFT-1–DRAFT-4](docs/features/draft-recovery.md#validation).
- [x] <a id="t20"></a> **T20 — Physical sample manager:** Depends on T08. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [SAMPLE-1–SAMPLE-4](docs/features/sample-manager.md#validation).
- [x] <a id="t21"></a> **T21 — Visual capture checklist:** Depends on T25/T01. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [LIVE-1–LIVE-4](docs/features/capture-checklist.md#validation).
- [x] <a id="t22"></a> **T22 — Interactive particle inspector:** Depends on T07. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [PART-1–PART-4](docs/features/particle-inspector.md#validation).
- [x] <a id="t23"></a> **T23 — Repeatability report:** Depends on T20/T07. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [REPEAT-1–REPEAT-4](docs/features/repeatability.md#validation).
- [x] <a id="t24"></a> **T24 — Offline library backup and restore:** Depends on T18–T23/T25–T27. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [BACKUP-1–BACKUP-4](docs/features/backup-restore.md#validation).
- [x] <a id="t25"></a> **T25 — Recorded tray verification:** Depends on T10/T02. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [TRAY-1–TRAY-4](docs/features/tray-verification.md#validation).
- [x] <a id="t26"></a> **T26 — Projects and specimen notes:** Depends on T20/T08. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [PROJ-1–PROJ-4](docs/features/projects-notes.md#validation).
- [x] <a id="t27"></a> **T27 — Reanalysis and immutable version history:** Depends on T19/T20/T07. Implementation: implemented. Software-tested: automated checks executed; remaining manual/stress gates in the [matrix](docs/research-features-verification.md). Laboratory-validated: no. Acceptance: [REAN-1–REAN-4](docs/features/reanalysis.md#validation).

## Storage cleaner increment

- [x] <a id="t28"></a> **T28 — Selectable storage cleaner:** Depends on T19/T24/T16/T17. Implemented and software-tested on Pixel/API 29, including guarded journal paths, provider metadata/access/delete failures, actual test-package force-stop, owned-AVD reboot and real bounded-filesystem exhaustion before/after removal. Confirmation/recreation/large-text/native-folder/Stop regressions and connected TalkBack controls pass. Only test-owned files are removed; remaining files/newest copies and saved research records stay. [Executed evidence](docs/VALIDATION.md#remaining-plan-verification--2026-10-09). Human speech/complete reading-order and arbitrary third-party-provider review remain broader T12 audits. Laboratory status: unchanged. Acceptance: [CLEAN-1–CLEAN-4](docs/features/storage-cleaner.md#validation).

## UI stability increment

- [x] <a id="t29"></a> **T29 — UI layout and navigation stability:** Depends on T16/T17/T22. Implemented and software-tested: separate sample-control bounds, immediate labeled tabs, immutable commands, preserved draft/detail ownership, nested Settings, stable guide placement, shell-owned insets, compact actions, large-font navigation and bounded/lazy images. Final Pixel/API 29 app suites, real landscape, native 320 dp/200%, memory pressure and connected TalkBack controls pass. Matched longer ART-speed debug profiles (three per APK, 128 switches/500 transient rows) improve median missed frames 1.880% → 1.708%; maximum measured main work is 9.262 ms. Short default-JIT profiles do not establish improvement and remain retained; cold-start/release/capture profiling and human speech audit remain T12 work. Scientific/schema status: unchanged. [Exact conditions/evidence](docs/ui-verification.md#completed-follow-up--2026-10-09).


## T30

**T30 — Quick-photo coarse analysis:** Implemented and software-tested; physical reference and laboratory validation remain open. Dependencies: T02/T03/T05/T07/T17/T19/T20/T24/T25/T27/T28/T29. Acceptance: [QUICK-1–QUICK-4](docs/features/quick-photo.md#validation). Controlled tray stays the default, and both methods remain research estimates. [Executed evidence and limitations](docs/VALIDATION.md#quick-photo-validation).

| Increment | Implementation | Software verification | Physical/laboratory validation |
| --- | --- | --- | --- |
| Protocol/profile/region contracts and documentation | Complete | Pure contracts, legacy decoding and 92-ID documentation checker pass | No scientific accuracy claim |
| Two-card calibration and printable references | Complete | Known transforms/dimensions, independent checks, native resolution, area/memory gates and unmarked-photo rejection pass | Actual printing/ruler and real-stone checks required |
| Camera/JPEG import, area review and contextual guides | Complete | Four workflow tests per device; recreation, recovery, optional guides and preserved gates pass | Real separated-stone captures with measured cards required |
| Reports/backups/reanalysis/export/research ingestion | Complete | Report 4, Room 3, backups 1/2, provenance, lineage and Python checks pass | Paired specimen data and model validation required |
| Research APK delivery | Complete | Debug build, lint, signature, static native alignment and Pixel/API 29 regressions pass | Broader T12 manual/provider/release/16 KB runtime audits remain |

## T31

**T31 — Yellow design system and complete visual refresh:** Implemented and software-tested, with final verification on 2026-10-27. The exact user color `#F4F78B` defines light backgrounds and dark primary actions; black light actions, mint selection and lavender comparisons follow the supplied reference. Both capture methods, guide IDs, existing appearance preferences, scientific data and formats are preserved. Manual outdoor readability and human TalkBack speech/complete reading-order review remain open. [Design](docs/DESIGN.md#yellow-refresh--t31), [UI matrix](docs/ui-verification.md#yellow-refresh--t31), [preview](design/yellow-preview.html), [current evidence](docs/VALIDATION.md#yellow-refresh-verification--2026-10-27).

| Increment | Implementation | Verification |
| --- | --- | --- |
| Offline preview | Complete: both themes/protocols, guides, results, errors/recovery | Offline 320/600/1000 px checks pass; no remote requests |
| Theme/components/identity | Complete: primary actions, status/evidence rows, chart roles, vector/launch colors | 32-pair palette and instrumented glass/control checks pass; actual Pixel background matches #F4F78B |
| Screens/navigation/guides | Complete: shared styling, compact history and labeled result evidence | Pixel 63 passes/3 skips; API 29 61 passes/5 skips; native 320 dp/200% twelve-case rerun passes; connected TalkBack control test passes |
| APK and performance | Complete: debug APK, checksum, screenshots and evidence | Three paired 128-switch runs/500 transient reports: median missed frames 2.269% → 1.909%; max after main work 10.190 ms; signature/native alignment/build/lint/docs pass |

Delivery: `output/apk/granulyx-fm-yellow-refresh-debug.apk`, SHA-256 `0c137421fed73bc89e175dda74d2425c7657dd02e383e642bcc2354685a4bab0`. Installed Pixel/API 29 copies match. Opt-in probes and emulator-only hardware skips are not counted as passes. Scientific/laboratory gates remain unchanged.

## T32

**[Protocol and contribution evidence](docs/research/plan.md#t32)** depends on T31.

| Implementation | Software verification | Physical or review gate |
| --- | --- | --- |
| Initial source matrix, protocol draft, private journal | Document review started | Literature review, protocol freeze and supervisor review pending |

## T33

**[Apparatus and laboratory FM](docs/research/plan.md#t33)** depends on T32 + approved procedure for calculator.

| Implementation | Software verification | Physical or review gate |
| --- | --- | --- |
| Practice worksheet, manual and CSV entry, signed difference, revisions and [station checker](docs/research/field-sheet.md#independent-flat-reference-check). Lab FM locked | Arithmetic, pan gate and preview tested | Station checks and independent worksheet parity required |

## T34

**[Paired pilot and validation dashboard](docs/research/plan.md#t34)** depends on T32 frozen + T33 fit and procedure checks.

| Implementation | Software verification | Physical or review gate |
| --- | --- | --- |
| Single-batch attempts, dashboard, export, [restore and audited link correction](docs/research/recovery.md), offline pairing | Synthetic parity, isolated Pixel provider restore, duplicate and conflict checks. Real field trial pending | Pilot and reconciled dashboard required |

## T35

**[Particle shape and estimator comparison](docs/research/plan.md#t35)** depends on T34 audited data.

| Implementation | Software verification | Physical or review gate |
| --- | --- | --- |
| Constant-factor invariant and offline shape diagnostic | Synthetic test only. No fitted model | Exploratory only until independent validation |

## T36

**[Reproduction and portfolio review](docs/research/plan.md#t36)** depends on T32-T35 evidence or documented shortfall.

| Implementation | Software verification | Physical or review gate |
| --- | --- | --- |
| Worked example, private summary generator, video outline and private APK | Device suites and packaging verified | Reproduction, permissions and explicit publication approval required |

[Private pilot build, commands and limits](docs/research/pilot-build.md)
