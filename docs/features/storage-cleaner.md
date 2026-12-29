# Selectable storage cleaner

Work: [T28](../../TASKS.md#t28).

## Purpose and user flow

Settings → Storage → Storage cleaner. Scan without deletion, choose items, review names/sizes/warnings, then explicitly delete permanently. Nothing is selected automatically. Stop takes effect before the next item. No scheduled cleaning or trash.

## Inputs and outputs

Opaque item IDs, categories, known byte counts, modification dates, fingerprints and protection reasons. Outcomes distinguish deleted, skipped, failed and interrupted/unconfirmed removals. Backup ages use provider modification dates; older than 30 days is the default filter. Display private and document sizes separately without claiming device free-space gains.

## Interfaces and ownership

StorageCleanerService resolves IDs from its latest scan and revalidates immediately before deletion. StorageCleanerViewModel exposes immutable StateFlow, preserves selections across recreation, and never restores confirmation as automatic authorization. StorageOperationGuard leases isolate cleanup from capture/analysis/save/export/reanalysis/restore/reference processing. SafeStorage rejects escapes and symlinks. BackupArchiveVerifier streams the same manifest/path/relationship/checksum checks used by restore, without extracting photos.

## Failure states

Changed, active, committed, referenced, unsafe and uninspectable files stay protected. Revoked/unavailable folder access and unsupported provider deletion show recovery actions. Corrupt/unrecognized/unsupported archives cannot be selected. Unknown dates and all newest-date ties remain protected. Partial failure does not roll back already deleted files; interrupted operations never restart automatically.

## Persistence impact

Separate cleaner DataStore remembers only the user-selected folder. A private AtomicFile journal records confirmed operation outcomes. Recovered drafts use the existing discard workflow; the open unsaved session stays protected. No Room/report/backup-format migration. Saved reports, images including developer masks, samples/projects/notes/labs/tray evidence and existing preferences remain outside the deletion allowlist. A chosen folder is scanned only at its direct children, with no broad storage permission.

Journal base/.new/.bak paths all reject symlinks before writing or reading. If a journal cannot be created, cleanup stops before the first removal. A provider that removes a file but loses folder access cannot supply a confirmed deletion or byte total. Actual interrupted removals are reported as UNKNOWN; missing items do not become fabricated successes.

## Validation

- CLEAN-1: Read-only scans, accurate known-size totals, explicit item/category selection, age boundaries, unknown metadata and accessible layouts; no automatic selection/deletion.
- CLEAN-2: Canonical containment, symlink rejection, saved/open/referenced data protection and shared operation exclusion; changed items skip on revalidation.
- CLEAN-3: Streaming backup validation, newest/read-only/tied/unknown-date protection, folder grants, revoked access and honest provider failure handling.
- CLEAN-4: Cancelled confirmation preserves files; deliberate permanent deletion, Stop, recreation and interruption report actual outcomes without automatic retry.

## Current and future status

Implemented and software-tested. Pure-policy, isolated storage/SAF-provider and Compose checks pass on Pixel/API 29, alongside existing research, navigation, premium UI and guide suites. Tests verify cancellation, revalidation, references, retention, Stop, recreation, a real folder grant and 320 dp/200% text. Native provider tests remove only synthetic ZIPs. Actual test-package force-stop, owned-AVD reboot and bounded-filesystem ENOSPC before/after removal pass; UNKNOWN outcomes never authorize automatic retry. Connected TalkBack can operate the named filter and navigation. [Memory](../MEMORY.md) and [follow-up validation](../VALIDATION.md#remaining-plan-verification--2026-10-09) record exact evidence. Human speech/complete reading-order and arbitrary third-party providers remain broader T12 audits. Scientific gates stay open. Saved-record deletion, scheduled cleaning, automatic age deletion and trash are outside this feature.

## Quick-photo integration — T30

Manifest-2 quick archives participate in the same streaming validity and newest-backup retention checks as version 1. Pending quick originals and every saved quick image/record remain protected. No cleaner category or deletion authorization changes. See [Quick photo](quick-photo.md).

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
