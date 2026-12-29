package kz.alish.craftofon.voice;

import de.maxhenkel.rnnoise4j.Denoiser;
import kz.alish.craftofon.Craftofon;

import java.util.Arrays;

/** Шумоподавление RNNoise: убирает клавиатуру, вентилятор и гул, оставляет голос. Кадры по 10 мс, 48 кГц. */
public final class Clean implements AutoCloseable {
	private static boolean broken;
	private Denoiser d;
	/** Насколько похоже на голос в последнем кадре, от 0 до 1. */
	public float voice = 1;

	/** Обработать n отсчётов на месте. on — включено ли; если библиотека не запустилась, звук не меняется. */
	public void process(short[] a, int n, boolean on) {
		voice = 1;
		if (!on || broken) return;
		try {
			if (d == null) d = new Denoiser();
			int f = d.getFrameSize();
			voice = 0;
			for (int i = 0; i + f <= n; i += f) {
				short[] b = Arrays.copyOfRange(a, i, i + f);
				voice = Math.max(voice, d.denoiseInPlace(b));
				System.arraycopy(b, 0, a, i, f);
			}
		} catch (Throwable e) {
			broken = true;
			voice = 1;
			Craftofon.LOG.warn("Шумоподавление не запустилось: {}", e.toString());
		}
	}

	public static boolean works() {
		return !broken;
	}

	@Override
	public void close() {
		if (d != null) d.close();
		d = null;
	}
}
