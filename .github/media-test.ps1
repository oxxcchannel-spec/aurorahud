# Checks the bridge on a real Windows: plays a generated track with metadata and reads it back.
$ErrorActionPreference = 'Continue'
$f = "$env:TEMP\t.wav"
$sr = 22050; $n = $sr * 20; $ms = New-Object IO.MemoryStream; $w = New-Object IO.BinaryWriter($ms)
$w.Write([Text.Encoding]::ASCII.GetBytes('RIFF')); $w.Write([int](36 + $n * 2)); $w.Write([Text.Encoding]::ASCII.GetBytes('WAVEfmt ')); $w.Write([int]16); $w.Write([int16]1); $w.Write([int16]1); $w.Write([int]$sr); $w.Write([int]($sr * 2)); $w.Write([int16]2); $w.Write([int16]16); $w.Write([Text.Encoding]::ASCII.GetBytes('data')); $w.Write([int]($n * 2))
$buf = New-Object byte[] ($n * 2); for ($i = 0; $i -lt $n; $i += 1) { $v = [int16](8000 * [Math]::Sin($i * 0.12)); $buf[2 * $i] = $v -band 255; $buf[2 * $i + 1] = ($v -shr 8) -band 255 }
$w.Write($buf); [IO.File]::WriteAllBytes($f, $ms.ToArray())
$player = @'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
[void][Windows.Media.Playback.MediaPlayer, Windows.Media.Playback, ContentType = WindowsRuntime]
[void][Windows.Media.Core.MediaSource, Windows.Media.Core, ContentType = WindowsRuntime]
[void][Windows.Media.MediaPlaybackStatus, Windows.Media, ContentType = WindowsRuntime]
[void][Windows.Media.SystemMediaTransportControlsTimelineProperties, Windows.Media, ContentType = WindowsRuntime]
$p = New-Object Windows.Media.Playback.MediaPlayer
$p.CommandManager.IsEnabled = $false
$c = $p.SystemMediaTransportControls
$c.IsEnabled = $true; $c.IsPlayEnabled = $true; $c.IsPauseEnabled = $true; $c.IsNextEnabled = $true
$d = $c.DisplayUpdater; $d.Type = [Windows.Media.MediaPlaybackType]::Music; $d.MusicProperties.Title = 'Test Song'; $d.MusicProperties.Artist = 'Aurora'; $d.Update()
$t = New-Object Windows.Media.SystemMediaTransportControlsTimelineProperties
$t.StartTime = [TimeSpan]::Zero; $t.EndTime = [TimeSpan]::FromSeconds(200); $t.Position = [TimeSpan]::FromSeconds(42); $c.UpdateTimelineProperties($t)
$c.PlaybackStatus = [Windows.Media.MediaPlaybackStatus]::Playing
Start-Sleep 40
'@
Set-Content "$env:TEMP\player.ps1" $player
$pl = Start-Process powershell -PassThru -ArgumentList '-NoProfile', '-STA', '-ExecutionPolicy', 'Bypass', '-File', "$env:TEMP\player.ps1"
Start-Sleep 6
$si = New-Object Diagnostics.ProcessStartInfo 'powershell', "-NoProfile -NonInteractive -ExecutionPolicy Bypass -File src/main/resources/assets/aurorahud/media/media.ps1 -GamePid $PID"
$si.WorkingDirectory = (Get-Location).Path
$si.RedirectStandardInput = $true; $si.RedirectStandardOutput = $true; $si.RedirectStandardError = $true; $si.UseShellExecute = $false
$p = [Diagnostics.Process]::Start($si)
$err = $p.StandardError.ReadToEndAsync()
$p.StandardInput.WriteLine('SRC|any'); $p.StandardInput.Flush()
$t = [Diagnostics.Stopwatch]::StartNew(); $lines = @(); $sent = $false
$task = $p.StandardOutput.ReadLineAsync()
while ($t.Elapsed.TotalSeconds -lt 18) {
  if ($task.Wait(500)) { if ($task.Result -eq $null) { 'EOF'; break }; $lines += $task.Result; $task = $p.StandardOutput.ReadLineAsync() }
  if (-not $sent -and $t.Elapsed.TotalSeconds -gt 9) { $sent = $true; $p.StandardInput.WriteLine('SEEK|5000'); $p.StandardInput.WriteLine('TOGGLE'); $p.StandardInput.Flush() }
}
$p.StandardInput.Close(); if (-not $p.WaitForExit(5000)) { 'DID NOT EXIT ON CLOSE'; $p.Kill() } else { 'exits when the game closes: ok' }
"levels: $(@($lines | ? { $_ -like 'L|*' }).Count)"
$lines | ? { $_ -notlike 'L|*' } | % { if ($_.Length -gt 160) { $_.Substring(0, 160) } else { $_ } } | Select-Object -First 60
'--- stderr'; $err.Result
try { $pl.Kill() } catch {}
exit 0
