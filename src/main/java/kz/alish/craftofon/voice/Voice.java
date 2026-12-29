package kz.alish.craftofon.voice;

import kz.alish.craftofon.Craftofon;
import kz.alish.craftofon.net.PhoneNet;
import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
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
import java.util.TreeMap;
import java.util.function.Consumer;

/** Голос звонка: микрофон → Opus → собеседник и обратно. Работает только во время разговора. */
public final class Voice implements PhoneNet.Media {
	private static final int RATE = 48000, FRAME = 960, READY = 4;

	public static volatile boolean phoneEffect = true;
	public static volatile float volume = 1f, micGain = 1f;
	/** Имя микрофона, пустое — тот, что выбран в системе. */
	public static volatile String micName = "";
	/** Что не так со звуком, null — всё хорошо. */
	public static volatile String micError, outError;
	/** Уровень своего микрофона 0…1 и когда последний раз говорили. */
	public static volatile float level;
	private static volatile long mineAt, peerAt;
	private static volatile String peer = "";
	public static volatile int sent, played;

	private final Consumer<byte[]> out;
	private volatile int session;
	private final TreeMap<Integer, byte[]> jitter = new TreeMap<>();

	public Voice(Consumer<byte[]> out) {
		this.out = out;
	}

	/** Говорит ли сейчас этот участник. */
	public static boolean talking(String id) {
		return System.currentTimeMillis() - (id.equals(peer) ? peerAt : mineAt) < 250;
	}

	public static List<String> mics() {
		try {
			List<String> l = ALUtil.getStringList(0L, ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
			return l == null ? List.of() : new ArrayList<>(l);
		} catch (RuntimeException e) {
			return List.of();
		}
	}

	@Override
	public void start(String who) {
		int s = ++session;
		Memo.cancel();
		Memo.stopPlay();
		peer = who;
		synchronized (jitter) {
			jitter.clear();
		}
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

	private void mic(int s) {
		OpusEncoder enc;
		try {
			enc = new OpusEncoder(RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP);
			enc.setBitrate(28000);
			enc.setComplexity(5);
		} catch (Exception e) {
			micError = "Не запустился кодек";
			return;
		}
		String open = null;
		long dev = 0;
		short[] pcm = new short[FRAME];
		byte[] buf = new byte[1000];
		int hold = 0;
		try {
			while (s == session) {
				// микрофон можно сменить прямо во время разговора
				if (dev == 0 || !micName.equals(open)) {
					if (dev != 0) ALC11.alcCaptureCloseDevice(dev);
					open = micName;
					dev = ALC11.alcCaptureOpenDevice(open.isEmpty() ? null : open, RATE, AL10.AL_FORMAT_MONO16, RATE);
					if (dev == 0 && !open.isEmpty()) dev = ALC11.alcCaptureOpenDevice((CharSequence) null, RATE, AL10.AL_FORMAT_MONO16, RATE);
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
				double sum = 0;
				for (int i = 0; i < FRAME; i++) {
					float v = pcm[i] * micGain;
					pcm[i] = (short) Math.max(-32767, Math.min(32767, v));
					sum += (double) pcm[i] * pcm[i];
				}
				float rms = (float) Math.sqrt(sum / FRAME) / 32768f;
				level = Math.max(level * 0.8f, Math.min(1, rms * 6));
				// тишину не передаём; хвост 400 мс, чтобы не резать концы слов
				if (rms > 0.006f) hold = 20;
				else if (hold > 0) hold--;
				if (hold == 0) continue;
				if (rms > 0.012f) mineAt = System.currentTimeMillis();
				int n = enc.encode(pcm, 0, FRAME, buf, 0, buf.length);
				if (n > 0) {
					out.accept(Arrays.copyOf(buf, n));
					sent++;
				}
			}
		} catch (Exception e) {
			micError = "Ошибка микрофона";
			Craftofon.LOG.warn("Микрофон: {}", e.toString());
		} finally {
			if (dev != 0) {
				ALC11.alcCaptureStop(dev);
				ALC11.alcCaptureCloseDevice(dev);
			}
		}
	}

	@Override
	public void voice(int seq, byte[] opus) {
		synchronized (jitter) {
			if (jitter.size() < 60) jitter.put(seq, opus);
		}
	}

	private void speaker(int s) {
		AudioFormat f = new AudioFormat(RATE, 16, 1, true, false);
		SourceDataLine line = null;
		PhoneDsp dsp = new PhoneDsp();
		try {
			OpusDecoder dec = new OpusDecoder(RATE, 1);
			try {
				line = AudioSystem.getSourceDataLine(f);
				line.open(f, FRAME * 2 * 4);
				line.start();
				outError = null;
			} catch (Exception e) {
				outError = "Нет устройства вывода";
				line = null;
			}
			short[] pcm = new short[FRAME];
			byte[] raw = new byte[FRAME * 2];
			int next = 0, lost = 0;
			boolean run = false;
			while (s == session) {
				byte[] d = null;
				boolean gap = false;
				synchronized (jitter) {
					while (run && !jitter.isEmpty() && jitter.firstKey() - next < 0) jitter.pollFirstEntry();
					if (!run && jitter.size() >= READY) {
						run = true;
						next = jitter.firstKey();
						lost = 0;
					}
					// накопилось лишнее — подтянуться к настоящему времени
					while (run && jitter.size() > 14) {
						jitter.pollFirstEntry();
						next = jitter.firstKey();
					}
					if (run) {
						d = jitter.remove(next);
						if (d == null) {
							gap = !jitter.isEmpty() || lost < 4;
							lost++;
							if (lost > 6) {
								run = false;
								gap = false;
							} else if (!jitter.isEmpty()) next++;
						} else {
							next++;
							lost = 0;
						}
					} else if (!jitter.isEmpty() && lost++ > 12) {
						// короткая фраза: дальше ничего не пришло — доиграть, что есть
						run = true;
						next = jitter.firstKey();
						lost = 0;
					}
				}
				try {
					if (d != null) dec.decode(d, 0, d.length, pcm, 0, FRAME, false);
					else if (gap) dec.decode(null, 0, 0, pcm, 0, FRAME, false);
					else Arrays.fill(pcm, (short) 0);
				} catch (Exception e) {
					Arrays.fill(pcm, (short) 0);
				}
				if (d != null) {
					played++;
					peerAt = System.currentTimeMillis();
				}
				short[] o = dsp.process(pcm, phoneEffect, volume);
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
