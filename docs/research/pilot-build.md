# Research pilot | Implementation record

[Protocol](plan.md) · [Prior work](prior-work.md) · [Field sheet](field-sheet.md) · [Practice report](practice-report.md) · [Task register](../../TASKS.md#t32)

## Try it

1. Create a separate practice project and sample under History → Projects and samples. Use a pseudonym. Keep real study projects separate.
2. Open History → Research pilot → Worksheet. Select the sample. Enter a reference, dry starting mass and measured masses for 19, 12.5, 9.5, 4.75 mm and pan. Choose g or kg before entering values. Alternatively select a single matching CSV with header sample_id,aperture_um,mass,unit and apertures 19000,12500,9500,4750,pan. Duplicate sample labels block import. The preview uses kg after import.
3. Check the recovered total and recovered minus starting mass. Percentages use recovered mass. Check the specimen and units before saving. A new revision supersedes the previous one for display. Previous rows remain in the private JSON. These are practice records. No approval rule, balance verdict or laboratory FM is configured.
4. Capture and save through the normal workflow. In Attempts choose the same specimen, method and rearrangement number. Log each rejection manually with a reason. Retry under that number until a report is linked. Once linked, that repeat closes even if the report contains exclusions. Log times in seconds when available. No backfill from image history.
5. Review Validation by History project and current source label. Each method shows its own values. First acceptance counts the first logged attempt for each started repeat. Eligible photos exclude incompatible coverage or exclusions. MAE compares separately normalized coarse fractions in percentage points. SD requires multiple compatible photographs. A mixed cohort suppresses pooled error. The app cannot detect attempts that you omit.
6. Export private pilot JSON to a protected folder. It contains all projects' pilot entries, identifiers, hashes and free text regardless of the current filter. Export separately from ordinary report backups. Use the [restore and link correction instructions](recovery.md) for the updated private build. Do not use it as the sole record of a physical experiment.

Only single-batch practice cases with the exact configured stack are supported in Android. The app does not validate specimen fit, weigh material or automatically record rejected shutter events. Source filters follow editable notes. Do not infer acquisition conditions from them. Cohorts use the current software's settings representation. Treat cross-version pooling as unsupported. Use the original report for provenance. Changing specimen or section clears unsaved fields. Keep private exports outside source control.

## Implementation map

- [PilotModels](../../core/model/src/main/kotlin/com/granulyx/fm/model/PilotModels.kt) defines a separate v1/v2 book. The application owns one synchronized AtomicFile store. Operations use the existing cleanup guard. A malformed file blocks updates. It is outside Room and library backup, and no report schema changed.
- [PilotStudy](../../core/domain/src/main/kotlin/com/granulyx/fm/domain/PilotStudy.kt) validates entries, checks specimen, protocol, capture ID and source hash, and calculates practice summaries. Photo eligibility is unchanged. Each sheet includes its own aperture list. A report with excluded contours counts as saved but cannot contribute numerical error.
- [Pilot screen](../../app/src/main/kotlin/com/granulyx/fm/PilotScreen.kt) and [ViewModel](../../app/src/main/kotlin/com/granulyx/fm/PilotViewModel.kt) keep IO off the UI thread. The dialog closes back to History. The dashboard uses the latest saved revision for each specimen. It never infers missing pan readings.
- [Python analysis](../../ml/pilot.py) reproduces summaries independently. It pairs only specimens with estimates for both protocols. It reads private data and writes private outputs. It is an analysis helper, not an import validator for untrusted archives.

## Reproduction

From the repository root, in the project Python environment with [requirements](../../ml/requirements.txt) available, choose a fresh output directory for each run.

```powershell
./scripts/build.ps1 :core:domain:test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
python -m unittest discover -s ml -p "test_*.py" -v
python ml/pilot.py ml/fixtures/pilot-synthetic.json --out output/pilot/example-01 --plot
python scripts/check_native.py app/build/outputs/apk/debug/app-debug.apk
python scripts/check_docs.py
```

For real exports replace the fixture with a private file path. An optional --particles CSV takes sample,particle,area_mm2,minor_mm,major_mm,mass_g,calibration_verified. Use one calibrated specimen, unique particle IDs and yes only after checking calibration. The shape proxy weights each particle by area × minor × minor/major. It tests a hypothesis about elongation. It is not a measured thickness model. Per-particle share MAE is a different endpoint from sieve-bin MAE. Count and area are diagnostic only. No model runs in production.

For the current build see [recovery verification](recovery.md#verification-scope).

## Original pilot evidence before recovery

Local base 20ed828 plus uncommitted pilot changes. Debug APK still identifies as 0.1.0. Distinguish it from the public release by SHA-256 829f74ae6b143bcda611d2a047849d1c6b521997a31420a1361cb1eecc4c24e9. Both device installations matched. Local evidence is under ignored output/pilot. No published APK was replaced.

| Check | Result |
| --- | --- |
| JVM domain / Python | 35 / 14 passed |
| Pixel 8 Pro | App 65 passed, 3 skipped. CV 17 passed. Data 31 passed, 3 skipped |
| API 29 emulator | App 63 passed, 5 skipped. CV 17 passed. Data 31 passed, 3 skipped |
| Additional pilot suite on both devices | 3 passed per device including two repeated cases. Do not add repeats to the full run |
| Build and lint | Debug build succeeded, 0 errors and 10 warnings. Static ELF and ZIP alignment checks passed. APK v2 verified |
| Device state | Pixel cold launch succeeded. Preference hashes matched before and after full tests. Draft and report directories empty before and after. Restored original stay-awake setting |

An initial compile error in attempt state and invalid-unit exception mismatch were corrected before the passing run. Automated tests cover preview gating, navigation, recreation, isolated record round trip, malformed storage, shared arithmetic fixture, changed settings, exclusions and duplicate photos. Skips include opt-in probes and hardware conditions. A dedicated API 29 test additionally passed the saved-report → CSV preview → practice revision → photo link → duplicate rejection → JSON readback path using private file URIs. It initially expected a numeric MAE, but the synthetic report contained excluded particles. The corrected test checks the original report, the exact exclusion reason, one saved photo, zero eligible photos and no MAE. No calculation was changed. Logs roundtrip.log and roundtrip-final.log retain both outcomes. This opt-in case uses pilotDisposable=yes only on an empty dedicated emulator. The system document picker and external provider round trip, an eligible end-to-end physical case, human accessibility review, station dimensions and actual lab agreement remain open.
