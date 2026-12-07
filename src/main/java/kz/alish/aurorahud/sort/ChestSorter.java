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
import net.minecraft.world.inventory.ClickType;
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

	private enum Phase {IDLE, SCAN, WORK, ARRANGE}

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
	private static int arranged;

	private ChestSorter() {
	}

	public static boolean running() {
		return phase != Phase.IDLE;
	}

	private static void msg(String s) {
		Minecraft.getInstance().gui.setOverlayMessage(Component.literal(s), false);
	}

	private static void chat(Component c) {
		if (settings.chatReport.on()) Minecraft.getInstance().gui.getChat().addMessage(c);
	}

	public static void stop(String why) {
		if (phase != Phase.IDLE && why != null) msg("Сортировка: " + why);
		phase = Phase.IDLE;
		clicks.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
	}

	public static void toggle() {
		if (running()) {
			stop("остановлена");
			return;
		}
		start();
	}

	// ------------------------------------------------------------------ старт

	public static void start() {
		Minecraft mc = Minecraft.getInstance();
		if (settings == null || !settings.enabled.on() || !HudManager.get().masterOn() || mc.player == null || mc.level == null) return;
		if (mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
		boxes.clear();
		homes.clear();
		clicks.clear();
		// пустые ячейки инвентаря — наш «склад» на время сортировки
		Inventory inv = mc.player.getInventory();
		List<Integer> free = new ArrayList<>();
		for (int i = 9; i < 36; i++) if (inv.getItem(i).isEmpty()) free.add(i);
		for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) free.add(i);
		if (free.size() < 3) {
			msg("Сортировка: освободи хотя бы 3 ячейки в инвентаре");
			return;
		}
		freeSlots = free.stream().mapToInt(Integer::intValue).toArray();

		// сундуки и бочки в досягаемости, двойной сундук — один
		Vec3 eye = mc.player.getEyePosition();
		double reach = mc.player.blockInteractionRange() + 0.4;
		BlockPos c = BlockPos.containing(eye);
		int r = (int) Math.ceil(reach) + 1;
		java.util.Set<BlockPos> seen = new java.util.HashSet<>();
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			BlockPos pos = p.immutable();
			if (seen.contains(pos)) continue;
			BlockEntity be = mc.level.getBlockEntity(pos);
			boolean chest = be instanceof ChestBlockEntity, barrel = be instanceof BarrelBlockEntity && settings.includeBarrels.on();
			if (!chest && !barrel) continue;
			if (eye.distanceTo(Vec3.atCenterOf(pos)) > reach) continue;
			seen.add(pos);
			if (chest) {
				BlockState st = mc.level.getBlockState(pos);
				if (st.hasProperty(ChestBlock.TYPE) && st.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
					Direction d = ChestBlock.getConnectedDirection(st);
					seen.add(pos.relative(d));
				}
			}
			boxes.add(new Box(pos));
		}
		if (boxes.isEmpty()) {
			msg("Сортировка: рядом нет сундуков");
			return;
		}
		// порядок сундуков: сверху вниз, слева направо
		boxes.sort(Comparator.<Box>comparingInt(b -> -b.pos.getY()).thenComparingInt(b -> b.pos.getX()).thenComparingInt(b -> b.pos.getZ()));
		buildOrder(mc);
		phase = Phase.SCAN;
		cursor = 0;
		opens = 0;
		opened = false;
		wait = 0;
		msg("Сортировка: найдено сундуков — " + boxes.size() + ", читаю…");
	}

	/** Порядок предметов как во вкладках творческого режима (стройматериалы, природа, редстоун, инструменты, еда…). */
	private static void buildOrder(Minecraft mc) {
		order = new HashMap<>();
		try {
			CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(), false, mc.level.registryAccess());
			int i = 0;
			for (CreativeModeTab tab : CreativeModeTabs.allTabs()) {
				if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
				for (ItemStack s : tab.getDisplayItems()) order.putIfAbsent(s.getItem(), i++);
				i += 100_000; // граница категории
			}
		} catch (Throwable ignored) {
		}
	}

	private static int key(Item it) {
		Integer o = order.get(it);
		return o != null ? o : 50_000_000 + BuiltInRegistries.ITEM.getId(it);
	}

	private static int category(Item it) {
		return key(it) / 100_000;
	}

	// ------------------------------------------------------------------ тик

	public static void tick(Minecraft mc) {
		if (phase == Phase.IDLE) return;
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
			if (!(mc.screen instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof ChestMenu)) {
				clicks.clear();
				return;
			}
			int id = s.getMenu().containerId;
			for (int i = 0; i < settings.clicksPerTick.i() && !clicks.isEmpty(); i++) {
				int slot = clicks.poll()[0];
				mc.gameMode.handleInventoryMouseClick(id, slot, 0, ClickType.PICKUP, mc.player);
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
		if (!(mc.screen instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof ChestMenu)) {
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
			default -> {
			}
		}
	}

	private static void nextBox() {
		cursor = (cursor + 1) % boxes.size();
		wait = 2;
	}

	private static void readOpen(Minecraft mc) {
		if (!(mc.screen instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof ChestMenu cm)) return;
		Box b = boxes.get(cursor);
		b.size = cm.getRowCount() * 9;
		b.items = new ItemStack[b.size];
		for (int i = 0; i < b.size; i++) b.items[i] = cm.getSlot(i).getItem().copy();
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
		// всё, что лежит в сундуках: количество и «штучные» предметы (инструменты, зелья и т. п.)
		Map<Item, Integer> counts = new LinkedHashMap<>();
		Map<Item, Integer> singles = new HashMap<>();
		int capacity = 0;
		for (Box b : boxes) {
			if (b.items == null) continue;
			capacity += b.size;
			for (ItemStack s : b.items) {
				if (s.isEmpty()) continue;
				if (s.getMaxStackSize() == 1) singles.merge(s.getItem(), 1, Integer::sum);
				else counts.merge(s.getItem(), s.getCount(), Integer::sum);
			}
		}
		List<Item> types = new ArrayList<>(counts.keySet());
		for (Item it : singles.keySet()) if (!types.contains(it)) types.add(it);
		types.sort(Comparator.comparingInt(ChestSorter::key));
		Map<Item, Integer> need = new HashMap<>();
		int total = 0;
		for (Item it : types) {
			int n = (counts.containsKey(it) ? stacks(counts, it) : 0) + singles.getOrDefault(it, 0);
			// разные компоненты (зачарования, имена) не складываются — запас по 1 стаку на тип с разными данными
			need.put(it, n);
			total += n;
		}
		if (total > capacity) {
			stop("предметам не хватает места (" + total + " стаков на " + capacity + " ячеек)");
			return;
		}
		// раскладка по сундукам; новая категория — с нового сундука, если влезает
		homes.clear();
		int box = 0, used = 0;
		int prevCat = Integer.MIN_VALUE;
		Map<Integer, Integer> catStacks = new HashMap<>();
		for (Item it : types) catStacks.merge(category(it), need.get(it), Integer::sum);
		int slack = capacity - total;
		for (Item it : types) {
			int cat = category(it);
			if (cat != prevCat && settings.newChestPerCategory.on() && used > 0 && box < boxes.size() - 1) {
				int free = boxes.get(box).size - used;
				int catSize = catStacks.get(cat);
				// переходим на новый сундук, если категория не влезает в остаток, но влезает целиком в следующий, и запас мест позволяет
				if (catSize > free && catSize <= boxes.get(box + 1).size && free <= slack) {
					slack -= free;
					box++;
					used = 0;
				}
			}
			prevCat = cat;
			int left = need.get(it);
			while (left > 0) {
				while (box < boxes.size() && (boxes.get(box).items == null || used >= boxes.get(box).size)) {
					box++;
					used = 0;
				}
				if (box >= boxes.size()) {
					stop("не удалось составить план");
					return;
				}
				int take = Math.min(left, boxes.get(box).size - used);
				homes.computeIfAbsent(it, k -> new ArrayList<>()).add(new int[]{box, take});
				used += take;
				left -= take;
			}
		}
		// сводка
		Map<Integer, Integer> perBox = new HashMap<>();
		for (List<int[]> l : homes.values()) for (int[] h : l) perBox.merge(h[0], h[1], Integer::sum);
		chat(Component.literal("✦ Сортировка: ").withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal(boxes.size() + " сундуков, " + total + " стаков, " + types.size() + " видов предметов. Раскладываю…")
						.withStyle(ChatFormatting.GRAY)));
		for (int i = 0; i < boxes.size(); i++) {
			List<String> names = new ArrayList<>();
			for (Item it : types) {
				for (int[] h : homes.get(it)) if (h[0] == i) {
					names.add(new ItemStack(it).getHoverName().getString());
					break;
				}
			}
			if (names.isEmpty()) continue;
			String list = String.join(", ", names.subList(0, Math.min(5, names.size()))) + (names.size() > 5 ? " и ещё " + (names.size() - 5) : "");
			BlockPos p = boxes.get(i).pos;
			chat(Component.literal("  " + (i + 1) + ". [" + p.getX() + " " + p.getY() + " " + p.getZ() + "] ").withStyle(ChatFormatting.DARK_GRAY)
					.append(Component.literal(list).withStyle(ChatFormatting.WHITE)));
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
		ChestMenu cm = (ChestMenu) ((AbstractContainerScreen<?>) mc.screen).getMenu();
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

	private static void afterVisit(Minecraft mc) {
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
		ChestMenu cm = (ChestMenu) ((AbstractContainerScreen<?>) mc.screen).getMenu();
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
		phase = Phase.IDLE;
		msg("✔ Сортировка завершена: " + boxes.size() + " сундуков");
		chat(Component.literal("✔ Сортировка завершена").withStyle(ChatFormatting.GREEN));
	}
}
