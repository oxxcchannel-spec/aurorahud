package kz.alish.aurorahud.voice;

/** Обработка одного голосового потока (48 кГц, моно, кадры по 960 сэмплов). Хранит состояние между кадрами. */
public final class VoiceDsp {
	private static final int SR = 48000;
	private final float[] ring = new float[1 << 15];
	private int w;
	private float pitchPhase;
	private double t;
	private float lp1, lp2, hp, hpPrev;
	private final float[] combA = new float[1559], combB = new float[1693], combC = new float[1879];
	private int ca, cb, cc;
	private final float[] echo = new float[SR / 3 + 10];
	private int ep;
	private long noise = 12345;

	private float read(double delay) {
		double pos = w - delay;
		while (pos < 0) pos += ring.length;
		int i0 = (int) pos;
		float f = (float) (pos - i0);
		float a = ring[i0 & (ring.length - 1)], b = ring[(i0 + 1) & (ring.length - 1)];
		return a + (b - a) * f;
	}

	/** Сдвиг высоты тона без изменения длительности: две «головки» с плавной сменой. */
	private float pitch(float x, float ratio) {
		final int win = 2400;
		ring[w & (ring.length - 1)] = x;
		w++;
		pitchPhase += (1 - ratio) / win;
		while (pitchPhase >= 1) pitchPhase -= 1;
		while (pitchPhase < 0) pitchPhase += 1;
		float p2 = pitchPhase + 0.5f;
		if (p2 >= 1) p2 -= 1;
		float g1 = (float) Math.sin(Math.PI * pitchPhase), g2 = (float) Math.sin(Math.PI * p2);
		return read(pitchPhase * win + 4) * g1 * g1 + read(p2 * win + 4) * g2 * g2;
	}

	private float lowpass(float x, float a) {
		lp1 += a * (x - lp1);
		lp2 += a * (lp1 - lp2);
		return lp2;
	}

	private float highpass(float x, float a) {
		hp = a * (hp + x - hpPrev);
		hpPrev = x;
		return hp;
	}

	private float rnd() {
		noise = noise * 6364136223846793005L + 1442695040888963407L;
		return ((noise >>> 40) / (float) (1 << 24)) * 2 - 1;
	}

	public short[] process(short[] in, VoiceSettings.Effect fx, float mix, float gainDb) {
		int n = in.length;
		short[] out = new short[n];
		float gain = (float) Math.pow(10, gainDb / 20.0);
		for (int i = 0; i < n; i++) {
			float x = in[i] / 32768f;
			float y = x;
			t += 1.0 / SR;
			switch (fx) {
				case DEEP -> y = pitch(x, 0.74f);
				case GIANT -> y = lowpass(pitch(x, 0.62f), 0.35f) * 1.3f;
				case HIGH -> y = pitch(x, 1.6f);
				case ROBOT -> {
					float r = x * (float) Math.sin(2 * Math.PI * 55 * t);
					y = Math.round(r * 24) / 24f * 1.6f;
				}
				case RADIO -> {
					float b = highpass(lowpass(x, 0.3f), 0.92f);
					y = (float) Math.tanh(b * 4) * 0.6f + rnd() * 0.012f;
				}
				case PHONE -> y = (float) Math.tanh(highpass(lowpass(x, 0.22f), 0.85f) * 2.2f) * 0.8f;
				case ECHO -> {
					float d = echo[ep];
					y = x + d * 0.55f;
					echo[ep] = x + d * 0.42f;
					ep = (ep + 1) % echo.length;
				}
				case CAVE -> {
					float a = combA[ca], b = combB[cb], c = combC[cc];
					combA[ca] = x + a * 0.76f;
					combB[cb] = x + b * 0.74f;
					combC[cc] = x + c * 0.72f;
					ca = (ca + 1) % combA.length;
					cb = (cb + 1) % combB.length;
					cc = (cc + 1) % combC.length;
					y = x * 0.7f + (a + b + c) * 0.22f;
				}
				case DEMON -> {
					float p = pitch(x, 0.6f);
					y = (float) Math.tanh(p * 3f) * 0.75f + p * 0.3f * (float) Math.sin(2 * Math.PI * 30 * t);
				}
				case ALIEN -> {
					float p = pitch(x, 1.25f);
					y = p * (0.6f + 0.4f * (float) Math.sin(2 * Math.PI * 7 * t)) * (float) Math.sin(2 * Math.PI * 320 * t) * 1.8f;
				}
				case UNDERWATER -> {
					ring[w & (ring.length - 1)] = x;
					w++;
					double d = 120 + 90 * Math.sin(2 * Math.PI * 4.5 * t);
					y = lowpass(read(d), 0.06f) * 2.2f;
				}
				default -> {
				}
			}
			float v = (x * (1 - mix) + y * mix) * gain;
			if (Math.abs(v) > 0.7f) v = (float) Math.tanh(v); // мягкий ограничитель
			out[i] = (short) Math.max(-32767, Math.min(32767, Math.round(v * 32767)));
		}
		return out;
	}

	public static float levelDb(short[] a) {
		if (a == null || a.length == 0) return -100;
		double s = 0;
		for (short v : a) s += (v / 32768.0) * (v / 32768.0);
		double rms = Math.sqrt(s / a.length);
		return (float) (20 * Math.log10(Math.max(1e-6, rms)));
	}
}
