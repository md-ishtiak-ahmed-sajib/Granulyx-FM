# History and comparison

Requirement: FR-08 in [PRD](../PRD.md). Work: [T08](../../TASKS.md#t08). Related: [Results](results.md), [Export](export.md), [Architecture](../ARCHITECTURE.md).

## Purpose and user flow

Keep an auditable local record. The user saves an accepted test, sees it in date-ordered history, opens the original report, and selects compatible records for comparison. Saved estimates retain their original method and configuration context.

## Inputs and outputs

Inputs: accepted result/image set, history query, selected test IDs, and comparison request. Outputs: persistent test ID, summary stream, complete detail record, compatible comparison data, or a storage/compatibility error.

## Interfaces and ownership

`AnalysisRepository.save(result, stagedDirectory)`, `get(id)` and `observeHistory()` provide idempotent publication, complete detail and summary Flow. Room v2 stores serialized immutable reports and profiles; v1 tables remain for incomplete legacy summaries. Files are synced in a pending directory, renamed, then published by a database transaction; failed or interrupted publication is recovered.

Construct the database/repository at the app composition boundary; expose history through ViewModel state. Compare only explicitly compatible units/sieve configurations; label differing methods/devices. Never silently interpolate incompatible bins into apparently equivalent laboratory comparisons.

## Failure states

Handle empty history, missing/damaged images, incomplete legacy records, database/file write failures, interrupted saves, failed migrations, and incompatible comparison requests. Do not erase history to recover from a schema mismatch. Keep prior successful records usable when a new save fails.

## Persistence impact

Implement atomic database writes and coordinated file publication/cleanup. Preserve all audit metadata, particles, configuration snapshots, and image relationships; define foreign keys/indexes and test migrations as the schema evolves. Reopened results must not depend on today's model/settings defaults.

## Validation

- HIST-1: Save and reopen a fixture; all numbers, images, provenance, quality, and configuration match.
- HIST-2: Inject a mid-save failure and verify no partially accepted record or lost prior test; successful saves appear once in date order.
- HIST-3: Migrate a fixture database without losing results and handle missing files explicitly.
- HIST-4: Compatible comparison renders correctly; incompatible configuration/method context is explained.

## Current and future status

Pixel 8 Pro instrumented tests cover full round trips, idempotence, missing files, rejected partial saves, orphan recovery and legacy migration. Workflow tests reopen saved reports and compare compatible configurations. Wider storage interruption and lifecycle stress testing remain release work.
