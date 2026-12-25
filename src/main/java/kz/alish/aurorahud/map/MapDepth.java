package kz.alish.aurorahud.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Глубина карты. Кроме поверхности есть слои по 16 блоков высоты, каждый хранится в своих файлах,
 * поэтому проход по верху Незера не затирает то, что записано внизу.
 */
public final class MapDepth {
	/** Вид сверху. В Незере — то, что над бедроковой крышей. */
	public static final int SURFACE = Integer.MIN_VALUE;
	private static final int THICK = 4;
	private static int current = SURFACE;
	private static ClientLevel level;

	private MapDepth() {
	}

	/** Слой, в котором игрок сейчас. */
	public static int current() {
		return current;
	}

	public static int of(int y) {
		return Math.floorDiv(y, 16);
	}

	public static String label(int layer, String dim) {
		if (layer == SURFACE) return nether(dim) ? "Над крышей" : "Поверхность";
		return "Y " + layer * 16 + "…" + (layer * 16 + 15);
	}

	/** Измерение с потолком, для которого «поверхность» — это крыша. */
	static boolean nether(String dim) {
		return dim != null && dim.endsWith("the_nether");
	}

	static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) return;
		boolean changed = mc.level != level;
		if (!changed && mc.player.tickCount % 5 != 0) return;
		level = mc.level;
		if (changed) current = SURFACE;
		int y = mc.player.getBlockY();
		boolean under;
		if (level.dimensionType().hasCeiling()) under = y < level.getMinY() + level.dimensionType().logicalHeight() - 1;
		else under = MapScanner.settings != null && MapScanner.settings.caves.on() && underground(mc, current != SURFACE);
		if (!under) {
			current = SURFACE;
			return;
		}
		// вниз переключаемся с запасом, чтобы на границе слоёв карта не мигала
		if (current != SURFACE && y >= current * 16 - 4 && y < current * 16 + 16) return;
		current = of(Math.max(level.getMinY(), y));
	}

	/** Толща породы над головой вокруг игрока. Крыша дома, листва и вода не считаются, узкая шахта под открытым небом — считается. */
	private static boolean underground(Minecraft mc, boolean was) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int px = mc.player.getBlockX(), py = mc.player.getBlockY(), pz = mc.player.getBlockZ(), covered = 0;
		boolean floor = false;
		for (int dx = -3; dx <= 3; dx += 3) for (int dz = -3; dz <= 3; dz += 3) {
			int n = 0, top = Math.min(level.getMaxY(), py + 160);
			for (int y = Math.max(level.getMinY(), py + 2); y <= top && n < THICK; y++) if (rock(pos.set(px + dx, y, pz + dz))) n++;
			if (n >= THICK) covered++;
			for (int y = py; !floor && y >= Math.max(level.getMinY(), py - 40); y--) floor = rock(pos.set(px + dx, y, pz + dz));
		}
		// под островом Энда над пустотой карту пещер показывать незачем
		return floor && covered >= (was ? 4 : 7);
	}

	private static boolean rock(BlockPos pos) {
		BlockState st = level.getBlockState(pos);
		return !st.isAir() && st.canOcclude() && !st.is(net.minecraft.tags.BlockTags.LEAVES) && !st.is(net.minecraft.tags.BlockTags.LOGS);
	}
}
