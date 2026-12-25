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
		if (settings != null) MapRegion.setMode(settings.layer.e().mode());
		if (settings == null || !settings.enabled.on() || mc.level == null || mc.player == null) return;
		String key = MapStorage.get().worldId() + "|" + MapStorage.get().dimension();
		if (!key.equals(scanKey)) {
			lastScan.clear();
			scanKey = key;
		}
		ClientLevel level = mc.level;
		int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
		int radius = Math.max(2, mc.options.getEffectiveRenderDistance());
		int budget = kz.alish.aurorahud.perf.PerfFx.low() ? 1 : settings.chunksPerTick.i();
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

	/** Трава, цветы, папоротники и прочая мелочь без коллизии — смотрим сквозь неё (снег — нет). */
	private static boolean seeThrough(BlockState st) {
		if (st.isAir()) return true;
		if (!st.getFluidState().isEmpty()) return false;
		if (st.getBlock() instanceof net.minecraft.world.level.block.SnowLayerBlock) return false;
		if (st.is(net.minecraft.tags.BlockTags.FLOWERS) || st.is(net.minecraft.tags.BlockTags.SAPLINGS)) return true;
		return st.canBeReplaced();
	}

	/** Пройти всё вокруг заново. */
	static void rescan() {
		lastScan.clear();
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
		int[] h = new int[17 * 17];
		int[] col = new int[16 * 16];
		int[] info = new int[16 * 16];
		boolean[] water = new boolean[16 * 16];
		MapPalette pal = MapPalette.get();
		String lastBiomeKey = null;
		int lastBiome = 0;

		for (int i = 0; i < 17; i++) {
			h[i] = neighbourHeight(level, ceiling, pos, bx - 1 + i, bz - 1, caveTop, minY);
			h[i * 17] = neighbourHeight(level, ceiling, pos, bx - 1, bz - 1 + i, caveTop, minY);
		}

		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int x = bx + lx, z = bz + lz;
				int idx = lz * 16 + lx;
				int y = ceiling ? findCaveFloor(level, pos, x, z, caveTop, minY)
						// карта высот с сервера бывает ниже настоящей поверхности (тогда вместо травы видна земля под ней) —
						// начинаем на несколько блоков выше и спускаемся сами
						: Math.min(level.getMaxY(), chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz) + 3);
				h[(lz + 1) * 17 + lx + 1] = Integer.MIN_VALUE;
				if (y < minY) continue;
				BlockState st = null;
				MapColor mcol = MapColor.NONE;
				// сверху вниз: пропускаем воздух, стекло и траву
				for (int k = 0; k < 32 && y >= minY; k++, y--) {
					pos.set(x, y, z);
					st = chunk.getBlockState(pos);
					if (seeThrough(st)) continue;
					mcol = st.getMapColor(level, pos);
					if (mcol == MapColor.NONE && st.getFluidState().isEmpty()) continue;
					break;
				}
				if (st == null || y < minY || mcol == MapColor.NONE && st.getFluidState().isEmpty()) continue;
				int surfaceY = y;
				int rgb = BlockTextures.color(st, level, pos, mcol);

				if (!st.getFluidState().isEmpty() && st.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
					// вода: ищем дно и смешиваем — на мелководье видно песок, на глубине — тёмная синева
					water[idx] = true;
					int depth = 0;
					BlockState bottom = null;
					for (int d = 1; d < 24 && y - d >= minY; d++) {
						pos.set(x, y - d, z);
						BlockState b = chunk.getBlockState(pos);
						if (b.getFluidState().isEmpty() || !b.getFluidState().is(net.minecraft.tags.FluidTags.WATER) && !b.isAir()) {
							bottom = b;
							break;
						}
						depth++;
					}
					float wa = Math.min(0.94f, 0.55f + depth * 0.06f);
					if (bottom != null && !seeThrough(bottom)) {
						int brgb = BlockTextures.color(bottom, level, pos, bottom.getMapColor(level, pos));
						rgb = mix(rgb, brgb, wa);
					} else {
						rgb = mix(rgb, 0x10204A, wa);
					}
					float dark = 1.05f - Math.min(depth, 16) * 0.022f;
					rgb = shade(rgb, dark);
				}
				h[(lz + 1) * 17 + lx + 1] = surfaceY;
				col[idx] = rgb;

				// данные для подсказки, биомов и высот
				pos.set(x, surfaceY, z);
				String blockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
				int biomeIdx = 0;
				if ((lx & 3) == 0 && (lz & 3) == 0 || lastBiomeKey == null) {
					String b = level.getBiome(pos).unwrapKey().map(k -> k.identifier().toString()).orElse("");
					lastBiomeKey = b;
					lastBiome = pal.biome(b);
				}
				biomeIdx = lastBiome;
				info[idx] = MapPalette.pack(pal.block(blockId), biomeIdx, surfaceY);
			}
		}

		MapProbe probe = MapWorlds.probe();
		if (probe != null && !probe.offer(cx, cz, info, region, pal)) return true;

		float relief = settings.relief.f();
		for (int lz = 0; lz < 16; lz++) {
			for (int lx = 0; lx < 16; lx++) {
				int idx = lz * 16 + lx;
				int y = h[(lz + 1) * 17 + lx + 1];
				if (y == Integer.MIN_VALUE || col[idx] == 0) continue;
				float f = 1f;
				if (!water[idx]) {
					int n = h[lz * 17 + lx + 1], w = h[(lz + 1) * 17 + lx];
					float d = 0;
					if (n != Integer.MIN_VALUE) d += y - n;
					if (w != Integer.MIN_VALUE) d += (y - w) * 0.6f;
					f = 1f + Math.max(-0.35f, Math.min(0.25f, d * relief * 0.1f));
				}
				int color = 0xFF000000 | grade(shade(col[idx], f));
				int x = bx + lx, z = bz + lz;
				MapRegion r = region;
				int rx = x >> 9, rz = z >> 9;
				if (rx != r.rx || rz != r.rz) r = MapStorage.get().region(rx, rz, true);
				if (r != null && r.loaded()) {
					r.set(x & 511, z & 511, color);
					r.setInfo(x & 511, z & 511, info[idx]);
				}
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

	/** Общая яркость и насыщенность карты (настройки). */
	private static int grade(int rgb) {
		float br = settings.brightness.f(), sat = settings.saturation.f();
		if (br == 1f && sat == 1f) return rgb;
		float r = ((rgb >> 16) & 255) * br, g = ((rgb >> 8) & 255) * br, b = (rgb & 255) * br;
		float l = 0.3f * r + 0.59f * g + 0.11f * b;
		r = l + (r - l) * sat;
		g = l + (g - l) * sat;
		b = l + (b - l) * sat;
		return clamp(r) << 16 | clamp(g) << 8 | clamp(b);
	}

	private static int clamp(float v) {
		return Math.max(0, Math.min(255, Math.round(v)));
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
