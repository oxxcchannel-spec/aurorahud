package kz.alish.aurorahud.map;

import java.util.HashMap;
import java.util.Map;

/**
 * Починка уже записанных участков без повторного прохода. Из-за заниженной карты высот с сервера
 * вместо травы записывался блок земли под ней: «землю» на поверхности перекрашиваем в траву биома,
 * сохраняя рельеф (яркость пикселя).
 */
public final class MapRepair {
	private static final Map<String, Integer> GRASS = new HashMap<>();

	static {
		g(0x91BD59, "plains", "sunflower_plains", "beach", "stony_shore");
		g(0x79C05A, "forest", "flower_forest");
		g(0x88BB67, "birch_forest", "old_growth_birch_forest");
		g(0x507A32, "dark_forest", "pale_garden");
		g(0x86B783, "taiga", "old_growth_spruce_taiga");
		g(0x86B87F, "old_growth_pine_taiga");
		g(0x80B497, "snowy_taiga", "snowy_plains", "snowy_beach", "grove", "snowy_slopes", "ice_spikes");
		g(0x59C93C, "jungle", "bamboo_jungle");
		g(0x64C73F, "sparse_jungle");
		g(0xBFB755, "savanna", "savanna_plateau", "windswept_savanna", "desert");
		g(0x6A7039, "swamp");
		g(0x8DB127, "mangrove_swamp");
		g(0x90814D, "badlands", "eroded_badlands", "wooded_badlands");
		g(0x83BB6D, "meadow");
		g(0xB6DB61, "cherry_grove");
		g(0x8AB689, "windswept_hills", "windswept_gravelly_hills", "windswept_forest", "stony_peaks");
		g(0x8EB971, "river", "ocean", "deep_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "warm_ocean", "cold_ocean", "deep_cold_ocean");
		g(0x55C93F, "mushroom_fields");
	}

	private static void g(int c, String... biomes) {
		for (String b : biomes) GRASS.put("minecraft:" + b, c);
	}

	private MapRepair() {
	}

	public static int grassColor(String biomeId) {
		return GRASS.getOrDefault(biomeId, 0x91BD59);
	}

	private static float lum(int c) {
		return 0.3f * ((c >> 16) & 255) + 0.59f * ((c >> 8) & 255) + 0.11f * (c & 255);
	}

	private static int scale(int rgb, float f) {
		int r = Math.min(255, Math.max(0, Math.round(((rgb >> 16) & 255) * f)));
		int g = Math.min(255, Math.max(0, Math.round(((rgb >> 8) & 255) * f)));
		int b = Math.min(255, Math.max(0, Math.round((rgb & 255) * f)));
		return r << 16 | g << 8 | b;
	}

	/** Похоже ли на цвет земли (ванильный MapColor DIRT с любой тенью)? */
	private static boolean dirtLike(int c) {
		int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
		if (r < 50 || r > 210) return false;
		float gr = g / (float) r, br = b / (float) r;
		return gr >= 0.64f && gr <= 0.78f && br >= 0.42f && br <= 0.60f;
	}

	/** true — что-то изменили. */
	public static boolean fix(int[] colors, int[] info) {
		MapPalette pal = MapPalette.get();
		int dirt = pal.block("minecraft:dirt"), grass = pal.block("minecraft:grass_block");
		boolean changed = false;
		float dirtLum = lum(0x8F613F); // средняя яркость «земли» у нового сканера
		for (int i = 0; i < colors.length; i++) {
			int c = colors[i];
			if (c == 0) continue;
			int inf = info[i];
			if (inf != 0) {
				if (MapPalette.blockOf(inf) != dirt) continue;
				String biome = pal.biomeId(MapPalette.biomeOf(inf));
				float k = lum(c & 0xFFFFFF) / dirtLum;
				colors[i] = 0xFF000000 | scale(brighten(grassColor(biome)), Math.max(0.55f, Math.min(1.3f, k)));
				info[i] = (inf & ~0xFFF) | grass;
				changed = true;
			} else if (dirtLike(c & 0xFFFFFF)) {
				// старый участок без данных: биом неизвестен — обычная трава равнин
				float k = lum(c & 0xFFFFFF) / lum(0x976D4D);
				colors[i] = 0xFF000000 | scale(brighten(0x91BD59), Math.max(0.55f, Math.min(1.3f, k)));
				changed = true;
			}
		}
		return changed;
	}

	/** Немного ярче — как у нового сканера после высветления текстуры травы. */
	private static int brighten(int c) {
		return scale(c, 0.97f);
	}
}
