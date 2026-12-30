package kz.alish.craftofon.voice;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import kz.alish.craftofon.Craftofon;
import kz.alish.craftofon.net.PhoneNet;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Голос звонка: микрофон → выравнивание громкости → Opus → собеседники и обратно. Работает только во время разговора. */
public final class Voice implements PhoneNet.Media {
	private static final int RATE = 48000, FRAME = 960;
	private static final byte[] END = {0};

	public static volatile boolean phoneEffect, auto = true;
	/** Убирать ли шум из моего микрофона. */
	public static volatile boolean denoise = true;
	public static volatile float volume = 1f, micGain = 1f;
	/** Имя микрофона, пустое — тот, что выбран в системе. */
	public static volatile String micName = "";
	/** Что не так со звуком, null — всё хорошо. */
	public static volatile String micError, outError;
	/** Уровень своего микрофона 0…1. */
	public static volatile float level;
	private static volatile long mineAt;
	private static final Map<String, Track> TRACKS = new ConcurrentHashMap<>();
	public static volatile int sent, played;

	private static final class Track {
		final Jitter jitter = new Jitter(false);
		final OpusDecoder dec;
		final Level lvl = new Level(0.6f, 5);
		final short[] pcm = new short[FRAME];
		volatile long at;

		Track() throws Exception {
			dec = new OpusDecoder(RATE, 1);
		}
	}

	private final Consumer<byte[]> out;
	private final BiConsumer<String, String> sounds;
	private volatile int session;

	public Voice(Consumer<byte[]> out, BiConsumer<String, String> sounds) {
		this.out = out;
		this.sounds = sounds;
	}

	/** Говорит ли сейчас этот участник. */
	public static boolean talking(String id) {
		Track t = TRACKS.get(id);
		return System.currentTimeMillis() - (t != null ? t.at : mineAt) < 250;
	}

	public static List<String> mics() {
		try {
			List<String> l = ALUtil.getStringList(0L, ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
			return l == null ? List.of() : new ArrayList<>(l);
		} catch (RuntimeException e) {
			return List.of();
		}
	}

	static long open() {
		String m = micName;
		long d = ALC11.alcCaptureOpenDevice(m.isEmpty() ? null : m, RATE, AL10.AL_FORMAT_MONO16, RATE);
		return d == 0 && !m.isEmpty() ? ALC11.alcCaptureOpenDevice((CharSequence) null, RATE, AL10.AL_FORMAT_MONO16, RATE) : d;
	}

	@Override
	public void add(String id) {
		TRACKS.computeIfAbsent(id, k -> {
			try {
				return new Track();
			} catch (Exception e) {
				Craftofon.LOG.warn("Декодер: {}", e.toString());
				return null;
			}
		});
	}

	@Override
	public void remove(String id) {
		TRACKS.remove(id);
	}

	@Override
	public void slow(String id, boolean slow) {
		Track t = TRACKS.get(id);
		if (t != null) t.jitter.slow(slow);
	}

	@Override
	public void sound(String id, String what) {
		sounds.accept(id, what);
	}

	@Override
	public void start() {
		int s = ++session;
		Memo.cancel();
		Memo.stopPlay();
		run("craftofon-mic", () -> mic(s));
		run("craftofon-speaker", () -> speaker(s));
	}

	@Override
	public void stop() {
		session++;
		level = 0;
	}

	private static void run(String n, Runnable r) {
		Thread t = new Thread(() -> {
			try {
				r.run();
			} catch (Throwable e) {
				Craftofon.LOG.warn("Звук звонка: {}", e.toString());
			}
		}, n);
		t.setDaemon(true);
		t.setPriority(Thread.MAX_PRIORITY);
		t.start();
	}

	private static void nap(int ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static OpusEncoder coder() throws Exception {
		OpusEncoder e = new OpusEncoder(RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP);
		e.setBitrate(40000);
		e.setComplexity(8);
		// каждый кадр несёт запасную копию предыдущего: одиночные потери не слышны
		e.setUseInbandFEC(true);
		e.setPacketLossPercent(10);
		return e;
	}

	private void mic(int s) {
		OpusEncoder enc;
		try {
			enc = coder();
		} catch (Exception e) {
			micError = "Не запустился кодек";
			return;
		}
		Level lvl = new Level(0.4f, 14);
		Clean clean = new Clean();
		String open = null;
		long dev = 0;
		short[] pcm = new short[FRAME];
		byte[] buf = new byte[1000];
		boolean was = false;
		try {
			while (s == session) {
				// микрофон можно сменить прямо во время разговора
				if (dev == 0 || !micName.equals(open)) {
					if (dev != 0) ALC11.alcCaptureCloseDevice(dev);
					open = micName;
					dev = open();
					if (dev == 0) {
						micError = "Микрофон не найден";
						nap(1500);
						continue;
					}
					micError = null;
					ALC11.alcCaptureStart(dev);
				}
				int have = ALC10.alcGetInteger(dev, ALC11.ALC_CAPTURE_SAMPLES);
				if (have < FRAME) {
					nap(4);
					continue;
				}
				ALC11.alcCaptureSamples(dev, pcm, FRAME);
				clean.process(pcm, FRAME, denoise);
				lvl.process(pcm, FRAME, micGain, auto, clean.voice);
				level = Math.max(level * 0.8f, lvl.speech ? Math.min(1, lvl.rms * lvl.gain() * micGain * 5) : 0);
				if (!lvl.speech) {
					if (was) out.accept(END);
					was = false;
					continue;
				}
				was = true;
				mineAt = System.currentTimeMillis();
				int n;
				try {
					n = enc.encode(pcm, 0, FRAME, buf, 0, buf.length);
				} catch (AssertionError | RuntimeException e) {
					// кодек изредка спотыкается на странном звуке: пропускаем кадр и начинаем заново
					enc = coder();
					continue;
				}
				if (n > 1) {
					out.accept(Arrays.copyOf(buf, n));
					sent++;
				}
			}
		} catch (Exception e) {
			micError = "Ошибка микрофона";
			Craftofon.LOG.warn("Микрофон: {}", e.toString());
		} finally {
			clean.close();
			if (dev != 0) {
				ALC11.alcCaptureStop(dev);
				ALC11.alcCaptureCloseDevice(dev);
			}
		}
	}

	@Override
	public void voice(String id, int seq, byte[] opus) {
		Track t = TRACKS.get(id);
		if (t != null) t.jitter.put(seq, opus);
	}

	/** Очередные 20 мс одного собеседника; false — он молчит. */
	private static boolean next(Track t) {
		Jitter.Out o = t.jitter.take();
		if (o.silent()) return false;
		try {
			if (o.data() != null) {
				t.dec.decode(o.data(), 0, o.data().length, t.pcm, 0, FRAME, false);
				t.at = System.currentTimeMillis();
				played++;
			} else if (o.next() != null && o.next().length > 1) t.dec.decode(o.next(), 0, o.next().length, t.pcm, 0, FRAME, true);
			else {
				if (o.next() == null) t.jitter.hungry();
				t.dec.decode(null, 0, 0, t.pcm, 0, FRAME, false);
			}
		} catch (Exception e) {
			return false;
		}
		t.lvl.process(t.pcm, FRAME, 1, auto, 1);
		return true;
	}

	private void speaker(int s) {
		SourceDataLine line = null;
		PhoneDsp dsp = new PhoneDsp();
		try {
			AudioFormat f = new AudioFormat(RATE, 16, 1, true, false);
			try {
				line = AudioSystem.getSourceDataLine(f);
				line.open(f, FRAME * 2 * 4);
				line.start();
				outError = null;
			} catch (Exception e) {
				outError = "Нет устройства вывода";
				line = null;
			}
			float[] mix = new float[FRAME];
			short[] pcm = new short[FRAME];
			byte[] raw = new byte[FRAME * 2];
			while (s == session) {
				Arrays.fill(mix, 0);
				for (Track t : TRACKS.values()) if (next(t)) for (int i = 0; i < FRAME; i++) mix[i] += t.pcm[i] / 32768f;
				for (int i = 0; i < FRAME; i++) {
					float v = mix[i] * volume, a = Math.abs(v);
					// громко, но без хрипа
					if (a > 0.6f) v = Math.signum(v) * (0.6f + 0.38f * (float) Math.tanh((a - 0.6f) / 0.38f));
					pcm[i] = (short) (v * 32767);
				}
				short[] o = phoneEffect ? dsp.process(pcm, true, 1) : pcm;
				for (int i = 0; i < FRAME; i++) {
					raw[i * 2] = (byte) o[i];
					raw[i * 2 + 1] = (byte) (o[i] >> 8);
				}
				if (line != null) line.write(raw, 0, raw.length);
				else nap(20);
			}
		} catch (Exception e) {
			outError = "Ошибка звука";
			Craftofon.LOG.warn("Динамик: {}", e.toString());
		} finally {
			if (line != null) line.close();
		}
	}
}
