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
import java.util.concurrent.ConcurrentHashMap;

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
			playPos = 0;
			playing = pcm;
			playingName = file.getFileName().toString().replaceAll("(?i)\\.wav$", "");
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Саундборд: не удалось прочитать {}", file.getFileName(), e);
			playingName = "Ошибка: нужен WAV 16 бит";
			playing = null;
		}
	}

	public static void stop() {
		playing = null;
		playingName = null;
	}

	/** Следующие 960 сэмплов саундборда для подмешивания в микрофон, или null. */
	public static short[] soundboardFrame() {
		short[] p = playing;
		if (p == null) return null;
		int pos = playPos;
		if (pos >= p.length) {
			playing = null;
			playingName = null;
			return null;
		}
		short[] f = new short[960];
		float vol = settings != null ? settings.soundboardVolume.f() : 0.8f;
		for (int i = 0; i < 960 && pos + i < p.length; i++) {
			f[i] = (short) Math.max(-32767, Math.min(32767, Math.round(p[pos + i] * vol)));
		}
		playPos = pos + 960;
		return f;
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
