package kz.alish.aurorahud.ui;

import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.mixin.ContainerScreenAccessor;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.Slot;

/** Отрисовка интерфейса в стиле худа. Вызывается из mixin'ов; всё безопасно выключается настройками. */
public final class UiStyle {
	public static UiStyleSettings settings;

	private UiStyle() {
	}

	public static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	public static boolean containers() {
		return on() && settings.containers.on();
	}

	public static boolean buttons() {
		return on() && settings.buttons.on();
	}

	public static boolean tooltips() {
		return on() && settings.tooltips.on();
	}

	public static boolean backgrounds() {
		return on() && settings.backgrounds.on();
	}

	private static int r() {
		return settings.radius.i();
	}

	private static int panelBg() {
		int p = Theme.get(Theme.Slot.PANEL);
		return Colors.withAlpha(p, Math.round(255 * settings.opacity.f()));
	}

	private static int accent() {
		return Colors.withAlpha(Theme.get(Theme.Slot.ACCENT), 255);
	}

	// ------------------------------------------------------------------ кнопки

	public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean hover) {
		Draw.alpha = 1f;
		int acc = accent();
		int base = Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.1f), 0xE6);
		int rad = Math.min(r(), h / 2);
		if (!active) {
			Draw.round(g, x, y, x + w, y + h, rad, Colors.withAlpha(0x000000, 0x90));
			Draw.outline(g, x, y, x + w, y + h, rad, 0x30FFFFFF);
			return;
		}
		Draw.round(g, x, y + 1, x + w, y + h + 1, rad, 0x40000000);
		Draw.round(g, x, y, x + w, y + h, rad, base);
		if (hover) {
			Draw.gradientV(g, x + 1, y + 1, x + w - 1, y + h - 1, Colors.withAlpha(acc, 70), Colors.withAlpha(acc, 25));
			Draw.outline(g, x, y, x + w, y + h, rad, acc);
			Draw.rect(g, x + rad + 2, y + h - 2, x + w - rad - 2, y + h - 1, acc);
		} else {
			Draw.rect(g, x + rad, y + 1, x + w - rad, y + 2, 0x16FFFFFF);
			Draw.outline(g, x, y, x + w, y + h, rad, Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 150));
		}
	}

	public static void slider(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, boolean active, boolean hover, net.minecraft.network.chat.Component msg) {
		Draw.alpha = 1f;
		int acc = accent();
		int rad = Math.min(r(), h / 2);
		Draw.round(g, x, y, x + w, y + h, rad, Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.25f), 0xE6));
		int fill = x + 2 + (int) Math.round((w - 4) * Math.max(0, Math.min(1, value)));
		if (active) Draw.gradientH(g, x + 2, y + 2, fill, y + h - 2, Colors.withAlpha(acc, 50), Colors.withAlpha(acc, hover ? 150 : 110));
		Draw.outline(g, x, y, x + w, y + h, rad, hover ? acc : Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 150));
		int hx = Math.max(x + 3, Math.min(x + w - 5, fill - 1));
		Draw.round(g, hx - 2, y + 2, hx + 3, y + h - 2, 2, active ? 0xFFFFFFFF : 0xFF808080);
		var font = Minecraft.getInstance().font;
		int color = active ? 0xFFFFFFFF : 0xFFA0A0A0;
		g.centeredText(font, msg, x + w / 2, y + (h - 8) / 2, color);
	}

	// ------------------------------------------------------------------ спрайты

	private enum Kind {FIELD, FIELD_HL, TAB, TAB_SEL, RECIPE_OK, RECIPE_OK_MANY, RECIPE_NO, RECIPE_NO_MANY, SCROLLER, SCROLLER_BG, MENU_TAB, MENU_TAB_SEL, MENU_TAB_HL,
		NONE, CELL, CELL_SEL, CELL_HL, CELL_OFF, BUTTON, BUTTON_HL, BUTTON_OFF, SKIP, CTAB_TOP, CTAB_TOP_SEL, CTAB_BOTTOM, CTAB_BOTTOM_SEL,
		PANEL, CHECK, CHECK_HL, CHECK_ON, CHECK_ON_HL, XP_BG, XP_CUR, XP_RES, FIELD_OFF}

	private static final java.util.Map<net.minecraft.resources.Identifier, Kind> SPRITES = new java.util.HashMap<>();

	static {
		sp("widget/text_field", Kind.FIELD);
		sp("widget/text_field_highlighted", Kind.FIELD_HL);
		sp("recipe_book/tab", Kind.TAB);
		sp("recipe_book/tab_selected", Kind.TAB_SEL);
		sp("recipe_book/slot_craftable", Kind.RECIPE_OK);
		sp("recipe_book/slot_many_craftable", Kind.RECIPE_OK_MANY);
		sp("recipe_book/slot_uncraftable", Kind.RECIPE_NO);
		sp("recipe_book/slot_many_uncraftable", Kind.RECIPE_NO_MANY);
		sp("widget/scroller", Kind.SCROLLER);
		sp("widget/scroller_background", Kind.SCROLLER_BG);
		sp("widget/tab", Kind.MENU_TAB);
		sp("widget/tab_selected", Kind.MENU_TAB_SEL);
		sp("widget/tab_highlighted", Kind.MENU_TAB_HL);
		sp("widget/tab_selected_highlighted", Kind.MENU_TAB_SEL);
	}

	private static void sp(String path, Kind k) {
		SPRITES.put(net.minecraft.resources.Identifier.withDefaultNamespace(path), k);
	}

	/** Правила по пути спрайта для экранов контейнеров, уведомлений и т. п. Кешируется. */
	private static Kind classify(net.minecraft.resources.Identifier id) {
		if (!"minecraft".equals(id.getNamespace())) return Kind.NONE;
		String p = id.getPath();
		switch (p) {
			case "widget/button" -> {
				return Kind.BUTTON;
			}
			case "widget/button_highlighted" -> {
				return Kind.BUTTON_HL;
			}
			case "widget/button_disabled" -> {
				return Kind.BUTTON_OFF;
			}
			case "widget/checkbox" -> {
				return Kind.CHECK;
			}
			case "widget/checkbox_highlighted" -> {
				return Kind.CHECK_HL;
			}
			case "widget/checkbox_selected" -> {
				return Kind.CHECK_ON;
			}
			case "widget/checkbox_selected_highlighted" -> {
				return Kind.CHECK_ON_HL;
			}
			case "popup/background", "toast/advancement", "toast/recipe", "toast/system", "toast/tutorial", "toast/now_playing" -> {
				return Kind.PANEL;
			}
			case "container/slot" -> {
				return Kind.CELL;
			}
			case "container/anvil/text_field" -> {
				return Kind.FIELD;
			}
			case "container/anvil/text_field_disabled" -> {
				return Kind.FIELD_OFF;
			}
			case "container/villager/experience_bar_background" -> {
				return Kind.XP_BG;
			}
			case "container/villager/experience_bar_current" -> {
				return Kind.XP_CUR;
			}
			case "container/villager/experience_bar_result" -> {
				return Kind.XP_RES;
			}
			default -> {
			}
		}
		if (p.startsWith("container/horse/") && p.contains("slot")) return Kind.SKIP;
		if (p.startsWith("container/creative_inventory/tab_")) {
			boolean sel = p.contains("_selected_");
			return p.contains("tab_top") ? (sel ? Kind.CTAB_TOP_SEL : Kind.CTAB_TOP) : (sel ? Kind.CTAB_BOTTOM_SEL : Kind.CTAB_BOTTOM);
		}
		if (p.startsWith("container/") && p.endsWith("/scroller")) return Kind.SCROLLER;
		if (p.startsWith("container/") && p.endsWith("/scroller_disabled")) return Kind.SCROLLER_BG;
		// кнопки-ячейки: зачарование, камнерез, ткацкий станок, маяк
		if (p.startsWith("container/enchanting_table/enchantment_slot") || p.startsWith("container/stonecutter/recipe")
				|| p.startsWith("container/loom/pattern") || p.startsWith("container/beacon/button")) {
			if (p.endsWith("_disabled")) return Kind.CELL_OFF;
			if (p.endsWith("_selected")) return Kind.CELL_SEL;
			if (p.endsWith("_highlighted")) return Kind.CELL_HL;
			return Kind.CELL;
		}
		return Kind.NONE;
	}

	private static final java.util.Map<net.minecraft.resources.Identifier, Kind> CLASSIFIED = new java.util.HashMap<>();

	/** true — спрайт нарисован в стиле темы, ванильный пропускаем. */
	public static boolean sprite(GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, int x, int y, int w, int h) {
		boolean done = sprite0(g, id, x, y, w, h);
		if (done && id.getPath().startsWith("toast/")) toastText = id.getPath().equals("toast/recipe") || id.getPath().equals("toast/tutorial") ? 2 : 0;
		return done;
	}

	private static boolean sprite0(GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, int x, int y, int w, int h) {
		if (!on()) return false;
		Kind k = SPRITES.get(id);
		if (k == null) {
			k = CLASSIFIED.computeIfAbsent(id, UiStyle::classify);
			if (k == Kind.NONE) return false;
		}
		boolean menus = settings.buttons.on(), cont = settings.containers.on();
		int acc = accent();
		float old = Draw.alpha;
		Draw.alpha = 1f;
		int rad = Math.min(r(), 3);
		int dark = Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.55f), 0xF0);
		switch (k) {
			case FIELD, FIELD_HL -> {
				if (!menus) return restore(old);
				Draw.round(g, x, y, x + w, y + h, rad, dark);
				Draw.outline(g, x, y, x + w, y + h, rad, k == Kind.FIELD_HL ? acc : Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 150));
				if (k == Kind.FIELD_HL) Draw.rect(g, x + rad, y + h - 1, x + w - rad, y + h, acc);
			}
			case TAB, TAB_SEL -> {
				if (!cont) return restore(old);
				boolean sel = k == Kind.TAB_SEL;
				Draw.round(g, x, y, x + w, y + h, rad, sel ? panelBg() : Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.3f), 0xE0));
				Draw.outline(g, x, y, x + w, y + h, rad, sel ? acc : Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 140));
				if (sel) Draw.rect(g, x + 1, y + 2, x + 3, y + h - 2, acc);
			}
			case RECIPE_OK, RECIPE_OK_MANY, RECIPE_NO, RECIPE_NO_MANY -> {
				if (!cont) return restore(old);
				boolean ok = k == Kind.RECIPE_OK || k == Kind.RECIPE_OK_MANY;
				int c = ok ? Theme.get(Theme.Slot.GOOD) : 0xFFE0457B;
				Draw.round(g, x, y, x + w, y + h, rad, dark);
				Draw.gradientV(g, x + 1, y + h / 2, x + w - 1, y + h - 1, Colors.withAlpha(c, 0), Colors.withAlpha(c, ok ? 50 : 35));
				Draw.outline(g, x, y, x + w, y + h, rad, Colors.withAlpha(c, ok ? 200 : 120));
				if (k == Kind.RECIPE_OK_MANY || k == Kind.RECIPE_NO_MANY) {
					Draw.rect(g, x + w - 6, y + 2, x + w - 2, y + 3, Colors.withAlpha(c, 200));
					Draw.rect(g, x + w - 6, y + 4, x + w - 2, y + 5, Colors.withAlpha(c, 200));
				}
			}
			case SCROLLER_BG -> {
				if (!menus) return restore(old);
				Draw.round(g, x, y, x + w, y + h, Math.min(rad, w / 2), 0x50000000);
			}
			case SCROLLER -> {
				if (!menus) return restore(old);
				Draw.round(g, x + 1, y, x + w - 1, y + h, Math.min(3, (w - 2) / 2), Colors.withAlpha(acc, 200));
			}
			case FIELD_OFF -> {
				if (!cont) return restore(old);
				Draw.round(g, x, y, x + w, y + h, rad, Colors.withAlpha(0x000000, 0x80));
				Draw.outline(g, x, y, x + w, y + h, rad, 0x30FFFFFF);
			}
			case SKIP -> {
				if (!cont) return restore(old);
			}
			case CELL, CELL_SEL, CELL_HL, CELL_OFF -> {
				if (!cont) return restore(old);
				int bg = k == Kind.CELL_OFF ? Colors.withAlpha(0x000000, 0x90) : dark;
				Draw.round(g, x, y, x + w, y + h, rad, bg);
				if (k == Kind.CELL_SEL) Draw.gradientV(g, x + 1, y + 1, x + w - 1, y + h - 1, Colors.withAlpha(acc, 90), Colors.withAlpha(acc, 40));
				if (k == Kind.CELL_HL) Draw.gradientV(g, x + 1, y + 1, x + w - 1, y + h - 1, Colors.withAlpha(acc, 50), Colors.withAlpha(acc, 15));
				int border = switch (k) {
					case CELL_SEL, CELL_HL -> acc;
					case CELL_OFF -> 0x20FFFFFF;
					default -> Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 130);
				};
				Draw.outline(g, x, y, x + w, y + h, rad, border);
			}
			case BUTTON, BUTTON_HL, BUTTON_OFF -> {
				if (!menus) return restore(old);
				button(g, x, y, w, h, k != Kind.BUTTON_OFF, k == Kind.BUTTON_HL);
			}
			case PANEL -> {
				if (!menus) return restore(old);
				Draw.round(g, x, y, x + w, y + h, rad, Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.2f), 0xF0));
				Draw.outline(g, x, y, x + w, y + h, rad, Colors.withAlpha(acc, 170));
				Draw.rect(g, x + 1, y + 2, x + 3, y + h - 2, acc);
			}
			case CHECK, CHECK_HL, CHECK_ON, CHECK_ON_HL -> {
				if (!menus) return restore(old);
				boolean onk = k == Kind.CHECK_ON || k == Kind.CHECK_ON_HL, hl = k == Kind.CHECK_HL || k == Kind.CHECK_ON_HL;
				Draw.round(g, x, y, x + w, y + h, rad, onk ? Colors.withAlpha(acc, 200) : dark);
				Draw.outline(g, x, y, x + w, y + h, rad, hl || onk ? acc : Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 150));
				if (onk) Draw.textScaled(g, "✔", x + w / 2f, y + h / 2f - 4, 1f, 0xFFFFFFFF, true);
			}
			case XP_BG -> {
				if (!cont) return restore(old);
				Draw.round(g, x, y, x + w, y + h, 2, 0x70000000);
			}
			case XP_CUR -> {
				if (!cont) return restore(old);
				Draw.round(g, x, y, x + w, y + h, 2, Colors.withAlpha(Theme.get(Theme.Slot.XP), 230));
			}
			case XP_RES -> {
				if (!cont) return restore(old);
				Draw.round(g, x, y, x + w, y + h, 2, Colors.withAlpha(Theme.get(Theme.Slot.GOOD), 200));
			}
			case CTAB_TOP, CTAB_TOP_SEL, CTAB_BOTTOM, CTAB_BOTTOM_SEL -> {
				if (!cont) return restore(old);
				boolean sel = k == Kind.CTAB_TOP_SEL || k == Kind.CTAB_BOTTOM_SEL;
				boolean topTab = k == Kind.CTAB_TOP || k == Kind.CTAB_TOP_SEL;
				int y1 = topTab ? y + 2 : y, y2 = topTab ? y + h : y + h - 2;
				Draw.round(g, x + 1, y1, x + w - 1, y2, rad, sel ? panelBg() : Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.35f), 0xE0));
				Draw.outline(g, x + 1, y1, x + w - 1, y2, rad, sel ? Colors.withAlpha(acc, 200) : Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 110));
				if (sel) {
					if (topTab) Draw.rect(g, x + 3, y1, x + w - 3, y1 + 2, acc);
					else Draw.rect(g, x + 3, y2 - 2, x + w - 3, y2, acc);
				}
			}
			case NONE -> {
				return restore(old);
			}
			case MENU_TAB, MENU_TAB_SEL, MENU_TAB_HL -> {
				if (!menus) return restore(old);
				boolean sel = k == Kind.MENU_TAB_SEL;
				Draw.rect(g, x, y, x + w, y + h, sel ? Colors.withAlpha(acc, 40) : k == Kind.MENU_TAB_HL ? 0x30FFFFFF : 0x50000000);
				Draw.rect(g, x, y + h - (sel ? 2 : 1), x + w, y + h, sel ? acc : 0x40FFFFFF);
			}
		}
		Draw.alpha = old;
		return true;
	}

	/** Большие текстуры: фон контейнеров, разделители и фоны списков в меню. */
	public static boolean texture(GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, int x, int y, int w, int h) {
		if (!on() || !"minecraft".equals(id.getNamespace())) return false;
		String p = id.getPath();
		if (!p.startsWith("textures/gui/")) return false;
		if (settings.buttons.on()) {
			switch (p) {
				case "textures/gui/header_separator.png", "textures/gui/inworld_header_separator.png",
					 "textures/gui/footer_separator.png", "textures/gui/inworld_footer_separator.png" -> {
					int acc = accent();
					Draw.gradientH(g, x, y, x + w / 2, y + 1, Colors.withAlpha(acc, 0), Colors.withAlpha(acc, 180));
					Draw.gradientH(g, x + w / 2, y, x + w, y + 1, Colors.withAlpha(acc, 180), Colors.withAlpha(acc, 0));
					return true;
				}
				case "textures/gui/menu_list_background.png", "textures/gui/inworld_menu_list_background.png" -> {
					Draw.rect(g, x, y, x + w, y + h, Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.4f), 0x90));
					return true;
				}
				case "textures/gui/menu_background.png", "textures/gui/inworld_menu_background.png" -> {
					Draw.rect(g, x, y, x + w, y + h, Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.5f), 0x70));
					return true;
				}
				default -> {
				}
			}
		}
		if (!p.startsWith("textures/gui/container/") || !containers()) return false;
		var mc = Minecraft.getInstance();
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) return false;
		ContainerScreenAccessor a = (ContainerScreenAccessor) s;
		int lx = a.aurora$getLeftPos(), ty = a.aurora$getTopPos(), iw = a.aurora$getImageWidth(), ih = a.aurora$getImageHeight();
		if (Math.abs(x - lx) > 2 || Math.abs(y - ty) > 2 || w < iw - 10 || h < ih / 2) return false;
		genericContainer(s, g, lx, ty, iw, ih);
		return true;
	}

	/** Любой контейнер без отдельной поддержки: панель + ячейки; остальное (кнопки, книга, иконки) ванила рисует сверху. */
	private static void genericContainer(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int x, int y, int w, int h) {
		panel(g, x, y, w, h);
		for (Slot sl : s.getMenu().slots) {
			if (!sl.isActive()) continue;
			slot(g, x + sl.x - 1, y + sl.y - 1, sl);
		}
	}

	/** Перекраска тёмных ванильных подписей, пока открыт контейнер в стиле Aurora. */
	/** Сколько строк уведомления ещё не нарисовано: у игры они тёмные, для светлого фона. */
	private static int toastText;

	public static int textColor(int c) {
		int rgb = c & 0xFFFFFF;
		if (toastText > 0 && (rgb == 0 || rgb == 0x500050)) {
			toastText--;
			return Colors.withAlpha(Theme.get(rgb == 0 ? Theme.Slot.TEXT : Theme.Slot.ACCENT), 255);
		}
		if (!containers()) return c;
		if (rgb != 0x404040 && rgb != 0x685E4A && rgb != 0x342F25 && rgb != 0x3F3F3F) return c;
		if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?>)) return c;
		int a = (c >>> 24) == 0 ? 0xFF : c >>> 24;
		int to = rgb == 0x342F25 ? Colors.shade(Theme.get(Theme.Slot.TEXT_DIM), -0.35f) : Theme.get(Theme.Slot.TEXT_DIM);
		return Colors.withAlpha(to, a);
	}

	private static boolean restore(float old) {
		Draw.alpha = old;
		return false;
	}

	// ------------------------------------------------------------------ подсказки

	public static void tooltip(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Draw.alpha = 1f;
		int acc = accent();
		int x1 = x - 4, y1 = y - 4, x2 = x + w + 4, y2 = y + h + 4;
		int rad = Math.min(r(), 4);
		Draw.round(g, x1 + 1, y1 + 2, x2 + 1, y2 + 2, rad, 0x50000000);
		Draw.round(g, x1, y1, x2, y2, rad, Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.2f), 0xF2));
		Draw.gradientV(g, x1 + 1, y1 + 1, x2 - 1, y1 + Math.min(14, h / 2 + 4), Colors.withAlpha(acc, 40), Colors.withAlpha(acc, 0));
		Draw.outline(g, x1, y1, x2, y2, rad, Colors.withAlpha(acc, 170));
		Draw.rect(g, x1 + rad + 1, y1, x2 - rad - 1, y1 + 1, acc);
	}

	// ------------------------------------------------------------------ контейнеры

	public static boolean styledContainer(Object screen) {
		return screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen
				|| screen instanceof net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen
				|| screen instanceof net.minecraft.client.gui.screens.inventory.HopperScreen
				|| screen instanceof net.minecraft.client.gui.screens.inventory.DispenserScreen
				|| screen instanceof net.minecraft.client.gui.screens.inventory.CraftingScreen
				|| screen instanceof net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen<?>
				|| screen instanceof net.minecraft.client.gui.screens.inventory.BrewingStandScreen
				|| screen instanceof InventoryScreen;
	}

	/** Фон контейнера вместо ванильной текстуры. true — отрисовали, ванилу пропускаем. */
	public static boolean containerBg(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
		if (!containers() || !styledContainer(s)) return false;
		ContainerScreenAccessor a = (ContainerScreenAccessor) s;
		int x = a.aurora$getLeftPos(), y = a.aurora$getTopPos(), w = a.aurora$getImageWidth(), h = a.aurora$getImageHeight();
		int acc = accent();
		panel(g, x, y, w, h);

		var menu = s.getMenu();
		// разделитель над инвентарём игрока
		int invTop = Integer.MAX_VALUE;
		for (Slot sl : menu.slots) if (sl.container instanceof Inventory && sl.isActive() && sl.getContainerSlot() >= 9 && sl.getContainerSlot() < 36) invTop = Math.min(invTop, sl.y);
		if (invTop != Integer.MAX_VALUE && !(s instanceof InventoryScreen)) {
			int ly = y + invTop - 13;
			Draw.gradientH(g, x + 6, ly, x + w / 2, ly + 1, Colors.withAlpha(acc, 0), Colors.withAlpha(acc, 120));
			Draw.gradientH(g, x + w / 2, ly, x + w - 6, ly + 1, Colors.withAlpha(acc, 120), Colors.withAlpha(acc, 0));
		}

		if (s instanceof InventoryScreen) inventoryExtras(s, g, x, y, mx, my);
		for (Slot sl : menu.slots) {
			if (!sl.isActive()) continue;
			slot(g, x + sl.x - 1, y + sl.y - 1, sl);
		}
		if (menu instanceof AbstractFurnaceMenu fm) furnace(g, x, y, fm);
		else if (menu instanceof BrewingStandMenu bm) brewing(g, x, y, bm);
		else if (menu instanceof CraftingMenu) arrow(g, x + 90, y + 35, 22, 1f);
		return true;
	}

	/** Панель окна: тень, фон темы, свечение сверху, рамка и акцентная полоса. */
	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Draw.alpha = 1f;
		int acc = accent();
		int rad = r();
		Draw.round(g, x - 2, y + 1, x + w + 2, y + h + 4, rad + 2, 0x45000000);
		Draw.round(g, x, y, x + w, y + h, rad, panelBg());
		Draw.gradientV(g, x + 1, y + 1, x + w - 1, y + 16, Colors.withAlpha(acc, 55), Colors.withAlpha(acc, 0));
		Draw.outline(g, x, y, x + w, y + h, rad, Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 200));
		Draw.rect(g, x + rad + 2, y, x + w - rad - 2, y + 1, acc);
	}

	private static void slot(GuiGraphicsExtractor g, int x, int y, Slot sl) {
		int acc = accent();
		boolean player = sl.container instanceof Inventory;
		boolean hotbar = player && sl.getContainerSlot() < 9 && settings.hotbarMark.on();
		boolean special = player && sl.getContainerSlot() >= 36; // броня и вторая рука
		int bg = Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.55f), 0xD8);
		Draw.round(g, x, y, x + 18, y + 18, Math.min(3, r()), bg);
		Draw.rect(g, x + 1, y + 1, x + 17, y + 2, 0x40000000);
		Draw.rect(g, x + 1, y + 16, x + 17, y + 17, 0x14FFFFFF);
		int border = hotbar ? Colors.withAlpha(acc, 120) : special ? Colors.withAlpha(acc, 80) : 0x28FFFFFF;
		Draw.outline(g, x, y, x + 18, y + 18, Math.min(3, r()), border);
		if (!player && !sl.hasItem()) return;
		if (sl.hasItem() && sl.getItem().getCount() >= sl.getItem().getMaxStackSize() && sl.getItem().getMaxStackSize() > 1) {
			Draw.rect(g, x + 2, y + 16, x + 16, y + 17, Colors.withAlpha(Theme.get(Theme.Slot.GOOD), 160));
		}
	}

	private static void inventoryExtras(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int x, int y, int mx, int my) {
		int acc = accent();
		int x1 = x + 26, y1 = y + 8, x2 = x + 75, y2 = y + 78;
		Draw.round(g, x1, y1, x2, y2, Math.min(3, r()), Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), -0.6f), 0xE0));
		Draw.gradientV(g, x1 + 1, y1 + (y2 - y1) / 2, x2 - 1, y2 - 1, Colors.withAlpha(acc, 0), Colors.withAlpha(acc, 60));
		Draw.outline(g, x1, y1, x2, y2, Math.min(3, r()), Colors.withAlpha(acc, 110));
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			InventoryScreen.extractEntityInInventoryFollowsMouse(g, x1, y1, x2, y2, 30, 0.0625f, mx, my, mc.player);
		}
		arrow(g, x + 135, y + 28, 16, 0.9f);
	}

	/** Стрелка «→» с подложкой: крафт, печь. */
	private static void arrow(GuiGraphicsExtractor g, int x, int y, int len, float progress) {
		int acc = accent();
		int cy = y + 8;
		Draw.round(g, x, cy - 2, x + len, cy + 2, 2, 0x50000000);
		if (progress > 0) Draw.gradientH(g, x, cy - 2, x + Math.round(len * progress), cy + 2, Colors.withAlpha(acc, 120), acc);
		Draw.textScaled(g, "▶", x + len + 3, cy - 4, 1f, progress >= 1 ? acc : Colors.withAlpha(acc, 140), true);
	}

	private static void furnace(GuiGraphicsExtractor g, int x, int y, AbstractFurnaceMenu m) {
		float cook = m.getBurnProgress();
		arrow(g, x + 79, y + 34, 18, cook);
		// огонь: вертикальная капсула, заполнение снизу
		int fx = x + 59, fy = y + 36, fw = 8, fh = 14;
		Draw.round(g, fx, fy, fx + fw, fy + fh, 3, 0x60000000);
		if (m.isLit()) {
			float lit = m.getLitProgress();
			int top = fy + fh - Math.round(fh * lit);
			Draw.gradientV(g, fx + 1, top, fx + fw - 1, fy + fh - 1, 0xFFFFE066, 0xFFFF6A1F);
		}
		Draw.outline(g, fx, fy, fx + fw, fy + fh, 3, m.isLit() ? 0xC0FFA040 : 0x40FFFFFF);
		if (cook > 0) Draw.textScaled(g, Math.round(cook * 100) + "%", x + 88, y + 52, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), true);
	}

	private static void brewing(GuiGraphicsExtractor g, int x, int y, BrewingStandMenu m) {
		int fuel = m.getFuel();
		int fx = x + 60, fy = y + 44;
		Draw.round(g, fx, fy, fx + 18, fy + 4, 2, 0x60000000);
		if (fuel > 0) Draw.gradientH(g, fx, fy, fx + Math.round(18 * Math.min(1f, fuel / 20f)), fy + 4, 0xFFFF8A3D, 0xFFFFD166);
		int ticks = m.getBrewingTicks();
		int bx = x + 98, by = y + 16, bh = 28;
		Draw.round(g, bx, by, bx + 6, by + bh, 3, 0x60000000);
		if (ticks > 0) {
			float p = 1f - ticks / 400f;
			Draw.gradientV(g, bx + 1, by + 1, bx + 5, by + 1 + Math.round((bh - 2) * p), accent(), Colors.withAlpha(Theme.get(Theme.Slot.GOOD), 255));
		}
	}

	/** Подписи контейнера (заголовок и «Инвентарь») светлым текстом темы. Координаты — относительные. */
	public static boolean labels(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
		if (!containers() || !styledContainer(s)) return false;
		ContainerScreenAccessor a = (ContainerScreenAccessor) s;
		var font = Minecraft.getInstance().font;
		int acc = accent();
		int w = a.aurora$getImageWidth();
		if (s instanceof InventoryScreen) {
			g.text(font, s.getTitle(), a.aurora$getTitleLabelX(), a.aurora$getTitleLabelY(), Theme.get(Theme.Slot.TEXT_DIM), false);
			return true;
		}
		g.text(font, s.getTitle(), a.aurora$getTitleLabelX(), a.aurora$getTitleLabelY(), acc, false);
		if (settings.fillInfo.on()) {
			int used = 0, total = 0;
			for (Slot sl : s.getMenu().slots) {
				if (sl.container instanceof Inventory) continue;
				total++;
				if (sl.hasItem()) used++;
			}
			if (total > 0) {
				String t = used + "/" + total;
				int tx = a.aurora$getTitleLabelX() + font.width(s.getTitle()) + 6;
				Draw.textScaled(g, t, tx, a.aurora$getTitleLabelY() + 1, 0.75f,
						used == total ? Theme.get(Theme.Slot.WARN) : Theme.get(Theme.Slot.TEXT_DIM), false);
			}
		}
		g.text(font, a.aurora$getPlayerInventoryTitle(), a.aurora$getInventoryLabelX(), a.aurora$getInventoryLabelY(), Theme.get(Theme.Slot.TEXT_DIM), false);
		return true;
	}
}
