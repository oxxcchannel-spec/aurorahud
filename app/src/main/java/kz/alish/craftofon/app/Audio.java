package kz.alish.craftofon.app;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.os.Build;
import android.util.Log;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import kz.alish.craftofon.net.PhoneNet;
import kz.alish.craftofon.voice.Jitter;
import kz.alish.craftofon.voice.Level;

/** Звук звонка: микрофон → Opus → собеседники и обратно. Эхо и шум убирает сам Android. */
final class Audio implements PhoneNet.Media {
	private static final int RATE = 48000, FRAME = 960;
	private static final byte[] END = {0};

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

	private final AudioManager am;
	private final Consumer<byte[]> out;
	private final Map<String, Track> tracks = new ConcurrentHashMap<>();
	private volatile int session;
	private volatile long mineAt;
	private AudioFocusRequest focus;
	private volatile boolean loud, on;
	/** Что не так со звуком; null — всё хорошо. */
	volatile String error;
	volatile int sent, played;
	/** Только в отладочной сборке: вместо микрофона — ровный голос-пищалка. */
	volatile boolean fake;

	Audio(Context c, Consumer<byte[]> out) {
		am = c.getSystemService(AudioManager.class);
		this.out = out;
	}

	boolean talking(String id, boolean me) {
		Track t = tracks.get(id);
		return System.currentTimeMillis() - (me ? mineAt : t == null ? 0 : t.at) < 250;
	}

	boolean loud() {
		return loud;
	}

	/** Громкая связь или динамик у уха (или наушники, если подключены). */
	void loud(boolean v) {
		loud = v;
		if (on) route();
	}

	private void route() {
		try {
			if (Build.VERSION.SDK_INT >= 31) {
				AudioDeviceInfo best = null;
				for (AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
					int t = d.getType();
					if (loud ? t == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER : t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == AudioDeviceInfo.TYPE_BLE_HEADSET || t == AudioDeviceInfo.TYPE_WIRED_HEADSET || t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_USB_HEADSET) best = d;
				}
				if (best != null) am.setCommunicationDevice(best);
				else am.clearCommunicationDevice();
			} else am.setSpeakerphoneOn(loud);
		} catch (RuntimeException e) {
			Log.w(Phone.TAG, "динамик", e);
		}
	}

	@Override
	public void add(String id) {
		tracks.computeIfAbsent(id, k -> {
			try {
				return new Track();
			} catch (Exception e) {
				Log.w(Phone.TAG, "декодер", e);
				return null;
			}
		});
	}

	@Override
	public void remove(String id) {
		tracks.remove(id);
	}

	@Override
	public void slow(String id, boolean slow) {
		Track t = tracks.get(id);
		if (t != null) t.jitter.slow(slow);
	}

	@Override
	public void sound(String id, String what) {
		// звуки игры вокруг собеседника: на телефоне их нет
	}

	@Override
	public void start() {
		int s = ++session;
		on = true;
		error = null;
		focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attrs()).build();
		am.requestAudioFocus(focus);
		am.setMode(AudioManager.MODE_IN_COMMUNICATION);
		route();
		run("craftofon-mic", () -> mic(s));
		run("craftofon-speaker", () -> speaker(s));
	}

	@Override
	public void stop() {
		session++;
		on = false;
		if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice();
		else am.setSpeakerphoneOn(false);
		am.setMode(AudioManager.MODE_NORMAL);
		if (focus != null) am.abandonAudioFocusRequest(focus);
		Log.i(Phone.TAG, "звук: отправлено " + sent + ", сыграно " + played);
	}

	private static AudioAttributes attrs() {
		return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
	}

	private void run(String n, Runnable r) {
		Thread t = new Thread(() -> {
			android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
			try {
				r.run();
			} catch (Throwable e) {
				error = "Ошибка звука";
				Log.w(Phone.TAG, n, e);
			}
		}, n);
		t.start();
	}

	private static OpusEncoder encoder() throws Exception {
		OpusEncoder e = new OpusEncoder(RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP);
		e.setBitrate(40000);
		e.setComplexity(5);
		e.setUseInbandFEC(true);
		e.setPacketLossPercent(10);
		return e;
	}

	@SuppressLint("MissingPermission")
	private void mic(int s) {
		int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
		AudioRecord r;
		try {
			r = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(min, FRAME * 2 * 4));
		} catch (RuntimeException e) {
			error = "Нет доступа к микрофону";
			return;
		}
		if (r.getState() != AudioRecord.STATE_INITIALIZED) {
			r.release();
			error = "Нет доступа к микрофону";
			return;
		}
		AcousticEchoCanceler aec = AcousticEchoCanceler.isAvailable() ? AcousticEchoCanceler.create(r.getAudioSessionId()) : null;
		NoiseSuppressor ns = NoiseSuppressor.isAvailable() ? NoiseSuppressor.create(r.getAudioSessionId()) : null;
		if (aec != null) aec.setEnabled(true);
		if (ns != null) ns.setEnabled(true);
		try {
			OpusEncoder enc = encoder();
			Level lvl = new Level(0.4f, 8);
			short[] pcm = new short[FRAME];
			byte[] buf = new byte[1000];
			boolean was = false;
			long k = 0;
			r.startRecording();
			while (s == session) {
				int n = 0;
				while (n < FRAME && s == session) {
					int got = r.read(pcm, n, FRAME - n);
					if (got < 0) throw new IllegalStateException("микрофон " + got);
					n += got;
				}
				if (n < FRAME) break;
				if (fake) for (int i = 0; i < FRAME; i++, k++) pcm[i] = (short) (k / 9600 % 3 == 2 ? 0 : 3000 * Math.sin(k * 0.03) + 1500 * Math.sin(k * 0.07));
				lvl.process(pcm, FRAME, 1, true, 1);
				if (!lvl.speech) {
					if (was) out.accept(END);
					was = false;
					continue;
				}
				was = true;
				mineAt = System.currentTimeMillis();
				int len;
				try {
					len = enc.encode(pcm, 0, FRAME, buf, 0, buf.length);
				} catch (Exception | AssertionError e) {
					// кодек иногда спотыкается на странном звуке: начинаем с чистого, а не молчим до конца звонка
					enc = encoder();
					continue;
				}
				if (len > 1) {
					out.accept(Arrays.copyOf(buf, len));
					sent++;
				}
			}
		} catch (Exception e) {
			error = "Ошибка микрофона";
			Log.w(Phone.TAG, "микрофон", e);
		} finally {
			if (aec != null) aec.release();
			if (ns != null) ns.release();
			r.release();
		}
	}

	@Override
	public void voice(String id, int seq, byte[] opus) {
		Track t = tracks.get(id);
		if (t != null) t.jitter.put(seq, opus);
	}

	/** Очередные 20 мс одного собеседника; false — он молчит. */
	private boolean next(Track t) {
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
		} catch (Exception | AssertionError e) {
			return false;
		}
		t.lvl.process(t.pcm, FRAME, 1, true, 1);
		return true;
	}

	private static AudioTrack track(AudioAttributes a) {
		int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
		return new AudioTrack.Builder().setAudioAttributes(a).setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
				.setBufferSizeInBytes(Math.max(min, FRAME * 2 * 3)).setTransferMode(AudioTrack.MODE_STREAM).build();
	}

	private void speaker(int s) {
		AudioTrack t = track(attrs());
		try {
			t.play();
			float[] mix = new float[FRAME];
			short[] pcm = new short[FRAME];
			while (s == session) {
				Arrays.fill(mix, 0);
				for (Track k : tracks.values()) if (next(k)) for (int i = 0; i < FRAME; i++) mix[i] += k.pcm[i] / 32768f;
				for (int i = 0; i < FRAME; i++) {
					float v = mix[i] * 1.3f, a = Math.abs(v);
					if (a > 0.6f) v = Math.signum(v) * (0.6f + 0.38f * (float) Math.tanh((a - 0.6f) / 0.38f));
					pcm[i] = (short) (v * 32767);
				}
				if (t.write(pcm, 0, FRAME) < 0) break;
			}
		} finally {
			t.release();
		}
	}

	private volatile int memo;

	/** Проиграть голосовое сообщение; повторный вызов останавливает. */
	void memo(byte[] d, Runnable end) {
		int id = ++memo;
		run("craftofon-memo", () -> {
			AudioTrack t = track(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
			try {
				OpusDecoder dec = new OpusDecoder(RATE, 1);
				short[] pcm = new short[FRAME];
				t.play();
				for (int p = 0; p + 2 <= d.length && id == memo; ) {
					int n = (d[p] & 255) << 8 | d[p + 1] & 255;
					p += 2;
					if (n == 0 || p + n > d.length) break;
					dec.decode(d, p, n, pcm, 0, FRAME, false);
					p += n;
					t.write(pcm, 0, FRAME);
				}
				if (id == memo) Thread.sleep(150);
			} catch (Exception e) {
				Log.w(Phone.TAG, "голосовое", e);
			} finally {
				t.release();
				end.run();
			}
		});
	}

	void memoStop() {
		memo++;
	}
}
