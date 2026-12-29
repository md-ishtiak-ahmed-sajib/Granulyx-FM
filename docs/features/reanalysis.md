# Reanalysis and immutable version history

Work: [T27](../../TASKS.md#t27). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Saved report → Details → Reanalysis. Verify original hash, run installed algorithm with recorded assumptions, save a linked new report.

## Inputs and outputs

Original capture metadata/hash; parent report ID; source capture ID; processing timestamp/device.

## Interfaces and ownership

ReanalysisUseCase behavior is coordinated by ResearchActions and existing AnalysisPipeline/AnalysisRepository.

## Failure states

Missing source/hash, changed photo, unassociated old reports and active unsaved work block reanalysis.

## Persistence impact

Original payload/image remain immutable; new run owns a self-contained image set and lineage.

## Validation

- REAN-1: Verify source hash before processing and preserve acquisition metadata.
- REAN-2: Use recorded tray/sieve/mass assumptions and a distinct new run ID.
- REAN-3: Rejection/cancellation/save failure leave old reports intact and recover the new draft.
- REAN-4: Compare version lineage explicitly and exclude reruns from independent repeats.

## Current and future status

Hash-checked original copying, current-algorithm processing with recorded assumptions, immutable parent/capture linkage and version comparison are implemented. Legacy associations are explicit and version families follow parent links. Domain/Python/Room/UI checks execute. Unavailable regression estimators and unsupported fine configurations reject explicitly; the old report remains preserved. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

## Quick-photo integration — T30

Quick reanalysis copies the hash-verified original, confirmed native-source region and recorded protocol/profile/preparation. It creates a new run while retaining original acquisition metadata and parent report. Backup lineage validation rejects changes to those original conditions. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
