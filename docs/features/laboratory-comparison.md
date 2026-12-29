# Laboratory comparison

Work: [T18](../../TASKS.md#t18). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Results → Details → Laboratory comparison. Enter every sieve and pan mass manually or preview CSV before confirming.

## Inputs and outputs

LaboratoryRecord; specimen UUID; configured integer micrometre apertures; explicit g/kg input converted to kg.

## Interfaces and ownership

LaboratoryRepository and pure LaboratoryComparisonCalculator; Room stores immutable lab revisions.

## Failure states

Missing masses, duplicate apertures, non-finite values, unmatched specimens and exclusions prevent numerical comparison.

## Persistence impact

Lab revisions retain source/manual unit or CSV hash and parent revision. Existing image reports remain immutable.

## Validation

- LAB-1: Require explicit same-specimen confirmation and complete sieve/pan masses, including zero.
- LAB-2: Manual/CSV units produce matching kg values; invalid rows publish no partial import.
- LAB-3: Full physical curves preserve pan; common-coarse comparisons use separately normalized fractions and label scope.
- LAB-4: Different configurations, unassociated samples and any exclusions explain unavailable errors.

## Current and future status

Manual entry and bounded CSV preview/atomic commit, immutable revisions, full laboratory curves and common-coarse retained/cumulative differences are implemented. Domain/Room/UI checks exercise units, unknown pan, exclusions, identity and frozen import configuration. Actual paired physical-sieve agreement remains unvalidated. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.

## Planned research milestones

T33 proposes standalone procedure-controlled entry. T34 keeps configuration mismatch blocking until an exact reviewed mapping exists. Current T18 behavior remains unchanged. [T32–T36 plan](../research/plan.md).

## Research pilot build

The pilot worksheet keeps its own versioned practice revisions separate from T18. A missing pan blocks Save. CSV preview requires a single matching label. [Pilot instructions](../research/pilot-build.md).
