package kz.alish.aurorahud.map;

/** Раскраска пикселей для режимов «Биомы» и «Высоты». */
public final class MapModes {
	private static final int[] BIOME_CACHE = new int[1024];
	private static final byte[] WATER_CACHE = new byte[4096];
	private static String cacheWorld;

	private MapModes() {
	}

	private static void check() {
		String w = MapStorage.get().worldId();
		if (w != null && !w.equals(cacheWorld)) {
			cacheWorld = w;
			java.util.Arrays.fill(BIOME_CACHE, 0);
			java.util.Arrays.fill(WATER_CACHE, (byte) 0);
		}
	}

	public static int biomeColor(int idx) {
		check();
		int c = BIOME_CACHE[idx];
		if (c == 0) {
			c = 0xFF000000 | BiomeColors.of(MapPalette.get().biomeId(idx));
			BIOME_CACHE[idx] = c;
		}
		return c;
	}

	private static boolean water(int blockIdx) {
		byte b = WATER_CACHE[blockIdx];
		if (b == 0) {
			String id = MapPalette.get().blockId(blockIdx);
			b = (byte) (id.contains("water") || id.contains("kelp") || id.contains("seagrass") ? 1 : 2);
			WATER_CACHE[blockIdx] = b;
		}
		return b == 1;
	}

	private static float lum(int c) {
		return (0.3f * ((c >> 16) & 255) + 0.59f * ((c >> 8) & 255) + 0.11f * (c & 255)) / 255f;
	}

	public static int pixel(MapRegion.Mode m, int[] colors, int[] info, int x, int z) {
		int i = z * MapRegion.SIZE + x;
		int c = colors[i];
		if (c == 0) return 0;
		int inf = info == null ? 0 : info[i];
		if (inf == 0) {
			// старые участки без данных — серым, чтобы было видно, что их надо пройти заново
			int l = Math.round(lum(c) * 140);
			return 0xFF000000 | l << 16 | l << 8 | l;
		}
		if (m == MapRegion.Mode.BIOMES) {
			int b = biomeColor(MapPalette.biomeOf(inf));
			float f = 0.72f + 0.55f * (lum(c) - 0.35f);
			return 0xFF000000 | scale(b, Math.max(0.55f, Math.min(1.25f, f)));
		}
		// высоты: гипсометрическая шкала + горизонтали каждые 8 блоков
		int h = MapPalette.heightOf(inf);
		if (h == Integer.MIN_VALUE) return c;
		int col;
		if (water(MapPalette.blockOf(inf))) col = 0x3A64C8;
		else col = heightColor(h);
		boolean contour = false, major = false;
		if (x > 0) {
			int hn = info[i - 1] == 0 ? h : MapPalette.heightOf(info[i - 1]);
			if (Math.floorDiv(hn, 8) != Math.floorDiv(h, 8)) {
				contour = true;
				major |= Math.floorDiv(hn, 32) != Math.floorDiv(h, 32);
			}
		}
		if (z > 0) {
			int hn = info[i - MapRegion.SIZE] == 0 ? h : MapPalette.heightOf(info[i - MapRegion.SIZE]);
			if (Math.floorDiv(hn, 8) != Math.floorDiv(h, 8)) {
				contour = true;
				major |= Math.floorDiv(hn, 32) != Math.floorDiv(h, 32);
			}
		}
		if (contour) col = scale(col, major ? 0.5f : 0.72f);
		return 0xFF000000 | col;
	}

	public static int heightColor(int h) {
		int[][] stops = {{-64, 0x2B1E3A}, {0, 0x3D3556}, {50, 0x2F6B3A}, {64, 0x4E9A3C}, {80, 0x9CC255}, {100, 0xE3D36A},
				{130, 0xC98A45}, {170, 0x8E6248}, {210, 0xBDB6B0}, {260, 0xFFFFFF}};
		if (h <= stops[0][0]) return stops[0][1];
		for (int k = 1; k < stops.length; k++) {
			if (h <= stops[k][0]) {
				float t = (h - stops[k - 1][0]) / (float) (stops[k][0] - stops[k - 1][0]);
				return lerp(stops[k - 1][1], stops[k][1], t);
			}
		}
		return stops[stops.length - 1][1];
	}

	private static int lerp(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | g << 8 | bl;
	}

	private static int scale(int rgb, float f) {
		int r = Math.min(255, Math.max(0, Math.round(((rgb >> 16) & 255) * f)));
		int g = Math.min(255, Math.max(0, Math.round(((rgb >> 8) & 255) * f)));
		int b = Math.min(255, Math.max(0, Math.round((rgb & 255) * f)));
		return r << 16 | g << 8 | b;
	}
}
