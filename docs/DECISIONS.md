# Decisions

These are implementation and research defaults, not evidence of laboratory accuracy. Changes require a rationale and synchronized [Memory](MEMORY.md), [Rules](RULES.md) and feature specifications.

## Release and scientific scope

- Offline Android 10/API 29+ research APK; compile/target SDK 35. Coarse particles with a minimum-Feret size proxy of approximately 4.75–20 mm are the first supported image workflow.
- Results estimate the detected visible coarse specimen. No extrapolation to a bulk sample, laboratory-equivalence claim or standards certification is supported.
- Geometric mass is the deployed baseline. Count/area/volume fractions are named diagnostic predictors, never substitutes for reported mass percentages. Density 2650 kg/m³ and thickness factor 0.65 are editable, unvalidated assumptions.
- Classical OpenCV precedes neural models; fine aggregate, macro/tiling and LiteRT require measured limitations and separate evidence.

## Tray and calibration

- A4 landscape 297 × 210 mm, four 30 mm DICT_4X4_50 markers: IDs 0–3 clockwise at (10,10), (257,10), (257,170), (10,170) mm. Centered sample ROI is 180 × 110 mm at (58.5,50) mm. Dark/light matte variants and a 100 mm scale check are bundled.
- Print at actual size/100%; a user must physically verify the scale and marker edges before capture is accepted. Uniform printer scaling cannot be inferred from a planar marker fit.
- All four markers are required. Homographies use known board coordinates and leave one marker out at a time for independent reprojection checks. Unknown lens distortion and stone height remain limitations.
- Processing scale is capped at 10 pixels/mm; native scale and dimensions remain explicit. Neither synthetic upsampling nor print confirmation alone establishes adequate image resolution.
- On 2026-10-07, digital fixtures exposed a 4.11 px held-out error with integer corner locations. Subpixel refinement reduced it to approximately 0.11 px while retaining the 4 px gate. This follows the [OpenCV detector API](https://docs.opencv.org/4.12.0/javadoc/org/opencv/objdetect/DetectorParameters.html). Provisional focus, contrast, perspective and resolution thresholds still need physical evidence.

## Measurement and distributions

- Pixel and physical particle models are distinct. Lengths divide by pixels/mm; areas divide by its square. Geometry uses mm/mm²; estimated mass uses kg, with explicit g conversion for laboratory import.
- Sieve identity uses integer micrometres: 19,000, 12,500, 9,500 and 4,750 plus pan. Top includes overflow; each subsequent retained interval includes its own aperture and excludes the preceding aperture. Equality belongs to the retaining sieve.
- Unknown fractions remain null, distinct from measured zero. Normalization describes represented mass only. Coarse image coverage is `VISIBLE_COARSE_ONLY`; missing fine/pan mass is not invented.
- FM requires an explicit summation series and complete coverage. Default coarse flags are disabled. The fine FM series remains available for pure calculation tests, not fine-image acceptance.

## Provenance, storage and export

- Room schema v2 stores the complete serialized report and scientific profiles. Original v1 rows are retained as incomplete legacy results; missing provenance is never fabricated.
- Files are synced in an app-private pending directory, renamed, then published by a Room transaction. Saves are idempotent by immutable report ID/content; cancellation-safe cleanup and startup orphan recovery protect interrupted publication.
- Report schema v2 adds an optional source SHA-256 field without invalidating older records. New captures hash original bytes; the paired-data importer rejects absent/mismatched hashes. Existing reports keep their actual configuration, assumptions and versions.
- DataStore holds the debug preference; immutable capture/mass/sieve profiles live in Room. Recovery runs once per application process before new captures, rather than on every ViewModel recreation.
- CSV is locale-independent UTF-8 with explicit units/versions/coverage/FM reason and formula-safe text. JSON and ZIP retain full provenance; PDF presents the same saved values with a research footer. All export is an explicit user action.

## Regression and test evidence

- Physical-sample 70/15/15 partitions keep repeated photographs together; repeated captures contribute equal sample weight. Training alone fits scaling, validation selects regularization, and test results are held out.
- Nonnegative L2-regularized predictions normalize to valid sieve-bin mass fractions. Candidates remain unreviewed; no real-data artifact is bundled or selected without review. Synthetic parity fixtures are test resources only.
- The unused scaffold artifact with empty coefficients and a mismatched fine-sieve list was removed from Android assets. Its presence must not be mistaken for a deployed coarse model.
- Android test dependencies were updated to JUnit extension 1.3.0, runner/rules 1.7.0 and Espresso 3.7.0 after the Pixel's API 37 exposed removed InputManager reflection. The fix is documented in [AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test#espresso-3.7.0); production SDK/toolchain pins stay unchanged.
- Software execution, native alignment, physical calibration and laboratory validation are separate gates. A successful APK/test suite cannot establish scientific accuracy.
