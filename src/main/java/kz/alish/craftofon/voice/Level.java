package kz.alish.craftofon.voice;

/** Выравнивание громкости: тихий голос поднимает, громкий придерживает, шум в паузах не трогает. */
public final class Level {
	private static final float GOAL = 0.13f;
	private final float min, max;
	private float gain = 1, noise = 0.002f, x1, y1;
	private int hold;
	/** Громкость кадра до усиления и говорят ли сейчас. */
	float rms;
	public boolean speech;

	public Level(float min, float max) {
		this.min = min;
		this.max = max;
	}

	/** voice — насколько это похоже на голос: по мнению шумоподавления, от 0 до 1. */
	public void process(short[] a, int n, float extra, boolean auto, float voice) {
		double sum = 0;
		for (int i = 0; i < n; i++) {
			// срез гула ниже 90 Гц
			float x = a[i] / 32768f, y = 0.9883f * (y1 + x - x1);
			x1 = x;
			y1 = y;
			a[i] = (short) Math.max(-32767, Math.min(32767, y * 32768));
			sum += y * y;
		}
		rms = (float) Math.sqrt(sum / n);
		// уровень шума: быстро вниз, медленно вверх
		noise += (rms - noise) * (rms < noise ? 0.2f : 0.002f);
		boolean loud = rms > Math.max(0.0028f, Math.min(0.02f, noise * 2.6f)) && voice > 0.25f;
		if (loud) hold = 25;
		else if (hold > 0) hold--;
		speech = hold > 0;
		float from = gain;
		if (auto && loud) {
			float want = Math.max(min, Math.min(max, GOAL / Math.max(0.0001f, rms)));
			gain += (want - gain) * (want < gain ? 0.25f : 0.05f);
		} else if (!auto) gain = 1;
		for (int i = 0; i < n; i++) {
			float g = from + (gain - from) * i / n, v = a[i] / 32768f * g * extra, m = Math.abs(v);
			// мягкий предел вместо хрипа
			if (m > 0.7f) v = Math.signum(v) * (0.7f + 0.28f * (float) Math.tanh((m - 0.7f) / 0.28f));
			a[i] = (short) (v * 32767);
		}
	}

	float gain() {
		return gain;
	}
}
