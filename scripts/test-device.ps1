param(
    [Parameter(Mandatory=$true)][string]$Serial,
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
$env:ANDROID_SERIAL = $Serial
$taskAdb = Join-Path (Split-Path -Parent $PSScriptRoot) '.tools/android-sdk/platform-tools/adb.exe'
if (-not (Test-Path $taskAdb)) { $taskAdb = 'adb' }
$taskConnection = (& $taskAdb -s $Serial get-state 2>$null)
if ($LASTEXITCODE -ne 0 -or $taskConnection -ne 'device') { throw 'The selected device is not connected to ADB. Reconnect and authorize USB debugging.' }
& $taskAdb -s $Serial shell input keyevent KEYCODE_WAKEUP
& $taskAdb -s $Serial shell wm dismiss-keyguard
$taskPolicy = & $taskAdb -s $Serial shell dumpsys window policy
if ($taskPolicy -match '^\s+showing=true\s*$') { throw 'Unlock the selected device before running camera/Compose tests.' }
$taskStayOn = (& $taskAdb -s $Serial shell settings get global stay_on_while_plugged_in).Trim()
$taskList = @(':core:domain:test', ':core:cv:connectedDebugAndroidTest', ':core:data:connectedDebugAndroidTest', ':app:connectedDebugAndroidTest', ':app:assembleDebug', ':app:lintDebug', "-Pandroid.injected.device.serial=$Serial", '-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true')
if ($Offline) { $taskList += '--offline' }
try {
    & $taskAdb -s $Serial shell svc power stayon usb
    & "$PSScriptRoot/build.ps1" @taskList
    $taskExit = $LASTEXITCODE
} finally {
    if ($taskStayOn -match '^\d+$') { & $taskAdb -s $Serial shell settings put global stay_on_while_plugged_in $taskStayOn }
}
exit $taskExit
