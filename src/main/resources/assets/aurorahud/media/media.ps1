# Aurora HUD: reads what is playing (Windows media controls) and the player's loudness.
# Works locally, no account, nothing is sent anywhere. ASCII only (Windows PowerShell 5.1).
param([int]$GamePid = 0)
$ErrorActionPreference = 'SilentlyContinue'
[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false)
$src = @'
using System;
using System.Collections.Concurrent;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.Runtime.InteropServices;
using System.Threading;

public static class AuroraAudio {
  [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class MMDeviceEnumerator { }
  [ComImport, Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IMMDeviceEnumerator { [PreserveSig] int EnumAudioEndpoints(int a, int b, out IntPtr c); [PreserveSig] int GetDefaultAudioEndpoint(int flow, int role, out IMMDevice d); }
  [ComImport, Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IMMDevice { [PreserveSig] int Activate(ref Guid iid, int ctx, IntPtr p, [MarshalAs(UnmanagedType.IUnknown)] out object o); }
  [ComImport, Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IAudioSessionManager2 { [PreserveSig] int A(IntPtr a, int b, out IntPtr c); [PreserveSig] int B(IntPtr a, int b, out IntPtr c); [PreserveSig] int GetSessionEnumerator(out IAudioSessionEnumerator e); }
  [ComImport, Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IAudioSessionEnumerator { [PreserveSig] int GetCount(out int n); [PreserveSig] int GetSession(int i, [MarshalAs(UnmanagedType.IUnknown)] out object s); }
  [ComImport, Guid("BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IAudioSessionControl2 {
    [PreserveSig] int GetState(out int s); [PreserveSig] int M1(out IntPtr p); [PreserveSig] int M2(IntPtr a, IntPtr b); [PreserveSig] int M3(out IntPtr p); [PreserveSig] int M4(IntPtr a, IntPtr b);
    [PreserveSig] int M5(out Guid g); [PreserveSig] int M6(IntPtr a, IntPtr b); [PreserveSig] int M7(IntPtr a); [PreserveSig] int M8(IntPtr a);
    [PreserveSig] int M9(out IntPtr p); [PreserveSig] int M10(out IntPtr p); [PreserveSig] int GetProcessId(out uint pid); [PreserveSig] int IsSystemSoundsSession(); [PreserveSig] int M11(bool b); }
  [ComImport, Guid("C02216F6-8C67-4B5B-9D00-D008E73E0064"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface IAudioMeterInformation { [PreserveSig] int GetPeakValue(out float p); }
  [ComImport, Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
  interface ISimpleAudioVolume { [PreserveSig] int SetMasterVolume(float v, ref Guid c); [PreserveSig] int GetMasterVolume(out float v); [PreserveSig] int SetMute(bool m, ref Guid c); [PreserveSig] int GetMute(out bool m); }

  public static ConcurrentQueue<string> Commands = new ConcurrentQueue<string>();
  public static volatile string Hint = "";
  public static volatile bool Meter = true;
  public static volatile bool Closed = false;
  public static float WantVolume = -1f;
  public static int GamePid;
  static readonly object Lock = new object();

  public static void Send(string s) { lock (Lock) { Console.Out.Write(s + "\n"); Console.Out.Flush(); } }

  public static void Start(int pid) {
    GamePid = pid;
    var r = new Thread(() => { string l; while ((l = Console.In.ReadLine()) != null) Commands.Enqueue(l); Closed = true; });
    r.IsBackground = true; r.Start();
    var m = new Thread(Loop); m.IsBackground = true; m.SetApartmentState(ApartmentState.MTA); m.Start();
  }

  static void Loop() {
    while (!Closed) {
      try { Round(); } catch (Exception e) { Send("E|meter " + e.GetType().Name); Thread.Sleep(3000); }
      Thread.Sleep(200);
    }
  }

  static void Round() {
    var en = (IMMDeviceEnumerator)(new MMDeviceEnumerator());
    IMMDevice dev; if (en.GetDefaultAudioEndpoint(0, 1, out dev) != 0 || dev == null) { Thread.Sleep(3000); return; }
    var iid = typeof(IAudioSessionManager2).GUID; object o;
    if (dev.Activate(ref iid, 23, IntPtr.Zero, out o) != 0) { Thread.Sleep(3000); return; }
    var mgr = (IAudioSessionManager2)o;
    IAudioSessionEnumerator se; if (mgr.GetSessionEnumerator(out se) != 0) return;
    int n; se.GetCount(out n);
    var match = new List<object>(); var rest = new List<object>();
    string hint = Hint.ToLowerInvariant();
    for (int i = 0; i < n; i++) {
      object s; if (se.GetSession(i, out s) != 0 || s == null) continue;
      var c = s as IAudioSessionControl2; if (c == null) continue;
      uint pid; if (c.GetProcessId(out pid) < 0) continue;
      if (pid == 0 || pid == GamePid) continue;
      string name = ""; try { name = Process.GetProcessById((int)pid).ProcessName.ToLowerInvariant(); } catch { }
      if (name == "" || name == "java" || name == "javaw" || name.StartsWith("obs")) continue;
      if (hint.Length > 0 && hint.Contains(name)) match.Add(s); else rest.Add(s);
    }
    var use = match.Count > 0 ? match : rest;
    if (match.Count > 0) { float v0; var sv0 = match[0] as ISimpleAudioVolume; if (sv0 != null && sv0.GetMasterVolume(out v0) == 0) Send("V|" + v0.ToString("0.00", CultureInfo.InvariantCulture)); }
    else Send("V|-1");
    string startHint = Hint;
    var sw = Stopwatch.StartNew();
    while (!Closed && sw.ElapsedMilliseconds < 4000 && startHint == Hint) {
      if (WantVolume >= 0 && match.Count > 0) {
        var ctx = Guid.Empty; foreach (var s in match) { var sv = s as ISimpleAudioVolume; if (sv != null) sv.SetMasterVolume(WantVolume, ref ctx); }
        WantVolume = -1f;
      }
      if (Meter) {
        float max = 0; foreach (var s in use) { var mi = s as IAudioMeterInformation; float p; if (mi != null && mi.GetPeakValue(out p) == 0 && p > max) max = p; }
        Send("L|" + max.ToString("0.000", CultureInfo.InvariantCulture));
        Thread.Sleep(22);
      } else Thread.Sleep(200);
    }
  }
}
'@
Add-Type -TypeDefinition $src -Language CSharp
[AuroraAudio]::Start($GamePid)
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | ? { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, $type) {
  if ($op -eq $null) { return $null }
  $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
  if (-not $t.Wait(2500)) { return $null }
  return $t.Result
}
function B64([string]$s) { return [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($s)) }
$MgrT = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
$PropT = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties, Windows.Media.Control, ContentType = WindowsRuntime]
$StrT = [Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$mgr = Await ($MgrT::RequestAsync()) $MgrT
if ($mgr -eq $null) { [AuroraAudio]::Send('E|smtc'); } else { [AuroraAudio]::Send('READY') }
$only = 'spotify'; $lastKey = ''; $coverTries = 0; $lastCover = ''; $lastP = ''; $n = 0
while (-not [AuroraAudio]::Closed) {
  $s = $null
  $list = @($mgr.GetSessions())
  $playing = $null; $spot = $null
  foreach ($x in $list) {
    if ($x -eq $null) { continue }
    $isSpot = $x.SourceAppUserModelId -match 'spotify'
    if ($isSpot) { $spot = $x }
    if ($playing -eq $null -and "$($x.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing') { $playing = $x }
  }
  if ($only -eq 'spotify') { $s = $spot }
  elseif ($only -eq 'prefer') {
    if ($spot -ne $null -and ("$($spot.GetPlaybackInfo().PlaybackStatus)" -eq 'Playing' -or $playing -eq $null)) { $s = $spot } elseif ($playing -ne $null) { $s = $playing } else { $s = $mgr.GetCurrentSession() }
  } else { $s = $mgr.GetCurrentSession(); if ($s -eq $null) { $s = $playing } }
  $c = ''
  while ([AuroraAudio]::Commands.TryDequeue([ref]$c)) {
    $p = $c.Split('|')
    switch ($p[0]) {
      'QUIT' { exit }
      'SRC' { $only = $p[1]; $lastKey = '' }
      'METER' { [AuroraAudio]::Meter = ($p[1] -eq '1') }
      'VOL' { [AuroraAudio]::WantVolume = [float]::Parse($p[1], [Globalization.CultureInfo]::InvariantCulture) }
      'AGAIN' { $lastKey = '' }
      default {
        if ($s -ne $null) {
          switch ($p[0]) {
            'TOGGLE' { [void]$s.TryTogglePlayPauseAsync() }
            'NEXT' { [void]$s.TrySkipNextAsync() }
            'PREV' { [void]$s.TrySkipPreviousAsync() }
            'SEEK' { [void]$s.TryChangePlaybackPositionAsync([long]$p[1] * 10000) }
            'SHUFFLE' { [void]$s.TryChangeShuffleActiveAsync($p[1] -eq '1') }
          }
          $n = 0
        }
      }
    }
  }
  if ($s -eq $null) {
    if ($lastKey -ne '-') { [AuroraAudio]::Send('N'); $lastKey = '-'; $lastP = ''; [AuroraAudio]::Hint = '' }
  } else {
    $id = "$($s.SourceAppUserModelId)"
    if ([AuroraAudio]::Hint -ne $id) { [AuroraAudio]::Hint = $id }
    $pi = $s.GetPlaybackInfo(); $tl = $s.GetTimelineProperties()
    $age = 0
    if ($tl.LastUpdatedTime.Year -gt 2000) { $age = [int64]([DateTimeOffset]::UtcNow - $tl.LastUpdatedTime).TotalMilliseconds }
    $rate = 1.0; if ($pi.PlaybackRate -ne $null -and $pi.PlaybackRate -gt 0) { $rate = [double]$pi.PlaybackRate }
    $sh = 0; if ($pi.IsShuffleActive) { $sh = 1 }
    $pl = 0; if ("$($pi.PlaybackStatus)" -eq 'Playing') { $pl = 1 }
    [AuroraAudio]::Send(('P|{0}|{1}|{2}|{3}|{4}|{5}' -f $pl, [int64]$tl.Position.TotalMilliseconds, [int64]($tl.EndTime - $tl.StartTime).TotalMilliseconds, $age, $rate.ToString('0.###', [Globalization.CultureInfo]::InvariantCulture), $sh))
    if ($n % 3 -eq 0 -or $coverTries -gt 0) {
      $mp = Await ($s.TryGetMediaPropertiesAsync()) $PropT
      if ($mp -ne $null) {
        $key = "$id`n$($mp.Title)`n$($mp.Artist)"
        if ($key -ne $lastKey) {
          $lastKey = $key; $coverTries = 8
          [AuroraAudio]::Send(('T|{0}|{1}|{2}|{3}' -f (B64 $mp.Title), (B64 $mp.Artist), (B64 $mp.AlbumTitle), (B64 $id)))
        }
        if ($coverTries -gt 0) {
          $coverTries--
          if ($mp.Thumbnail -ne $null) {
            $st = Await ($mp.Thumbnail.OpenReadAsync()) $StrT
            if ($st -ne $null -and $st.Size -gt 0 -and $st.Size -lt 6000000) {
              $rs = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($st)
              $ms = New-Object System.IO.MemoryStream; $rs.CopyTo($ms); $rs.Dispose()
              $b = [Convert]::ToBase64String($ms.ToArray())
              if ($b -ne $lastCover) { $lastCover = $b; [AuroraAudio]::Send('C|' + $b); if ($coverTries -gt 3) { $coverTries = 3 } }
            }
          }
        }
      }
    }
  }
  $n++
  Start-Sleep -Milliseconds 280
}
