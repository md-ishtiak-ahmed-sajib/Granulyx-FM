# Engineering and scientific rules

This is the implementation rulebook for the coarse aggregate MVP. Its requirements do not imply all release gates have passed. [Memory](MEMORY.md) records actual status. [AGENTS.md](../AGENTS.md) remains the canonical agent guidance; this document explains how to apply its scientific constraints.

## Approved technologies and boundaries

- Use Kotlin for Android and domain calculations, Compose Material 3 for UI, CameraX for camera access, Room for structured local records, and Python for research.
- OpenCV is the planned classical image-processing adapter. Add C++/NDK only after profiling, and LiteRT only after a measured need and model validation.
- Use constructor injection and unidirectional screen state. Do not introduce a DI framework just to pass a few dependencies.
- Keep Android, camera, database, and OpenCV types outside `core:model` and `core:domain`. Composables render state and emit events; domain calculations and persistence belong behind interfaces.
- Run full-resolution processing off the UI thread. Support cancellation and release image frames, executors, and native buffers according to their lifecycle.

## Measurement and terminology

Apply the non-negotiable rules in [AGENTS.md](../AGENTS.md): calibrate before physical measurement, separate scientific stages, preserve provenance, and make no unsupported compliance claim.

| Term | Meaning and use |
| --- | --- |
| Coarse aggregate | First material targeted for validation; no material is validated yet. |
| Calibration marker | Known-size DICT_4X4_50 reference on the controlled tray. |
| Pixels/mm | Validated spatial scale; not a substitute for optical resolution or perspective correction. |
| Sieve-bin mass fraction | Fraction of total represented sample mass retained in a sieve interval, including accounting for pan/overflow. |
| Cumulative retained percentage | Sum of mass percentages retained from the largest sieve through the current sieve. |
| FM estimate | Sum of the configured cumulative retained percentages divided by 100; dimensionless. |
| Confidence | Evidence and limitations of quality/calibration/model validation; never an invented probability. |
| Research-only status | Image-derived results have no demonstrated laboratory-equivalent claim. |

- Keep count-based and projected-area distributions explicitly labeled as diagnostics. They cannot silently substitute for sieve-bin mass fractions.
- Keep density, thickness/shape assumptions, physical units, and sieve-size model versions visible in result provenance.
- Missing or unresolved size fractions remain an explicit limitation; never silently renormalize an incomplete distribution into a complete sample claim.

## Naming and API conventions

- Use immutable domain records such as `ParticleMeasurement`, `CalibrationResult`, and `AnalysisResult`. Name units explicitly: `Mm`, `Mm2`, `Px`, and an explicit mass unit.
- Validate finite values, dimensions, image-buffer sizes, positive scales, ordered unique sieve apertures, and non-negative mass at boundaries.
- Pass calibrated physical measurements to domain estimators; use separate pixel/physical representations or an explicit conversion boundary.
- Keep interfaces small. Mark future APIs as proposed in feature documents until implemented; do not describe them as available.

## Error handling

- Block measurement when marker, calibration, perspective, exposure, focus, resolution, framing, or overlap checks make the result unreliable. Do not offer a user override that presents a rejected image as valid.
- Explain what failed, why it affects measurement, and the specific recapture action. Distinguish capture failures, pipeline failures, unsupported models, and storage/export failures.
- Preserve contour rejection reasons and processing warnings. Expose debug images only through an explicit developer setting.
- Missing/untrained/incompatible models must never appear as calibrated predictions. A supported geometric baseline must be labeled with its assumptions and research-only status.

## Versioning and verification

- Record algorithm, size/mass model, dataset, calibration profile, sieve configuration, and data-schema versions or snapshots with results.
- Change versions when measurement behavior or artifact contracts change. Update [Decisions](DECISIONS.md) for scientific assumptions and compatibility decisions.
- Test domain math and units, CV fixtures, Room transactions/migrations, and UI error/cancellation states. Report authored tests separately from tests actually executed.
- Research splits must be enforced at physical sample level. Evaluate held-out source, device, lighting, and operator groups when the dataset supports them.
- A model metadata flag is not evidence that a split was enforced or accuracy measured; preserve the report and dataset provenance.

## Privacy and maintenance

- Keep normal processing offline and images/results in app-controlled storage. Export only on an explicit user action; handle backup/share policy deliberately.
- Do not log raw samples or enable automatic debug exports by default. Missing files and partial saves must be recoverable.
- Update [Memory](MEMORY.md) after implementation turns that change project state, [Tasks](../TASKS.md) for actionable progress, and [Phases](PHASES.md) only when exit criteria are met.
- Never mark a feature complete because a class, screen, or dependency exists. Describe implementation evidence and verification separately.

## Research-library data rules

[Roadmap](FEATURE_ROADMAP.md). Never infer a physical-sample match from an old display label alone. Never count reanalysis as repeatability. Preserve acquisition metadata separately from processing metadata. Lab pan must be supplied, and unknown image pan is never zero. Backup conflicts cannot overwrite existing immutable data; importing a profile never silently activates it. Provisional print readiness is not laboratory validation.

## Cleanup rules

Only explicit selected-item confirmation authorizes cleaner deletion. Never clear the entire cache/files/database tree or saved report artifacts. Reject symlinks/escapes, recheck references and fingerprints, and serialize destructive cleanup against active storage work. Do not delete newest verified backup ties or unknown-date archives. Do not resume deletion automatically after interruption. SAF access is limited to the selected folder; invalid/read-only/unavailable backups remain protected. No measurement/provenance change is allowed.

Validate the AtomicFile journal base, `.new` and `.bak` paths before reading or writing. Failure to record consent stops before removal. If a removal happened but its outcome could not be committed, report it as unconfirmed/UNKNOWN with no claimed byte total; require a fresh scan and confirmation for remaining work. Storage-exhaustion and reboot probes must use the owned emulator and test-owned fixtures, never fill or reboot the user's phone.


## Quick-reference rules

Never use a plate rim/diameter, an unverified print or processing metadata as a substitute for valid marker calibration/acquisition provenance. Quick and tray profiles remain distinct. Reference-dimension checks are input diagnostics, not statistical confidence or guaranteed particle accuracy. Keep unknown fines/pan unknown and FM unavailable. Preserve originals and legacy payloads; use protocol-compatible comparisons/artifacts. [Decisions](DECISIONS.md#quick-photo-protocol-and-compatibility--2026-10-09).
