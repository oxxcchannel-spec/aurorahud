package kz.alish.craftofon.voice;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import kz.alish.craftofon.Craftofon;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** Голосовые сообщения: запись и прослушивание. Внутри — кадры Opus по 20 мс, перед каждым два байта длины. */
public final class Memo {
	public static final int MAX_SECONDS = 30;
	private static final int RATE = 48000, FRAME = 960;
	private static volatile int rec, play;
	private static volatile ByteArrayOutputStream out;
	private static volatile int frames;
	public static volatile boolean recording;
	/** Что сейчас играет и какая часть уже прозвучала. */
	public static volatile long playing = -1;
	public static volatile float progress;
	public static volatile String error;

	private Memo() {
	}

	private static void run(String n, Runnable r) {
		Thread t = new Thread(() -> {
			try {
				r.run();
			} catch (Throwable e) {
				error = "Ошибка звука";
				Craftofon.LOG.warn("Голосовое: {}", e.toString());
			}
		}, n);
		t.setDaemon(true);
		t.start();
	}

	public static int seconds() {
		return frames / 50;
	}

	public static void start() {
		stopPlay();
		int s = ++rec;
		frames = 0;
		error = null;
		ByteArrayOutputStream o = out = new ByteArrayOutputStream();
		recording = true;
		run("craftofon-memo", () -> {
			long dev = 0;
			try {
				OpusEncoder enc = new OpusEncoder(RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP);
				enc.setBitrate(14000);
				enc.setComplexity(6);
				String m = Voice.micName;
				dev = ALC11.alcCaptureOpenDevice(m.isEmpty() ? null : m, RATE, AL10.AL_FORMAT_MONO16, RATE);
				if (dev == 0 && !m.isEmpty()) dev = ALC11.alcCaptureOpenDevice((CharSequence) null, RATE, AL10.AL_FORMAT_MONO16, RATE);
				if (dev == 0) {
					error = "Микрофон не найден";
					return;
				}
				ALC11.alcCaptureStart(dev);
				short[] pcm = new short[FRAME];
				byte[] b = new byte[400];
				while (s == rec && recording && frames < MAX_SECONDS * 50) {
					if (ALC10.alcGetInteger(dev, ALC11.ALC_CAPTURE_SAMPLES) < FRAME) {
						Thread.sleep(4);
						continue;
					}
					ALC11.alcCaptureSamples(dev, pcm, FRAME);
					double sum = 0;
					for (int i = 0; i < FRAME; i++) {
						pcm[i] = (short) Math.max(-32767, Math.min(32767, pcm[i] * Voice.micGain));
						sum += (double) pcm[i] * pcm[i];
					}
					Voice.level = Math.max(Voice.level * 0.8f, Math.min(1, (float) Math.sqrt(sum / FRAME) / 32768f * 6));
					int n = enc.encode(pcm, 0, FRAME, b, 0, b.length);
					synchronized (o) {
						if (n <= 0 || o.size() + n + 2 > 58000) break;
						o.write(n >> 8);
						o.write(n);
						o.write(b, 0, n);
					}
					frames++;
				}
			} catch (Exception e) {
				error = "Ошибка микрофона";
				Craftofon.LOG.warn("Запись: {}", e.toString());
			} finally {
				if (dev != 0) {
					ALC11.alcCaptureStop(dev);
					ALC11.alcCaptureCloseDevice(dev);
				}
				Voice.level = 0;
			}
		});
	}

	/** Закончить запись. Меньше половины секунды — null: нажали случайно. */
	public static byte[] finish() {
		recording = false;
		rec++;
		ByteArrayOutputStream o = out;
		if (o == null || frames < 25) return null;
		synchronized (o) {
			return o.toByteArray();
		}
	}

	public static void cancel() {
		recording = false;
		rec++;
	}

	public static void stopPlay() {
		play++;
		playing = -1;
	}

	public static void play(long key, byte[] d) {
		int s = ++play;
		playing = key;
		progress = 0;
		run("craftofon-memo-play", () -> {
			SourceDataLine line = null;
			try {
				AudioFormat f = new AudioFormat(RATE, 16, 1, true, false);
				line = AudioSystem.getSourceDataLine(f);
				line.open(f, FRAME * 2 * 6);
				line.start();
				OpusDecoder dec = new OpusDecoder(RATE, 1);
				short[] pcm = new short[FRAME];
				byte[] raw = new byte[FRAME * 2];
				for (int p = 0; p + 2 <= d.length && s == play; ) {
					int n = (d[p] & 255) << 8 | d[p + 1] & 255;
					p += 2;
					if (n == 0 || p + n > d.length) break;
					try {
						dec.decode(d, p, n, pcm, 0, FRAME, false);
					} catch (Exception e) {
						Arrays.fill(pcm, (short) 0);
					}
					p += n;
					for (int i = 0; i < FRAME; i++) {
						int v = (int) Math.max(-32767, Math.min(32767, pcm[i] * Voice.volume));
						raw[i * 2] = (byte) v;
						raw[i * 2 + 1] = (byte) (v >> 8);
					}
					line.write(raw, 0, raw.length);
					progress = p / (float) d.length;
				}
				if (s == play) line.drain();
			} catch (Exception e) {
				error = "Нет устройства вывода";
			} finally {
				if (line != null) line.close();
				if (s == play) playing = -1;
			}
		});
	}
}
