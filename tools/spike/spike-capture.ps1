<#
.SYNOPSIS
  Start or stop the phone-side reference captures for research spikes S2 and S6 (tasks T024, T026).

.DESCRIPTION
  S2: runs s2cap.sh on the phone (dumpsys telephony.registry about every second).
      stop -> specs/001-fb-radio-telemetry/evidence/S2-dumpsys-<stop time>.txt
  S6: records the system event log (logcat -b events) on the phone.
      stop -> evidence/S6-events-<stop time>.txt, keeping only Facebook activity lines (wm_*).
  Both use the phone clock, the same clock as the app's wall_ms column.

.EXAMPLE
  .\tools\spike\spike-capture.ps1 -Spike S2 -Action start
  .\tools\spike\spike-capture.ps1 -Spike S2 -Action stop
#>
param(
    [Parameter(Mandatory = $true)][ValidateSet('S2', 'S6')][string]$Spike,
    [Parameter(Mandatory = $true)][ValidateSet('start', 'stop')][string]$Action
)
$ErrorActionPreference = 'Stop'
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$evidence = Join-Path $PSScriptRoot '..\..\specs\001-fb-radio-telemetry\evidence'
New-Item -ItemType Directory -Force $evidence | Out-Null
$evidence = (Resolve-Path $evidence).Path
$remote = '/data/local/tmp'
# saved files carry the stop time, so a second run never overwrites an earlier one
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
# pkill runs in its own adb shell call, with a [x]yz pattern, so it never kills the shell running it;
# setsid + stdin from /dev/null keep the capture alive after the adb shell session closes

switch ("$Spike-$Action") {
    'S2-start' {
        & $adb push (Join-Path $PSScriptRoot 's2cap.sh') "$remote/s2cap.sh" | Out-Null
        & $adb shell 'pkill -f [s]2cap.sh'
        & $adb shell "rm -f $remote/S2-dumpsys.txt; setsid nohup sh $remote/s2cap.sh > $remote/S2-dumpsys.txt 2>&1 < /dev/null &"
        Write-Host 'S2 capture started on the phone. Now press Start S2 in FbRP Spikes.'
    }
    'S2-stop' {
        & $adb shell 'pkill -f [s]2cap.sh'
        $out = Join-Path $evidence "S2-dumpsys-$stamp.txt"
        & $adb pull "$remote/S2-dumpsys.txt" $out | Out-Null
        Write-Host "Saved $out ($((Get-Item $out).Length) bytes)"
    }
    'S6-start' {
        & $adb shell "pkill -f '[l]ogcat -b events'"
        & $adb shell "rm -f $remote/S6-events.txt; setsid nohup logcat -b events -v epoch -T 1 -f $remote/S6-events.txt > /dev/null 2>&1 < /dev/null &"
        Write-Host 'S6 capture started on the phone. Now press Start S6 in FbRP Spikes.'
    }
    'S6-stop' {
        & $adb shell "pkill -f '[l]ogcat -b events'"
        $tmp = Join-Path $env:TEMP 'S6-events-all.txt'
        & $adb pull "$remote/S6-events.txt" $tmp | Out-Null
        # privacy: keep only Facebook activity lines, drop every other app
        $lines = @(Get-Content $tmp | Where-Object { $_ -match 'wm_' -and $_ -match 'com\.facebook\.(katana|lite)' })
        $out = Join-Path $evidence "S6-events-$stamp.txt"
        [System.IO.File]::WriteAllLines($out, [string[]]$lines)
        Remove-Item $tmp
        Write-Host "Saved $out ($($lines.Count) Facebook lines)"
    }
}
