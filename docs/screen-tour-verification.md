# Contextual-tour verification — T17

The Settings and Capture guides highlight real controls. This matrix is separate from the existing 44 feature acceptance IDs and [premium UI matrix](ui-verification.md). Software checks do not establish physical/laboratory accuracy. See [tasks](../TASKS.md#t17) and [simple instructions](user-guide.md#settings-guide).

| ID | Requirement | Evidence / remaining check |
| --- | --- | --- |
| CT-01 | Ten Settings, four setup and five camera steps; correct target, Back/Next/Skip/Finish, replay | `ScreenTourInstrumentedTest`, `ScreenTourStateInstrumentedTest`; device execution recorded in Memory |
| CT-02 | Independent Start/Skip flags, original demo flag retained, preference failures usable | Real DataStore round trips/fresh controllers and failing preference fake |
| CT-03 | Bounds/auto-scroll/reflow, stable IDs, activity recreation and draft retention | All target checks, IME/recreation, 320 dp/200%, wide rail and short-landscape hosts; keyboard-aware shell sizing and a side coach preserve actual camera preview height in landscape |
| CT-04 | Optional reading changes no scientific settings, photos/history/unsaved report or permissions | File hashes/settings/history snapshots, unsaved fixture workflow, denied-permission AVD case |
| CT-05 | Normal deliberate edits, invalid Save retains draft, saved tray export/mismatch warning | Real appearance/background/density/thickness controls, invalid constructor rejection, actual saved variant |
| CT-06 | External picker/permission and priority dialogs pause; flow departure/capture close guidance | Real cancelled tray picker plus state-machine checks; native permission-denial result tested separately on API 29; higher-priority-dialog traversal remains manual |
| CT-07 | Setup prerequisites preserved; Finish needs no photo; Continue enters Camera | Blank ID/unverified tray and normal enabled Continue checks |
| CT-08 | Single PreviewView, real focus taps/accessible focus request, actual live checks, disabled capture | Native preview identity across steps, touch/semantic focus feedback, marker-missing gate; printed-tray capture remains physical gate |
| CT-09 | Missing permission/camera/targets leave Next/Finish usable | Owned API 29 AVD denied-permission case and unavailable-target explanation; hardware camera-failure manual injection remains open |
| CT-10 | Theme/reduced motion, reachable 48 dp controls, accessible target/panel, unrelated controls hidden | Light/dark/standard/reduced/200% host checks, semantics and actual rotation/restored draft; full TalkBack traversal remains a manual release check |
| CT-11 | Existing scientific, storage, navigation, premium, demo and export behavior retained | Domain/CV/storage/app suites, build/lint/docs; executed totals in Memory/Validation |

## Reproduction

Use `scripts/test-device.ps1 -Serial YOUR_AUTHORIZED_SERIAL -Offline` for the full Pixel suite with an unlocked device. Contextual classes are `ScreenTourInstrumentedTest` and `ScreenTourStateInstrumentedTest`. `ScreenTourPermissionInstrumentedTest` is intentionally skipped on a granted device; run it separately on the owned API 29 AVD after revoking that AVD's camera grant. Do not revoke the user's phone permission or clear app data.

The API 29 app selection excludes hardware JPEG capture and the denied-permission case while running the ordinary granted-camera/UI suites. Run the permission case separately. Tests preserve settings, appearance and invitation flags, remove only test-created captures/reports and retain installed APKs. Fresh domain execution, lint and documentation checks complement the device XML. Evidence/screenshots live in ignored `output/screen-tours/`.

Executed: Pixel app 32 passed/one intentional permission skip, then eleven guide/navigation subset checks; API 29 app 31 plus its native permission-denial check passed. Existing CV/storage are seven/three on each device; fresh domain is fifteen. The owned cold-boot AVD needed its framework restarted after heap-property initialization; [Memory](MEMORY.md#screen-guides-increment--2026-10-08) records this setup. Debug APK, signature/native alignment, lint (zero errors/17 existing warnings) and documentation checks pass. See [delivery evidence](VALIDATION.md#screen-guides-evidence--2026-10-08).

## Release review still required

Complete manual TalkBack order/focus announcements, prolonged camera/lifecycle interaction, permission grant/permanent-denial recovery, camera-unavailable injection and higher-priority-dialog traversal. Test real marker-seen capture with a physically measured tray. Broader process-death/storage/16 KB runtime/performance and paired laboratory validation remain in [T12](../TASKS.md#t12) and [Validation](VALIDATION.md).
