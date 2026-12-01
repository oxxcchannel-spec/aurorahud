package kz.alish.aurorahud.render;

/** Плавные значения, не зависящие от FPS. */
public final class Anim {
	private Anim() {
	}

	/** Экспоненциальное приближение к цели. speed ~ «во сколько раз в секунду». */
	public static float approach(float current, float target, float speed, float dt) {
		float k = 1f - (float) Math.exp(-speed * dt);
		float v = current + (target - current) * k;
		if (Math.abs(target - v) < 0.0005f) v = target;
		return v;
	}

	/** Пружина: хранит позицию и скорость, даёт лёгкий «перелёт». */
	public static final class Spring {
		public float pos, vel;
		private boolean init;

		public float update(float target, float stiffness, float damping, float dt) {
			if (!init) {
				pos = target;
				init = true;
				return pos;
			}
			// несколько подшагов для стабильности при низком FPS
			int steps = Math.max(1, (int) Math.ceil(dt / 0.008f));
			float h = dt / steps;
			for (int i = 0; i < steps; i++) {
				float force = (target - pos) * stiffness - vel * damping;
				vel += force * h;
				pos += vel * h;
			}
			if (Math.abs(target - pos) < 0.01f && Math.abs(vel) < 0.01f) {
				pos = target;
				vel = 0;
			}
			return pos;
		}

		public void snap(float v) {
			pos = v;
			vel = 0;
			init = true;
		}
	}

	public static float easeOutCubic(float t) {
		t = Math.max(0, Math.min(1, t));
		float u = 1 - t;
		return 1 - u * u * u;
	}

	public static float easeOutBack(float t) {
		t = Math.max(0, Math.min(1, t));
		float c1 = 1.70158f, c3 = c1 + 1;
		return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
	}
}
