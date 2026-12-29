# Paired specimen regression workflow

This workflow consumes original photographs and JSON reports explicitly exported by the Android app, paired with physical sieve measurements of the **same photographed coarse specimen**. Do not pair a small image subset with an entire bulk-sample sieve test. No laboratory data or deployable model is supplied in this repository.

Install `ml/requirements.txt` in a Python 3.12 virtual environment, then run:

```powershell
python ml/train.py --dataset-dir D:/research/dataset-v1 --out ml/reports/dataset-v1
python -m unittest discover -s ml -p 'test_*.py' -v
```

The importer checks sample/capture identities, original-photo hashes, explicit mass units, every sieve and pan, nonnegative finite values, supported coverage, calibration evidence and diagnostic feature dimensions. Repeated captures remain in the same physical-sample split and receive inverse-repeat weights. Frozen partitions and dataset hashes prevent accidental changes to the evaluated split. The minimum of seven samples makes partitions nonempty; it is not a sufficient sample-size recommendation.

The feature order is count fractions, projected-area fractions, geometric-volume fractions, mean aspect ratio and mean solidity. These are predictors, not direct mass measurements. Nonnegative ridge regression uses training-only RMS scaling, validation-only regularization selection and a held-out test. Predictions normalize to mass fractions and never invent absolute kilograms.

Outputs include `candidate.json`, `partitions.json`, `validation.json`, `audit.json`, `parity.json` and `gradation.png`. The candidate has `reviewedForDeployment: false`; Python tests or low synthetic errors cannot authorize deployment. Group summaries by source/device/lighting/operator are descriptive test breakdowns, not independent source/device holdouts. Dedicated group-holdout experiments and annotated-mask segmentation metrics remain additional research work.

See [Dataset](../docs/DATASET.md), [Validation](../docs/VALIDATION.md), [Memory](../docs/MEMORY.md) and [T11](../TASKS.md#t11). The pure Kotlin `RegressionPredictor` validates compatible artifacts and supplies a future inference boundary; the first APK reports only the geometric baseline.


For report schema 3, `captures.csv` uses the immutable physical `sample_id` (report `provenance.sampleUuid`), source `capture_id` (`provenance.captureId`) and explicit `analysis_id` (`report.id`). Export/select exactly one run for each photograph. Use that sample UUID in laboratory `sieves.csv` as well; the Android import can resolve project labels, but research partitions must retain immutable identities. Schema-2 reports retain their documented label/report-ID mapping, with manual same-specimen auditing. Duplicate source hashes and multiple selected runs of one capture reject rather than inflating sample counts.

## Private research pilot build

See the [pilot commands and data boundaries](../docs/research/pilot-build.md). Pilot summaries and shape diagnostics do not train or publish models.

## Private pilot recovery

Use python ml/pilot_report.py ml/fixtures/pilot-synthetic.json --out output/pilot/example-review.md to produce a new local Markdown report. The destination must not exist. Direct identifiers, reasons, hashes and reference text are omitted. Review the resulting numbers and reidentification risk before sharing. Keep the input checksum private. [Recovery and current-link rules](../docs/research/recovery.md).

For an independent flat gauge run python ml/station_check.py PATH_TO_COMPLETED_CSV using the [station instructions](../docs/research/field-sheet.md#independent-flat-reference-check). Each run requires exactly ten calibrated observations.
