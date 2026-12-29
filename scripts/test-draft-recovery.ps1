param([Parameter(Mandatory=$true)][string]$Serial)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskAdb = Join-Path $taskRoot '.tools/android-sdk/platform-tools/adb.exe'
if (-not (Test-Path $taskAdb)) { $taskAdb = 'adb' }
$taskEvidence = Join-Path $taskRoot 'output/research-features'
New-Item -ItemType Directory -Force -Path $taskEvidence | Out-Null
$taskStayOn = (& $taskAdb -s $Serial shell settings get global stay_on_while_plugged_in).Trim()
function Invoke-DraftProbe([string]$Action) {
    $taskOutput = & $taskAdb -s $Serial shell am instrument -w -r -e class com.granulyx.fm.DraftProcessInstrumentedTest -e probeAction $Action com.granulyx.fm.test/androidx.test.runner.AndroidJUnitRunner
    $taskOutput | Tee-Object -FilePath (Join-Path $taskEvidence "$Serial-$Action.log")
    if (($taskOutput -join "`n") -notmatch 'OK \(1 test\)') { throw "Draft probe failed: $Action. Inspect evidence before retrying; preserve real sessions." }
}
try {
    & $taskAdb -s $Serial shell input keyevent KEYCODE_WAKEUP
    & $taskAdb -s $Serial shell wm dismiss-keyguard
    & $taskAdb -s $Serial shell svc power stayon usb
    foreach ($taskPhase in @('completed','processing','partial')) {
        Invoke-DraftProbe "seed-$taskPhase"
        & $taskAdb -s $Serial shell am force-stop com.granulyx.fm
        & $taskAdb -s $Serial shell am start -W -n com.granulyx.fm/.MainActivity
        Invoke-DraftProbe "check-$taskPhase"
    }
} finally {
    if ($taskStayOn -match '^\d+$') { & $taskAdb -s $Serial shell settings put global stay_on_while_plugged_in $taskStayOn }
}
