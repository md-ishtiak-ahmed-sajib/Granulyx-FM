# Pilot field sheet

Print one copy per specimen. Keep completed copies private. See the [protocol](plan.md#t34). Blank means unknown. Enter 0 only for a measured zero.

## Before collecting pilot data

- [ ] Obtain the approved blank worksheet, procedure title, edition, supervisor review and effective date.
- [ ] Confirm sampling, required mass, permitted splitting, preparation, drying, sieving endpoint and oversize handling.
- [ ] Copy every aperture in order, FM summation flags if applicable, pan, units, weighing precision and balance checks.
- [ ] Confirm initial versus recovered denominator, allowable mass discrepancy, rounding stages, failed-test handling and permitted reporting.
- [ ] Obtain independently worked examples including nonzero pan, a tolerance boundary and an invalid case. Record reviewer and date.
- [ ] Check scale and all reference edges. Photograph mount and independent dimensions. Record whether the full specimen fits. Resolve any missing requirements before the pilot.

## Specimen and equipment

| Field | Entry |
| --- | --- |
| Protocol version, date, operator code | |
| Source, lot, sampling method, specimen UUID and label | |
| Preparation and dry starting mass with unit | |
| Balance, calipers, sieve IDs, readability and checks | |
| Phone, app version, lens, height, lighting | |
| Tray and card verification IDs, independent length checks | |
| Batch count, batch IDs, individual masses and sum | |
| Starting method, deviations, permission record | |

## Photography

Use the same complete material in both methods before sieving. Keep cards flat, stones dry and separated, and all markers visible. Log every shutter attempt, including failed ones, on additional rows as needed. Reposition between repeats. Keep first attempts visible after retries.

| Method | Repeat | Batch | Attempt | Capture/run ID or failure reference | Setup / processing seconds | Accepted, exclusions or rejection reason |
| --- | --- | --- | --- | --- | --- | --- |
| Tray | 1 | | | | | |
| Tray | 2 | | | | | |
| Tray | 3 | | | | | |
| Quick | 1 | | | | | |
| Quick | 2 | | | | | |
| Quick | 3 | | | | | |

## Laboratory record

Reconcile all batches and return every measured particle before sieving. Attach the full approved worksheet. Repeat rows for every physical sieve. Do not overwrite a rejected revision.

| Aperture in µm or pan | Retained mass | Unit | Included in lab FM? | Notes |
| --- | --- | --- | --- | --- |
| | | | | |
| Pan | | | No | |

Recovered total ____  Signed difference from starting mass ____  Allowed tolerance and basis ____  Pass / fail ____  Lab revision ____  Reviewer ____  Eligible comparison or reason withheld ____

## Optional particle subset

| Particle ID | Capture and outline ID | Axes and resting thickness (mm) | Repeat readings | Mass and unit | Resolution or matching concern |
| --- | --- | --- | --- | --- | --- |
| | | | | | |

- [ ] Check missing batches, duplicate files, units and specimen linkage.
- [ ] Preserve originals, rejected attempts and the selected analysis run per photograph.
- [ ] Record deviations and storage location in the private journal. Review before the next specimen.

## Independent flat reference check

Copy the [station template](station-template.csv) outside the repository for each station and method. Measure an independent flat gauge along both axes at each marked position. Use the ruler or caliper reading for known_mm and a separately calibrated image reading for measured_mm. Use yes only after verifying image calibration. Keep the original files, gauge ID, station ID, image IDs and operator in your private journal. Do not reuse the marker used to set scale as an independent test.

Run python ml/station_check.py PATH_TO_COMPLETED_CSV. The tool checks completeness, reports signed measured-minus-known error and relative error per axis, mean absolute mm and worst absolute percent. It does not set a tolerance, approve the station or predict accuracy on raised stones.
