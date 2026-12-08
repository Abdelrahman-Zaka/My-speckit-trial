<#
.SYNOPSIS
  Copy the app's spike logs (files/spike/*.log, app-private) from the phone to
  specs/001-fb-radio-telemetry/evidence/ using run-as (debug build only).

.EXAMPLE
  .\tools\spike\pull-spike-logs.ps1           # copy all logs
  .\tools\spike\pull-spike-logs.ps1 -Clear    # copy, then delete them from the phone
#>
param([switch]$Clear)
$ErrorActionPreference = 'Stop'
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$pkg = 'com.example.fbradioprobe'
$evidence = Join-Path $PSScriptRoot '..\..\specs\001-fb-radio-telemetry\evidence'
New-Item -ItemType Directory -Force $evidence | Out-Null
$evidence = (Resolve-Path $evidence).Path

$names = & $adb shell run-as $pkg ls files/spike 2>$null | ForEach-Object { $_.Trim() } | Where-Object { $_ -like '*.log' }
if (-not $names) { Write-Host 'No spike logs on the phone.'; exit 0 }
foreach ($n in $names) {
    $lines = & $adb exec-out run-as $pkg cat "files/spike/$n"
    $out = Join-Path $evidence $n
    [System.IO.File]::WriteAllLines($out, [string[]]$lines)
    Write-Host "pulled $n ($($lines.Count) lines)"
}
if ($Clear) {
    & $adb shell "run-as $pkg sh -c 'rm -f files/spike/*.log'"
    Write-Host 'Deleted the logs from the phone.'
}
