package kz.alish.aurorahud.map;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.MapColor;

/**
 * Срез чанка на глубине. Смотрим от верха слоя вниз: первый пол под воздухом.
 * Результат зависит только от слоя, а не от того, где именно стоит игрок.
 */
final class CaveScan {
	private static final int SOLID = Integer.MIN_VALUE, W = 18;

	private CaveScan() {
	}

	static boolean scan(ClientLevel level, int layer, int cx, int cz) {
		ChunkAccess chunk = chunk(level, cx, cz);
		if (chunk == null) return false;
		MapRegion region = MapStorage.live().region(layer, cx >> 5, cz >> 5, true);
		if (region == null || !region.loaded()) return false;
		int bx = cx << 4, bz = cz << 4, minY = level.getMinY();
		int top = Math.min(level.getMaxY(), layer * 16 + 15), bottom = Math.max(minY, layer * 16);
		// в Незере с высоты видно далеко вниз, до лавового моря
		int look = level.dimensionType().hasCeiling() ? 64 : 32;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int[] h = new int[W * W];
		ChunkAccess[] near = {chunk(level, cx - 1, cz - 1), chunk(level, cx, cz - 1), chunk(level, cx + 1, cz - 1), chunk(level, cx - 1, cz), chunk,
				chunk(level, cx + 1, cz), chunk(level, cx - 1, cz + 1), chunk(level, cx, cz + 1), chunk(level, cx + 1, cz + 1)};
		for (int z = -1; z <= 16; z++) for (int x = -1; x <= 16; x++) {
			ChunkAccess c = near[((z >> 4) + 1) * 3 + (x >> 4) + 1];
			h[(z + 1) * W + x + 1] = c == null ? SOLID : floor(level, c, pos, bx + x, bz + z, top, bottom, Math.max(minY, bottom - look));
		}

		MapPalette pal = MapPalette.live();
		int[] col = new int[256], info = new int[256];
		int[] biomes = new int[16];
		java.util.Arrays.fill(biomes, -1);
		float relief = MapScanner.settings.relief.f();
		for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
			int i = z * 16 + x, k = (z + 1) * W + x + 1, y = h[k];
			boolean wall = y == SOLID;
			if (wall) {
				boolean edge = false;
				for (int dz = -1; dz <= 1 && !edge; dz++) for (int dx = -1; dx <= 1; dx++) edge |= h[k + dz * W + dx] != SOLID;
				// сплошная порода остаётся пустой, рисуем только стены вдоль проходов
				if (!edge) continue;
				y = (top + bottom) / 2;
			}
			pos.set(bx + x, y, bz + z);
			BlockState st = chunk.getBlockState(pos);
			int q = (z >> 2) * 4 + (x >> 2);
			if (biomes[q] < 0) biomes[q] = pal.biome(level.getBiome(pos).unwrapKey().map(b -> b.identifier().toString()).orElse(""));
			int block = pal.block(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString());
			int rgb = BlockTextures.color(st, level, pos, st.getMapColor(level, pos));
			if (wall) {
				col[i] = 0xFF000000 | MapScanner.grade(MapScanner.shade(rgb, 0.32f));
				info[i] = MapPalette.packWall(block, biomes[q]);
				continue;
			}
			boolean water = st.getFluidState().is(FluidTags.WATER), lava = st.getFluidState().is(FluidTags.LAVA);
			if (water) rgb = MapScanner.water(level, chunk, pos, bx + x, y, bz + z, minY, rgb);
			float f = 1f;
			if (!water && !lava) {
				int n = h[k - W], w = h[k - 1];
				float d = 0;
				if (n != SOLID) d += y - n;
				if (w != SOLID) d += (y - w) * 0.6f;
				f = 1f + Math.max(-0.35f, Math.min(0.25f, d * relief * 0.1f));
			}
			// чем ниже пол, тем темнее: видно обрывы и нижние ярусы
			if (!lava) f *= 1f - 0.6f * Math.min(1f, Math.max(0, top - 6 - y) / 60f);
			col[i] = 0xFF000000 | MapScanner.grade(MapScanner.shade(rgb, f));
			info[i] = MapPalette.pack(block, biomes[q], y);
		}

		MapProbe probe = MapWorlds.probe();
		if (probe != null && !probe.offer(layer, cx, cz, info, region, pal)) return true;
		int ox = (cx & 31) << 4, oz = (cz & 31) << 4;
		for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
			region.set(ox + x, oz + z, col[z * 16 + x]);
			region.setInfo(ox + x, oz + z, info[z * 16 + x]);
		}
		return true;
	}

	private static ChunkAccess chunk(ClientLevel level, int cx, int cz) {
		ChunkAccess c = level.getChunk(cx, cz, ChunkStatus.FULL, false);
		return c instanceof EmptyLevelChunk ? null : c;
	}

	private static int floor(ClientLevel level, ChunkAccess c, BlockPos.MutableBlockPos pos, int x, int z, int top, int bottom, int limit) {
		boolean air = false;
		for (int y = top; y >= (air ? limit : bottom); y--) {
			BlockState st = c.getBlockState(pos.set(x, y, z));
			if (MapScanner.seeThrough(st) || st.getFluidState().isEmpty() && st.getMapColor(level, pos) == MapColor.NONE) air = true;
			else if (air || st.getFluidState().is(FluidTags.WATER)) return y;
		}
		return SOLID;
	}
}
