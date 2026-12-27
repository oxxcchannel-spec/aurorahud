package kz.alish.auroraphone.voice;

/** Звук как из трубки: срезаны басы и верх, лёгкое сжатие. Состояние хранится между кадрами. */
final class PhoneDsp {
	private float lp1, lp2, hp, prev;

	short[] process(short[] in, boolean effect, float volume) {
		short[] out = new short[in.length];
		for (int i = 0; i < in.length; i++) {
			float x = in[i] / 32768f, y = x;
			if (effect) {
				lp1 += 0.36f * (x - lp1);
				lp2 += 0.36f * (lp1 - lp2);
				hp = 0.95f * (hp + lp2 - prev);
				prev = lp2;
				y = (float) Math.tanh(hp * 1.9f) * 0.85f;
			}
			y *= volume;
			if (Math.abs(y) > 0.8f) y = Math.signum(y) * (0.8f + 0.2f * (float) Math.tanh((Math.abs(y) - 0.8f) * 5));
			out[i] = (short) Math.round(Math.max(-1, Math.min(1, y)) * 32767);
		}
		return out;
	}
}
