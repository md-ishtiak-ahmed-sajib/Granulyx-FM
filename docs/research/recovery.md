# Private pilot recovery and corrections

## Restore a pilot

1. Export your library backup and **History → Research pilot → Export all pilot JSON**. Keep both private. The pilot file includes entries across projects, correction reasons and historical report IDs. It does not include photographs or create sample records.
2. On a different device, restore the library first. Select **Restore pilot JSON** near the bottom of the pilot. Choose a trusted original file up to 4 MiB. Never edit a file to make a mismatch disappear.
3. Check the counts of worksheets, active attempts and corrections. The preview compares records by specimen ID and sequence. Identical records are skipped. New records for other specimens or compatible extensions can be added. Different versions of the same history block the entire restore. Keep both copies for review.
4. **Cancel** makes no change. **Confirm restore** applies the reviewed snapshot once. A newer local change requires a fresh preview. The latest worksheet can change the displayed practice statistics.

A JSON export is neither signed nor a replacement for original lab evidence. The app checks linked report provenance and stored source hashes against the restored library. It does not independently authenticate the author of a worksheet. Missing sample IDs, missing reports, mismatched scientific values and broken correction chains block the import. A corrupt local book is protected from overwrite. Seek recovery from a separate installation with an intact library and export.

## Fix a link

In **Attempts**, select the specimen and method, then **Correct repeat**. Pick another saved report for the same specimen and method, or remove a mistaken link and reopen that repeat. Enter a reason. Review the report IDs before confirming. To move a link to another repeat, reopen the old slot first, then record the photograph under the correct repeat. A replacement keeps the original attempt timing fields. Reopen and record again if timings also need to change.

The original report, photograph and prior rejected attempts remain. A correction records its own ID, time, reason, original entry, replacement if any and sequence position. The history appears below the specimen's attempts. Reopening removes the active link from statistics. The original remains in the audit trail. Reanalysis of a photo already active elsewhere cannot fill a second slot. A saved report with exclusions remains ineligible for numerical comparison.

## Compatibility and limits

- The app reads the original v1 pilot format. A corrected book uses v2. Use the updated app for subsequent imports. The private storage filename stays the same. Existing Room, library archive, report and scientific calculation contracts are unchanged.
- Use [pilot.py](../../ml/pilot.py) on trusted exports. It summarizes the active attempt list only and reports the correction count. Android performs restore validation.
- A diverging older device cannot automatically adopt a replacement for an already linked photo. Reconcile the original reports manually. A new empty pilot with the matching library can restore the full corrected history.
- Conflicting records require manual review. This software release makes no physical accuracy claim. The [practice protocol](plan.md) still requires supervisor review.

## Verification scope

The Pixel test uses an isolated cache book and a test content provider. It captures a synthetic fixture through the analysis workflow, saves the report, logs an excluded attempt, checks duplicate-photo rejection, cancels and confirms reopening, verifies that the saved report still exists, and blocks an older conflicting export. It then exports, removes only its own test file, previews and cancels, restores on confirmation, checks an identical replay and rejects broken JSON. The system picker itself, external providers and replacing a link between two physical photographs are separate field checks. JVM tests cover direct replacement, invalid edits and history replay.

The [private summary generator](../../ml/pilot_report.py) produces a Markdown report from trusted JSON with local specimen codes. It omits free-text fields, hashes and report IDs. It does not guarantee anonymity. Never publish an unreviewed summary.
