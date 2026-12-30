package kz.alish.aurorahud.schem;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.cosmetics.Voxel;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.map.MapStorage;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Стройка по схемам: выделение, размещение, голограмма, подсчёт материалов, подстановка блока в руку. */
public final class BuildFx {
	public static BuildSettings settings;

	// выделение (для сохранения)
	public static BlockPos pos1, pos2;

	// размещённая схема
	public static Schematic schem;
	public static String schemFile;
	public static BlockPos origin;
	public static int rot;
	public static boolean mirror;
	public static int layer;
	private static String placementWorld;

	// голограмма: готовый кеш (рисуется) и собираемый по частям
	private static long[] gPos = new long[0];
	private static int[] gCol = new int[0];
	private static int gCount;
	private static long[] nPos = new long[4096];
	private static int[] nCol = new int[4096];
	private static int nCount, scanCursor;
	private static final Map<Long, BlockState> missingNext = new HashMap<>();
	private static Map<Long, BlockState> missing = new HashMap<>();

	// материалы: предмет → {нужно, поставлено}
	public static Map<Item, int[]> materials = new LinkedHashMap<>();
	private static Map<Item, int[]> materialsNext = new HashMap<>();
	public static int total, placed;
	private static int totalNext, placedNext;
	private static long lastPickTarget = Long.MIN_VALUE;

	private static final Set<String> IGNORE = Set.of("distance", "persistent", "waterlogged", "power", "powered", "lit", "age", "moisture",
			"triggered", "occupied", "open", "enabled", "has_book", "note", "instrument", "stage", "bites", "level", "honey_level", "eggs", "hatch",
			"in_wall", "attached", "disarmed", "extended", "short", "locked", "delay", "mode", "inverted", "signal_fire", "drag", "berries");

	private BuildFx() {
	}

	public static boolean on() {
		return settings != null && HudManager.get().masterOn();
	}

	// ------------------------------------------------------------------ преобразование координат

	private static Rotation rotation() {
		return switch (rot & 3) {
			case 1 -> Rotation.CLOCKWISE_90;
			case 2 -> Rotation.CLOCKWISE_180;
			case 3 -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	/** Мировые координаты ячейки (x,y,z) схемы. */
	public static BlockPos world(int x, int y, int z) {
		int mx = mirror ? schem.sx - 1 - x : x;
		int dx, dz;
		switch (rot & 3) {
			case 1 -> {
				dx = schem.sz - 1 - z;
				dz = mx;
			}
			case 2 -> {
				dx = schem.sx - 1 - mx;
				dz = schem.sz - 1 - z;
			}
			case 3 -> {
				dx = z;
				dz = schem.sx - 1 - mx;
			}
			default -> {
				dx = mx;
				dz = z;
			}
		}
		return origin.offset(dx, y, dz);
	}

	public static BlockState expected(int x, int y, int z) {
		BlockState s = schem.at(x, y, z);
		if (mirror) s = s.mirror(Mirror.FRONT_BACK);
		return s.rotate(rotation());
	}

	/** Размер в мировых осях (с учётом поворота). */
	public static int sizeX() {
		return (rot & 1) == 0 ? schem.sx : schem.sz;
	}

	public static int sizeZ() {
		return (rot & 1) == 0 ? schem.sz : schem.sx;
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static boolean sameState(BlockState a, BlockState b) {
		if (a.getBlock() != b.getBlock()) return false;
		for (Property p : a.getProperties()) {
			if (IGNORE.contains(p.getName()) || !b.hasProperty(p)) continue;
			if (!a.getValue(p).equals(b.getValue(p))) return false;
		}
		return true;
	}

	/** Какой предмет и сколько штук нужно на ячейку (0 — ничего: верх двери, голова кровати, жидкость). */
	private static int itemCount(BlockState s) {
		if (s.isAir() || s.getBlock() instanceof LiquidBlock) return 0;
		if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return 0;
		if (s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) return 0;
		if (s.hasProperty(BlockStateProperties.SLAB_TYPE) && s.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) return 2;
		return 1;
	}

	// ------------------------------------------------------------------ загрузка и размещение

	public static void load(Path f, Minecraft mc) {
		try {
			schem = Schematic.load(f);
			schemFile = f.getFileName().toString();
			if (origin == null && mc.player != null) origin = mc.player.blockPosition();
			layer = schem.sy - 1;
			resetScan();
			savePlacement(mc);
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Не удалось загрузить схему", e);
			msg("Не удалось загрузить схему: " + e.getMessage());
		}
	}

	public static void unload(Minecraft mc) {
		schem = null;
		schemFile = null;
		gCount = 0;
		missing = new HashMap<>();
		materials = new LinkedHashMap<>();
		savePlacement(mc);
	}

	public static void resetScan() {
		scanCursor = 0;
		nCount = 0;
		missingNext.clear();
		materialsNext = new HashMap<>();
		totalNext = placedNext = 0;
	}

	public static void moved(Minecraft mc) {
		resetScan();
		savePlacement(mc);
	}

	private static Path placementFile(Minecraft mc) {
		return HudManager.get().dataDir().resolve("maps").resolve(MapStorage.worldId(mc)).resolve("build.json");
	}

	private static void savePlacement(Minecraft mc) {
		if (mc.level == null) return;
		try {
			JsonObject o = new JsonObject();
			if (schem != null && origin != null) {
				o.addProperty("file", schemFile);
				o.addProperty("x", origin.getX());
				o.addProperty("y", origin.getY());
				o.addProperty("z", origin.getZ());
				o.addProperty("rot", rot);
				o.addProperty("mirror", mirror);
				o.addProperty("layer", layer);
			}
			MapStorage.register();
			Path f = placementFile(mc);
			Files.createDirectories(f.getParent());
			Files.writeString(f, new Gson().toJson(o), StandardCharsets.UTF_8);
		} catch (Exception ignored) {
		}
	}

	public static void reloadPlacement() {
		placementWorld = null;
	}

	private static void loadPlacement(Minecraft mc) {
		schem = null;
		gCount = 0;
		try {
			Path f = placementFile(mc);
			if (!Files.exists(f)) return;
			JsonObject o = new Gson().fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class);
			if (o == null || !o.has("file")) return;
			Path sf = Schematic.dir().resolve(o.get("file").getAsString());
			if (!Files.exists(sf)) return;
			schem = Schematic.load(sf);
			schemFile = sf.getFileName().toString();
			origin = new BlockPos(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("z").getAsInt());
			rot = o.get("rot").getAsInt();
			mirror = o.get("mirror").getAsBoolean();
			layer = Math.min(schem.sy - 1, o.get("layer").getAsInt());
			resetScan();
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Стройка: не удалось восстановить размещение", e);
		}
	}

	static void msg(String s) {
		Minecraft.getInstance().gui.setOverlayMessage(Component.literal(s), false);
	}

	public static BlockPos target(Minecraft mc) {
		if (mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) return b.getBlockPos();
		return mc.player != null ? mc.player.blockPosition() : null;
	}

	public static void setPos1() {
		Minecraft mc = Minecraft.getInstance();
		pos1 = target(mc);
		if (pos1 != null) msg("Точка 1: " + pos1.getX() + " " + pos1.getY() + " " + pos1.getZ());
	}

	public static void setPos2() {
		Minecraft mc = Minecraft.getInstance();
		pos2 = target(mc);
		if (pos2 != null) msg("Точка 2: " + pos2.getX() + " " + pos2.getY() + " " + pos2.getZ());
	}

	// ------------------------------------------------------------------ тик: голограмма по частям + материалы

	private static boolean layerVisible(int y) {
		return switch (settings.layers.e()) {
			case ALL -> true;
			case BELOW -> y <= layer;
			case ONLY -> y == layer;
		};
	}

	public static void tick(Minecraft mc) {
		if (!on() || mc.level == null || mc.player == null) return;
		String w = MapStorage.worldId(mc);
		if (!w.equals(placementWorld)) {
			placementWorld = w;
			loadPlacement(mc);
		}
		if (schem == null || origin == null) return;
		Vec3 eye = mc.player.position();
		double r2 = (double) settings.range.i() * settings.range.i();
		int alpha = Math.round(255 * settings.alpha.f());
		int budget = kz.alish.aurorahud.perf.PerfFx.low() ? 12_000 : 60_000;
		int n = schem.cells.length;
		BlockPos.MutableBlockPos wp = new BlockPos.MutableBlockPos();
		while (budget-- > 0 && scanCursor < n) {
			int i = scanCursor++;
			short c = schem.cells[i];
			if (c == 0) continue;
			int x = i % schem.sx, z = (i / schem.sx) % schem.sz, y = i / (schem.sx * schem.sz);
			BlockPos p = world(x, y, z);
			BlockState exp = expected(x, y, z);
			boolean loaded = mc.level.isLoaded(p);
			BlockState cur = loaded ? mc.level.getBlockState(p) : null;
			boolean sameBlock = cur != null && cur.getBlock() == exp.getBlock();
			// материалы — по всей схеме
			int cnt = itemCount(exp);
			if (cnt > 0) {
				Item it = exp.getBlock().asItem();
				if (it != Items.AIR) {
					int[] m = materialsNext.computeIfAbsent(it, k -> new int[2]);
					m[0] += cnt;
					totalNext += cnt;
					if (sameBlock) {
						m[1] += cnt;
						placedNext += cnt;
					}
				}
			}
			// голограмма — только рядом и по слоям
			if (!loaded || !layerVisible(y) || p.distToCenterSqr(eye) > r2) continue;
			int col;
			if (cur.isAir() || cur.canBeReplaced() && !sameBlock) {
				int mc2 = exp.getMapColor(mc.level, p).col;
				col = Colors.withAlpha(mc2 == 0 ? 0xFFFFFF : mc2, alpha);
				missingNext.put(p.asLong(), exp);
			} else if (sameBlock) {
				if (!settings.wrong.on() || sameState(cur, exp)) continue;
				col = 0x99FFA040; // тот блок, но другим боком
			} else {
				if (!settings.wrong.on()) continue;
				col = 0x88FF3B3B; // не тот блок
			}
			if (nCount >= nPos.length) {
				if (nPos.length >= 40_000) continue;
				nPos = java.util.Arrays.copyOf(nPos, nPos.length * 2);
				nCol = java.util.Arrays.copyOf(nCol, nCol.length * 2);
			}
			nPos[nCount] = p.asLong();
			nCol[nCount] = col;
			nCount++;
		}
		if (scanCursor >= n) {
			// проход завершён — показываем новый кеш и материалы
			gPos = java.util.Arrays.copyOf(nPos, nCount);
			gCol = java.util.Arrays.copyOf(nCol, nCount);
			gCount = nCount;
			missing = new HashMap<>(missingNext);
			Map<Item, int[]> sorted = new LinkedHashMap<>();
			materialsNext.entrySet().stream()
					.sorted((a, b) -> Integer.compare(b.getValue()[0] - b.getValue()[1], a.getValue()[0] - a.getValue()[1]))
					.forEach(e -> sorted.put(e.getKey(), e.getValue()));
			materials = sorted;
			total = totalNext;
			placed = placedNext;
			resetScan();
		}
		autoPick(mc);
	}

	/** Смотришь на место из голограммы — нужный блок оказывается в руке. */
	private static void autoPick(Minecraft mc) {
		if (!settings.autoPick.on() || mc.gui.screen() != null || mc.gameMode == null) return;
		if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
		BlockPos place = hit.getBlockPos().relative(hit.getDirection());
		long key = place.asLong();
		BlockState exp = missing.get(key);
		if (exp == null) exp = missing.get(hit.getBlockPos().asLong());
		if (exp == null || key == lastPickTarget) return;
		lastPickTarget = key;
		Item need = exp.getBlock().asItem();
		if (need == Items.AIR) return;
		Inventory inv = mc.player.getInventory();
		if (inv.getSelectedItem().is(need)) return;
		for (int i = 0; i < 9; i++) {
			if (inv.getItem(i).is(need)) {
				inv.setSelectedSlot(i);
				return;
			}
		}
		for (int i = 9; i < 36; i++) {
			if (inv.getItem(i).is(need)) {
				// ячейки 9–35 инвентаря совпадают с номерами слотов меню инвентаря
				mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId, i, inv.getSelectedSlot(), ClickType.SWAP, mc.player);
				return;
			}
		}
	}

	/** id предмета для поиска на складе. */
	public static String materialName(Item it) {
		return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(it).getPath();
	}

	public static int have(Minecraft mc, Item it) {
		if (mc.player == null) return 0;
		Inventory inv = mc.player.getInventory();
		int n = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(it)) n += inv.getItem(i).getCount();
		return n;
	}

	// ------------------------------------------------------------------ отрисовка

	public static void renderWorld(WorldRenderContext ctx) {
		if (!on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		var m = new PoseStack().last().pose();
		int acc = Theme.get(Theme.Slot.ACCENT);
		// рамка выделения
		if (settings.selection.on() && pos1 != null) {
			BlockPos b = pos2 != null ? pos2 : pos1;
			float x0 = (float) (Math.min(pos1.getX(), b.getX()) - cam.x) - 0.01f, y0 = (float) (Math.min(pos1.getY(), b.getY()) - cam.y) - 0.01f,
					z0 = (float) (Math.min(pos1.getZ(), b.getZ()) - cam.z) - 0.01f;
			float x1 = (float) (Math.max(pos1.getX(), b.getX()) + 1 - cam.x) + 0.01f, y1 = (float) (Math.max(pos1.getY(), b.getY()) + 1 - cam.y) + 0.01f,
					z1 = (float) (Math.max(pos1.getZ(), b.getZ()) + 1 - cam.z) + 0.01f;
			Voxel.boxEdges(v, m, x0, y0, z0, x1, y1, z1, 0.025f, Colors.withAlpha(acc, 230));
			cornerMark(v, m, pos1, cam, 0xE07CE38B);
			if (pos2 != null) cornerMark(v, m, pos2, cam, 0xE04FC3F7);
		}
		if (schem == null || origin == null || !settings.hologram.on()) return;
		// контур всей постройки
		float ox = (float) (origin.getX() - cam.x), oy = (float) (origin.getY() - cam.y), oz = (float) (origin.getZ() - cam.z);
		Voxel.boxEdges(v, m, ox, oy, oz, ox + sizeX(), oy + schem.sy, oz + sizeZ(), 0.02f, Colors.withAlpha(acc, 140));
		long[] pos = gPos;
		int[] col = gCol;
		int cnt = Math.min(gCount, pos.length);
		for (int i = 0; i < cnt; i++) {
			long l = pos[i];
			float x = (float) (BlockPos.getX(l) - cam.x), y = (float) (BlockPos.getY(l) - cam.y), z = (float) (BlockPos.getZ(l) - cam.z);
			int c = col[i];
			boolean ghost = (c >>> 24) <= 210 && c != 0x99FFA040 && c != 0x88FF3B3B;
			float in = ghost ? 0.08f : -0.005f;
			Voxel.cube(v, m, x + in, y + in, z + in, x + 1 - in, y + 1 - in, z + 1 - in, c);
		}
	}

	private static void cornerMark(VertexConsumer v, org.joml.Matrix4f m, BlockPos p, Vec3 cam, int c) {
		float x = (float) (p.getX() - cam.x), y = (float) (p.getY() - cam.y), z = (float) (p.getZ() - cam.z);
		Voxel.boxEdges(v, m, x, y, z, x + 1, y + 1, z + 1, 0.035f, c);
	}
}
