# Offline library backup and restore

Work: [T24](../../TASKS.md#t24). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Settings → Offline backup. Export saved library ZIP; preview restore, then explicitly merge.

## Inputs and outputs

Versioned manifest with report payloads, research records, links, files, byte counts and SHA-256.

## Interfaces and ownership

BackupService coordinates Room/files; SAF selects source/destination without broad permissions.

## Failure states

Reject conflicts, missing photos, unknown versions, unsafe paths, unlisted entries, checksum/size failures and insufficient space.

## Persistence impact

Exclude drafts/appearance/guide flags. Imported scientific profiles remain inactive until explicitly applied.

## Validation

- BACKUP-1: Round-trip saved reports, photos, projects/samples/lab/tray evidence and profiles.
- BACKUP-2: Skip identical data and block conflicting identities without overwriting.
- BACKUP-3: Reject malicious/corrupt/incomplete archives before publication.
- BACKUP-4: Rollback failed merges and preserve active drafts and current settings.

## Current and future status

Version-1 logical ZIP export/preview/atomic merge are implemented, including legacy raw rows/photos, reference photos and inactive scientific snapshots. Domain-valid report values, source/reference hashes, paths, byte limits, relationships, parent lineage and conflicts are checked. Round-trip, duplicate/conflict, unsafe archive, checksum and startup-cleanup checks execute. Abrupt kills at every file/transaction boundary and low-space stress remain T12 work. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

[T28](../../TASKS.md#t28) reuses streaming archive validation for a read-only cleaner scan. ZIPs remain outside app storage until the user selects a folder; the cleaner can remove selected older verified copies but preserves the newest ties and unknown dates. No manifest-format changes. [Cleaner specification](storage-cleaner.md).

Cleaner interruption tests on Pixel/API 29 verify the newer backup survives force-stop/reboot and remaining removals need fresh confirmation. Real bounded-filesystem exhaustion verifies unconfirmed removal reporting. These tests close cleaner-specific stress checks; they do not establish every backup-restore transaction boundary or every external provider. See [follow-up evidence](../VALIDATION.md#remaining-plan-verification--2026-10-09).

## Quick-photo integration — T30

New library archives use manifest 2 and preserve schema-4 quick profiles, physical verification, area, acquisition metadata and lineage. Streaming verification accepts version 1 for older reports; schema-4 reports cannot be mislabeled as version 1. Restore does not apply profiles automatically. The cleaner uses this same validation/retention path without extracting images. See [Quick photo](quick-photo.md).

## Pilot recovery

Pilot JSON is a separate restore operation under History. It requires existing matching samples and original saved reports. Ordinary ZIP restore does not contain the pilot. [Instructions](../research/recovery.md).
