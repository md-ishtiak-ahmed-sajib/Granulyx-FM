param([Parameter(Mandatory=$true)][string]$Serial, [switch]$RebootOwnedEmulator)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskAdb = Join-Path $taskRoot '.tools/android-sdk/platform-tools/adb.exe'
$taskPackage = 'com.granulyx.fm.data.test'
if ($RebootOwnedEmulator -and $Serial -ne 'emulator-5554') { throw 'Reboot is limited to the owned Granulyx API 29 emulator.' }
if ($RebootOwnedEmulator -and (& $taskAdb -s $Serial emu avd name)[0].Trim() -ne 'Granulyx_API_29') { throw 'The connected AVD is not the owned Granulyx test emulator.' }
$taskToken = [guid]::NewGuid().ToString()
$taskOutput = Join-Path $taskRoot 'output/remaining-verification'
New-Item -ItemType Directory -Path $taskOutput -Force | Out-Null
$taskKind = if ($RebootOwnedEmulator) { 'reboot' } else { 'force-stop' }
$taskPrefix = Join-Path $taskOutput "$Serial-cleaner-$taskKind"
$taskSeed = Start-Process -FilePath $taskAdb -ArgumentList '-s',$Serial,'shell','am','instrument','-w','-r','-e','class','com.granulyx.fm.data.CleanerProcessInstrumentedTest','-e','cleanerProcessAction','seed','-e','cleanerProcessToken',$taskToken,"$taskPackage/androidx.test.runner.AndroidJUnitRunner" -PassThru -WindowStyle Hidden -RedirectStandardOutput "$taskPrefix-seed.txt" -RedirectStandardError "$taskPrefix-seed.stderr.txt"
$taskCheckpoint = $false
try {
    $taskDeadline = [DateTime]::UtcNow.AddSeconds(35)
    while ([DateTime]::UtcNow -lt $taskDeadline) {
        $taskValue = (& $taskAdb -s $Serial shell run-as $taskPackage cat files/cleaner-stress-documents/checkpoint 2>$null) -join ''
        if ($taskValue.Trim() -eq 'old.zip') { $taskCheckpoint = $true; break }
        if ($taskSeed.HasExited) { throw "Seed exited before checkpoint. Inspect $taskPrefix-seed.txt" }
        Start-Sleep -Milliseconds 250
    }
    if (-not $taskCheckpoint) { throw 'Test provider never reached its deletion checkpoint.' }
    if ($RebootOwnedEmulator) {
        & $taskAdb -s $Serial reboot
        & $taskAdb -s $Serial wait-for-device
        $taskDeadline = [DateTime]::UtcNow.AddSeconds(60)
        while ((& $taskAdb -s $Serial shell getprop sys.boot_completed).Trim() -ne '1') {
            if ([DateTime]::UtcNow -gt $taskDeadline) { throw 'Owned emulator did not restart.' }
            Start-Sleep -Milliseconds 500
        }
        & $taskAdb -s $Serial root
        & $taskAdb -s $Serial wait-for-device
        & $taskAdb -s $Serial shell stop
        Start-Sleep -Seconds 2
        & $taskAdb -s $Serial shell start
        $taskDeadline = [DateTime]::UtcNow.AddSeconds(60)
        while ((& $taskAdb -s $Serial shell service check activity) -notmatch ': found\s*$') {
            if ([DateTime]::UtcNow -gt $taskDeadline) { throw 'Owned emulator activity service is unavailable.' }
            Start-Sleep -Milliseconds 500
        }
        Start-Sleep -Seconds 2
    } else { & $taskAdb -s $Serial shell am force-stop $taskPackage }
    & $taskAdb -s $Serial shell am instrument -w -r -e class com.granulyx.fm.data.CleanerProcessInstrumentedTest -e cleanerProcessAction check -e cleanerProcessToken $taskToken "$taskPackage/androidx.test.runner.AndroidJUnitRunner" *> "$taskPrefix-check.txt"
    $taskResult = Get-Content -Raw "$taskPrefix-check.txt"
    if ($taskResult -notmatch 'OK \(1 test\)' -or $taskResult -match 'FAILURES|Process crashed') { throw 'Interrupted-cleanup recovery failed. Inspect the check log.' }
    @{ serial=$Serial; interruption=$taskKind; token=$taskToken; checkpoint='old.zip removed before outcome commit'; automatic_resumption=$false; missing_item_status='UNKNOWN'; remaining_file_preserved=$true; newest_backup_preserved=$true; fresh_confirmation_required=$true; user_app_force_stopped=$false } | ConvertTo-Json | Set-Content "$taskPrefix.json"
} finally {
    if (-not $taskSeed.HasExited) { & $taskAdb -s $Serial shell am force-stop $taskPackage; $taskSeed.WaitForExit(5000) | Out-Null }
}
