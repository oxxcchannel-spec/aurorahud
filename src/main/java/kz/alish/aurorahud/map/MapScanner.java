package kz.alish.aurorahud.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

/** Понемногу каждый тик сканирует загруженные чанки вокруг игрока и записывает цвета в регионы. */
public final class MapScanner {
	public static MapSettings settings;
	private static final Map<Long, Long> lastScan = new HashMap<>();
	private static String scanKey;

	private MapScanner() {
	}

	public static void tick(Minecraft mc) {
		MapStorage.get().tick(mc);
		if (settings == null || !settings.enabled.on() || mc.level == null || mc.player == null) return;
		String key = MapStorage.get().worldId() + "|" + MapStorage.get().dimension();
		if (!key.equals(scanKey)) {
			lastScan.clear();
			scanKey = key;
		}
		ClientLevel level = mc.level;
		int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
		int radius = Math.max(2, mc.options.getEffectiveRenderDistance());
		int budget = settings.chunksPerTick.i();
		long now = System.currentTimeMillis();

		// по спирали от игрока: ближние чанки обновляются чаще (там строят и ломают)
		for (int r = 0; r <= radius && budget > 0; r++) {
			for (int dx = -r; dx <= r && budget > 0; dx++) {
				for (int dz = -r; dz <= r && budget > 0; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					int cx = pcx + dx, cz = pcz + dz;
					long k = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
					Long t = lastScan.get(k);
					long interval = r <= 1 ? 3_000 : r <= 3 ? 10_000 : 60_000;
					if (t != null && now - t < interval) continue;
					if (scanChunk(mc, level, cx, cz)) {
						lastScan.put(k, now);
						budget--;
					}
				}
			}
		}
		if (lastScan.size() > 20_000) lastScan.clear();
		MapStorage.get().trim(mc.player.getBlockX() >> 9, mc.player.getBlockZ() >> 9, 48);
	}

	private static boolean scanChunk(Minecraft mc, ClientLevel level, int cx, int cz) {
		ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
		if (chunk == null || chunk instanceof EmptyLevelChunk) return false;
		int bx = cx << 4, bz = cz << 4;
		MapRegion region = MapStorage.get().region(bx >> 9, bz >> 9, true);
		if (region == null || !region.loaded()) return false;

		boolean ceiling = level.dimensionType().hasCeiling();
		int minY = level.getMinY();
		int caveTop = mc.player.getBlockY() + 2;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		// высоты 17×17: строка/столбец 0 — соседние чанки с севера и запада, чтобы тени не рвались на границах чанков
		int[] h = new int[17 * 17];
		int[] col = new int[16 * 16];
		boolean[] water = new boolean[16 * 16];
		int[] depth = new int[16 * 16];

		for (int i = 0; i < 17; i++) {
			h[i] = neighbourHeight(level, ceiling, pos, bx - 1 + i, bz - 1, caveTop, minY);
			h[i * 17] = neighbourHeight(level, ceiling, pos, bx - 1, bz - 1 + i, caveTop, minY);
		}

		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int x = bx + lx, z = bz + lz;
				int y = ceiling ? findCaveFloor(level, pos, x, z, caveTop, minY)
						: chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz) - 1;
				int idx = lz * 16 + lx;
				if (y < minY) {
					h[(lz + 1) * 17 + lx + 1] = Integer.MIN_VALUE;
					continue;
				}
				MapColor mcol = MapColor.NONE;
				BlockState st = null;
				for (int i = 0; i < 12 && y >= minY; i++) {
					pos.set(x, y, z);
					st = chunk.getBlockState(pos);
					mcol = st.getMapColor(level, pos);
					if (mcol != MapColor.NONE) break;
					y--;
				}
				h[(lz + 1) * 17 + lx + 1] = y;
				if (mcol == MapColor.NONE || st == null) continue;

				int rgb = mcol.col;
				// трава, листва, вода, лианы — берём настоящий цвет биома, как Xaero
				if (settings.biomeColors.on() && (mcol == MapColor.GRASS || mcol == MapColor.PLANT || mcol == MapColor.WATER)) {
					try {
						int tint = mc.getBlockColors().getColor(st, level, pos, 0);
						if (tint != -1) rgb = mix(tint & 0xFFFFFF, rgb, mcol == MapColor.WATER ? 0.85f : 0.75f);
					} catch (Throwable ignored) {
					}
				}
				if (mcol == MapColor.WATER || !st.getFluidState().isEmpty() && mcol == MapColor.WATER) {
					water[idx] = true;
					int d = 0;
					for (int k = 1; k < 16; k++) {
						pos.set(x, y - k, z);
						if (chunk.getBlockState(pos).getFluidState().isEmpty()) break;
						d++;
					}
					depth[idx] = d;
				}
				col[idx] = rgb;
			}
		}

		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int idx = lz * 16 + lx;
				int y = h[(lz + 1) * 17 + lx + 1];
				if (y == Integer.MIN_VALUE || col[idx] == 0) continue;
				float f;
				if (water[idx]) {
					// глубже — темнее, плавно; лёгкая рябь шахматкой как у ванильных карт
					f = 1.08f - Math.min(depth[idx], 12) * 0.035f;
					if (((bx + lx + bz + lz) & 1) == 0 && depth[idx] > 2) f -= 0.03f;
				} else {
					int n = h[lz * 17 + lx + 1], w = h[(lz + 1) * 17 + lx];
					float d = 0;
					int cnt = 0;
					if (n != Integer.MIN_VALUE) {
						d += y - n;
						cnt++;
					}
					if (w != Integer.MIN_VALUE) {
						d += (y - w) * 0.7f;
						cnt++;
					}
					// свет с северо-запада: склоны к свету ярче, от света темнее
					f = cnt == 0 ? 1f : 1f + Math.max(-0.32f, Math.min(0.22f, d * settings.relief.f() * 0.09f));
					// высота даёт лёгкий общий тон: горы чуть светлее, низины чуть темнее
					f *= 0.94f + Math.max(0, Math.min(0.12f, (y - 40) / 1200f));
				}
				int color = 0xFF000000 | shade(col[idx], f);
				int x = bx + lx, z = bz + lz;
				MapRegion r = region;
				int rx = x >> 9, rz = z >> 9;
				if (rx != r.rx || rz != r.rz) r = MapStorage.get().region(rx, rz, true);
				if (r != null && r.loaded()) r.set(x & 511, z & 511, color);
			}
		}
		return true;
	}

	private static int neighbourHeight(ClientLevel level, boolean ceiling, BlockPos.MutableBlockPos pos, int x, int z, int caveTop, int minY) {
		if (ceiling) return Integer.MIN_VALUE;
		ChunkAccess c = level.getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
		if (c == null || c instanceof EmptyLevelChunk) return Integer.MIN_VALUE;
		int y = c.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15) - 1;
		return y < minY ? Integer.MIN_VALUE : y;
	}

	private static int mix(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) * t + ((b >> 16) & 255) * (1 - t));
		int g = Math.round(((a >> 8) & 255) * t + ((b >> 8) & 255) * (1 - t));
		int bl = Math.round((a & 255) * t + (b & 255) * (1 - t));
		return (r << 16) | (g << 8) | bl;
	}

	private static int shade(int rgb, float f) {
		int r = Math.min(255, Math.max(0, Math.round(((rgb >> 16) & 255) * f)));
		int g = Math.min(255, Math.max(0, Math.round(((rgb >> 8) & 255) * f)));
		int b = Math.min(255, Math.max(0, Math.round((rgb & 255) * f)));
		return (r << 16) | (g << 8) | b;
	}

	/** Для Незера: от уровня игрока вниз — первый твёрдый блок под воздухом. */
	private static int findCaveFloor(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int z, int top, int minY) {
		boolean seenAir = false;
		for (int y = top; y >= Math.max(minY, top - 64); y--) {
			pos.set(x, y, z);
			BlockState s = level.getBlockState(pos);
			if (s.isAir()) seenAir = true;
			else if (seenAir) return y;
		}
		return minY - 1;
	}
}
