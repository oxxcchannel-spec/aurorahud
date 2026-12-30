package kz.alish.aurorahud.sort;

import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Сортировка сундуков рядом.
 * 1) находит сундуки и бочки в досягаемости, 2) открывает и считывает каждый,
 * 3) считает план (категории как во вкладках творческого режима, по стакам с учётом вместимости),
 * 4) перекладывает через пустые ячейки инвентаря (свои предметы игрока не трогает),
 * 5) объединяет неполные стаки и упорядочивает предметы внутри сундуков.
 */
public final class ChestSorter {
	public static ChestSortSettings settings;

	private enum Phase {IDLE, SCAN, WORK, ARRANGE, DUMP}

	private static final class Box {
		final BlockPos pos;
		ItemStack[] items; // известное содержимое
		int size;

		Box(BlockPos pos) {
			this.pos = pos;
		}
	}

	private static Phase phase = Phase.IDLE;
	private static final List<Box> boxes = new ArrayList<>();
	private static int cursor; // какой сундук сейчас
	private static int wait, opens, waitOpen;
	private static boolean opened;
	private static final Deque<int[]> clicks = new ArrayDeque<>(); // {slot}
	private static int[] freeSlots = new int[0]; // ячейки инвентаря, пустые на старте (0..35)
	/** item → список {индекс сундука, стаков} */
	private static final Map<Item, List<int[]>> homes = new HashMap<>();
	private static Map<Item, Integer> order = new HashMap<>();
	private static Map<Item, String> tabOf = new HashMap<>();
	private static int arranged;

	private ChestSorter() {
	}

	public static boolean running() {
		return phase != Phase.IDLE;
	}

	private static void msg(String s) {
		Minecraft.getInstance().gui.hud.setOverlayMessage(Component.literal(s), false);
	}

	private static void chat(Component c) {
		if (settings.chatReport.on()) Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(c);
	}

	public static void stop(String why) {
		if (phase != Phase.IDLE && why != null) msg("Сортировка: " + why);
		phase = Phase.IDLE;
		clicks.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.gui.screen() instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
	}

	public static void toggle() {
		if (running()) {
			stop("остановлена");
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && settings != null && settings.enabled.on()) mc.gui.setScreen(new SortScreen());
	}

	/** Сундук или бочка рядом. other — вторая половина двойного сундука. */
	public record Cand(BlockPos pos, BlockPos other, boolean barrel, double dist) {
		public String label() {
			return barrel ? "Бочка" : other != null ? "Двойной сундук" : "Сундук";
		}

		public net.minecraft.world.phys.AABB box() {
			net.minecraft.world.phys.AABB a = new net.minecraft.world.phys.AABB(pos);
			return other == null ? a : a.minmax(new net.minecraft.world.phys.AABB(other));
		}
	}

	/** Канонический блок контейнера: у двойного сундука — меньшая половина. */
	public static BlockPos canonical(Minecraft mc, BlockPos pos) {
		BlockState st = mc.level.getBlockState(pos);
		if (st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos o = pos.relative(ChestBlock.getConnectedDirection(st));
			return o.asLong() < pos.asLong() ? o : pos;
		}
		return pos;
	}

	public static List<Cand> candidates(Minecraft mc) {
		List<Cand> out = new ArrayList<>();
		if (mc.player == null || mc.level == null) return out;
		Vec3 eye = mc.player.getEyePosition();
		double reach = mc.player.blockInteractionRange() + 0.4;
		BlockPos c = BlockPos.containing(eye);
		int r = (int) Math.ceil(reach) + 1;
		java.util.Set<Long> seen = new java.util.HashSet<>();
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			BlockPos pos = p.immutable();
			if (seen.contains(pos.asLong())) continue;
			BlockEntity be = mc.level.getBlockEntity(pos);
			boolean chest = be instanceof ChestBlockEntity, barrel = be instanceof BarrelBlockEntity && settings.includeBarrels.on();
			if (!chest && !barrel) continue;
			BlockPos other = null;
			if (chest) {
				BlockState st = mc.level.getBlockState(pos);
				if (st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
					other = pos.relative(ChestBlock.getConnectedDirection(st));
					seen.add(other.asLong());
				}
			}
			seen.add(pos.asLong());
			BlockPos main = other != null && other.asLong() < pos.asLong() ? other : pos;
			BlockPos sec = main == pos ? other : pos;
			double d = Math.min(eye.distanceTo(Vec3.atCenterOf(pos)), other == null ? 99 : eye.distanceTo(Vec3.atCenterOf(other)));
			if (d > reach) continue;
			out.add(new Cand(main, sec, barrel, d));
		}
		out.sort(Comparator.<Cand>comparingInt(b -> -b.pos.getY()).thenComparingInt(b -> b.pos.getX()).thenComparingInt(b -> b.pos.getZ()));
		return out;
	}

	public static void start(List<Cand> chosen, boolean dump) {
		Minecraft mc = Minecraft.getInstance();
		if (settings == null || !settings.enabled.on() || !HudManager.get().masterOn() || mc.player == null || mc.level == null) return;
		if (mc.gui.screen() != null) mc.gui.setScreen(null);
		boxes.clear();
		homes.clear();
		clicks.clear();
		Inventory inv = mc.player.getInventory();
		List<Integer> free = new ArrayList<>();
		for (int i = 9; i < 36; i++) if (inv.getItem(i).isEmpty()) free.add(i);
		for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) free.add(i);
		if (!dump && free.size() < 3) {
			msg("Сортировка: освободи хотя бы 3 ячейки в инвентаре");
			return;
		}
		freeSlots = free.stream().mapToInt(Integer::intValue).toArray();
		for (Cand c : chosen) boxes.add(new Box(c.pos));
		if (boxes.isEmpty()) {
			msg("Сортировка: не выбрано ни одного сундука");
			return;
		}
		buildOrder(mc);
		phase = dump ? Phase.DUMP : Phase.SCAN;
		cursor = 0;
		opens = 0;
		opened = false;
		wait = 0;
		msg(dump ? "Раскладываю инвентарь по сундукам…" : "Сортировка: сундуков — " + boxes.size() + ", читаю…");
	}

	/** Порядок предметов как во вкладках творческого режима (стройматериалы, природа, редстоун, инструменты, еда…). */
	private static void buildOrder(Minecraft mc) {
		order = new HashMap<>();
		tabOf = new HashMap<>();
		try {
			CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(), false, mc.level.registryAccess());
			int i = 0;
			for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
				if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
				var tk = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
				String tp = tk == null ? null : tk.getPath();
				for (ItemStack s : tab.getDisplayItems()) {
					order.putIfAbsent(s.getItem(), i++);
					if (tp != null) tabOf.putIfAbsent(s.getItem(), tp);
				}
				i += 100_000; // граница категории
			}
		} catch (Throwable ignored) {
		}
	}

	private static int key(Item it) {
		Integer o = order.get(it);
		return o != null ? o : 50_000_000 + BuiltInRegistries.ITEM.getId(it);
	}

	public static Category category(Item it) {
		return Category.of(it, tabOf.get(it));
	}

	// ------------------------------------------------------------------ тик

	// ------------------------------------------------------------------ память сундуков, поиск, подсветка

	private static BlockPos lastUse, tracking;
	private static long lastUseAt;
	private static int trackTick;
	public static final List<BlockPos> found = new ArrayList<>();
	public static final Map<BlockPos, Integer> foundCount = new HashMap<>();
	public static long foundUntil;
	public static String foundName = "";
	private static final Map<String, String> NAMES = new HashMap<>();

	public static void registerEvents() {
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClientSide() && !running()) {
				BlockEntity be = world.getBlockEntity(hit.getBlockPos());
				if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) {
					lastUse = canonical(Minecraft.getInstance(), hit.getBlockPos());
					lastUseAt = System.currentTimeMillis();
				}
			}
			return net.minecraft.world.InteractionResult.PASS;
		});
	}

	/** Запоминаем содержимое сундуков, которые ты открываешь сам. */
	private static void trackManual(Minecraft mc) {
		if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof ChestMenu cm) {
			if (tracking == null && lastUse != null && System.currentTimeMillis() - lastUseAt < 3000) {
				tracking = lastUse;
				lastUse = null;
				trackTick = 0;
			}
			if (tracking != null && trackTick++ % 10 == 0) {
				int size = cm.getRowCount() * 9;
				ItemStack[] items = new ItemStack[size];
				for (int i = 0; i < size; i++) items[i] = cm.getSlot(i).getItem();
				StorageData.record(tracking, items);
			}
		} else if (tracking != null) {
			tracking = null;
			StorageData.save();
		}
	}

	public static String itemName(String id) {
		return NAMES.computeIfAbsent(id, k -> {
			try {
				return new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(k))).getHoverName().getString();
			} catch (Exception e) {
				return k;
			}
		});
	}

	/** Поиск предмета по памяти сундуков (по названию или id). Возвращает сундук → сколько штук. */
	public static Map<BlockPos, Integer> search(String q) {
		Map<BlockPos, Integer> out = new LinkedHashMap<>();
		String query = q.toLowerCase(java.util.Locale.ROOT).trim();
		if (query.length() < 2) return out;
		String idq = query.replace(' ', '_');
		for (Map.Entry<String, StorageData.Snapshot> e : StorageData.index().entrySet()) {
			int n = 0;
			for (Map.Entry<String, Integer> it : e.getValue().items.entrySet()) {
				String id = it.getKey();
				if (id.contains(idq) || itemName(id).toLowerCase(java.util.Locale.ROOT).contains(query)) n += it.getValue();
			}
			if (n > 0) out.put(StorageData.pos(e.getKey()), n);
		}
		return out;
	}

	public static void highlight(Map<BlockPos, Integer> res, String name) {
		found.clear();
		found.addAll(res.keySet());
		foundCount.clear();
		foundCount.putAll(res);
		foundName = name;
		foundUntil = System.currentTimeMillis() + 30_000;
	}

	/** Рамки в мире: выбор в меню склада, найденные сундуки, текущий сундук при сортировке. */
	public static void renderWorld(kz.alish.aurorahud.render.WorldDraw ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || settings == null || !HudManager.get().masterOn()) return;
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		var v = ctx.consumers().getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.debugFilledBox());
		var m = new com.mojang.blaze3d.vertex.PoseStack().last().pose();
		float pulse = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 180.0);
		if (mc.gui.screen() instanceof SortScreen ss) {
			for (Cand c : ss.cands()) {
				boolean on = ss.selected(c);
				Category pin = StorageData.pinned(c.pos());
				int col = !on ? 0x90FF5A5A : pin != null ? (pin.color & 0xFFFFFF) | 0xE0000000 : (kz.alish.aurorahud.render.Theme.get(kz.alish.aurorahud.render.Theme.Slot.ACCENT) & 0xFFFFFF) | 0xE0000000;
				if (ss.isHot(c)) col = 0xF0FFFFFF;
				edges(v, m, c.box(), cam, on ? 0.02f : 0.012f, col);
			}
			for (BlockPos p : ss.matches()) edges(v, m, new net.minecraft.world.phys.AABB(p), cam, 0.03f, 0xF0FFD166);
		} else if (System.currentTimeMillis() < foundUntil) {
			for (BlockPos p : found) {
				var bb = new net.minecraft.world.phys.AABB(p);
				BlockState st = mc.level.getBlockState(p);
				if (st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE)
					bb = bb.minmax(new net.minecraft.world.phys.AABB(p.relative(ChestBlock.getConnectedDirection(st))));
				edges(v, m, bb, cam, 0.03f, ((int) (pulse * 240) << 24) | 0xFFD166);
			}
		}
		if (running() && cursor < boxes.size()) {
			edges(v, m, new net.minecraft.world.phys.AABB(boxes.get(cursor).pos), cam, 0.03f, ((int) (pulse * 240) << 24) | 0x7CE38B);
		}
	}

	private static void edges(com.mojang.blaze3d.vertex.VertexConsumer v, org.joml.Matrix4f m, net.minecraft.world.phys.AABB b, Vec3 cam, float t, int c) {
		float e = 0.01f;
		kz.alish.aurorahud.cosmetics.Voxel.boxEdges(v, m, (float) (b.minX - cam.x) - e, (float) (b.minY - cam.y) - e, (float) (b.minZ - cam.z) - e,
				(float) (b.maxX - cam.x) + e, (float) (b.maxY - cam.y) + e, (float) (b.maxZ - cam.z) + e, t, c);
	}

	/** Подписи над найденными сундуками (после закрытия меню, 30 секунд). */
	public static void renderHud(net.minecraft.client.gui.GuiGraphicsExtractor g, kz.alish.aurorahud.map.Projector proj) {
		if (System.currentTimeMillis() > foundUntil || found.isEmpty()) return;
		for (BlockPos p : found) {
			double[] s = proj.project(p.getX() + 0.5, p.getY() + 1.3, p.getZ() + 0.5);
			if (s[2] < 0.1) continue;
			String t = "⌕ " + foundName + " ×" + foundCount.getOrDefault(p, 0);
			int w = kz.alish.aurorahud.render.Draw.width(t);
			kz.alish.aurorahud.render.Draw.round(g, (int) s[0] - w / 2 - 4, (int) s[1] - 6, (int) s[0] + w / 2 + 4, (int) s[1] + 6, 3, 0xC0000000);
			kz.alish.aurorahud.render.Draw.textCentered(g, t, (int) s[0], (int) s[1] - 4, 0xFFFFD166);
		}
	}

	public static void tick(Minecraft mc) {
		if (phase == Phase.IDLE) {
			if (mc.player != null && settings != null) trackManual(mc);
			return;
		}
		if (mc.player == null || mc.level == null || mc.gameMode == null) {
			stop(null);
			return;
		}
		if (opens > boxes.size() * 12 + 40) {
			stop("слишком много шагов — остановлено");
			return;
		}
		// клики по открытому сундуку
		if (!clicks.isEmpty()) {
			if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof ChestMenu)) {
				clicks.clear();
				return;
			}
			int id = s.getMenu().containerId;
			for (int i = 0; i < settings.clicksPerTick.i() && !clicks.isEmpty(); i++) {
				int[] c = clicks.poll();
				mc.gameMode.handleContainerInput(id, c[0], 0, c.length > 1 && c[1] == 1 ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP, mc.player);
			}
			if (clicks.isEmpty()) {
				readOpen(mc); // актуальное состояние после кликов
				mc.player.closeContainer();
				opened = false;
				wait = 2;
				afterVisit(mc);
			}
			return;
		}
		if (wait > 0) {
			wait--;
			return;
		}
		if (!opened) {
			Box b = boxes.get(cursor);
			if (mc.player.getEyePosition().distanceTo(Vec3.atCenterOf(b.pos)) > mc.player.blockInteractionRange() + 1) {
				stop("ты отошёл от сундуков");
				return;
			}
			if (mc.player.isShiftKeyDown()) {
				msg("Сортировка: отпусти Shift");
				return;
			}
			BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(b.pos).add(0, 0.5, 0), Direction.UP, b.pos, false);
			mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
			opened = true;
			opens++;
			waitOpen = 0;
			wait = settings.openDelay.i();
			return;
		}
		// ждём окно сундука
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof ChestMenu)) {
			if (++waitOpen > 40) {
				opened = false;
				msg("Сортировка: сундук не открылся, пропускаю");
				nextBox();
			}
			return;
		}
		readOpen(mc);
		switch (phase) {
			case SCAN -> {
				mc.player.closeContainer();
				opened = false;
				wait = 1;
				msg("Сортировка: прочитано " + (cursor + 1) + "/" + boxes.size());
				if (cursor + 1 < boxes.size()) cursor++;
				else plan(mc);
			}
			case WORK -> planVisit(mc);
			case ARRANGE -> planArrange(mc);
			case DUMP -> planDump(mc);
			default -> {
			}
		}
	}

	private static void nextBox() {
		cursor = (cursor + 1) % boxes.size();
		wait = 2;
	}

	private static void readOpen(Minecraft mc) {
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof ChestMenu cm)) return;
		Box b = boxes.get(cursor);
		b.size = cm.getRowCount() * 9;
		b.items = new ItemStack[b.size];
		for (int i = 0; i < b.size; i++) b.items[i] = cm.getSlot(i).getItem().copy();
		StorageData.record(b.pos, b.items);
	}

	/** Номер слота меню для ячейки инвентаря игрока. */
	private static int menuSlotOfInv(ChestMenu cm, int invIndex) {
		for (Slot sl : cm.slots) if (sl.container instanceof Inventory && sl.getContainerSlot() == invIndex) return sl.index;
		return -1;
	}

	// ------------------------------------------------------------------ план

	private static int stacks(Map<Item, Integer> counts, Item it) {
		int max = new ItemStack(it).getMaxStackSize();
		return (counts.get(it) + max - 1) / max;
	}

	private static void plan(Minecraft mc) {
		// всё содержимое: количество; «штучные» (инструменты, зелья) — по одному стаку на предмет
		Map<Item, Integer> counts = new LinkedHashMap<>();
		Map<Item, Integer> singles = new HashMap<>();
		int capacity = 0;
		for (Box b : boxes) {
			if (b.items == null) continue;
			capacity += b.size;
			StorageData.record(b.pos, b.items);
			for (ItemStack s : b.items) {
				if (s.isEmpty()) continue;
				if (s.getMaxStackSize() == 1) singles.merge(s.getItem(), 1, Integer::sum);
				else counts.merge(s.getItem(), s.getCount(), Integer::sum);
			}
		}
		StorageData.save();
		List<Item> types = new ArrayList<>(counts.keySet());
		for (Item it : singles.keySet()) if (!types.contains(it)) types.add(it);
		types.sort(Comparator.comparingInt(ChestSorter::key));
		Map<Item, Integer> need = new HashMap<>();
		int total = 0;
		for (Item it : types) {
			int n = (counts.containsKey(it) ? stacks(counts, it) : 0) + singles.getOrDefault(it, 0);
			need.put(it, n);
			total += n;
		}
		if (total > capacity) {
			stop("предметам не хватает места (" + total + " стаков на " + capacity + " ячеек)");
			return;
		}
		// предметы по категориям
		Map<Category, List<Item>> byCat = new java.util.EnumMap<>(Category.class);
		for (Item it : types) byCat.computeIfAbsent(category(it), k -> new ArrayList<>()).add(it);
		// закреплённые сундуки
		Map<Integer, Category> pinned = new HashMap<>();
		for (int i = 0; i < boxes.size(); i++) {
			Category c = StorageData.pinned(boxes.get(i).pos);
			if (c != null && boxes.get(i).items != null) pinned.put(i, c);
		}
		// группы: сначала каждая категория отдельно; если сундуков мало — сливаем соседние самые маленькие
		List<List<Category>> groups = new ArrayList<>();
		for (Category c : byCat.keySet()) groups.add(new ArrayList<>(List.of(c)));
		Map<Item, List<int[]>> res = null;
		while (true) {
			res = simulate(groups, byCat, need, pinned);
			if (res != null || groups.size() <= 1 || !settings.newChestPerCategory.on()) break;
			int best = -1, bestSize = Integer.MAX_VALUE;
			for (int g = 0; g + 1 < groups.size(); g++) {
				int sz = groupStacks(groups.get(g), byCat, need) + groupStacks(groups.get(g + 1), byCat, need);
				if (sz < bestSize) {
					bestSize = sz;
					best = g;
				}
			}
			groups.get(best).addAll(groups.remove(best + 1));
		}
		if (res == null) {
			// не влезает даже по сундуку на группу — плотная упаковка без разрывов
			groups = new ArrayList<>(List.of(new ArrayList<>(byCat.keySet())));
			res = simulate(groups, byCat, need, Map.of());
		}
		if (res == null) {
			stop("не удалось составить план — мало места");
			return;
		}
		homes.clear();
		homes.putAll(res);

		// сводка в чат
		chat(Component.literal("✦ Сортировка: ").withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal(boxes.size() + " сундуков, " + total + " стаков, " + types.size() + " видов, "
						+ byCat.size() + " категорий").withStyle(ChatFormatting.GRAY)));
		for (List<Category> g : groups) {
			if (g.size() > 1) {
				StringBuilder sb = new StringBuilder();
				for (Category c : g) sb.append(sb.length() > 0 ? " + " : "").append(c.label);
				chat(Component.literal("  ⚠ Сундуков мало — вместе: " + sb).withStyle(ChatFormatting.GOLD));
			}
		}
		for (int i = 0; i < boxes.size(); i++) {
			java.util.LinkedHashSet<Category> cats = new java.util.LinkedHashSet<>();
			for (Item it : types) for (int[] h : homes.get(it)) if (h[0] == i) cats.add(category(it));
			if (cats.isEmpty()) continue;
			StringBuilder sb = new StringBuilder();
			for (Category c : cats) sb.append(sb.length() > 0 ? ", " : "").append(c.icon).append(" ").append(c.label);
			BlockPos p = boxes.get(i).pos;
			chat(Component.literal("  " + (i + 1) + ". [" + p.getX() + " " + p.getY() + " " + p.getZ() + "] ").withStyle(ChatFormatting.DARK_GRAY)
					.append(Component.literal(sb.toString()).withStyle(ChatFormatting.WHITE)));
		}
		phase = Phase.WORK;
		int first = firstWithWork(mc);
		if (first == -2) return;
		if (first < 0) {
			if (settings.arrange.on()) {
				phase = Phase.ARRANGE;
				arranged = 0;
				cursor = 0;
			} else finish();
			return;
		}
		cursor = first;
	}

	private static int groupStacks(List<Category> g, Map<Category, List<Item>> byCat, Map<Item, Integer> need) {
		int n = 0;
		for (Category c : g) for (Item it : byCat.get(c)) n += need.get(it);
		return n;
	}

	/** Раскладка групп по сундукам: каждая группа — с нового сундука; закреплённые сундуки — только своей категории. */
	private static Map<Item, List<int[]>> simulate(List<List<Category>> groups, Map<Category, List<Item>> byCat, Map<Item, Integer> need,
												   Map<Integer, Category> pinned) {
		Map<Item, List<int[]>> h = new HashMap<>();
		int[] used = new int[boxes.size()];
		List<Integer> free = new ArrayList<>();
		for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).items != null && !pinned.containsKey(i)) free.add(i);
		int fi = 0;
		for (List<Category> g : groups) {
			boolean started = false;
			for (Category c : g) {
				for (Item it : byCat.get(c)) {
					int left = need.get(it);
					// сначала в сундуки, закреплённые за этой категорией
					for (Map.Entry<Integer, Category> e : pinned.entrySet()) {
						if (left == 0 || e.getValue() != c) continue;
						int b = e.getKey();
						int take = Math.min(left, boxes.get(b).size - used[b]);
						if (take <= 0) continue;
						h.computeIfAbsent(it, k -> new ArrayList<>()).add(new int[]{b, take});
						used[b] += take;
						left -= take;
					}
					while (left > 0) {
						if (!started) {
							// новая группа — с нового сундука
							while (fi < free.size() && used[free.get(fi)] > 0) fi++;
							started = true;
						}
						while (fi < free.size() && used[free.get(fi)] >= boxes.get(free.get(fi)).size) fi++;
						if (fi >= free.size()) return null;
						int b = free.get(fi);
						int take = Math.min(left, boxes.get(b).size - used[b]);
						h.computeIfAbsent(it, k -> new ArrayList<>()).add(new int[]{b, take});
						used[b] += take;
						left -= take;
					}
				}
			}
		}
		return h;
	}

	private static boolean belongs(Item it, int box) {
		List<int[]> l = homes.get(it);
		if (l == null) return false;
		for (int[] h : l) if (h[0] == box) return true;
		return false;
	}

	private static int quota(Item it, int box) {
		List<int[]> l = homes.get(it);
		if (l == null) return 0;
		for (int[] h : l) if (h[0] == box) return h[1];
		return 0;
	}

	private static int slotsOf(ItemStack[] items, Item it) {
		int n = 0;
		for (ItemStack s : items) if (!s.isEmpty() && s.is(it)) n++;
		return n;
	}

	private static List<ItemStack> carried(Minecraft mc) {
		List<ItemStack> l = new ArrayList<>();
		Inventory inv = mc.player.getInventory();
		for (int i : freeSlots) l.add(inv.getItem(i));
		return l;
	}

	private static boolean hasForeign(int i) {
		Box b = boxes.get(i);
		if (b.items == null) return false;
		for (ItemStack s : b.items) if (!s.isEmpty() && (!belongs(s.getItem(), i) || slotsOf(b.items, s.getItem()) > quota(s.getItem(), i))) return true;
		return false;
	}

	/** Можно ли положить этот предмет в сундук прямо сейчас (дополнить стак или занять пустую ячейку по квоте). */
	private static boolean canDeposit(ItemStack c, int i) {
		Box b = boxes.get(i);
		if (b.items == null || !belongs(c.getItem(), i)) return false;
		boolean empty = false;
		for (ItemStack s : b.items) {
			if (s.isEmpty()) empty = true;
			else if (ItemStack.isSameItemSameComponents(s, c) && s.getCount() < s.getMaxStackSize()) return true;
		}
		return empty && slotsOf(b.items, c.getItem()) < quota(c.getItem(), i);
	}

	/** Какой сундук открыть следующим. -1 — всё разложено. */
	private static int firstWithWork(Minecraft mc) {
		List<ItemStack> carry = carried(mc);
		boolean anyCarry = false, freeCarry = false;
		for (ItemStack s : carry) {
			if (s.isEmpty()) freeCarry = true;
			else anyCarry = true;
		}
		// 1) отнести несомое туда, где есть место
		for (ItemStack s : carry) {
			if (s.isEmpty()) continue;
			for (int i = 0; i < boxes.size(); i++) if (canDeposit(s, i)) return i;
		}
		// 2) несомое некуда положить — идём к его сундуку менять на чужое (обмен через курсор)
		if (anyCarry) {
			for (ItemStack s : carry) {
				if (s.isEmpty()) continue;
				for (int i = 0; i < boxes.size(); i++) if (belongs(s.getItem(), i) && hasForeign(i)) return i;
			}
		}
		// 3) забрать чужое, если есть куда
		if (freeCarry) for (int i = 0; i < boxes.size(); i++) if (hasForeign(i)) return i;
		if (anyCarry) {
			stop("застряли: несомым предметам некуда лечь. Освободи ещё ячейки инвентаря и запусти снова");
			return -2;
		}
		return -1;
	}

	/** Одно посещение сундука: положить своё, забрать чужое (в пустые ячейки), положить своё ещё раз. */
	private static void planVisit(Minecraft mc) {
		ChestMenu cm = (ChestMenu) ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu();
		Box b = boxes.get(cursor);
		ItemStack[] box = b.items.clone();
		for (int i = 0; i < box.length; i++) box[i] = box[i].copy();
		Inventory inv = mc.player.getInventory();
		ItemStack[] carry = new ItemStack[freeSlots.length];
		for (int i = 0; i < freeSlots.length; i++) carry[i] = inv.getItem(freeSlots[i]).copy();

		deposit(cm, box, carry);
		// забрать чужое и лишнее
		for (int i = 0; i < box.length; i++) {
			ItemStack s = box[i];
			if (s.isEmpty()) continue;
			boolean foreign = !belongs(s.getItem(), cursor) || slotsOf(box, s.getItem()) > quota(s.getItem(), cursor);
			if (!foreign) continue;
			int dst = -1;
			for (int k = 0; k < carry.length; k++) if (carry[k].isEmpty()) {
				dst = k;
				break;
			}
			if (dst < 0) break;
			clicks.add(new int[]{i});
			clicks.add(new int[]{menuSlotOfInv(cm, freeSlots[dst])});
			carry[dst] = s;
			box[i] = ItemStack.EMPTY;
		}
		deposit(cm, box, carry);
		// обмен: несомый стак отсюда кладём на место чужого, чужой — в ту же ячейку склада
		for (int k = 0; k < carry.length; k++) {
			ItemStack c = carry[k];
			if (c.isEmpty() || !belongs(c.getItem(), cursor) || slotsOf(box, c.getItem()) >= quota(c.getItem(), cursor)) continue;
			for (int i = 0; i < box.length; i++) {
				ItemStack s = box[i];
				if (s.isEmpty() || belongs(s.getItem(), cursor) && slotsOf(box, s.getItem()) <= quota(s.getItem(), cursor)) continue;
				int src = menuSlotOfInv(cm, freeSlots[k]);
				clicks.add(new int[]{src}); // взять несомое
				clicks.add(new int[]{i});   // положить, чужое — на курсор
				clicks.add(new int[]{src}); // чужое — в ячейку склада
				box[i] = c;
				carry[k] = s;
				break;
			}
		}
		if (clicks.isEmpty()) {
			mc.player.closeContainer();
			opened = false;
			wait = 2;
			afterVisit(mc);
		}
	}

	/** Положить из «склада» в открытый сундук всё, что сюда относится (с учётом квоты стаков). */
	private static void deposit(ChestMenu cm, ItemStack[] box, ItemStack[] carry) {
		for (int k = 0; k < carry.length; k++) {
			ItemStack c = carry[k];
			if (c.isEmpty() || !belongs(c.getItem(), cursor)) continue;
			// сначала дополнить такой же неполный стак
			for (int i = 0; i < box.length && !c.isEmpty(); i++) {
				ItemStack s = box[i];
				if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, c) || s.getCount() >= s.getMaxStackSize()) continue;
				int move = Math.min(c.getCount(), s.getMaxStackSize() - s.getCount());
				int src = menuSlotOfInv(cm, freeSlots[k]);
				clicks.add(new int[]{src});
				clicks.add(new int[]{i});
				s.grow(move);
				c = c.copyWithCount(c.getCount() - move);
				if (!c.isEmpty()) clicks.add(new int[]{src}); // остаток — обратно в ячейку
			}
			// потом в пустую ячейку, если есть квота
			if (!c.isEmpty() && slotsOf(box, c.getItem()) < quota(c.getItem(), cursor)) {
				for (int i = 0; i < box.length; i++) {
					if (!box[i].isEmpty()) continue;
					int src = menuSlotOfInv(cm, freeSlots[k]);
					clicks.add(new int[]{src});
					clicks.add(new int[]{i});
					box[i] = c;
					c = ItemStack.EMPTY;
					break;
				}
			}
			carry[k] = c;
		}
	}

	/** «Разложить инвентарь»: Shift-клик по своим предметам, которые уже лежат в этом сундуке. Хотбар не трогаем. */
	private static void planDump(Minecraft mc) {
		ChestMenu cm = (ChestMenu) ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu();
		Box b = boxes.get(cursor);
		java.util.Set<Item> here = new java.util.HashSet<>();
		for (ItemStack s : b.items) if (!s.isEmpty()) here.add(s.getItem());
		Category pin = StorageData.pinned(b.pos);
		Inventory inv = mc.player.getInventory();
		for (int i = 9; i < 36; i++) {
			ItemStack s = inv.getItem(i);
			if (s.isEmpty()) continue;
			if (here.contains(s.getItem()) || pin != null && category(s.getItem()) == pin) {
				int slot = menuSlotOfInv(cm, i);
				if (slot >= 0) clicks.add(new int[]{slot, 1});
			}
		}
		if (clicks.isEmpty()) {
			mc.player.closeContainer();
			opened = false;
			wait = 2;
			afterVisit(mc);
		}
	}

	private static void afterVisit(Minecraft mc) {
		if (phase == Phase.DUMP) {
			if (cursor + 1 >= boxes.size()) {
				StorageData.save();
				phase = Phase.IDLE;
				msg("✔ Инвентарь разложен по сундукам");
				return;
			}
			cursor++;
			return;
		}
		if (phase == Phase.ARRANGE) {
			arranged++;
			if (arranged >= boxes.size()) {
				finish();
				return;
			}
			cursor = arranged;
			return;
		}
		int next = firstWithWork(mc);
		if (next == -2) return;
		if (next < 0) {
			if (settings.arrange.on()) {
				phase = Phase.ARRANGE;
				arranged = 0;
				cursor = 0;
				msg("Сортировка: навожу порядок внутри сундуков…");
			} else finish();
			return;
		}
		// прогресс: сколько стаков уже на своих местах
		msg("Сортировка: раскладываю… " + progress() + "%");
		cursor = next;
	}

	private static int progress() {
		int ok = 0, all = 0;
		for (int i = 0; i < boxes.size(); i++) {
			Box b = boxes.get(i);
			if (b.items == null) continue;
			for (ItemStack s : b.items) {
				if (s.isEmpty()) continue;
				all++;
				if (belongs(s.getItem(), i)) ok++;
			}
		}
		return all == 0 ? 100 : ok * 100 / all;
	}

	/** Внутри сундука: объединить неполные стаки и расставить по порядку категорий. */
	private static void planArrange(Minecraft mc) {
		ChestMenu cm = (ChestMenu) ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu();
		Box b = boxes.get(cursor);
		ItemStack[] box = new ItemStack[b.size];
		for (int i = 0; i < b.size; i++) box[i] = b.items[i].copy();
		// объединение
		for (int i = 0; i < box.length; i++) {
			if (box[i].isEmpty() || box[i].getCount() >= box[i].getMaxStackSize()) continue;
			for (int j = i + 1; j < box.length; j++) {
				if (box[j].isEmpty() || !ItemStack.isSameItemSameComponents(box[i], box[j])) continue;
				int move = Math.min(box[j].getCount(), box[i].getMaxStackSize() - box[i].getCount());
				clicks.add(new int[]{j});
				clicks.add(new int[]{i});
				box[i].grow(move);
				box[j].shrink(move);
				if (!box[j].isEmpty()) clicks.add(new int[]{j});
				else box[j] = ItemStack.EMPTY;
				if (box[i].getCount() >= box[i].getMaxStackSize()) break;
			}
		}
		// порядок: категории → предмет → полнее раньше; пустые в конце
		List<ItemStack> want = new ArrayList<>();
		for (ItemStack s : box) if (!s.isEmpty()) want.add(s);
		want.sort(Comparator.<ItemStack>comparingInt(s -> key(s.getItem())).thenComparingInt(s -> -s.getCount()));
		for (int i = 0; i < want.size(); i++) {
			ItemStack target = want.get(i);
			if (box[i] == target) continue;
			int j = -1;
			for (int k = i; k < box.length; k++) if (box[k] == target) {
				j = k;
				break;
			}
			if (j < 0) continue;
			// обмен через курсор: взять j, положить в i (берём то, что было в i), положить в j
			clicks.add(new int[]{j});
			clicks.add(new int[]{i});
			if (!box[i].isEmpty()) clicks.add(new int[]{j});
			ItemStack t = box[i];
			box[i] = box[j];
			box[j] = t;
		}
		if (clicks.isEmpty()) {
			mc.player.closeContainer();
			opened = false;
			wait = 2;
			afterVisit(mc);
		}
	}

	private static void finish() {
		StorageData.save();
		phase = Phase.IDLE;
		msg("✔ Сортировка завершена: " + boxes.size() + " сундуков");
		chat(Component.literal("✔ Сортировка завершена").withStyle(ChatFormatting.GREEN));
	}
}
