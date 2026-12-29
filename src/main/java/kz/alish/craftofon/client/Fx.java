package kz.alish.craftofon.client;

/** Маски, фильтры и позы для камеры. Здесь же сами фильтры: они меняют готовый кадр. */
public final class Fx {
	/** Имя и предмет-значок. Ноль — ничего. */
	public static final String[][] MASKS = {{"Без маски", "barrier"}, {"Собачка", "bone"}, {"Котик", "cod"}, {"Зайка", "carrot"}, {"Корона", "gold_ingot"}, {"Крутые очки", "spyglass"}, {"Чертёнок", "blaze_powder"},
			{"Ангел", "feather"}, {"Влюблён", "red_dye"}, {"Венок", "dandelion"}, {"Радуга", "prismarine_crystals"}, {"Клоун", "red_wool"}, {"Большая голова", "melon"}, {"Усы и шляпа", "ink_sac"}};
	public static final String[][] FILTERS = {{"Без фильтра", "barrier"}, {"Чёрно-белый", "gray_dye"}, {"Старое фото", "honeycomb"}, {"Закат", "sunflower"}, {"Мороз", "blue_ice"}, {"Розовый", "pink_dye"}, {"Неон", "glow_ink_sac"},
			{"Пиксели", "painting"}, {"Кассета", "music_disc_cat"}, {"Комикс", "writable_book"}, {"Кривое зеркало", "slime_ball"}, {"Близнецы", "glass_pane"}, {"Вихрь", "nautilus_shell"}, {"Ночное зрение", "ender_eye"}};
	public static final String[][] POSES = {{"Обычная", "armor_stand"}, {"Привет", "yellow_dye"}, {"Руки вверх", "firework_rocket"}, {"Сердечко", "poppy"}, {"Дэб", "diamond"}, {"Супергерой", "elytra"}, {"Руки скрещены", "iron_chestplate"},
			{"Думаю", "book"}, {"Самолёт", "phantom_membrane"}, {"Ой!", "creeper_head"}, {"Танец", "jukebox"}, {"Сижу", "oak_stairs"}, {"Это ты!", "arrow"}, {"Йога", "lily_pad"}};
	public static final int BIG = 12;

	/** Что выбрано сейчас: действует на фото, кружки и видеозвонок. */
	public static int mask, filter, pose;

	private static int was;

	private Fx() {
	}

	public static void reset() {
		mask = filter = pose = 0;
	}

	/** Камеру переключили или выключили — маска, фильтр и поза снимаются. */
	static void tick(int mode) {
		if (mode == was) return;
		if (was != 0) {
			reset();
			PhoneScreen.trayOff();
		}
		was = mode;
	}

	private static int rgb(float r, float g, float b) {
		return 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
	}

	private static int clamp(float v) {
		return v < 0 ? 0 : v > 255 ? 255 : (int) v;
	}

	private static float lum(int c) {
		return 0.3f * (c >> 16 & 255) + 0.59f * (c >> 8 & 255) + 0.11f * (c & 255);
	}

	private static int at(int[] p, int w, int h, int x, int y) {
		return p[Math.max(0, Math.min(h - 1, y)) * w + Math.max(0, Math.min(w - 1, x))];
	}

	/** Применить фильтр к кадру w×h. Возвращает тот же или новый массив. */
	public static int[] apply(int f, int[] p, int w, int h, long time) {
		if (f <= 0 || f >= FILTERS.length) return p;
		int[] o = new int[p.length];
		float cx = w / 2f, cy = h / 2f;
		switch (f) {
			case 1, 2, 3, 4, 5, 13 -> {
				for (int i = 0; i < p.length; i++) {
					int c = p[i];
					float r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, l = lum(c);
					// у краёв чуть темнее, как у настоящего объектива
					float dx = (i % w - cx) / cx, dy = (i / w - cy) / cy, v = 1.06f - 0.22f * (dx * dx + dy * dy);
					o[i] = switch (f) {
						case 1 -> {
							float q = ((l - 128) * 1.25f + 128) * v;
							yield rgb(q, q, q);
						}
						case 2 -> rgb((l * 1.05f + 28) * v, (l * 0.88f + 14) * v, l * 0.62f * v);
						case 3 -> rgb((r * 1.12f + 26) * v, (g * 0.98f + 6) * v, (b * 0.72f + 8) * v);
						case 4 -> rgb((r * 0.78f + l * 0.08f) * v, (g * 0.95f + 10) * v, (b * 1.12f + 30) * v);
						case 5 -> rgb((l * 0.35f + r * 0.65f + 40) * v, (l * 0.25f + g * 0.6f + 8) * v, (l * 0.3f + b * 0.65f + 34) * v);
						default -> {
							int y = i / w;
							float q = Math.min(255, l * 1.5f + 24) * v * (y % 4 < 2 ? 1 : 0.82f);
							yield rgb(q * 0.22f, q, q * 0.3f);
						}
					};
				}
			}
			case 6 -> {
				for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
					float gx = lum(at(p, w, h, x + 1, y)) - lum(at(p, w, h, x - 1, y)), gy = lum(at(p, w, h, x, y + 1)) - lum(at(p, w, h, x, y - 1));
					float e = Math.min(1, (float) Math.sqrt(gx * gx + gy * gy) / 46), hue = (x + y) * 0.012f + time * 0.0006f;
					int c = p[y * w + x];
					o[y * w + x] = rgb((c >> 16 & 255) * 0.22f + e * (150 + 105 * (float) Math.sin(hue)), (c >> 8 & 255) * 0.16f + e * (130 + 120 * (float) Math.sin(hue + 2.1f)), (c & 255) * 0.34f + 14 + e * (170 + 85 * (float) Math.sin(hue + 4.2f)));
				}
			}
			case 7 -> {
				int s = Math.max(4, w / 40);
				for (int y = 0; y < h; y += s) for (int x = 0; x < w; x += s) {
					int r = 0, g = 0, b = 0, n = 0;
					for (int j = y; j < Math.min(h, y + s); j++) for (int i = x; i < Math.min(w, x + s); i++) {
						int c = p[j * w + i];
						r += c >> 16 & 255;
						g += c >> 8 & 255;
						b += c & 255;
						n++;
					}
					int c = rgb((r / n + 8) / 24 * 24, (g / n + 8) / 24 * 24, (b / n + 8) / 24 * 24);
					for (int j = y; j < Math.min(h, y + s); j++) for (int i = x; i < Math.min(w, x + s); i++) o[j * w + i] = c;
				}
			}
			case 8 -> {
				int band = (int) (time / 14 % (h * 2)), d = Math.max(2, w / 90);
				for (int y = 0; y < h; y++) {
					int wob = Math.abs(y - band) < h / 24 ? (int) (d * 3 * Math.sin(y * 0.9 + time)) : (int) (d * 0.5 * Math.sin(y * 0.05 + time * 0.004));
					float k = y / 2 % 2 == 0 ? 1.05f : 0.86f;
					for (int x = 0; x < w; x++) {
						int c = at(p, w, h, x + wob, y);
						o[y * w + x] = rgb((at(p, w, h, x + wob + d, y) >> 16 & 255) * k + 10, (c >> 8 & 255) * k, (at(p, w, h, x + wob - d, y) & 255) * k + 16);
					}
				}
			}
			case 9 -> {
				for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
					int c = p[y * w + x];
					float gx = lum(at(p, w, h, x + 1, y)) - lum(at(p, w, h, x - 1, y)), gy = lum(at(p, w, h, x, y + 1)) - lum(at(p, w, h, x, y - 1));
					if (gx * gx + gy * gy > 52 * 52) o[y * w + x] = 0xFF101018;
					else o[y * w + x] = rgb(((c >> 16 & 255) + 26) / 51 * 51 * 1.08f, ((c >> 8 & 255) + 26) / 51 * 51 * 1.08f, ((c & 255) + 26) / 51 * 51 * 1.08f);
				}
			}
			case 10, 12 -> {
				float rad = w * (f == 10 ? 0.5f : 0.6f), my = h * 0.45f;
				for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
					float dx = x - cx, dy = y - my, r = (float) Math.sqrt(dx * dx + dy * dy) / rad;
					if (r >= 1) {
						o[y * w + x] = p[y * w + x];
						continue;
					}
					if (f == 10) {
						float k = 0.42f + 0.58f * r * r;
						o[y * w + x] = at(p, w, h, Math.round(cx + dx * k), Math.round(my + dy * k));
					} else {
						double a = (1 - r) * (1 - r) * 2.4 * Math.sin(time * 0.0016);
						float s = (float) Math.sin(a), c = (float) Math.cos(a);
						o[y * w + x] = at(p, w, h, Math.round(cx + dx * c - dy * s), Math.round(my + dx * s + dy * c));
					}
				}
			}
			case 11 -> {
				for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) o[y * w + x] = p[y * w + (x < w / 2 ? x : w - 1 - x)];
			}
			default -> {
				return p;
			}
		}
		return o;
	}
}
