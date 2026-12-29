# Features 1–10 implementation roadmap

Agreed on 2026-10-08. Offline coarse-only research estimates; existing four tabs and guides stay available.

## Feature and task index

| Feature | Task | Specification |
| --- | --- | --- |
| 1. Laboratory comparison | [T18](../TASKS.md#t18) | [LAB-1–LAB-4](features/laboratory-comparison.md#validation) |
| 2. Durable draft recovery | [T19](../TASKS.md#t19) | [DRAFT-1–DRAFT-4](features/draft-recovery.md#validation) |
| 3. Physical sample manager | [T20](../TASKS.md#t20) | [SAMPLE-1–SAMPLE-4](features/sample-manager.md#validation) |
| 4. Visual capture checklist | [T21](../TASKS.md#t21) | [LIVE-1–LIVE-4](features/capture-checklist.md#validation) |
| 5. Interactive particle inspector | [T22](../TASKS.md#t22) | [PART-1–PART-4](features/particle-inspector.md#validation) |
| 6. Repeatability report | [T23](../TASKS.md#t23) | [REPEAT-1–REPEAT-4](features/repeatability.md#validation) |
| 7. Offline library backup and restore | [T24](../TASKS.md#t24) | [BACKUP-1–BACKUP-4](features/backup-restore.md#validation) |
| 8. Recorded tray verification | [T25](../TASKS.md#t25) | [TRAY-1–TRAY-4](features/tray-verification.md#validation) |
| 9. Projects and specimen notes | [T26](../TASKS.md#t26) | [PROJ-1–PROJ-4](features/projects-notes.md#validation) |
| 10. Reanalysis and immutable version history | [T27](../TASKS.md#t27) | [REAN-1–REAN-4](features/reanalysis.md#validation) |

## Delivery order

Contracts/documentation → sample/projects/durable drafts → tray/checklist → inspector → laboratory/repeatability → reanalysis/Python identity compatibility → backup → release matrix. Each stage requires buildable software and honest evidence before completion.

## Scientific and compatibility contracts

Distinct project/sample/source-capture/run/session IDs prevent sample leakage and duplicate-photo repeatability. New report schema 3 carries provenance; schema-2 payloads remain readable and unmodified. Room 1→2→3 preserves legacy rows. Historical labels are not automatically grouped.

Lab input requires all configured bins plus pan and explicit units. Full measured specimen curves are separate from visible-coarse estimates. Initial errors require matched specimen/configuration and no exclusions, and compare separately normalized coarse bins only. Unknown pan remains unknown; coarse FM is unavailable.

New captures require confirmed ruler readings within provisional ±1% of nominal scale/marker edges. The optional flat reference check records error without asserting accuracy. Reanalysis uses the saved acquisition/assumption snapshots with a new processing identity.

Backups are portable saved-data ZIPs, excluding unfinished sessions; strict hashes/paths/relationships and a merge preview block immutable conflicts. Imported profiles do not activate themselves.

## Verification and external gates

Preserve the existing 44 feature IDs and eleven contextual checks; add forty IDs for these features. Domain/Python/Room/CV/UI tests, Pixel/API 29 layouts, process restart, storage failures, archive safety, accessibility and native checks are required. Physical print checks, actual laboratory pairs, annotated stones, TalkBack and broader release profiling retain independent evidence gates.

## Storage maintenance follow-up

[T28](../TASKS.md#t28) adds the [selectable storage cleaner](features/storage-cleaner.md) after the research-library contracts. It protects saved data and open sessions, preserves backup retention, and introduces no scientific or schema changes. See [current evidence](VALIDATION.md#storage-cleaner-verification--2026-10-08).
