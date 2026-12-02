package kz.alish.aurorahud.map;

import java.util.HashMap;
import java.util.Map;

/** Цвета биомов для режима «Биомы» (в духе Amidst/Chunkbase, океаны посветлее). */
public final class BiomeColors {
	private static final Map<String, Integer> C = new HashMap<>();

	static {
		put(0x8DB360, "plains");
		put(0xB5DB88, "sunflower_plains");
		put(0xF2F7FA, "snowy_plains");
		put(0xB4DCDC, "ice_spikes");
		put(0xFA9418, "desert");
		put(0x4C763C, "swamp");
		put(0x2CCC8E, "mangrove_swamp");
		put(0x056621, "forest");
		put(0x2D8E49, "flower_forest");
		put(0x307444, "birch_forest");
		put(0x40511A, "dark_forest");
		put(0x589C6C, "old_growth_birch_forest");
		put(0x596651, "old_growth_pine_taiga");
		put(0x818E79, "old_growth_spruce_taiga");
		put(0x0B6659, "taiga");
		put(0x31554A, "snowy_taiga");
		put(0xBDB25F, "savanna");
		put(0xA79D64, "savanna_plateau");
		put(0x606060, "windswept_hills");
		put(0x888888, "windswept_gravelly_hills");
		put(0x507050, "windswept_forest");
		put(0xE5DA87, "windswept_savanna");
		put(0x537B09, "jungle");
		put(0x628B17, "sparse_jungle");
		put(0x768E14, "bamboo_jungle");
		put(0xD94515, "badlands");
		put(0xFF6D3D, "eroded_badlands");
		put(0xB09765, "wooded_badlands");
		put(0x60A445, "meadow");
		put(0xE8A6C9, "cherry_grove");
		put(0x47726C, "grove");
		put(0xD6DCE3, "snowy_slopes");
		put(0xA0A0FF, "frozen_peaks");
		put(0xDCDCDC, "jagged_peaks");
		put(0x7B8F74, "stony_peaks");
		put(0x3F6FE0, "river");
		put(0xA0C0FF, "frozen_river");
		put(0xFADE55, "beach");
		put(0xFAF0C0, "snowy_beach");
		put(0xA2A284, "stony_shore");
		put(0x35A3C8, "warm_ocean");
		put(0x2C7FBF, "lukewarm_ocean");
		put(0x1F5E99, "deep_lukewarm_ocean");
		put(0x2E4AA8, "ocean");
		put(0x1C2F78, "deep_ocean");
		put(0x3B5A9E, "cold_ocean");
		put(0x2A4280, "deep_cold_ocean");
		put(0x8FA8E0, "frozen_ocean");
		put(0x6078B8, "deep_frozen_ocean");
		put(0xFF00FF, "mushroom_fields");
		put(0x7A6E54, "dripstone_caves");
		put(0x50A030, "lush_caves");
		put(0x0F2A35, "deep_dark");
		put(0xB8C0B4, "pale_garden");
		put(0xBF3B3B, "nether_wastes");
		put(0x5E3830, "soul_sand_valley");
		put(0xDD0808, "crimson_forest");
		put(0x49907B, "warped_forest");
		put(0x403636, "basalt_deltas");
		put(0x8080FF, "the_end");
		put(0xB5B536, "end_highlands");
		put(0xFFFFB0, "end_midlands");
		put(0x4B4BAB, "small_end_islands");
		put(0x7070CC, "end_barrens");
	}

	private static void put(int c, String path) {
		C.put("minecraft:" + path, c);
	}

	private BiomeColors() {
	}

	public static int of(String id) {
		Integer c = C.get(id);
		if (c != null) return c;
		if (id == null || id.isEmpty()) return 0x303030;
		// биомы модов и датапаков — стабильный цвет по хешу
		int h = id.hashCode();
		return 0x404040 | (h & 0xBFBFBF);
	}
}
