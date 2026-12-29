# Projects and specimen notes

Work: [T26](../../TASKS.md#t26). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

History → Projects and samples. Create/select project, edit sample notes, reopen related reports.

## Inputs and outputs

ProjectRecord; source/operator/lighting/preparation/free text; filter selection.

## Interfaces and ownership

SpecimenRepository and ResearchStore; UI uses StateFlow.

## Failure states

Blank projects, duplicate sample labels and invalid associations are explained.

## Persistence impact

Notes are editable metadata; each capture records a frozen snapshot.

## Validation

- PROJ-1: Create projects and organize samples without a fifth navigation tab.
- PROJ-2: Filter history by project/sample while leaving ungrouped legacy reports visible.
- PROJ-3: Persist notes and show associated captures/lab revisions.
- PROJ-4: Later notes edits never rewrite saved report snapshots.

## Current and future status

History contains projects, physical samples, report/lab lists and editable source/operator/lighting/preparation/notes. Captures freeze relevant notes into provenance. Filtering and persistence/UI checks execute; note edits never rewrite saved reports. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
