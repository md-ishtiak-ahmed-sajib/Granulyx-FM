# Research features verification matrix

This matrix supplements the [84 feature acceptance IDs](PRD.md#features-110-requirements), existing [UI matrix](ui-verification.md), and eleven [contextual guide checks](screen-tour-verification.md). IDs describe requirements; the count does not mean all physical/manual gates passed. [Memory](MEMORY.md) records final commands/artifacts.

| Work | Implemented path and automated evidence | Remaining gate |
| --- | --- | --- |
| T18 / LAB | Manual/CSV units, all-bin/pan validation, specimen match, exclusions, common-coarse retained/cumulative arithmetic, immutable revisions and preview configuration | Actual paired specimens and error/curve review |
| T19 / DRAFT | Atomic journal, durable source, fresh ViewModel/completed hash, interrupted restart, partial rejection, unreadable-journal preservation and explicit discard | Reboot/low-space, Save interruption at every publication boundary |
| T20 / SAMPLE | Unique project labels, UUIDs, lock at capture, repeat selection, immutable report identity | Ambiguous human specimen matching remains user responsibility |
| T21 / LIVE | Shared viewport/crop, known transforms at 0/90/180/270, actual corner detection, independent preview focus/exposure, stale reset, single native preview/focus | Physical marker alignment, lens/range/exposure hardware review |
| T22 / PART | Polygon selection, bounded decode, EXIF Original separation, particle list/details | Full TalkBack and dense-specimen zoom/pan selection/performance |
| T23 / REPEAT | Mean/sample SD/range, scope/version/assumption compatibility, same-photo/hash rejection, unknown omission | Actual repeatability by phone/source/operator |
| T24 / BACKUP | Saved-library/legacy/reference round trips, duplicates/conflicts, unsafe path/unlisted entry rejection, hash/provenance checks, atomic merge/startup cleanup | All interrupted merge boundaries, disk exhaustion |
| T25 / TRAY | ±1% inclusive ruler boundaries, no automatic confirmation, matching profile/background, calibrated reference endpoints/source | Physical ruler readings and independent planar reference accuracy |
| T26 / PROJ | Project/sample grouping, editable notes, immutable capture snapshots, history filtering | Full large-content/TalkBack review |
| T27 / REAN | Source hash, recorded assumptions, acquisition vs processing metadata, parent families, immutable old report, Python source/run identities | Long-running cancellation/storage failure matrix and actual-data accuracy |

## Device execution

Full suite commands select an authorized serial and preserve installed APKs/data. Test fixtures use owned UUIDs and a clearly named synthetic verification; they never confirm a user's physical print. API 29 excludes hardware high-resolution JPEG capture and runs native permission denial separately. Explicit draft probes seed a synthetic journal, force-stop/relaunch, then validate/clean up in a new process. A normal test run skips these probes.

Final execution counts, screenshots, signature/native checks and APK SHA-256 belong in [Validation](VALIDATION.md) and [Memory](MEMORY.md), with no laboratory-equivalent claim. No actual lab pairs/annotated stones or physical print have been supplied.
