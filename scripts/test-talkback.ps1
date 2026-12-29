param([Parameter(Mandatory=$true)][string]$Serial, [ValidatePattern('^[a-z0-9-]+$')][string]$EvidenceName)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskAdb = Join-Path $taskRoot '.tools/android-sdk/platform-tools/adb.exe'
$taskOutput = if($EvidenceName) { Join-Path $taskRoot "output/remaining-verification/$EvidenceName" } else { Join-Path $taskRoot 'output/remaining-verification' }
New-Item -ItemType Directory -Path $taskOutput -Force | Out-Null
$taskOriginal = @{}
foreach($taskKey in @('enabled_accessibility_services','accessibility_enabled','touch_exploration_enabled')) { $taskOriginal[$taskKey] = (& $taskAdb -s $Serial shell settings get secure $taskKey).Trim() }
$taskStayOn = (& $taskAdb -s $Serial shell settings get global stay_on_while_plugged_in).Trim()
$taskService = 'com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService'
try {
    & $taskAdb -s $Serial shell input keyevent KEYCODE_WAKEUP
    & $taskAdb -s $Serial shell svc power stayon usb
    $taskServices = $taskOriginal.enabled_accessibility_services
    if ($taskServices -eq 'null') { $taskServices = '' }
    if ($taskServices -notlike "*$taskService*") { $taskServices = (@($taskServices,$taskService) | Where-Object { $_ }) -join ':' }
    & $taskAdb -s $Serial shell settings put secure enabled_accessibility_services $taskServices
    & $taskAdb -s $Serial shell settings put secure accessibility_enabled 1
    Start-Sleep -Seconds 3
    & $taskAdb -s $Serial shell am instrument -w -r -e class com.granulyx.fm.TalkBackInstrumentedTest -e realTalkBack true com.granulyx.fm.test/androidx.test.runner.AndroidJUnitRunner *> "$taskOutput/$Serial-talkback.txt"
    $taskText = Get-Content -Raw "$taskOutput/$Serial-talkback.txt"
    if($taskText -notmatch 'OK \(1 test\)' -or $taskText -match 'FAILURES|Process crashed') { throw 'Real TalkBack focus/action test failed. See the retained log.' }
    & $taskAdb -s $Serial exec-out run-as com.granulyx.fm cat files/verification/talkback.json > "$taskOutput/$Serial-talkback.json"
} finally {
    foreach($taskKey in $taskOriginal.Keys) {
        if($taskOriginal[$taskKey] -eq 'null') { & $taskAdb -s $Serial shell settings delete secure $taskKey }
        else { & $taskAdb -s $Serial shell settings put secure $taskKey $taskOriginal[$taskKey] }
    }
    & $taskAdb -s $Serial shell settings put global stay_on_while_plugged_in $taskStayOn
    $taskRestored = @{}
    foreach($taskKey in $taskOriginal.Keys) { $taskRestored[$taskKey] = (& $taskAdb -s $Serial shell settings get secure $taskKey).Trim() }
    @{ before=$taskOriginal; after=$taskRestored; settings_restored=($taskOriginal.Keys | Where-Object { $taskOriginal[$_] -ne $taskRestored[$_] }).Count -eq 0 } | ConvertTo-Json -Depth 3 | Set-Content "$taskOutput/$Serial-talkback-settings.json"
}
