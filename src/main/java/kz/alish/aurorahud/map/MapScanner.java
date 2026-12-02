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
		int[] heights = new int[16 * 16];

		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int x = bx + lx, z = bz + lz;
				int y;
				if (ceiling) {
					y = findCaveFloor(level, pos, x, z, caveTop, minY);
				} else {
					y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz) - 1;
				}
				if (y < minY) {
					heights[lz * 16 + lx] = Integer.MIN_VALUE;
					continue;
				}
				// пропускаем прозрачное (стекло, воздух в свечах и т.п.)
				MapColor mcol = MapColor.NONE;
				BlockState st = null;
				for (int i = 0; i < 12 && y >= minY; i++) {
					pos.set(x, y, z);
					st = chunk.getBlockState(pos);
					mcol = st.getMapColor(level, pos);
					if (mcol != MapColor.NONE) break;
					y--;
				}
				heights[lz * 16 + lx] = y;
				if (mcol == MapColor.NONE) continue;

				MapColor.Brightness br;
				if (mcol == MapColor.WATER) {
					// глубина воды → оттенок, как на ванильных картах
					int depth = 0;
					for (int d = 1; d < 12; d++) {
						pos.set(x, y - d, z);
						if (chunk.getBlockState(pos).getFluidState().isEmpty()) break;
						depth++;
					}
					br = depth < 2 ? MapColor.Brightness.HIGH : depth < 5 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
				} else {
					int north;
					if (lz > 0) north = heights[(lz - 1) * 16 + lx];
					else north = Integer.MIN_VALUE;
					if (north == Integer.MIN_VALUE) br = MapColor.Brightness.NORMAL;
					else if (y > north) br = MapColor.Brightness.HIGH;
					else if (y < north) br = MapColor.Brightness.LOW;
					else br = MapColor.Brightness.NORMAL;
				}
				int color = mcol.calculateARGBColor(br) | 0xFF000000;
				MapRegion r = region;
				int rx = x >> 9, rz = z >> 9;
				if (rx != r.rx || rz != r.rz) r = MapStorage.get().region(rx, rz, true);
				if (r != null && r.loaded()) r.set(x & 511, z & 511, color);
			}
		}
		return true;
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
