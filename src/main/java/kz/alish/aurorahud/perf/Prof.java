package kz.alish.aurorahud.perf;

/** Сколько миллисекунд на кадр тратит сам Aurora HUD (сглаженно). */
public final class Prof {
	public static final String[] NAMES = {"HUD на экране", "Мир (метки, голограмма, косметика…)", "Тик (карта, сортировка, стройка…)"};
	private static final float[] avg = new float[3];
	private static final long[] acc = new long[3];

	private Prof() {
	}

	public static long start() {
		return System.nanoTime();
	}

	public static void end(int slot, long t0) {
		acc[slot] += System.nanoTime() - t0;
	}

	/** Раз в кадр: накопленное за кадр → скользящее среднее. */
	public static void frame() {
		for (int i = 0; i < 3; i++) {
			if (i == 2) continue;
			avg[i] = avg[i] * 0.95f + acc[i] / 1e6f * 0.05f;
			acc[i] = 0;
		}
	}

	/** Раз в тик для тиковых задач. */
	public static void tickDone() {
		avg[2] = avg[2] * 0.9f + acc[2] / 1e6f * 0.1f;
		acc[2] = 0;
	}

	public static float ms(int slot) {
		return avg[slot];
	}

	public static float total() {
		return avg[0] + avg[1];
	}
}
