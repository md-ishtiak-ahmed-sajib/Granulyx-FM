# Dataset format

Pair photographs with physical sieve ground truth for exactly the same photographed coarse specimen. The Android ZIP export contains `<capture-id>/original.jpg`, `report.json`, the rectified ROI and overlay. Keep physical sample identity stable across repeated captures. The app does not extrapolate visible particles to an entire bulk sample.

## Versioned directory contract

```text
dataset-v1/
  dataset.json
  captures.csv
  sieves.csv
  captures/<capture-id>/original.jpg
  captures/<capture-id>/report.json
```

`dataset.json`:

```json
{"version":"coarse-paired-v1","sieveAperturesUm":[19000,12500,9500,4750],"coverage":"VISIBLE_COARSE_ONLY"}
```

`captures.csv` has required columns `sample_id,capture_id,image_path,report_path`; optional group columns are `source,device,lighting,operator`. Paths resolve within the supplied dataset directory. Capture ID must equal report `id`; sample ID must equal report `sampleId`. The original image SHA-256 must match report `capture.sourceSha256`; older reports without a hash need recapture/re-export with a compatible version, never invented metadata.

`sieves.csv` contains `sample_id,aperture_um,mass,unit`. Aperture is an integer micrometre value or literal `pan`; units are explicit `g` or `kg`. Every sample has exactly one row per configured aperture plus pan. Zero is an observed value; blank, omitted, duplicate, negative or non-finite mass is rejected. Top-bin mass includes overflow. The specimen must be dry, with documented collection and sieving procedures.

## Audit and partitioning

The importer verifies report schema, native resolution, physical print-scale confirmation, coverage, consistent sieve order and usable particle features. Pairs with particle exclusions are rejected by the first trainer because their mass coverage cannot yet be reconciled. Preserve the raw dataset and record source/device/lighting/operator, density and specimen preparation in research notes.

The deterministic 70/15/15 split is by physical sample. Repeated images cannot cross partitions; duplicate original photographs are rejected. Repeated captures are weighted so each physical sample contributes equally. A dataset hash includes metadata, sieve records, capture records, reports and source photographs. `partitions.json` is frozen per output directory; changed data require a new versioned output.

Only training data fit feature scaling and coefficients. Validation selects regularization. Test data are evaluated once for candidate reporting. Nonnegative coefficients/intercepts, ordered features, units, sieve apertures, versions, scope, partitions and measured metrics are exported. The candidate stays unreviewed until a researcher assesses sufficient independent evidence.

See [workflow commands](../ml/README.md), [Gradation](features/gradation.md), [Validation](VALIDATION.md), [T11](../TASKS.md#t11) and [Memory](MEMORY.md). No paired laboratory dataset is currently present here. Synthetic fixtures test software contracts only.

## Schema-3 run identities

[Roadmap](FEATURE_ROADMAP.md). For reports with provenance, captures.csv uses sample_id = physical sample UUID, capture_id = source capture UUID and an additional analysis_id = saved report/run ID. Display labels are descriptive only. Existing schema-2 rows continue using their original sample_id/capture_id mapping. Select one run per photograph, preserve original hashes, and keep every repeated photograph of a sample in one partition.


## Protocol identity

Schema-4 reports retain sample/capture/run identities and explicitly identify CONTROLLED_TRAY or QUICK_REFERENCE. Dataset metadata capture_protocol defaults to CONTROLLED_TRAY only for legacy datasets. Audit rejects protocol mismatches and preserves one selected run per photograph, original-image hash checks and physical-sample splitting. Train separate compatible artifacts; do not mix protocols silently. Imported acquisition metadata may be unknown. [Quick specification](features/quick-photo.md).

## Planned research milestones

Keep source, lot, specimen, presentation, batch, attempt, capture and run distinct in the private study ledger. Preserve failures and group related data before splitting. The proposed ledger is separate from dataset-v1. [T32–T36 plan](research/plan.md).

## Research pilot build

Pilot v1 JSON is a separate analysis input for ml/pilot.py. It cannot be imported as a production laboratory dataset. Keep exports private. Save report archives separately and link by source hashes. [Pilot instructions](research/pilot-build.md).

## Pilot recovery

Pilot v2 corrections are historical evidence. Count only active attempts and keep the correction count. Never treat prior links as additional photographs. These exports are separate from training data. [Operational rules](research/recovery.md).
