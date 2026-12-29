# Physical sample manager

Work: [T20](../../TASKS.md#t20). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Capture suggests an ID. New sample creates a new identity; Another photo reuses the selected physical sample.

## Inputs and outputs

SampleRecord UUID/project/label/notes, SourceCaptureRecord and RunProvenance.

## Interfaces and ownership

SpecimenRepository validates project membership, unique labels and locked identifiers.

## Failure states

Duplicate labels within a project, missing projects and changing captured identity are rejected.

## Persistence impact

Labels lock at the first capture; old free-text reports remain ungrouped until explicitly associated.

## Validation

- SAMPLE-1: Suggest an editable unused sample label before capture.
- SAMPLE-2: Different stones receive different UUIDs; repeated photos retain one UUID and distinct capture IDs.
- SAMPLE-3: Prevent captured sample label/project changes while allowing notes edits.
- SAMPLE-4: Legacy association preserves original report JSON and requires a deliberate action.

## Current and future status

Suggested editable IDs, immutable UUIDs, repeated-photo selection and locked captured labels/projects are implemented. Domain/Room/UI checks execute. The label locks when capture begins, including failed/partial attempts; notes remain editable. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

T29 gives the project label, wrapping sample actions and repeated-photo explanation separate vertical bounds. Standard and 320 dp/200% dark-layout assertions execute on Pixel/API 29; switching tabs preserves the selected sample and editable label. The presentation repair changes no identity or locking rules.
