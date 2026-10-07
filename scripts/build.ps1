param([Parameter(ValueFromRemainingArguments=$true)][string[]]$Tasks)
$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
Set-Location $taskRoot
if (Test-Path "$taskRoot/.tools/jdk-home.txt") { $env:JAVA_HOME = (Get-Content -Raw "$taskRoot/.tools/jdk-home.txt").Trim() }
if (Test-Path "$taskRoot/.tools/android-sdk") { $env:ANDROID_HOME = "$taskRoot/.tools/android-sdk" }
if (-not $Tasks) { $Tasks = @(':core:domain:test', ':app:assembleDebug', ':app:lintDebug') }
& "$taskRoot/gradlew.bat" @Tasks --console=plain
exit $LASTEXITCODE
