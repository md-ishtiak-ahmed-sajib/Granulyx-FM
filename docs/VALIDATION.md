# Validation protocol

Status: software verification executes on the Pixel 8 Pro; no paired laboratory validation dataset is present. The app remains research-only. The software evidence below is separate from the physical protocol.

## Software evidence — 2026-10-07

| Check | Result | Scope |
| --- | --- | --- |
| Debug build and lint | Pass; zero lint errors | Pinned toolchain, not numerical accuracy |
| Domain | 15 passed | Units, intervals, pan, mass/fractions, FM eligibility, export, regression parity |
| Pixel OpenCV | 7 passed | Synthetic known geometry, homography/rotation, touching circles, blur/blank and pipeline |
| Pixel storage | 3 passed | Round trip/idempotence, partial save/recovery, legacy migration |
| Pixel app | 5 passed | Actual native JPEG/rebind, navigation/gating, fixture save/reopen/compare/export, rejection/cancellation |
| Python research tooling | 7 passed | Audit/hashes, sample split/weighting, nonnegative fitting and unreviewed outputs |
| Native | ARM64 loaded; static ELF/ZIP 16 KB alignment passed | Pixel runs with 4 KB pages; 16 KB runtime remains open |
| PDF report | Two pages rendered and visually inspected | Saved table/curve, provenance, unknown pan/FM and disclaimer; synthetic example only |

Device: Pixel 8 Pro, Android 17/API 37. Unlocking is a test precondition; a locked-phone rerun failed, then the complete run passed after unlock. Commands and remaining checks are in [Memory](MEMORY.md) and [Tasks](../TASKS.md). Build/test output lives under module `build/`; scripts can reproduce it. The 40 feature acceptance checks are a starting matrix, not a claim that every physical/UI edge case is complete.

Delivered debug APK: `output/apk/granulyx-fm-research-debug.apk`, installed and launched on the Pixel. SHA-256: `befcbf500c58fb690a99919f9fa28db6791b406cfe5f12f52b6672cece5692b0`. The merged APK declares camera and a package-signature receiver permission; no Internet permission is present. Lint reports zero errors and 13 warnings (pinned-dependency updates and a redundant resource qualifier). Home layout/system-bar contrast was visually checked on the phone after final packaging. The unused untrained model asset was removed; both printable tray PDFs remain bundled.

Synthetic circle tolerances are ±0.3 mm for separated contours, ±0.4 mm under the known homography/180° rotation and ±0.6 mm for the touching-circle fixture. Digital scale is approximately 10 pixels/mm with held-out marker error approximately 0.11 px after subpixel refinement. These fixture tolerances and errors are not field/laboratory thresholds.

## Physical laboratory protocol

Photograph a representative physical sample using the controlled tray, then sieve that same sample and record mass by aperture. Preserve sample/source/device/operator/lighting metadata. Split by physical sample ID, never by image or tile; hold out source/device groups when the dataset supports it.

Report FM absolute error and MAE, sieve-bin mass MAE, cumulative retained/passing MAE, calibration scale/reprojection error, particle-size error, segmentation precision/recall/IoU where masks exist, repeatability across repeated photos, and physical-versus-image gradation curves. Include denominators, missing/pan fractions, confidence method, artifact versions, and failure exclusions.

Acceptance thresholds are a project decision after baseline data collection, not an assumed standard. Results remain research estimates until supported evidence, review, and claim scope are recorded in [DECISIONS.md](DECISIONS.md) and [MEMORY.md](MEMORY.md).
