# Premium UI verification

Owners: [T16](../TASKS.md#t16), [T29](../TASKS.md#t29), and [T31](../TASKS.md#t31). Feature acceptance remains the current 92 checks in [feature specifications](PRD.md#feature-index). These checks verify presentation, not laboratory accuracy. Dated earlier counts and palettes are historical evidence.

| Check | Required evidence | Current state |
| --- | --- | --- |
| Navigation | Four tabs; Back; repeated taps; focused camera/analysis; wide rail | Pixel/API 29 tab/Back/repeated-tap and 640 dp rail tests pass; focused flows implemented; processing Back confirmation needs an extended lifecycle check |
| Draft safety | Independent history detail; explicit Save/Discard/Cancel; failed save preserves draft | Workflow verifies independent saved detail, failed Save, Cancel and explicit Discard; successful replacement save and restored result are checked separately |
| Restoration | Settings drafts, sample ID, search/result tab across navigation/recreation | Pixel/API 29 settings/sample/search tests pass; active result and selected result tab covered by the workflow; durable process-death recovery remains outside this increment |
| Appearance | System/light/dark persistence; separate preferences; reduced motion/transparency | Pixel/API 29 persistence/recreation and atomic-toggle tests pass; defaults are system/standard/selective glass; scientific settings remain separate |
| Readability | Log ticks/units/exact table/unknown fractions; comparison line patterns | Pixel result screenshots reviewed; log ticks avoid label collisions; exact values remain in the horizontally scrolling table; comparison uses distinct markers/lines |
| Learning | Nine topics/seven demos preserve underlying work | Eight guide checks pass on Pixel/API 29; workflow verifies unsaved-report isolation |
| Accessibility | 320 dp/200% text; 48 dp targets; status/chart semantics | Controlled 320 dp/200% layout and 640 dp rail checks pass; navigation labels/selection present in the device accessibility tree; full TalkBack reading order and extended landscape layouts remain open |
| Runtime | Pixel/API 29; camera cleanup; frame profiling; build/lint | 29 Pixel and 28 API 29 device checks pass; Pixel includes native JPEG/rebind; debug build/signature/native alignment pass; lint has 0 errors/17 warnings; warm Pixel tab profile recorded below |

## Defaults and recovery

Default: system theme, standard motion, selective glass. Static gradients/tints provide glass accents; window blur is not required. Scientific settings need Save; appearance persists separately. Unsaved results survive tabs and activity recreation. Durable recovery now belongs to [T19](../TASKS.md#t19); interrupted processing resumes through the explicit recovery action.

## Executed evidence — 2026-10-08

Fresh domain execution: 15 tests. Pixel 8 Pro (Android 17/API 37, ARM64): 7 CV, 3 storage and 19 app tests. Android 10/API 29 x86_64 emulator: 7 CV, 3 storage and 18 app tests; real-camera hardware capture is tested on the Pixel. Final chart/UI changes also pass the nine workflow/premium tests on each device. XML, screenshots and preview smoke output are retained in ignored `output/premium-ui/`.

The API 29 emulator initially exhausted its 16 MB Java heap on image fixtures. A phone-sized AVD configuration fixed the test environment; its running system reports a 512 MB heap. This failure did not establish a measurement defect. The AVD remains available as `Granulyx_API_29`.

A warm foreground Pixel debug run of the delivered APK switched main tabs 32 times with a 450 ms pause: 2,266 frames, 56 janky frames (2.47%), median 6 ms, 90th percentile 8 ms, 95th percentile 15 ms and 99th percentile 57 ms. `dumpsys gfxinfo` and run conditions are retained. Debug overhead, idle frames and ADB input make this a diagnostic observation; release performance and capture/CV memory profiling remain separate checks.

Contrast calculations for the specified palette exceed 4.5:1 for tested normal-text pairs (light blue/background 9.23:1, light amber/background 4.53:1, dark blue/background 9.34:1). Screenshots complement these calculations; they do not complete a full accessibility audit.

## Reproduction and delivery

Run `./scripts/build.ps1 :core:domain:test --rerun-tasks --offline`, `./scripts/test-device.ps1 -Serial YOUR_ADB_SERIAL -Offline`, and `python scripts/check_docs.py`. Devices must be unlocked. API 29 emulator runs exclude the physical-camera test. [Memory](MEMORY.md) records commands, hash and open gates. The [clickable preview](../design/premium-preview.html) contains demo values only.

APK: `output/apk/granulyx-fm-premium-ui-debug.apk`, debug-signed and installed on the Pixel without clearing app data. No Internet permission, Room migration or scientific calculation change was introduced.

## UI stability repair — T29

Implemented and software-tested on Pixel/API 29. The 2026-10-09 follow-up below supersedes the earlier failed candidate profiles. Earlier T16 counts/profiles above are historical evidence for that increment.

| Check | Required evidence | Status |
| --- | --- | --- |
| UI-01 | Sample label/buttons/repeated-photo explanation have separate bounds | Standard and 320 dp/200% dark assertions pass; bounds include off-screen rows rather than clipped accessibility rectangles |
| UI-02 | Rapid native taps, no duplicate destinations or outgoing screen content | Native Pixel input and intermediate 32 ms frozen-clock assertions pass; selected-tab and Back regression checks pass |
| UI-03 | Pending command survives observation; stale acknowledgement cannot clear it | Observation/stale-acknowledgement and deliberate-tab supersession tests pass |
| UI-04 | Settings child/drafts survive tabs/recreation; correct Back | Nested Settings child, scientific edit, search, active result and selected result tab regressions pass |
| UI-05 | Guide docking/keyboard/rotation preserve targets and one preview | Guide/docking/focus/same-preview/rotation assertions pass; camera fixture waits for observed tray evidence before confirming its synthetic print |
| UI-06 | Compact results/camera, 320 dp/200% text, both themes/wide rail | Controlled and actual landscape tests, native 320 dp/200% configuration and screenshots pass; font-scaled rail/two-row tabs keep words readable; connected TalkBack actions pass |
| UI-07 | Dense lazy particles; bounded image/cache/loading behavior | 1,000 particles, selection restoration, twelve large photographs, actual trim callbacks, EXIF/bounds/cache reuse/changed-file/missing-image checks pass; visible images are not recycled |
| UI-08 | Matched three-run Pixel profiles and 500 synthetic reports; main work below 100 ms | Pass under longer identically compiled debug conditions: median 1.880% → 1.708%, maximum main work 9.262 ms; short default-JIT runs remain variable, with no proven improvement |
| UI-09 | Existing suites, build/lint/docs/native packaging | 26 domain/eight Python, ten CV per device, 29 regular storage passes per device, 56 Pixel/54 API 29 regular app passes plus explicit probes; build/lint/signature/alignment/docs pass |

No feature IDs or scientific claims are added. Full manual TalkBack and release/capture profiling remain separate checks.

### Completed follow-up — 2026-10-09

Final APK SHA-256: `92d94ff73c640235fc0438058b1d582a3240d4b25506bac88623e8cea4c90ec4`. The final source uses normal rendering: the forced full-viewport layer candidate was removed, and immediate tabs no longer write outgoing snapshots. Scientific calculations, schemas, capture gates and the single preview remain unchanged.

The accepted matched benchmark deliberately lengthens each run to 128 native switches (100 ms pause), keeps 500 transient rows and two warm-up cycles, and applies ART `speed` compilation identically to both debug APKs. Order is B1/A1/A2/B2/B3/A3. Before: 2.084%, 1.880%, 1.561%; after: 1.708%, 1.879%, 1.619%. All three runs count; the third pair is worse. The median improvement is about 9.2% relative. No measured input/animation/layout/draw frame exceeds 100 ms; maximum after is 9.262 ms. This closes the specified median gate for that workload, not cold-start or release performance.

Short, default-JIT measurements remain retained and do not prove improvement: the final normal-rendering candidate had medians 1.109% → 1.151%; its earlier forced-layer candidate had 1.002% → 1.333%. The small absolute differences and differing compilation/workload conditions must not be collapsed into one claim. Original failed profiles below remain historical evidence.

Reproduce the accepted workload with `./scripts/profile-tabs-paired.ps1 -Serial YOUR_PIXEL_SERIAL -EvidenceName compiled-long-paired -Compilation speed -Cycles 32`. Use default options to reproduce the 32-switch/JIT workload. Logs, per-run compilation/thermal records and raw gfxinfo/FrameMetrics live in ignored `output/remaining-verification/`; [Validation](VALIDATION.md#remaining-plan-verification--2026-10-09) and [Memory](MEMORY.md) record counts, delivery and limitations.

Real TalkBack focus/actions operate tabs, the cleaner's named checkable filter and Settings guide Next/Back/Skip. The probe starts through the real guide entry, avoiding a test race between a ViewModel route mirror and native rendering. Original accessibility preferences are restored. Speech listening and a full reading-order audit remain human T12 work. Large-font/native landscape screenshots are visually checked; emulator size/density/font overrides are restored. Build/lint: zero errors, nine existing app warnings. Signature and static 16 KB ELF/ZIP checks pass; a 16 KB runtime remains untested.

### Repair evidence and limitations

Evidence lives in ignored `output/ui-repair/`. The matched benchmark uses LIGHT theme, standard motion/transparency, 500 transient report summaries, two warm-up cycles and three 32-switch runs with 100 ms pauses. It writes raw `gfxinfo` and FrameMetrics summaries. Synthetic rows never enter Room. Aggregate janky-frame rates include display scheduling; FrameMetrics separately bounds input/animation/layout/draw work. The intermediate comparison did not satisfy the required improved median. Final rendering optimizations must be measured before closing that gate. Earlier System-theme measurements changed theme and are diagnostic only.

Regression-harness corrections: compare unclipped layout coordinates when 200% text places rows below the viewport; wait for an attached decor display after rotation; use native window screenshots for evidence. Physical JPEG and FrameMetrics checks run on the Pixel; the emulator retains functional camera preview/focus/navigation checks. The final Pixel checks now pass across the full run and corrected camera-guide rerun; exact-ownership cleanup removed the interrupted synthetic fixture. No saved research records or measurement contracts are changed by the repair.

### Reconnected Pixel verification

All 55 Pixel app cases are accounted for: 53 passed/two intentional skips across the full run and corrected camera-guide test rerun. The test waits for its inserted verification record to reach ViewModel state before attempting confirmation; the real gate is unchanged. The same-preview/focus and actual rotation checks pass. The known interrupted synthetic journal/sample/verification are removed, without overwriting scientific preferences (print confirmation was already false). Final installed APK hash matches delivery and cold launch succeeds.

A fresh complete matched pair after reconnection retained three runs each. Before: 0.987%, 1.792%, 0.972%; after: 1.597%, 1.447%, 1.272%. Medians are 0.987% and 1.447%. Maximum measured main input/animation/layout/draw work is 10.08 ms, with zero frames above 100 ms. The improved missed-frame gate remains unmet; further optimization/reprofiling is required. Earlier profiles remain retained rather than discarded.

## Yellow refresh — T31

| Check | Required evidence | Status |
| --- | --- | --- |
| YUI-01 | Offline preview, both protocols/themes, failures/recovery, narrow/wide layouts | Pass: 320/600/1000 px; zero remote requests/errors |
| YUI-02 | Normal text 4.5:1; essential controls/charts 3:1; opaque glass interpolation | Pass: 32 palette pairs (minimum audited normal-text ratio 6.65:1), instrumented 21-stop glass interpolation per theme, and exact Pixel #F4F78B background pixel |
| YUI-03 | All screens/themes, 320 dp/200%, portrait/landscape/wide, 48 dp targets | Pass: both device suites and twelve native 320 dp/200% cases; screenshots reviewed; landscape/wide/reduced-motion/keyboard checks included |
| YUI-04 | Rapid tabs/Back/restoration; drafts and saved-detail isolation | Pass: full navigation/stability/workflow suites on Pixel and API 29 |
| YUI-05 | Both capture modes, guides, one preview, saving/exports/cleaner | Pass: app/CV/storage suites; connected Pixel TalkBack controls including the real Settings guide entry/Next/Back/Skip |
| YUI-06 | Three paired warm Pixel runs; no median regression or main work over 100 ms | Pass in matched ART-speed debug workload: 2.269% → 1.909%; no main work above 100 ms; maximum after 10.190 ms |
| YUI-07 | Build/lint/domain/Python/CV/data/docs/native checks and APK hash | Pass: 30 domain/9 Python; 17 CV and 31 storage passes per device; Pixel app 63 passes/3 skips, API 29 61 passes/5 skips; build/lint/signature/static native checks pass |
| YUI-08 | Outdoor readability and human TalkBack order/speech | Open manual checks. Connected accessibility actions and contrast calculations do not establish sunlight readability or complete speech/order quality |

Feature acceptance remains 92 IDs and eleven contextual-guide checks. [Design](DESIGN.md#yellow-refresh--t31), [preview](../design/yellow-preview.html), [reproduction and evidence](VALIDATION.md#yellow-refresh-verification--2026-10-27).

The earlier native large-text failure is retained: the appearance test tapped a control outside the visible scroll area. Explicit scrolling resolves it without changing the app gate. The initial connected TalkBack helper searched forward only after Settings restored a lower scroll position; a native backward/forward search now reaches the real guide. The failed and corrected runs remain separate. No automatic Save, export, confirmation, capture or cleaner deletion is introduced.
