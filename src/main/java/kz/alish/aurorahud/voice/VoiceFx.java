package kz.alish.aurorahud.voice;

import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/**
 * Всё, что делает мод с голосовым чатом, без прямых ссылок на API Simple Voice Chat
 * (оно подключается отдельным классом-плагином, только если мод голосового чата установлен).
 */
public final class VoiceFx {
	public static VoiceSettings settings;
	public static volatile boolean available;

	private static final VoiceDsp MIC = new VoiceDsp();
	private static final Map<UUID, VoiceDsp> OTHERS = new ConcurrentHashMap<>();

	/** Кто говорит: время последнего кадра и уровень (дБ). */
	public record Talk(long at, float db) {
	}

	public static final Map<UUID, Talk> TALKING = new ConcurrentHashMap<>();
	public static volatile long selfAt;
	public static volatile float selfDb = -100;

	// саундборд
	public record Sound(String name, short[] pcm) {
	}

	private static volatile short[] playing;
	private static volatile int playPos;
	public static volatile String playingName;

	private VoiceFx() {
	}

	private static boolean on() {
		return settings != null && HudManager.get().masterOn();
	}

	/** Свой микрофон: эффект, усиление, шумодав. null — не трогать кадр. */
	public static short[] processMic(short[] in) {
		if (in == null || in.length == 0) return null;
		if (!on()) {
			selfAt = System.currentTimeMillis();
			selfDb = VoiceDsp.levelDb(in);
			return null;
		}
		float db = VoiceDsp.levelDb(in);
		short[] out = in;
		boolean changed = false;
		if (settings.gate.on() && db < settings.gateLevel.i()) {
			out = new short[in.length];
			changed = true;
		} else if (settings.effect.e() != VoiceSettings.Effect.OFF || settings.gain.f() != 0) {
			out = MIC.process(in, settings.effect.e(), settings.effect.e() == VoiceSettings.Effect.OFF ? 0 : settings.mix.f(), settings.gain.f());
			changed = true;
		}
		selfAt = System.currentTimeMillis();
		selfDb = VoiceDsp.levelDb(out);
		return changed ? out : null;
	}

	/** Чужой голос: отметить «говорит» и, если включено, наложить эффект (только для себя). */
	public static short[] processIncoming(UUID id, short[] in) {
		if (in == null || in.length == 0) return null;
		TALKING.put(id, new Talk(System.currentTimeMillis(), VoiceDsp.levelDb(in)));
		if (!on() || settings.others.e() == VoiceSettings.Effect.OFF) return null;
		return OTHERS.computeIfAbsent(id, k -> new VoiceDsp()).process(in, settings.others.e(), 1f, 0);
	}

	// ------------------------------------------------------------------ саундборд

	public static Path folder() {
		return HudManager.get().dataDir().resolve("sounds");
	}

	public static List<Path> soundFiles() {
		List<Path> l = new ArrayList<>();
		try {
			Files.createDirectories(folder());
			try (var s = Files.list(folder())) {
				s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".wav")).sorted().forEach(l::add);
			}
		} catch (Exception ignored) {
		}
		return l;
	}

	public static void play(Path file) {
		try {
			short[] pcm = loadWav(file);
			synchronized (VoiceFx.class) {
				VOICE_Q.clear();
				playPos = 0;
				playing = pcm;
				playingName = file.getFileName().toString().replaceAll("(?i)\\.wav$", "");
				ensurePlayer();
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Саундборд: не удалось прочитать {}", file.getFileName(), e);
			playingName = "Ошибка: нужен WAV 16 бит";
			playing = null;
		}
	}

	public static void stop() {
		playing = null;
		playingName = null;
		VOICE_Q.clear();
		SourceDataLine l = line;
		if (l != null) {
			try {
				l.flush();
			} catch (Exception ignored) {
			}
		}
	}

	/** Кадры для голосового чата (их забирает Simple Voice Chat каждые 20 мс). */
	private static final ArrayBlockingQueue<short[]> VOICE_Q = new ArrayBlockingQueue<>(25);
	private static volatile SourceDataLine line;
	private static Thread player;

	/**
	 * Один «часовой» поток: каждые 20 мс берёт следующий кадр звука, играет его у тебя в наушниках
	 * (если включено) и кладёт копию в очередь для голосового чата. Так звук идёт в реальном времени,
	 * даже когда микрофон молчит, и ты слышишь ровно то же, что и другие.
	 */
	private static void ensurePlayer() {
		if (player != null && player.isAlive()) return;
		player = new Thread(VoiceFx::playerLoop, "Aurora-Soundboard");
		player.setDaemon(true);
		player.start();
	}

	private static void playerLoop() {
		long next = System.nanoTime();
		long idleSince = 0;
		byte[] bytes = new byte[960 * 2];
		while (true) {
			short[] p = playing;
			int pos = playPos;
			if (p == null || pos >= p.length) {
				if (p != null) {
					playing = null;
					playingName = null;
				}
				if (idleSince == 0) idleSince = System.currentTimeMillis();
				if (System.currentTimeMillis() - idleSince > 3000) {
					closeLine();
					synchronized (VoiceFx.class) {
						if (playing == null) {
							player = null;
							return;
						}
					}
				}
				sleepMs(20);
				next = System.nanoTime();
				continue;
			}
			idleSince = 0;
			float vol = settings != null ? settings.soundboardVolume.f() : 0.8f;
			boolean hear = settings == null || settings.sbHearSelf.on();
			float lvol = settings != null ? settings.sbLocalVolume.f() : 0.6f;
			short[] voice = new short[960];
			for (int i = 0; i < 960; i++) {
				int s = pos + i < p.length ? p[pos + i] : 0;
				voice[i] = (short) Math.max(-32767, Math.min(32767, Math.round(s * vol)));
				int ls = Math.max(-32767, Math.min(32767, Math.round(s * lvol)));
				bytes[i * 2] = (byte) ls;
				bytes[i * 2 + 1] = (byte) (ls >> 8);
			}
			playPos = pos + 960;
			if (!VOICE_Q.offer(voice)) {
				VOICE_Q.poll();
				VOICE_Q.offer(voice);
			}
			SourceDataLine l = hear ? openLine() : null;
			if (l != null) {
				if (!hear) closeLine();
				l.write(bytes, 0, bytes.length);   // блокируется — это и есть темп реального времени
				next = System.nanoTime();
			} else {
				if (line != null) closeLine();
				next += 20_000_000L;
				long wait = next - System.nanoTime();
				if (wait > 0) sleepMs(wait / 1_000_000L);
				else next = System.nanoTime();
			}
		}
	}

	private static SourceDataLine openLine() {
		SourceDataLine l = line;
		if (l != null) return l;
		try {
			AudioFormat fmt = new AudioFormat(48000f, 16, 1, true, false);
			l = AudioSystem.getSourceDataLine(fmt);
			l.open(fmt, 960 * 2 * 6);
			l.start();
			line = l;
			return l;
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Саундборд: не удалось открыть звук для себя", e);
			return null;
		}
	}

	private static void closeLine() {
		SourceDataLine l = line;
		line = null;
		if (l != null) {
			try {
				l.drain();
				l.close();
			} catch (Exception ignored) {
			}
		}
	}

	private static void sleepMs(long ms) {
		try {
			Thread.sleep(Math.max(1, ms));
		} catch (InterruptedException ignored) {
		}
	}

	/** Следующие 960 сэмплов саундборда для подмешивания в микрофон, или null. */
	public static short[] soundboardFrame() {
		return VOICE_Q.poll();
	}

	/** WAV PCM 8/16 бит, моно/стерео, любая частота → 48 кГц моно. */
	private static short[] loadWav(Path file) throws Exception {
		byte[] data = Files.readAllBytes(file);
		ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
		if (data.length < 44 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) throw new IllegalArgumentException("не WAV");
		int pos = 12, channels = 1, rate = 48000, bits = 16, dataStart = -1, dataLen = 0;
		while (pos + 8 <= data.length) {
			int id = b.getInt(pos), len = b.getInt(pos + 4);
			if (id == 0x20746D66) { // "fmt "
				channels = b.getShort(pos + 10);
				rate = b.getInt(pos + 12);
				bits = b.getShort(pos + 22);
			} else if (id == 0x61746164) { // "data"
				dataStart = pos + 8;
				dataLen = Math.min(len, data.length - dataStart);
				break;
			}
			pos += 8 + len + (len & 1);
		}
		if (dataStart < 0 || (bits != 16 && bits != 8)) throw new IllegalArgumentException("формат");
		int bytesPer = bits / 8 * channels;
		int frames = dataLen / bytesPer;
		float[] mono = new float[frames];
		for (int i = 0; i < frames; i++) {
			float s = 0;
			for (int c = 0; c < channels; c++) {
				int o = dataStart + i * bytesPer + c * (bits / 8);
				s += bits == 16 ? b.getShort(o) / 32768f : ((data[o] & 0xFF) - 128) / 128f;
			}
			mono[i] = s / channels;
		}
		int outLen = (int) ((long) frames * 48000 / Math.max(1, rate));
		outLen = Math.min(outLen, 48000 * 60); // не больше минуты
		short[] out = new short[outLen];
		double step = rate / 48000.0;
		for (int i = 0; i < outLen; i++) {
			double sp = i * step;
			int i0 = (int) sp;
			float f = (float) (sp - i0);
			float a = mono[Math.min(i0, frames - 1)], c = mono[Math.min(i0 + 1, frames - 1)];
			out[i] = (short) Math.max(-32767, Math.min(32767, Math.round((a + (c - a) * f) * 32767)));
		}
		return out;
	}

	/** Чистка «кто говорит». */
	public static void tick() {
		long now = System.currentTimeMillis();
		TALKING.entrySet().removeIf(e -> now - e.getValue().at() > 3000);
		if (OTHERS.size() > 64) OTHERS.clear();
	}
}
