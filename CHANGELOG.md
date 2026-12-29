# Granulyx FM release history

## [v0.1.1 — Research pilot and recovery](https://github.com/md-ishtiak-ahmed-sajib/Granulyx-FM/releases/tag/v0.1.1)

Open **History → Research pilot** on Android 10 or later.

- Preview practice worksheets from manual or CSV input. Record rejected attempts and compare compatible visible coarse fractions.
- Export and restore pilot JSON with conflict checks. Correct photo links with a reason and preserve prior entries in the audit history.
- Reproduce the [synthetic example](docs/research/practice-report.md) with Python, generate a local report and check flat-reference observations.
- Review [test results](docs/VALIDATION.md#pilot-recovery-verification) and [recovery instructions](docs/research/recovery.md). The software and documentation are now under the [MIT License](LICENSE).

**Before updating**, back up the library and export pilot JSON separately if you used a private pilot build. Restore the library first. Do not uninstall if Android reports a signature mismatch before securing your records.

The debug-signed APK retains Android version name 0.1.0. Its SHA-256 is `926e0781281d53394987896a5ca68e0fa2d638da9171f09397bab3f3e7c95124`. The GitHub tag distinguishes this release from the original. Laboratory approval and physical accuracy validation are pending. Neither photo method provides FM.

## [v0.1.0 — Initial Android research build](https://github.com/md-ishtiak-ahmed-sajib/Granulyx-FM/releases/tag/v0.1.0)

Introduced controlled-tray and experimental quick-photo workflows, particle inspection, saved reports and offline exports.
