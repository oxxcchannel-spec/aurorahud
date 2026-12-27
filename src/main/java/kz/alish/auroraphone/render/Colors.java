package kz.alish.auroraphone.render;

public final class Colors {
	private Colors() {
	}

	public static int a(int c) {
		return (c >>> 24) & 0xFF;
	}

	public static int r(int c) {
		return (c >> 16) & 0xFF;
	}

	public static int g(int c) {
		return (c >> 8) & 0xFF;
	}

	public static int b(int c) {
		return c & 0xFF;
	}

	public static int argb(int a, int r, int g, int b) {
		return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(255, v));
	}

	/** Умножить альфу цвета на k (0..1). */
	public static int mulAlpha(int c, float k) {
		int a = Math.round(a(c) * Math.max(0, Math.min(1, k)));
		return (a << 24) | (c & 0xFFFFFF);
	}

	public static int withAlpha(int c, int a) {
		return (clamp(a) << 24) | (c & 0xFFFFFF);
	}

	public static int lerp(int c1, int c2, float t) {
		t = Math.max(0, Math.min(1, t));
		return argb(
				Math.round(a(c1) + (a(c2) - a(c1)) * t),
				Math.round(r(c1) + (r(c2) - r(c1)) * t),
				Math.round(g(c1) + (g(c2) - g(c1)) * t),
				Math.round(b(c1) + (b(c2) - b(c1)) * t));
	}

	/** Осветлить (k>0) или затемнить (k<0), сохраняя альфу. */
	public static int shade(int c, float k) {
		int target = k >= 0 ? (c | 0x00FFFFFF) : (c & 0xFF000000);
		return lerp(c, target, Math.abs(k));
	}

	/** HSV (0..1) → RGB без альфы. */
	public static int hsv(float h, float s, float v) {
		h = h - (float) Math.floor(h);
		int i = (int) (h * 6);
		float f = h * 6 - i;
		float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		float r, g, b;
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return argb(0, Math.round(r * 255), Math.round(g * 255), Math.round(b * 255)) & 0xFFFFFF;
	}

	/** RGB → {h, s, v} в диапазоне 0..1. */
	public static float[] toHsv(int c) {
		float r = r(c) / 255f, g = g(c) / 255f, b = b(c) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
		float d = max - min, h = 0;
		if (d > 0) {
			if (max == r) h = ((g - b) / d) % 6;
			else if (max == g) h = (b - r) / d + 2;
			else h = (r - g) / d + 4;
			h /= 6;
			if (h < 0) h += 1;
		}
		return new float[]{h, max == 0 ? 0 : d / max, max};
	}
}
