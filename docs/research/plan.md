# Granulyx FM | Twelve-week research plan

**Protocol draft.** See the [private implementation record](pilot-build.md) for completed software and remaining work. No real specimen data or approvals are implied. The pilot asks whether visible coarse mass fractions estimated from photographs agree with measurements on the same material, and what is lost when two portable references replace a controlled tray.

[Field worksheet](field-sheet.md) · [Evidence journal](evidence-journal.md) · [Task status](../../TASKS.md#t32) · [Existing comparison](../features/laboratory-comparison.md) · [Existing method](../ALGORITHM.md)

## Decisions and constraints

- Plan for a sieve stack with pan, balance and calipers. Record actual equipment identifiers, readability, range and check status before use. A phone and printed references alone cannot supply ground truth.
- Aim for ten independently collected specimens, five from each of two sources if available. Record parent lot and sampling method. Subdivisions of a single specimen are batches. If only one source or few independent lots are available, disclose that scope and avoid source-generalization claims.
- Use the laboratory's approved worksheet and procedure once supplied. Keep lab FM unavailable pending review. Both current photo protocols remain coarse-only with pan unknown and FM unavailable.
- Work locally. Keep raw data, identities, original media and unpublished documents outside the repository. Only reviewed, anonymized examples and results may be proposed for public sharing. Require explicit approval of the final files before any upload.

## Sequence and decision points

| Weeks | Work | Exit evidence |
| --- | --- | --- |
| 1 | T32 define the question, evidence trail, prior work and roles | Dated protocol draft, source matrix and contribution record |
| 2 | T33 build and check the station, examine specimen fit, map the lab worksheet | Dimensioned setup, equipment checks, fit decision and open questions |
| 3 | T33/T34 dry run on practice material, test data linkage and calculator fixtures | One reconstructable practice case and one rejected case, both excluded from pilot |
| 4 | T34 freeze protocol, run first two pilot specimens if ready | Audit every attempt and mass balance before continuing |
| 5–6 | T34 finish remaining eight under the frozen protocol | Ten specimen records or documented shortfall, with all failures |
| 7 | T34 reproduce dashboard statistics independently | Locked analysis table, plots and Kotlin/Python fixture agreement |
| 8–9 | T35 investigate shape, thickness and failure modes | Matched particle measurements, baseline comparison and errors |
| 10 | T35 decide whether independent expansion is feasible | Written decision to expand, revise or stop. No pilot-trained deployment |
| 11 | T36 reproduce results, review limitations and assemble media | Reviewable report, accessible demo and permission inventory |
| 12 | T36 verify package and obtain release approval | Private candidate, checksums and review log. Publish only approved material |

If the worksheet is late, advance the station, synthetic fixtures, UI prototypes and dry runs. Defer governed measurements and FM. If a pilot procedure changes, version it, document why and repeat affected specimens or separate cohorts. Do not silently pool revisions.

## T32

**Research design and personal contribution.** Search for image-based aggregate gradation, virtual sieving, particle orientation, 2D-to-3D estimation and mass weighting. Start with the lab procedure, published experimental papers and method documentation. For each source record citation, specimen range, scale reference, ground truth, split unit, reported errors, assumptions and a design decision. Check primary texts before asserting novelty. Use the [journal](evidence-journal.md) for process photographs, failed approaches, assistance and individual work.

Freeze a dated protocol before observing pilot outcomes. Primary endpoint is the specimen-weighted mean absolute error of retained percentages over the common coarse bins, in percentage points, by method. Pair it with usable measurement yield. Secondary outcomes include cumulative errors, repeatability, dimensional checks, setup time, processing time and rejection reasons. State exclusions and the repeat handling below in advance. Set any application-specific tolerances with the lab before confirmatory evaluation. The pilot is descriptive.

## T33

**Station and laboratory worksheet.** Build a stable adjustable mount over a flat matte base with diffuse lighting. Record mount height, lens, lighting positions, materials, dimensions, actual costs and photographs. Check the printed scale and each marker edge under existing verification rules. Measure independent flat references near the center and corners in both axes. Compare measured and known lengths in mm and percent. Passing a marker check does not establish particle accuracy. Run a practice fit with dry stones and gaps before committing to a specimen size.

**Laboratory UI.** Under History → sample, add a laboratory worksheet independent of a photo result. Reuse manual entry, CSV preview and revision history. Show procedure revision, units, starting dry mass, retained mass per aperture and pan, recovered total, discrepancy, cumulative retained, passing, FM eligibility and reason. Support review and explicit save. Never carry a laboratory FM value into a photo result.

**Calculation contract.** Review the [worksheet checklist](field-sheet.md) with the supervisor. Implement a versioned procedure profile and pure Kotlin eligibility check before calling the existing GradationCalculator and FinenessModulusCalculator. Confirm denominator, tolerance basis, sieve flags and rounding against signed-off hand calculations. If the existing arithmetic differs, isolate the procedure-specific calculation and test it separately. Preserve the photo engine. Convert g to kg once. Include measured pan in recovered mass, never in the FM summation. Missing values, zero totals, invalid units, duplicates, missing approval, failed balance or unsupported series block FM with an actionable reason. A complete stack need not define an FM series.

**Engineering gate.** Store the original entries, profile snapshot, approval reference, balance check and derived values with each immutable lab revision. Review ResearchStore, LaboratoryRecord, BackupArchiveVerifier, export and restore together. Preserve historical records as procedure unknown. Decide on serialization and any migration after inspecting the worksheet. Require old-record round trips, failed-save recovery, explicit-zero versus blank, g/kg equivalence, tolerance boundaries, pan, extra sieves, rounding and independent worksheet parity before enabling the feature.

## T34

**Paired pilot and dashboard.** Follow the [field sheet](field-sheet.md). Use three independently rearranged presentations per method per specimen. Alternate starting method within each source. Keep operator, camera, illumination and setup consistent except for protocol-required changes. Record preparation time separately. Ten single-batch specimens yield 60 planned presentations and ten sieve records. Repeats do not increase the independent specimen count.

**Fit rule.** Prefer complete single presentations. If required mass exceeds capacity, use supervised, uniquely labeled non-overlapping batches with an inventory and measured mass reconciliation. Each complete repeat must include each batch once. For a proposed offline composite, sum unnormalized estimated bin masses across all batches before normalizing once. Never average batch percentages. A missing, duplicated, rejected or incompatible batch invalidates the composite. Validate against a known partition fixture first. Until this is implemented and reviewed, keep multi-batch cases outside numerical app comparisons. Never compare one batch with the parent sieve result.

**Eligibility.** Require the same specimen, a locked lab revision, compatible scope, complete represented coarse bins, positive coarse totals and no exclusions. Existing T18 requires equal configurations. A future reviewed mapping may combine measured adjacent intervals only when all target boundaries exist exactly. Test conservation, overflow and pan. Never split a measured bin, interpolate missing boundaries or silently change T18. Show full lab data separately. Do not compare cross-protocol reports as interchangeable repeats.

**Analysis.** For each eligible presentation normalize measured and estimated coarse masses independently. For bin j use 100 × (image fraction − lab fraction). Average absolute bin errors within a presentation, then across presentations within a specimen, then equally across specimens. Compute signed bias and cumulative errors separately. Report eligible counts for every summary. Compare protocols on the same paired specimens with both methods eligible, also showing all-method yields. For each specimen and method report sample SD and range per bin only with at least two distinct complete repeats. Mark singletons unavailable. No invented zeros or independent treatment of repeated photographs.

Record first-attempt acceptance, eventual usable presentations over planned presentations, missing attempts, retries and capture-level failure counts separately. Preserve every failure. Show individual paired dots, sieve curves, error by sieve and an accessible table before summary statistics. Track failures by source and protocol. Ten specimens cannot support reliable held-out accuracy or a deployment decision.

**Implementation.** Start with a private attempt ledger and independent Python summaries. Add History → project → Validation with method/source filters, counts, exclusion reasons and drill-down to linked reports. Keep calculations in core:domain, orchestration in a ViewModel and presentation in Compose. Reuse LaboratoryComparisonCalculator and RepeatabilityCalculator within their existing scopes. Never infer failed-attempt counts from saved reports. If no ledger exists show yield unavailable. Verify unequal repeat counts, partial batches, repeated reanalysis, unknown pan, zero compatible pairs and filtered denominators.

## T35

**Shape and error investigation.** Select a documented subset across sizes and shapes before examining residuals. Assign particle IDs. Photograph separately with a calibrated scale and link outlines to measured axes, resting thickness and individual mass when balance resolution permits. Record repeated caliper readings and ambiguous matches. Keep unresolved masses unknown. Do not attach a specimen's bin mass to individual stones.

The current weight is area × minor axis × constant thickness factor × constant density with a unit conversion. Both positive constants cancel in normalized shares. Test that rescaling either changes total kg while leaving fractions unchanged. Investigate whether error follows aspect ratio, solidity, orientation, segmentation or sieve-boundary proximity. Separate sizing errors from mass errors by checking manual dimensions and outlines first.

Compare M0 count and M1 projected area as diagnostics only, M2 existing geometric mass, M3 particle-specific thickness using image-derived features, and M4 constrained regression only after expansion. Physically measured thickness is a reference, never an unavailable inference input. Use the same eligible cases for each comparison. Report cases where complexity fails to help.

Use pilot dispersion, source diversity and a predefined precision goal to plan additional independent collections. Keep pilot data exploratory. For future modeling, group related lots, specimens, captures, batches and reanalyses before splitting. Freeze train/validation/test identities, fit transforms on training only, select on validation only and evaluate once on untouched data. Check duplicate images, protocol scope and Android/Python parity. No model promotion without separate review.

## T36

**Reproduction and portfolio.** Prepare a short report covering motivation, prior work, apparatus, methods, results, errors, failed attempts, contribution and limitations. Include one traceable worked example, one rejected example, an anonymized data dictionary, environment versions, analysis commands and expected output. Ask another reader to reproduce one table from a clean checkout. Record disagreements. Check current submission instructions before selecting media.

Prepare a captioned 90-second demonstration showing the problem, build process, calibration, outlines, comparison where available and one limitation. Include only authentic, permitted evidence. Label synthetic demonstrations. Describe AI tools, collaborators and personal decisions accurately. Avoid invented user impact, certification or novelty.

Run domain and Python tests, app build and lint, CV, Room, restore, accessibility and UI checks on Pixel 8 Pro and API 29 using test-owned records. Test both photo methods, guide isolation, keyboard/rotation, unknown FM and historical report preservation. Keep the research phone's data intact. Record commit, test counts, skips, APK checksum and limitations. Review metadata, faces, labels, paths, location, source permissions and release file list before approval. No automatic GitHub push, dataset upload or new APK release.

## Pilot recovery

[Recovery and correction](recovery.md) extends T34. T36 now has a [local report generator](../../ml/pilot_report.py) for reviewed practice data. No collection or permission gate has been closed.
