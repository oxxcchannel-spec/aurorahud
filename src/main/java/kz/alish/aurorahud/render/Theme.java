package kz.alish.aurorahud.render;

import kz.alish.aurorahud.config.Labeled;

/** Палитра. Все цвета, «следующие теме», читаются отсюда. */
public final class Theme {
	public enum Slot implements Labeled {
		PANEL("Фон панелей", 0xA6140A24),
		BORDER("Рамка панелей", 0x99A78BFA),
		ACCENT("Акцент", 0xFFB388FF),
		TEXT("Текст", 0xFFF3EDFF),
		TEXT_DIM("Приглушённый текст", 0xFFA898C8),
		HEALTH("Здоровье", 0xFFE0457B),
		HEALTH_LOW("Здоровье (мало)", 0xFFFF2060),
		GHOST("След урона", 0xFFF5E6FF),
		ABSORB("Поглощение", 0xFFFFD36E),
		FOOD("Голод", 0xFFE79B5A),
		SATURATION("Насыщение", 0xFFFFD6A0),
		ARMOR("Броня", 0xFF9FA8FF),
		AIR("Воздух", 0xFF8EC5FF),
		XP("Опыт", 0xFFD08CFF),
		GOOD("Позитив", 0xFF8BE9C7),
		BAD("Негатив", 0xFFFF5C8A),
		WARN("Предупреждение", 0xFFFFC46B);

		public final String label;
		public final int fallback;

		Slot(String label, int fallback) {
			this.label = label;
			this.fallback = fallback;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public enum Preset implements Labeled {
		GLASS("Тёмное стекло", new int[]{0x8C0E0A18, 0x3DCBB8FF, 0xFFA97BFF, 0xFFF4F0FF, 0xFFA79DBD, 0xFFF0527F, 0xFFFF2B5E, 0xFFF7EBFF, 0xFFFFD36E, 0xFFF2A65A, 0xFFFFD9A6, 0xFF9FB2FF, 0xFF83CCFF, 0xFFC792FF, 0xFF7FE8C3, 0xFFFF6288, 0xFFFFC46B}),
		AMETHYST("Аметист (фиолетовая)", new int[]{0xA6140A24, 0x99A78BFA, 0xFFB388FF, 0xFFF3EDFF, 0xFFA898C8, 0xFFE0457B, 0xFFFF2060, 0xFFF5E6FF, 0xFFFFD36E, 0xFFE79B5A, 0xFFFFD6A0, 0xFF9FA8FF, 0xFF8EC5FF, 0xFFD08CFF, 0xFF8BE9C7, 0xFFFF5C8A, 0xFFFFC46B}),
		VIOLET_NIGHT("Фиолетовая ночь", new int[]{0xC00B0618, 0xCC7C3AED, 0xFF8B5CF6, 0xFFEDE9FE, 0xFF9F8FD0, 0xFFF43F5E, 0xFFFF1F4B, 0xFFFDE2FF, 0xFFFCD34D, 0xFFF59E0B, 0xFFFDE68A, 0xFFA5B4FC, 0xFF7DD3FC, 0xFFC084FC, 0xFF34D399, 0xFFF43F5E, 0xFFFBBF24}),
		AURORA("Аврора (стекло)", new int[]{0x99101A18, 0x665DCAA5, 0xFF5DCAA5, 0xFFE1F5EE, 0xFF8FB8AA, 0xFFE24B4A, 0xFFFF2A2A, 0xFFFCEBEB, 0xFFFAC775, 0xFFBA7517, 0xFFFAC775, 0xFF85B7EB, 0xFF9FE1FF, 0xFF97C459, 0xFF5DCAA5, 0xFFE24B4A, 0xFFEF9F27}),
		NEON("Неон", new int[]{0xB0090014, 0xAAFF2BD6, 0xFF00F0FF, 0xFFF5F0FF, 0xFFB08ACF, 0xFFFF2B6B, 0xFFFF0040, 0xFFFFFFFF, 0xFFFFE600, 0xFFFF9F1C, 0xFFFFE066, 0xFF00F0FF, 0xFF7DF9FF, 0xFFB6FF00, 0xFF00FFA3, 0xFFFF2B6B, 0xFFFFE600}),
		PARCHMENT("Пергамент", new int[]{0xC02A1E12, 0xCCC9A227, 0xFFE8C766, 0xFFF3E6C4, 0xFFB8A27A, 0xFFB3261E, 0xFFE0301E, 0xFFF3E6C4, 0xFFE8C766, 0xFFA0632A, 0xFFE8C766, 0xFF9DB4C0, 0xFFA8D5E2, 0xFF7FB800, 0xFF8FBF4F, 0xFFB3261E, 0xFFE8A33D}),
		SAKURA("Сакура", new int[]{0x99201018, 0x88ED93B1, 0xFFF4C0D1, 0xFFFFF0F5, 0xFFD4A5B5, 0xFFE85D8A, 0xFFFF3366, 0xFFFFE4EE, 0xFFFFD9A0, 0xFFF0997B, 0xFFFAD4C0, 0xFFCECBF6, 0xFFB5E3F4, 0xFFC0DD97, 0xFF9FE1CB, 0xFFE24B4A, 0xFFFAC775}),
		MINIMAL("Минимал", new int[]{0x66000000, 0x00000000, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFAAAAAA, 0xFFEF5350, 0xFFFF1744, 0xFFFFFFFF, 0xFFFFD54F, 0xFFFFB74D, 0xFFFFE082, 0xFF90CAF9, 0xFF81D4FA, 0xFFAED581, 0xFF81C784, 0xFFEF5350, 0xFFFFB74D}),
		MONO("Монохром", new int[]{0x88000000, 0x55FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF9A9A9A, 0xFFEEEEEE, 0xFFFFFFFF, 0xFF777777, 0xFFCCCCCC, 0xFFBBBBBB, 0xFFFFFFFF, 0xFFDDDDDD, 0xFFDDDDDD, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFAAAAAA, 0xFFFFFFFF}),
		EMBER("Угли", new int[]{0xA0140A06, 0x88FF6A2B, 0xFFFF8A3D, 0xFFFFEBD9, 0xFFC09070, 0xFFFF3D2E, 0xFFFF0000, 0xFFFFD0B0, 0xFFFFC14D, 0xFFE0782A, 0xFFFFC98A, 0xFFB0B8C8, 0xFF8ED8F0, 0xFFFFD23F, 0xFFFFB347, 0xFFFF3D2E, 0xFFFFC14D}),
		DEEP_SEA("Глубина", new int[]{0xA0021626, 0x8840A9FF, 0xFF40A9FF, 0xFFE0F2FF, 0xFF7FA7C4, 0xFFFF5470, 0xFFFF2050, 0xFFDDEEFF, 0xFFFFD166, 0xFFF4A261, 0xFFFFE0A3, 0xFF8AB4F8, 0xFF7FE7FF, 0xFF72EFDD, 0xFF4CC9F0, 0xFFFF5470, 0xFFFFD166});

		public final String label;
		public final int[] colors;

		Preset(String label, int[] colors) {
			this.label = label;
			this.colors = colors;
		}

		@Override
		public String label() {
			return label;
		}
	}

	private static final int[] PALETTE = new int[Slot.values().length];

	static {
		for (Slot s : Slot.values()) PALETTE[s.ordinal()] = s.fallback;
	}

	private Theme() {
	}

	public static boolean rainbow;
	public static float rainbowSpeed = 0.1f;

	public static int get(Slot s) {
		if (rainbow && s == Slot.ACCENT) {
			float h = (System.nanoTime() / 1_000_000_000f * rainbowSpeed) % 1f;
			return (PALETTE[s.ordinal()] & 0xFF000000) | Colors.hsv(h, 0.55f, 1f);
		}
		return PALETTE[s.ordinal()];
	}

	public static void set(Slot s, int argb) {
		PALETTE[s.ordinal()] = argb;
	}
}
