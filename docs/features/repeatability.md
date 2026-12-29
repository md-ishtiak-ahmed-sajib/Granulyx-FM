# Repeatability report

Work: [T23](../../TASKS.md#t23). Specification: [Roadmap](../FEATURE_ROADMAP.md).

## Purpose and user flow

Sample details or Results → Details → Repeatability. Select compatible independent photographs.

## Inputs and outputs

At least two reports; sample UUID/explicit association; source hashes and capture IDs.

## Interfaces and ownership

Pure RepeatabilityCalculator produces count, mean, sample SD and range in percentage points.

## Failure states

Different samples/settings/versions or duplicate photographs reject with an explanation.

## Persistence impact

Derived views use immutable saved values; reanalysis is not an independent repeat.

## Validation

- REPEAT-1: Validate same specimen and compatible profiles/configurations/methods/versions/assumptions.
- REPEAT-2: Reject two analysis runs of one source photograph.
- REPEAT-3: Verify mean, sample SD and range using known fixtures.
- REPEAT-4: Leave unknown pan/cumulative values unavailable and label variation as repeatability.

## Current and future status

Compatible reports from distinct source photographs of one physical sample produce mean, sample SD and min/max for known retained/cumulative rows. Domain checks prove arithmetic and reject same-photo reanalysis. Unknown rows are omitted. Real repeated captures and operator/device variation remain unmeasured. See [verification matrix](../research-features-verification.md) for executed evidence and open gates. No laboratory accuracy claim is established.

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
