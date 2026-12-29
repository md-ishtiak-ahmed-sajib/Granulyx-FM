# Durable draft recovery

Work: [T19](../../TASKS.md#t19). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Home offers Resume / Discard after restart. A finished unsaved result reopens; interrupted processing restarts explicitly.

## Inputs and outputs

DraftSession with request snapshot, durable paths, phase and optional completed result.

## Interfaces and ownership

DraftSessionRepository / DurableDrafts uses AtomicFile outside cache; ViewModel owns recovery actions.

## Failure states

Partial/missing photos require recapture. Invalid journals preserve files and explain storage failure.

## Persistence impact

One private active session; saved-report publication precedes journal cleanup and is idempotent.

[T28](../../TASKS.md#t28) classifies a recovered session as one selectable item. It reuses deliberate discard, preserves the open unsaved session and sample identity, and never interprets restored confirmation as renewed consent. Cleaner force-stop/reboot tests preserve unprocessed files; a storage-failed journal cannot silently authorize removal. Broader capture/save process-death scenarios retain their own release gates.

## Validation

- DRAFT-1: Recover finished unsaved results after a fresh application process.
- DRAFT-2: Restart interrupted analysis with recorded assumptions and original acquisition provenance.
- DRAFT-3: Partial/corrupt photos never become accepted results; discard is explicit.
- DRAFT-4: Interrupted or repeated Save cannot lose the draft or duplicate a report.

## Current and future status

Atomic private journaling and recovery are implemented. Completed results verify the source hash; interrupted analysis restarts explicitly; partial photos reject; unreadable journals preserve files and keep history usable until deliberate discard. Repository/fresh-ViewModel checks execute; the process-restart matrix is recorded separately. Reboot, forced disk exhaustion and every Save interruption boundary remain T12 work. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

The [storage cleaner](storage-cleaner.md) may explicitly discard a recovered session or damaged journal through DurableDrafts, preserving samples and the currently open unsaved result. Scanning never discards.

## Quick-photo integration — T30

REGION_PENDING stores a published source JPEG and original acquisition snapshot before quick analysis. Resume returns to area review and does not run inference automatically. Region edits are serialized before analysis; starting another method cannot discard the pending photo. Unreadable or partial sources retain explicit recapture/discard paths. See [Quick photo](quick-photo.md).
