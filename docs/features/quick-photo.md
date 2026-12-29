# Quick-photo coarse analysis

Work: [T30](../../TASKS.md#t30). Scientific rules: [Algorithm](../ALGORITHM.md), [Validation](../VALIDATION.md), [Decisions](../DECISIONS.md).

## Purpose and user flow

Capture retains Controlled tray as its default and adds Quick photo — experimental. Select/create a specimen, place dry separated coarse stones and two verified marker cards on the same plain flat matte surface, take or import a JPEG, confirm the sample area, then inspect/save/export the geometric research estimate. Both methods remain available because quick references have less geometric redundancy. FM remains unavailable.

## Inputs and outputs

Quick profile v1: DICT_4X4_50 IDs 10/11, 30 mm black marker edges, two 40 mm cards with 5 mm white margins. Printing is verified with a 100 mm bar and both axes of each marker using the provisional ±1% gate. User-confirmed flat preparation and a region in oriented native-source pixels are required. Output includes source provenance, transforms, region polygon, reference-dimension diagnostics, calibrated particles/exclusions and visible-coarse gradation with unknown pan.

## Interfaces and ownership

CaptureProtocol separates the existing board strategy from QuickReferenceCalibrationEngine. CalibrationEngine accepts a SampleRegion. Marker 10 establishes planar coordinates; marker 11 is checked by known edges/diagonals, then the check is reversed. Neither inter-card distance nor orientation is assumed. Both cards must bracket the selected area and remain outside it. A 5 × 5 region grid checks native and decoded scale/perspective. Initial gates: 2% maximum dimension disagreement, 8 usable pixels/mm, perspective ratio 1.4. These are experimental input gates, never accuracy guarantees. ViewModel actions and the explicit pipeline own I/O/CV; Composables display/edit the area only. Import supports JPEG up to 256 MB through the system document picker.

## Failure states

Unverified prints, absent/wrong/duplicate markers, missing preparation/area, mismatched source dimensions, overlapping references, cards not bracketing the region, inconsistent dimensions, insufficient resolution, excessive perspective, failed segmentation and storage problems have explicit recovery instructions. The app cannot prove surface coplanarity, dryness or absence of hidden stones. Supplied unmarked plate photos must reject without producing physical dimensions, mass gradation or FM. Missing images and unknown acquisition provenance are displayed honestly.

## Persistence impact

Report schema 4 adds protocol/reference/region and acquisition-source provenance. Schema-2/3 JSON continues decoding using explicit controlled-tray defaults; historical payloads remain unchanged. Room remains version 3. Backup format 2 retains version-1 restore support; streaming cleaner validation uses the same verifier. REGION_PENDING drafts preserve originals before review, and require deliberate analysis after recovery. Reanalysis retains the original protocol, area and preparation. Numerical comparisons/repeatability require compatible profiles/protocols. Imported acquisition time/device are unknown; processing time/device are separate. No broad storage permission, neural model or deployed regression is added.

## Validation

- QUICK-1: Controlled-tray/default and quick camera/import selection, preparation/verification gates, area review, resource isolation and preserved drafts/guides.
- QUICK-2: Known geometry, independent two-way dimension checks, rotated images, native resolution, missing/wrong references, region masks and explicit rejection of unmarked photographs.
- QUICK-3: Schema-2/3 compatibility, schema-4 provenance, recovery/reanalysis, protocol comparisons, CSV/PDF/JSON/ZIP, backup formats 1/2 and cleaner protection.
- QUICK-4: Pixel/API 29 workflows and existing suites, accessible area controls, lifecycle/large-image handling, build/lint/docs/native evidence; separate physical/laboratory accuracy gates.

## Current and future status

Implemented and software-tested on the Pixel 8 Pro and API 29 emulator. Seven new CV cases, four quick-workflow cases and two storage cases supplement the existing suites. Camera preview, imported-source recovery, explicit area review, activity recreation, guarded analysis, saved-detail reopening, reanalysis, PDF provenance and compatible backups pass. Synthetic fixtures establish software behavior only. Executed commands, counts and known limitations are recorded in [Validation](../VALIDATION.md#quick-photo-validation) and [Memory](../MEMORY.md). Physical print dimensions, annotated real stones and paired sieve validation remain open. Future regression requires a separate compatible protocol artifact and sample-level evaluation. Fine aggregate, neural segmentation and photograph-derived FM are outside this increment.

Quick image budgets are 16 million decoded source pixels and 4 million rectified-area pixels. The smaller area limit bounds watershed label/seed arrays on Android 10; oversized specimens reject with recapture guidance. Do not silently crop stones or reduce below 8 usable pixels/mm to pass the memory gate.

### Presentation refresh — T31

Use the current [lemon/black/mint/lavender design](../DESIGN.md#yellow-refresh--t31) and shared action/status/evidence components. Preserve existing inputs, handlers, scientific status, saved provenance, guide targets and acceptance IDs. [Executed UI evidence](../ui-verification.md#yellow-refresh--t31) records verification separately from laboratory validation.
