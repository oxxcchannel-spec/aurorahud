package kz.alish.aurorahud.music;

/**
 * Пульс музыки. Windows отдаёт только громкость плеера (без частот), поэтому «удар» —
 * это резкий рост громкости относительно последних секунд.
 */
public final class Beat {
	public static BeatSettings settings;
	private static final int N = 64;
	private static final float[] HIST = new float[N];
	private static int head;
	private static volatile float raw;
	private static float avg = 0.2f, dev = 0.05f, prev, peak = 0.3f;
	private static volatile long lastBeat;
	private static volatile int beats;
	private static float level;
	private static long levelAt;

	private Beat() {
	}

	/** Нужен ли вообще замер громкости (иначе фоновый процесс его не делает). */
	public static boolean wanted() {
		return settings != null && settings.enabled.on() || MusicModule.visualizerOn();
	}

	/** Новый замер громкости 0..1 (примерно 45 раз в секунду, поток чтения). */
	public static synchronized void level(float v) {
		raw = v;
		HIST[head] = v;
		head = (head + 1) % N;
		peak = Math.max(v, peak * 0.9985f);
		float rise = v - prev;
		prev = prev * 0.55f + v * 0.45f;
		float strength = v - avg;
		avg += (v - avg) * 0.03f;
		dev += (Math.abs(strength) - dev) * 0.03f;
		long now = System.currentTimeMillis();
		if (v > 0.04f && strength > dev * 1.15f && rise > 0.02f && now - lastBeat > 230) {
			lastBeat = now;
			beats++;
		}
	}

	public static boolean on() {
		return settings != null && settings.enabled.on() && Music.on() && Music.playing();
	}

	/** Громкость 0..1 относительно самого громкого места, сглаженная. */
	public static float level() {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - levelAt) / 1e9f);
		levelAt = now;
		float t = Music.playing() ? Math.min(1f, raw / Math.max(0.08f, peak)) : 0;
		float speed = t > level ? 28f : 7f;
		level += (t - level) * (1 - (float) Math.exp(-speed * dt));
		return level;
	}

	/** Вспышка удара 1 → 0 за треть секунды, с учётом силы из настроек. */
	public static float pulse() {
		if (!on()) return 0;
		float t = (System.currentTimeMillis() - lastBeat) / 330f;
		if (t >= 1 || t < 0) return 0;
		return (1 - t) * (1 - t) * settings.power.f();
	}

	/** Счётчик ударов: изменился — был новый удар. */
	public static int count() {
		return beats;
	}

	/** Громкость i шагов назад (для полосок). */
	public static synchronized float history(int i) {
		return Math.min(1f, HIST[Math.floorMod(head - 1 - i, N)] / Math.max(0.08f, peak));
	}
}
