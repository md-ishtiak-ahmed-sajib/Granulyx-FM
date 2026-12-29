# Practice report | Can a smartphone estimate coarse gradation?

**Synthetic software demonstration only.** No physical specimen, laboratory approval or accuracy result is represented. The [prior work](prior-work.md) motivates separating an image sizing error from a mass weighting error.

## Bench preparation

| Item | Check before collection | Record |
| --- | --- | --- |
| Stable stand with adjustable clamp | Secure phone above center, lens parallel to sample plane, no visible movement | Height to lens, clamp position, photograph |
| Matte base and two diffuse lights | Check corners for glare and shadows with representative dry stones | Light positions, background, actual cost |
| Printed tray and two cards | Print at 100%, check bar and both axes of every marker | Reference IDs, dimensions, date |
| Independent flat gauge | Measure both axes at center and four corners with calipers and reference workflow | Known mm, measured mm, signed difference and percent |
| Balance and stack | Record readability, capacity, check status, stack order and pan | Lab worksheet and reviewer |
| Full dry practice specimen | Check gaps and edges within the usable area of both methods | Single fit or batch IDs and reconciled masses |

Stop if the required specimen will not fit. The offline composite helper tests mass pooling only. It does not establish complete physical coverage. Keep split specimens outside the Android pilot until reviewed.

## Worked example

The [synthetic fixture](../../ml/fixtures/pilot-synthetic.json) uses starting mass 110 g and recovered readings 10, 20, 30, 40 and 5 g. The difference is −5 g. It is intentionally nonzero to test the interface. Without the procedure there is no pass/fail result. The practice table divides by 105 g. The numerical photo comparison uses the 100 g coarse subset.

| Aperture | Coarse reference | Repeat 1 | Repeat 2 | Mean signed bias |
| --- | ---: | ---: | ---: | ---: |
| 19 mm | 10% | 20% | 10% | +5 pp |
| 12.5 mm | 20% | 10% | 20% | −5 pp |
| 9.5 mm | 30% | 30% | 30% | 0 pp |
| 4.75 mm | 40% | 40% | 40% | 0 pp |

The first attempt failed for blur. The retry and second presentation were accepted. Repeat three is absent. Mean absolute retained error is (5 + 0) / 2 = 2.5 pp. Cumulative MAE is 1.25 pp. The first bin's sample SD is 7.071 pp. These figures test arithmetic only. There is no Quick Photo pair. No FM is inferred.

## Evidence still needed for a physical report

Record lots, sampling, deviations, measured dimensions, grounded mass readings, failed captures and author contributions using the [field sheet](field-sheet.md) and [journal](evidence-journal.md). Show both denominators and rejection counts. Distinguish exploratory pilot findings from independent validation. Report disagreement with the geometric baseline even when an alternative performs worse.

## Proposed 90-second demonstration

| Seconds | Evidence and narration |
| --- | --- |
| 0–12 | Show sieve stack and stones. Explain why visible area alone cannot measure mass. |
| 12–27 | Show construction, ruler checks and reference placement. Identify personal work and assistance. |
| 27–43 | Record a real rejection, explain its cause, then show repositioning. |
| 43–58 | Show accepted outlines and inspect a particle. Identify the geometric assumption. |
| 58–77 | Show the same specimen's measured worksheet if reviewed. Otherwise label the entire example synthetic. |
| 77–90 | Explain unknown pan, withheld FM and the next experiment. Caption every scene and check permissions. |

The station, physical results, footage, independent reproduction and publication approval are still pending.
