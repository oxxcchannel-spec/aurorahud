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

	private static volatile Stream current;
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
				s.filter(p -> { String n = p.getFileName().toString().toLowerCase(); return n.endsWith(".wav") || n.endsWith(".mp3"); }).sorted().forEach(l::add);
			}
		} catch (Exception ignored) {
		}
		return l;
	}

	public static String displayName(Path file) {
		return file.getFileName().toString().replaceAll("(?i)\\.(wav|mp3)$", "");
	}

	/** Только для меня: в голосовой чат не идёт. */
	private static volatile boolean solo;
	/** Текущая громкость звука для выравнивания: резкие и перегруженные звуки становятся тише. */
	private static float loud;

	public static void play(Path file) {
		play(file, displayName(file), false);
	}

	public static void play(Path file, String name, boolean onlyMe) {
		try {
			Stream src = Stream.open(file);
			synchronized (VoiceFx.class) {
				Stream old = current;
				current = src;
				if (old != null) old.close();
				VOICE_Q.clear();
				playingName = name;
				solo = onlyMe;
				loud = 0;
				ensurePlayer();
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Саундборд: не удалось открыть {}", file.getFileName(), e);
			playingName = "Ошибка: файл не читается (нужен MP3 или WAV)";
			current = null;
		}
	}

	public static void stop() {
		Stream old = current;
		current = null;
		if (old != null) old.close();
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

	/** Мемы бывают оглушительными: всё, что громче обычной речи, плавно убавляется. */
	static void level(short[] a) {
		double s = 0;
		for (short v : a) s += (double) v * v;
		float rms = (float) Math.sqrt(s / a.length) / 32768f, was = loud;
		loud = Math.max(rms, loud * 0.985f);
		float k0 = was < 0.001f ? Math.min(1, 0.16f / Math.max(0.16f, loud)) : 0.16f / Math.max(0.16f, was), k1 = 0.16f / Math.max(0.16f, loud);
		for (int i = 0; i < a.length; i++) a[i] = (short) (a[i] * (k0 + (k1 - k0) * i / a.length));
	}

	private static void playerLoop() {
		long next = System.nanoTime();
		long idleSince = 0;
		byte[] bytes = new byte[960 * 2];
		while (true) {
			Stream src = current;
			short[] frame = src == null ? null : src.frame();
			if (frame == null) {
				if (src != null) {
					synchronized (VoiceFx.class) {
						if (current == src) {
							current = null;
							playingName = null;
						}
					}
					src.close();
				}
				if (idleSince == 0) idleSince = System.currentTimeMillis();
				if (System.currentTimeMillis() - idleSince > 3000) {
					closeLine();
					synchronized (VoiceFx.class) {
						if (current == null) {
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
			boolean mine = solo, hear = mine || settings == null || settings.sbHearSelf.on();
			if (settings == null || settings.sbLevel.on()) level(frame);
			float lvol = settings != null ? settings.sbLocalVolume.f() : 0.6f;
			short[] voice = new short[960];
			for (int i = 0; i < 960; i++) {
				int s = frame[i];
				voice[i] = (short) Math.max(-32767, Math.min(32767, Math.round(s * vol)));
				int ls = Math.max(-32767, Math.min(32767, Math.round(s * lvol)));
				bytes[i * 2] = (byte) ls;
				bytes[i * 2 + 1] = (byte) (ls >> 8);
			}
			if (!mine && !VOICE_Q.offer(voice)) {
				VOICE_Q.poll();
				VOICE_Q.offer(voice);
			}
			SourceDataLine l = hear ? openLine() : null;
			if (l != null) {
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

	/**
	 * Звук, который читается по кусочку прямо во время проигрывания (MP3 декодируется на лету),
	 * поэтому длинная музыка идёт до конца и не занимает память. На выходе — кадры по 960 сэмплов, 48 кГц моно.
	 */
	static final class Stream {
		private final java.io.InputStream in;
		private final kz.alish.aurorahud.lib.mp3.Sound mp3;
		private final int channels, bits, rate;
		private final double step;
		private final float[] buf = new float[16384];
		private final byte[] raw = new byte[8192];
		private int n, carry = 0;
		private final byte[] carryBytes = new byte[8];
		private double t;
		private boolean eof, closed;

		private Stream(java.io.InputStream in, kz.alish.aurorahud.lib.mp3.Sound mp3, int channels, int bits, int rate) {
			this.in = in;
			this.mp3 = mp3;
			this.channels = Math.max(1, channels);
			this.bits = bits;
			this.rate = Math.max(1, rate);
			this.step = this.rate / 48000.0;
		}

		static Stream open(Path file) throws Exception {
			String name = file.getFileName().toString().toLowerCase();
			java.io.InputStream in = new java.io.BufferedInputStream(Files.newInputStream(file), 65536);
			try {
				if (name.endsWith(".mp3")) {
					kz.alish.aurorahud.lib.mp3.Sound s = new kz.alish.aurorahud.lib.mp3.Sound(in);
					return new Stream(s, s, s.isStereo() ? 2 : 1, 16, s.getSamplingFrequency());
				}
				// WAV: читаем заголовок до блока data, дальше поток PCM
				java.io.DataInputStream d = new java.io.DataInputStream(in);
				byte[] h = new byte[12];
				d.readFully(h);
				ByteBuffer hb = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
				if (hb.getInt(0) != 0x46464952 || hb.getInt(8) != 0x45564157) throw new IllegalArgumentException("не WAV");
				int channels = 1, rate = 48000, bits = 16;
				while (true) {
					byte[] ch = new byte[8];
					d.readFully(ch);
					ByteBuffer cb = ByteBuffer.wrap(ch).order(ByteOrder.LITTLE_ENDIAN);
					int id = cb.getInt(0), len = cb.getInt(4);
					if (id == 0x20746D66) { // "fmt "
						byte[] f = new byte[len + (len & 1)];
						d.readFully(f);
						ByteBuffer fb = ByteBuffer.wrap(f).order(ByteOrder.LITTLE_ENDIAN);
						channels = fb.getShort(2);
						rate = fb.getInt(4);
						bits = fb.getShort(14);
					} else if (id == 0x61746164) { // "data"
						break;
					} else {
						d.skipNBytes(len + (len & 1));
					}
				}
				if (bits != 16 && bits != 8) throw new IllegalArgumentException("WAV должен быть 8 или 16 бит");
				return new Stream(in, null, channels, bits, rate);
			} catch (Exception e) {
				try {
					in.close();
				} catch (Exception ignored) {
				}
				throw e;
			}
		}

		/** Дочитывает исходные сэмплы (моно, -1..1) в буфер. */
		private void fill() {
			int k = (int) t;
			if (k > 0) {
				System.arraycopy(buf, k, buf, 0, n - k);
				n -= k;
				t -= k;
			}
			int bpf = bits / 8 * channels;   // байт на кадр
			int room = (buf.length - n) * bpf;
			if (room < bpf * 64) return;
			int want = Math.min(raw.length - carry, room);
			want -= want % bpf;
			if (want <= 0) want = bpf;
			System.arraycopy(carryBytes, 0, raw, 0, carry);
			int got;
			try {
				got = in.read(raw, carry, Math.max(1, want - carry));
			} catch (Exception e) {
				got = -1;
			}
			if (got < 0) {
				eof = true;
				return;
			}
			int total = carry + got;
			int frames = total / bpf;
			int bps = bits / 8;
			for (int i = 0; i < frames; i++) {
				float sum = 0;
				for (int c = 0; c < channels; c++) {
					int o = i * bpf + c * bps;
					sum += bits == 16 ? (short) ((raw[o] & 0xFF) | (raw[o + 1] << 8)) / 32768f : ((raw[o] & 0xFF) - 128) / 128f;
				}
				buf[n++] = sum / channels;
			}
			carry = total - frames * bpf;
			System.arraycopy(raw, frames * bpf, carryBytes, 0, carry);
		}

		/** Следующие 960 сэмплов (48 кГц моно) или null, если звук кончился. */
		synchronized short[] frame() {
			if (closed) return null;
			short[] out = new short[960];
			int i = 0;
			for (; i < 960; i++) {
				while (!eof && t + 1 >= n) fill();
				if (t + 1 >= n) break;
				int i0 = (int) t;
				float f = (float) (t - i0);
				float v = buf[i0] + (buf[i0 + 1] - buf[i0]) * f;
				out[i] = (short) Math.max(-32767, Math.min(32767, Math.round(v * 32767)));
				t += step;
			}
			if (i == 0) return null;
			return out;
		}

		synchronized void close() {
			if (closed) return;
			closed = true;
			try {
				in.close();
			} catch (Exception ignored) {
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

	/** Чистка «кто говорит». */
	public static void tick() {
		long now = System.currentTimeMillis();
		TALKING.entrySet().removeIf(e -> now - e.getValue().at() > 3000);
		if (OTHERS.size() > 64) OTHERS.clear();
	}
}
