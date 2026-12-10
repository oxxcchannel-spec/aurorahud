package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.AuroraHud;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Озвучка через голоса Windows. Один постоянный процесс PowerShell читает строки и говорит:
 * сначала пробуем современные голоса (Windows.Media — там обычно есть русские Irina/Pavel/Svetlana),
 * если нет — старый движок System.Speech. Звук идёт в устройство вывода по умолчанию: его слышишь ты
 * и его захватывает OBS («Звук рабочего стола»).
 */
public final class Tts {
	private static final String SCRIPT = String.join("\n",
			"$ErrorActionPreference='SilentlyContinue'",
			"[Console]::InputEncoding=[Text.Encoding]::UTF8",
			"[Console]::OutputEncoding=[Text.Encoding]::UTF8",
			"$mode='none'; $names=@()",
			"try {",
			"  Add-Type -AssemblyName System.Runtime.WindowsRuntime",
			"  $asTask=([System.WindowsRuntimeSystemExtensions].GetMethods()|?{$_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'})[0]",
			"  [void][Windows.Media.SpeechSynthesis.SpeechSynthesizer,Windows.Media.SpeechSynthesis,ContentType=WindowsRuntime]",
			"  $syn=New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer",
			"  $all=[Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices",
			"  $names+=($all|%{$_.DisplayName+' ('+$_.Language+')'})",
			"  $ru=$all|?{$_.Language -like 'ru*'}|select -First 1",
			"  if($ru){$syn.Voice=$ru; $mode='winrt'}",
			"} catch {}",
			"Add-Type -AssemblyName System.Speech",
			"$sp=New-Object System.Speech.Synthesis.SpeechSynthesizer",
			"$sp.SetOutputToDefaultAudioDevice()",
			"$old=$sp.GetInstalledVoices()|?{$_.Enabled}",
			"$names+=($old|%{$_.VoiceInfo.Name+' ('+$_.VoiceInfo.Culture.Name+')'})",
			"if($mode -eq 'none'){ $r=$old|?{$_.VoiceInfo.Culture.Name -like 'ru*'}|select -First 1; if($r){$sp.SelectVoice($r.VoiceInfo.Name)}; $mode='sapi' }",
			"function Pick($want){",
			"  if(-not $want){return}",
			"  if($all){ $v=$all|?{$_.DisplayName -like ('*'+$want+'*')}|select -First 1; if($v){$syn.Voice=$v; $script:mode='winrt'; return} }",
			"  $o=$old|?{$_.VoiceInfo.Name -like ('*'+$want+'*')}|select -First 1; if($o){$sp.SelectVoice($o.VoiceInfo.Name); $script:mode='sapi'}",
			"}",
			"function Cur(){ if($mode -eq 'winrt'){ return $syn.Voice.DisplayName+' ('+$syn.Voice.Language+')' } else { return $sp.Voice.Name+' ('+$sp.Voice.Culture.Name+')' } }",
			"[Console]::Out.WriteLine('READY|'+(Cur)+'|'+($names -join ';')); [Console]::Out.Flush()",
			"while(($l=[Console]::In.ReadLine()) -ne $null){",
			"  $p=$l.Split('|',4)",
			"  if($p[0] -eq 'VOICE'){ Pick $p[1]; [Console]::Out.WriteLine('VOICE|'+(Cur)); [Console]::Out.Flush(); continue }",
			"  if($p[0] -ne 'SAY'){continue}",
			"  $rate=[int]$p[1]; $vol=[int]$p[2]; $text=$p[3]",
			"  try {",
			"    if($mode -eq 'winrt'){",
			"      $syn.Options.SpeakingRate=[Math]::Max(0.5,[Math]::Min(3.0,1.0+$rate*0.15))",
			"      $syn.Options.AudioVolume=$vol/100.0",
			"      $t=$asTask.MakeGenericMethod([Windows.Media.SpeechSynthesis.SpeechSynthesisStream]).Invoke($null,@($syn.SynthesizeTextToStreamAsync($text)))",
			"      $t.Wait(-1)|Out-Null",
			"      $ms=[System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($t.Result)",
			"      $buf=New-Object System.IO.MemoryStream; $ms.CopyTo($buf); $buf.Position=0; $ms.Dispose()",
			"      $pl=New-Object System.Media.SoundPlayer($buf); $pl.PlaySync(); $pl.Dispose(); $buf.Dispose()",
			"    } else { $sp.Rate=[Math]::Max(-10,[Math]::Min(10,$rate)); $sp.Volume=$vol; $sp.Speak($text) }",
			"  } catch {}",
			"  [Console]::Out.WriteLine('DONE'); [Console]::Out.Flush()",
			"}");

	private static final Pattern LINK = Pattern.compile("(https?://\\S+|www\\.\\S+|\\S+\\.(ru|com|net|org|tv|gg|kz|io)(/\\S*)?)", Pattern.CASE_INSENSITIVE);
	private static final ArrayDeque<String> QUEUE = new ArrayDeque<>();
	private static Process proc;
	private static Writer in;
	private static volatile boolean busy, ready;
	private static volatile String voice = "—", voices = "";
	private static long startedAt;
	private static boolean muted;

	private Tts() {
	}

	public static String voice() {
		return voice;
	}

	public static String voices() {
		return voices;
	}

	public static boolean muted() {
		return muted;
	}

	public static void toggleMute() {
		muted = !muted;
		if (muted) skip();
	}

	private static boolean windows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	}

	private static synchronized void ensure() {
		if (proc != null && proc.isAlive()) return;
		if (!windows()) {
			voice = "озвучка работает только в Windows";
			return;
		}
		if (System.currentTimeMillis() - startedAt < 3000) return;
		startedAt = System.currentTimeMillis();
		try {
			ready = false;
			busy = false;
			String enc = java.util.Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
			ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", enc);
			pb.redirectErrorStream(true);
			proc = pb.start();
			in = new OutputStreamWriter(proc.getOutputStream(), StandardCharsets.UTF_8);
			Process p = proc;
			Thread rd = new Thread(() -> {
				try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
					String line;
					while ((line = r.readLine()) != null) {
						if (line.startsWith("READY|")) {
							String[] parts = line.split("\\|", 3);
							voice = parts.length > 1 ? parts[1] : "?";
							voices = parts.length > 2 ? parts[2] : "";
							ready = true;
							String want = TwitchChat.settings == null ? "" : TwitchChat.settings.ttsVoice.s().trim();
							if (!want.isEmpty()) send("VOICE|" + want.replace("|", " "));
						} else if (line.startsWith("VOICE|")) {
							voice = line.substring(6);
						} else if (line.equals("DONE")) {
							busy = false;
						}
					}
				} catch (Exception ignored) {
				}
				busy = false;
				ready = false;
			}, "Aurora TTS reader");
			rd.setDaemon(true);
			rd.start();
		} catch (Exception e) {
			voice = "не удалось запустить PowerShell";
			AuroraHud.LOGGER.warn("TTS: {}", e.toString());
		}
	}

	private static synchronized void send(String line) {
		try {
			in.write(line.replace("\n", " ").replace("\r", " ") + "\n");
			in.flush();
		} catch (Exception e) {
			proc = null;
		}
	}

	/** Сменить голос (после правки настройки). */
	public static void applyVoice() {
		if (ready && TwitchChat.settings != null) send("VOICE|" + TwitchChat.settings.ttsVoice.s().trim().replace("|", " "));
	}

	/** Пропустить то, что сейчас читается (перезапуск процесса — самый надёжный способ остановить звук). */
	public static synchronized void skip() {
		QUEUE.clear();
		if (proc != null) proc.destroyForcibly();
		proc = null;
		busy = false;
		startedAt = 0;
	}

	public static void say(String text) {
		ensure();
		var s = TwitchChat.settings;
		int max = s == null ? 6 : s.ttsQueue.i();
		synchronized (QUEUE) {
			QUEUE.add(text);
			while (QUEUE.size() > max) QUEUE.poll();
		}
	}

	static void onChat(TwitchChat.Msg m) {
		var s = TwitchChat.settings;
		if (s == null || !s.tts.on() || muted) return;
		String text = m.text().trim();
		if (s.ttsCommands.on() && text.startsWith("!")) return;
		String login = m.nick().toLowerCase(Locale.ROOT);
		for (String ig : s.ttsIgnore.s().toLowerCase(Locale.ROOT).split(",")) if (!ig.isBlank() && login.equals(ig.trim())) return;
		if (s.ttsLinks.on()) text = LINK.matcher(text).replaceAll("ссылка");
		text = text.replaceAll("(.)\\1{4,}", "$1$1$1"); // «аааааааа» → «ааа»
		if (text.length() > s.ttsMaxLen.i()) text = text.substring(0, s.ttsMaxLen.i()) + "…";
		if (text.isBlank()) return;
		say(s.ttsNick.on() ? m.nick().replace('_', ' ') + " пишет: " + text : text);
	}

	private static String lastVoiceSetting;

	public static void tick() {
		var s = TwitchChat.settings;
		if (s == null) return;
		if (ready && !s.ttsVoice.s().equals(lastVoiceSetting)) {
			lastVoiceSetting = s.ttsVoice.s();
			applyVoice();
		}
		if (!s.tts.on()) {
			synchronized (QUEUE) {
				QUEUE.clear();
			}
			return;
		}
		if (QUEUE.isEmpty() || muted) return;
		ensure();
		if (!ready || busy) return;
		String next;
		synchronized (QUEUE) {
			next = QUEUE.poll();
		}
		if (next == null) return;
		busy = true;
		send("SAY|" + s.ttsRate.i() + "|" + s.ttsVolume.i() + "|" + next.replace("|", " "));
	}

	public static void shutdown() {
		if (proc != null) proc.destroyForcibly();
	}
}
