# Export

Requirement: FR-09 in [PRD](../PRD.md). Work: [T09](../../TASKS.md#t09). Related: [Results](results.md), [History](history.md), [Dataset](../DATASET.md).

## Purpose and user flow

Let the user deliberately export a saved result as CSV, complete JSON, a photograph/report ZIP bundle or a paginated PDF report. Export is separate from research-side lab-data import. Settings exports the selected printable tray PDF.

## Inputs and outputs

Inputs: a complete saved result, export format/version, and user-chosen destination. Output: a file/URI with reported values, units, method, confidence limitations, research-only status, and audit provenance, or a recoverable export error.

CSV includes report schema, IDs/time, algorithm/model/dataset/profile, coverage/method/scope/research status, aperture in mm, estimated mass in kg, retained/cumulative/passing percentages and FM availability/reason. Unknown values are empty fields; pan is literal `pan`. JSON/ZIP preserve the complete schema-v2 result, image references and original source hash.

## Interfaces and ownership

Pure `ReportExporter.csv` and `ReportJson` serialize saved domain values. `GranulyxViewModel.export` handles explicit Storage Access Framework destinations on an IO dispatcher; ZIP includes report.json and saved image files. `ResearchPdfExporter` uses Android PdfDocument to present the saved table, logarithmic curve, assumptions, calibration, provenance and limitations without re-estimation.

PDF uses readable pagination and wraps long identifiers. The table and curve use the saved sieve rows; original full particle provenance remains in JSON/ZIP. Research-only status appears in both the content and page footer.

## Failure states

Handle cancelled selection/share, unavailable destination, insufficient space, write failure, incomplete legacy result, and invalid schema/units. Do not announce success until writing completes, and do not alter saved test data to recover from an export failure.

## Persistence impact

Exports are opt-in; user-selected copies are separate from app-owned originals. Only the explicitly selected ZIP includes raw photographs. Nothing uploads automatically. User-cancelled document selection is a no-op. Write failure leaves the original saved result intact and may leave a partial file at the destination; the user can discard or retry that copy.

## Validation

- EXP-1: Parse exported CSV back and compare numeric values, missing FM state, units, and provenance with the saved fixture.
- EXP-2: Test locale-independent numbers, quoted text/commas/newlines, and spreadsheet formula-like user metadata as safe text.
- EXP-3: Cancellation/write errors do not corrupt the original result or leave false success UI.
- EXP-4: When PDF is added, render and inspect tables, curves, pagination, and disclaimer readability with long/short reports.

## Current and future status

CSV/JSON/ZIP and PDF report export are implemented. Kotlin tests cover locale/escaping/unknown values; Pixel workflow tests exercise saved-record exports and PDF readability. Rendered PDF review and any remaining device checks are recorded in [Memory](../MEMORY.md). Tray PDFs are bundled and physically unverified until printed and measured.
