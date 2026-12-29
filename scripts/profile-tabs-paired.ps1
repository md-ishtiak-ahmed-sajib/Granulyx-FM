param([Parameter(Mandatory=$true)][string]$Serial, [ValidatePattern('^[a-z0-9-]+$')][string]$EvidenceName = 'paired', [ValidateSet('default','speed')][string]$Compilation = 'default', [ValidateRange(1,64)][int]$Cycles = 8, [string]$BeforeApk)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskAdb = Join-Path $taskRoot '.tools/android-sdk/platform-tools/adb.exe'
$taskBefore = if($BeforeApk) { (Resolve-Path -LiteralPath $BeforeApk).Path } else { Join-Path $taskRoot 'output/apk/granulyx-fm-storage-cleaner-debug.apk' }
$taskAfter = Join-Path $taskRoot 'app/build/outputs/apk/debug/app-debug.apk'
$taskTests = Join-Path $taskRoot 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'
$taskOutput = Join-Path $taskRoot "output/remaining-verification/$EvidenceName"
if ((& $taskAdb -s $Serial get-state 2>$null) -ne 'device') { throw 'Connect and authorize the selected device before profiling.' }
foreach($taskArtifact in @($taskBefore,$taskAfter,$taskTests)) { if(-not (Test-Path -LiteralPath $taskArtifact -PathType Leaf)) { throw "Missing APK: $taskArtifact" } }
New-Item -ItemType Directory -Path $taskOutput -Force | Out-Null
$taskStayOn = (& $taskAdb -s $Serial shell settings get global stay_on_while_plugged_in).Trim()
$taskResults = @{before=@(); after=@()}
try {
    & $taskAdb -s $Serial shell input keyevent KEYCODE_WAKEUP
    & $taskAdb -s $Serial shell svc power stayon usb
    & $taskAdb -s $Serial install -r $taskTests
    if($LASTEXITCODE -ne 0) { throw 'Test APK installation failed.' }
    # Alternate order to avoid attributing device warming to only the second APK.
    foreach($taskRun in @('before-1','after-1','after-2','before-2','before-3','after-3')) {
        $taskKind = $taskRun.Split('-')[0]
        $taskApk = if($taskKind -eq 'before') { $taskBefore } else { $taskAfter }
        & $taskAdb -s $Serial install -r $taskApk
        if($LASTEXITCODE -ne 0) { throw 'APK installation failed.' }
        if($Compilation -eq 'speed') {
            & $taskAdb -s $Serial shell cmd package compile -f -m speed com.granulyx.fm > "$taskOutput/paired-$taskRun-compilation.txt"
            if($LASTEXITCODE -ne 0 -or (Get-Content -Raw "$taskOutput/paired-$taskRun-compilation.txt") -notmatch 'Success') { throw 'Controlled ART compilation failed.' }
        }
        & $taskAdb -s $Serial shell dumpsys thermalservice > "$taskOutput/paired-$taskRun-thermal.txt"
        & $taskAdb -s $Serial shell am instrument -w -r -e class com.granulyx.fm.UiTabBenchmarkInstrumentedTest -e uiProfileLabel "paired-$taskRun" -e uiProfileRuns 1 -e uiProfileCycles $Cycles com.granulyx.fm.test/androidx.test.runner.AndroidJUnitRunner *> "$taskOutput/paired-$taskRun-test.txt"
        $taskLog = Get-Content -Raw "$taskOutput/paired-$taskRun-test.txt"
        if($taskLog -notmatch 'OK \(1 test\)' -or $taskLog -match 'FAILURES|Process crashed') { throw "Profiling failed: $taskRun" }
        & $taskAdb -s $Serial exec-out run-as com.granulyx.fm cat "files/verification/ui-profile-paired-$taskRun.json" > "$taskOutput/paired-$taskRun.json"
        & $taskAdb -s $Serial exec-out run-as com.granulyx.fm cat "files/verification/ui-gfx-paired-$taskRun-1.txt" > "$taskOutput/paired-$taskRun-gfx.txt"
        $taskSample = (Get-Content -Raw "$taskOutput/paired-$taskRun.json" | ConvertFrom-Json).runs[0]
        $taskSample | Add-Member -NotePropertyName pair -NotePropertyValue ([int]$taskRun.Split('-')[1])
        $taskResults[$taskKind] += $taskSample
    }
    $taskBeforeMedian=($taskResults.before.gfx_missed_percent | Sort-Object)[1]
    $taskAfterMedian=($taskResults.after.gfx_missed_percent | Sort-Object)[1]
    $taskStalls=($taskResults.before.main_work_over_100ms + $taskResults.after.main_work_over_100ms | Measure-Object -Sum).Sum
    $taskNoRegression=$taskAfterMedian -le $taskBeforeMedian
    @{before_apk_sha256=(Get-FileHash $taskBefore -Algorithm SHA256).Hash.ToLower(); after_apk_sha256=(Get-FileHash $taskAfter -Algorithm SHA256).Hash.ToLower(); order=@('B1','A1','A2','B2','B3','A3'); compilation=$Compilation; theme='LIGHT'; reports=500; switches_per_run=($Cycles*4); pause_ms=100; warm_cycles=2; before=$taskResults.before; after=$taskResults.after; before_median_percent=$taskBeforeMedian; after_median_percent=$taskAfterMedian; improved_median=($taskAfterMedian -lt $taskBeforeMedian); no_median_regression=$taskNoRegression; main_stalls_over_100ms=$taskStalls; yellow_refresh_gate_passed=($taskNoRegression -and $taskStalls -eq 0)} | ConvertTo-Json -Depth 5 | Set-Content "$taskOutput/paired-performance.json"
} finally {
    & $taskAdb -s $Serial install -r $taskAfter
    & $taskAdb -s $Serial shell settings put global stay_on_while_plugged_in $taskStayOn
}
