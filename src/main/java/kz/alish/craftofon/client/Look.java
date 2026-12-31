package kz.alish.craftofon.client;

import kz.alish.craftofon.render.Mc;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Внешний вид телефона: цвет корпуса, цвет темы и живые обои. */
public final class Look {
	public static final String[] BODY_NAMES = {"Графит", "Снег", "Сакура", "Аметист", "Изумруд", "Золото"}, THEME_NAMES = {"Изумруд", "Небо", "Аметист", "Сакура", "Закат", "Бирюза"};
	private static final int[] BODY = {0xFF2C2C34, 0xFFE2E2E8, 0xFFE59AB5, 0xFF7A5AB8, 0xFF2F8F5B, 0xFFD9A441};
	private static final int[] THEME = {0xFF3FA050, 0xFF3B82E0, 0xFF8A5AE0, 0xFFD85A92, 0xFFE07A2A, 0xFF1FA39A};
	/** Живые обои идут после четырёх обоев из блоков. */
	static final String[] LIVE = {"Сияние", "Ночь", "Закат", "Снег"};
	private static final int[] FLAT = {0xFF1C4A55, 0xFF20265A, 0xFFB45A78, 0xFF4A6A98};

	private Look() {
	}

	public static int body() {
		return BODY[Cfg.get().body];
	}

	/** Надписи на самом корпусе. */
	public static int ink() {
		return Cfg.get().body == 0 || Cfg.get().body == 3 || Cfg.get().body == 4 ? 0xFFFFFFFF : 0xFF2A2A30;
	}

	public static int accent() {
		return THEME[Cfg.get().theme];
	}

	static boolean live() {
		return Cfg.get().wallpaper >= PhoneScreen.WALLS.length;
	}

	/** Ровный цвет живых обоев: для маленького телефона в руке. */
	static int flat() {
		return FLAT[Cfg.get().wallpaper - PhoneScreen.WALLS.length];
	}

	private static float noise(int i) {
		int h = i * 374761393;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65536f;
	}

	private static void hills(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, float base, float high, int seed, int color) {
		int h = y2 - y1;
		for (int x = x1; x < x2; x += 4) {
			float t = (x - x1) / 26f + seed;
			float v = base + high * (float) (Math.sin(t) * 0.6 + Math.sin(t * 2.3 + seed) * 0.4);
			int top = y2 - Math.round(h * v) / 4 * 4;
			g.fill(x, Math.max(y1, top), Math.min(x2, x + 4), y2, color);
		}
	}

	private static void stars(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int n, float part) {
		long now = System.currentTimeMillis();
		for (int i = 0; i < n; i++) {
			int x = x1 + (int) (noise(i) * (x2 - x1 - 1)), y = y1 + (int) (noise(i + 91) * (y2 - y1) * part);
			int a = 70 + (int) (110 * (0.5 + 0.5 * Math.sin(now / 900.0 + i * 1.7)));
			g.fill(x, y, x + 1, y + 1, a << 24 | 0xFFFFFF);
		}
	}

	static void live(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
		int k = Cfg.get().wallpaper - PhoneScreen.WALLS.length, w = x2 - x1, h = y2 - y1;
		double t = System.currentTimeMillis() % 1_000_000 / 1000.0;
		switch (k) {
			case 0 -> {
				g.fillGradient(x1, y1, x2, y2, 0xFF060B1E, 0xFF14404A);
				stars(g, x1, y1, x2, y2, 24, 0.6f);
				for (int b = 0; b < 2; b++) for (int x = x1; x < x2; x += 4) {
					double p = (x - x1) / 24.0 + b * 2.1;
					int top = y1 + (int) (h * (0.2 + b * 0.13) + Math.sin(p + t * 0.35) * h * 0.06 + Math.sin(p * 2.3 - t * 0.2) * h * 0.03), len = (int) (h * (0.2 + 0.07 * Math.sin(p * 1.7 + t * 0.5)));
					int a = (int) (95 + 45 * Math.sin(p * 1.4 + t * 0.6)), c = b == 0 ? 0x4DFFB8 : 0x9A6BFF;
					int to = Math.min(x2, x + 4), low = Math.min(y2, top + len);
					if (top < low) g.fillGradient(x, top, to, low, c, a << 24 | c);
					if (low < y2) g.fillGradient(x, low, to, Math.min(y2, low + len / 4), a << 24 | c, c);
				}
				hills(g, x1, y1, x2, y2, 0.2f, 0.06f, 1, 0xFF0C2430);
				hills(g, x1, y1, x2, y2, 0.12f, 0.05f, 4, 0xFF081820);
			}
			case 1 -> {
				g.fillGradient(x1, y1, x2, y2, 0xFF080B22, 0xFF353A78);
				stars(g, x1, y1, x2, y2, 40, 0.75f);
				int s = Math.max(6, w / 9), mx = x2 - s - w / 8, my = y1 + h / 7;
				g.fill(mx - 2, my - 2, mx + s + 2, my + s + 2, 0x28FFFFFF);
				g.fill(mx, my, mx + s, my + s, 0xFFF2EED8);
				g.fill(mx + s / 4, my + s / 3, mx + s / 2, my + s / 2, 0xFFD5CFB4);
				hills(g, x1, y1, x2, y2, 0.22f, 0.07f, 2, 0xFF23285A);
				hills(g, x1, y1, x2, y2, 0.13f, 0.05f, 6, 0xFF161A40);
			}
			case 2 -> {
				int m = y1 + h * 55 / 100;
				g.fillGradient(x1, y1, x2, m, 0xFF2A1C50, 0xFFB4487A);
				g.fillGradient(x1, m, x2, y2, 0xFFB4487A, 0xFFFFB066);
				stars(g, x1, y1, x2, y2, 14, 0.3f);
				int s = Math.max(10, w / 5), sx = x1 + w / 2 - s / 2, sy = m + h / 12;
				g.fill(sx - 3, sy - 3, sx + s + 3, sy + s + 3, 0x30FFE0A0);
				g.fill(sx, sy, sx + s, sy + s, 0xFFFFE2A0);
				hills(g, x1, y1, x2, y2, 0.24f, 0.07f, 3, 0xFF6E2F5E);
				hills(g, x1, y1, x2, y2, 0.14f, 0.05f, 8, 0xFF3E1D42);
			}
			default -> {
				g.fillGradient(x1, y1, x2, y2, 0xFF16223E, 0xFF6C8DB8);
				hills(g, x1, y1, x2, y2, 0.26f, 0.07f, 5, 0xFF4C6790);
				hills(g, x1, y1, x2, y2, 0.15f, 0.05f, 9, 0xFFC9D8EA);
				for (int i = 0; i < 34; i++) {
					double sp = 9 + noise(i + 7) * 14;
					int x = x1 + (int) Math.floorMod((long) (noise(i) * w + Math.sin(t * 0.7 + i) * 5), (long) w), y = y1 + (int) ((noise(i + 40) * h + t * sp) % h), z = i % 3 == 0 ? 2 : 1;
					g.fill(x, y, Math.min(x2, x + z), Math.min(y2, y + z), 0xD0FFFFFF);
				}
			}
		}
	}
}
