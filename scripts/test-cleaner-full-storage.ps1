param([ValidateSet('emulator-5554')][string]$Serial = 'emulator-5554')
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskAdb = Join-Path $taskRoot '.tools/android-sdk/platform-tools/adb.exe'
if ((& $taskAdb -s $Serial shell getprop ro.kernel.qemu).Trim() -ne '1') { throw 'Storage faults are limited to the owned Android emulator.' }
if ((& $taskAdb -s $Serial emu avd name)[0].Trim() -ne 'Granulyx_API_29') { throw 'The connected AVD is not the owned Granulyx test emulator.' }
$taskPath='/data/user/0/com.granulyx.fm.data.test/files/cleaner-full-journal'
$taskEnforce=(& $taskAdb -s $Serial shell getenforce).Trim()
$taskMounted=$false
$taskRemoved=$false
try {
    & $taskAdb -s $Serial shell mkdir -p $taskPath
    & $taskAdb -s $Serial shell setenforce 0
    & $taskAdb -s $Serial shell mount -t tmpfs -o size=64k,mode=0777 tmpfs $taskPath
    if($LASTEXITCODE -ne 0) { throw 'Cannot mount the isolated test filesystem.' }
    $taskMounted=$true
    & $taskAdb -s $Serial shell mkdir "$taskPath/cleaner-state"
    & $taskAdb -s $Serial shell chmod 777 "$taskPath/cleaner-state"
    & $taskAdb -s $Serial shell touch "$taskPath/owned-avd"
    & $taskAdb -s $Serial shell dd if=/dev/zero "of=$taskPath/reserved" bs=4096 count=16
    & $taskAdb -s $Serial shell df $taskPath > "$taskRoot/output/remaining-verification/api29-full-filesystem.txt"
    & $taskAdb -s $Serial shell am instrument -w -r -e class com.granulyx.fm.data.CleanerFullStorageInstrumentedTest -e cleanerFullFilesystem owned-avd com.granulyx.fm.data.test/androidx.test.runner.AndroidJUnitRunner *> "$taskRoot/output/remaining-verification/api29-enospc-final.txt"
    $taskResult = Get-Content -Raw "$taskRoot/output/remaining-verification/api29-enospc-final.txt"
    if($taskResult -notmatch 'OK \(2 tests\)' -or $taskResult -match 'FAILURES|Process crashed') { throw 'Bounded-filesystem cleanup checks failed.' }
} finally {
    if($taskMounted) { & $taskAdb -s $Serial shell umount $taskPath; $taskRemoved=($LASTEXITCODE -eq 0) }
    & $taskAdb -s $Serial shell rmdir $taskPath
    if($taskEnforce -eq 'Enforcing') { & $taskAdb -s $Serial shell setenforce 1 }
    @{ isolated_filesystem_kb=64; phone_storage_filled=$false; selinux_before=$taskEnforce; selinux_after=(& $taskAdb -s $Serial shell getenforce).Trim(); mount_removed=$taskRemoved } | ConvertTo-Json | Set-Content "$taskRoot/output/remaining-verification/api29-enospc-settings.json"
}
