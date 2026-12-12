package kz.alish.aurorahud.gui;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Setting;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Меню Aurora: окно в центре, слева категории, справа карточки разделов; внутри раздела — настройки.
 * Поиск по всем настройкам сверху. HUD за окном виден вживую.
 */
public class ConfigScreen extends UiScreen {
	private record Category(String id, String icon, String title, String subtitle) {
	}

	private static final List<Category> CATEGORIES = List.of(
			new Category("home", "★", "Главное", "Общие настройки и тема"),
			new Category("hud", "▦", "HUD", "Модули на экране"),
			new Category("combat", "⚔", "Комбат", "Хитбоксы, удары, тотемы, урон"),
			new Category("voice", "♫", "Голос", "Изменение голоса, саундборд"),
			new Category("extras", "✦", "Плюшки", "Время суток, погода"),
			new Category("world", "◈", "Мир и бой", "Мир, зум, фрилук, звуки, FPS"),
			new Category("ui", "▤", "Интерфейс", "Инвентарь, меню, стиль"),
			new Category("map", "⌖", "Карта", "Карта, метки, радар"),
			new Category("cosmetics", "❀", "Косметика", "Плащи, крылья, питомцы"),
			new Category("build", "⌂", "Стройка", "Схемы, голограмма, материалы"),
			new Category("stream", "●", "Стрим", "Чат Twitch в мире, озвучка"),
			new Category("profiles", "☰", "Профили", "Сохранение и обмен"));

	private static final Map<String, String> GROUP_CAT = new LinkedHashMap<>();
	private static final Map<String, String> ICONS = new LinkedHashMap<>();

	static {
		for (String id : new String[]{"general", "theme"}) GROUP_CAT.put(id, "home");
		for (String id : new String[]{"extras"}) GROUP_CAT.put(id, "extras");
		for (String id : new String[]{"world", "screen_fx", "zoom", "freelook", "alerts", "perf", "performance"}) GROUP_CAT.put(id, "world");
		for (String id : new String[]{"combat", "combat_hud", "combo", "damage_dir", "crosshair", "target"}) GROUP_CAT.put(id, "combat");
		for (String id : new String[]{"voice", "voice_hud"}) GROUP_CAT.put(id, "voice");
		for (String id : new String[]{"ui_style", "inventory", "chest_sort", "autotrade", "menu", "vanilla_ui"}) GROUP_CAT.put(id, "ui");
		for (String id : new String[]{"map", "markers", "minimap", "nearby", "compass"}) GROUP_CAT.put(id, "map");
		GROUP_CAT.put("cosmetics", "cosmetics");
		GROUP_CAT.put("build", "build");
		GROUP_CAT.put("stream", "stream");
		GROUP_CAT.put("build_hud", "build");
		GROUP_CAT.put("dig", "build");
		String[][] ic = {{"general", "⚙"}, {"theme", "◐"}, {"extras", "✦"}, {"world", "◈"}, {"screen_fx", "◎"}, {"zoom", "⌕"}, {"freelook", "◉"},
				{"alerts", "♪"}, {"perf", "⚡"}, {"performance", "▲"}, {"combo", "✚"}, {"damage_dir", "➹"}, {"crosshair", "✛"}, {"ui_style", "▤"},
				{"inventory", "▣"}, {"menu", "☰"}, {"vanilla_ui", "▭"}, {"map", "⌖"}, {"markers", "⚑"}, {"minimap", "◍"}, {"nearby", "☺"},
				{"compass", "➤"}, {"cosmetics", "❀"}, {"health", "♥"}, {"food", "☕"}, {"armor", "⛨"}, {"air", "○"}, {"xp", "✧"}, {"mount", "♞"},
				{"hotbar", "▬"}, {"effects", "☄"}, {"equipment", "⚒"}, {"target", "⌖"}, {"info", "ℹ"}, {"clock", "☀"}, {"session", "⌛"},
				{"keystrokes", "⌨"}, {"server", "☁"}, {"block_info", "■"}, {"flight", "✈"}, {"biome_title", "⛰"}, {"pickup_feed", "⇣"},
				{"consumables", "☕"}, {"combat", "⚔"}, {"combat_hud", "⚔"}, {"voice", "♫"}, {"voice_hud", "☊"}, {"autotrade", "⇄"}, {"chest_sort", "⇅"}, {"build", "⌂"}, {"build_hud", "⌂"}, {"dig", "⛏"}, {"stream", "●"}};
		for (String[] p : ic) ICONS.put(p[0], p[1]);
	}

	private static String category = "home";
	private static String openGroupId;
	private static float railY = -1;

	private final Screen parent;
	private EditBox search;
	private String query = "";
	private float scroll;
	private int contentH;
	private ColorSetting openColor;
	private float pickerHue = -1;
	private String toast;
	private long toastUntil;
	private long confirmResetUntil;

	// геометрия окна
	private int wx, wy, ww, wh, railW, cX, cW, top, bottom;

	public ConfigScreen(Screen parent) {
		this(parent, null);
	}

	public ConfigScreen(Screen parent, String focusId) {
		super(Component.literal("Aurora HUD"));
		this.parent = parent;
		if (focusId != null) {
			openGroupId = focusId;
			category = categoryOf(focusId);
		}
	}

	private HudManager hud() {
		return HudManager.get();
	}

	private static String categoryOf(String groupId) {
		String c = GROUP_CAT.get(groupId);
		if (c != null) return c;
		return "hud";
	}

	private static String icon(SettingsGroup g) {
		return ICONS.getOrDefault(g.id, "◆");
	}

	private List<SettingsGroup> groupsIn(String cat) {
		List<SettingsGroup> l = new ArrayList<>();
		for (SettingsGroup g : hud().groups()) {
			String c = GROUP_CAT.get(g.id);
			if (c == null) c = g instanceof HudModule ? "hud" : "world";
			if (c.equals(cat)) l.add(g);
			// миникарта и «рядом» — модули HUD, но удобно видеть их и в «Карте»
			else if (cat.equals("hud") && g instanceof HudModule && !c.equals("hud")) l.add(g);
		}
		return l;
	}

	private SettingsGroup group(String id) {
		if (id == null) return null;
		for (SettingsGroup g : hud().groups()) if (g.id.equals(id)) return g;
		return null;
	}

	private static BoolSetting enabledOf(SettingsGroup g) {
		if (g instanceof HudModule m) return m.enabled;
		for (Setting<?> s : g.settings) if (s.key.equals("enabled") && s instanceof BoolSetting b) return b;
		return null;
	}

	@Override
	protected void init() {
		super.init();
		layout();
		search = new EditBox(font, cX + cW - 150, wy + 12, 150, 16, Component.literal("Поиск"));
		search.setHint(Component.literal("⌕ Поиск настроек…"));
		search.setMaxLength(40);
		search.setValue(query);
		search.setResponder(v -> {
			query = v;
			scroll = 0;
		});
		addRenderableWidget(search);
	}

	private void layout() {
		ww = Math.min(width - 16, 680);
		wh = Math.min(height - 16, 420);
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
		railW = Math.min(140, Math.max(110, ww / 5));
		cX = wx + railW + 12;
		cW = wx + ww - 12 - cX;
		top = wy + 40;
		bottom = wy + wh - 8;
	}

	@Override
	public void resize(int w, int h) {
		query = search != null ? search.getValue() : query;
		super.resize(w, h);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		// мир и HUD видны: только лёгкое затемнение
		if (minecraft == null || minecraft.level == null) super.renderBackground(g, mx, my, partial);
		else Draw.gradientV(g, 0, 0, width, height, 0x50000000, 0x90000000);
	}

	@Override
	public void onClose() {
		hud().save();
		if (minecraft != null) minecraft.setScreen(parent);
	}

	private void pickCape() {
		new Thread(() -> {
			String f = kz.alish.aurorahud.cosmetics.CapeImage.pickFile();
			minecraft.execute(() -> {
				if (f == null) return;
				if (f.startsWith("\0")) {
					toast("Перетащи картинку прямо в это окно игры");
					return;
				}
				applyCape(java.nio.file.Path.of(f));
			});
		}, "Aurora cape picker").start();
	}

	private void applyCape(java.nio.file.Path p) {
		var cs = kz.alish.aurorahud.cosmetics.CosmeticsFx.settings;
		String err = kz.alish.aurorahud.cosmetics.CapeImage.importImage(p, cs.capeFit.e());
		if (err != null) {
			toast(err);
			return;
		}
		cs.cape.set(kz.alish.aurorahud.cosmetics.CosmeticsSettings.Cape.CUSTOM);
		HudManager.get().save();
		toast("Картинка на плаще! Смотри в F5");
	}

	@Override
	public void onFilesDrop(java.util.List<java.nio.file.Path> files) {
		for (java.nio.file.Path p : files) {
			if (kz.alish.aurorahud.cosmetics.CapeImage.isImage(p)) {
				applyCape(p);
				return;
			}
		}
		toast("Это не картинка (нужен PNG, JPG, BMP или GIF)");
	}

	private void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 2500;
	}

	@Override
	protected void draw(GuiGraphics g) {
		hud().general.applyToDraw();
		layout();
		if (search != null) {
			search.setX(cX + cW - 150);
			search.setY(wy + 12);
		}
		int acc = accent();
		// окно: тень, фон, свечение сверху, рамка
		Draw.round(g, wx - 2, wy + 2, wx + ww + 2, wy + wh + 5, 8, 0x60000000);
		Draw.round(g, wx, wy, wx + ww, wy + wh, 6, UI_BG);
		Draw.gradientV(g, wx + 1, wy + 1, wx + ww - 1, wy + 40, Colors.withAlpha(acc, 45), Colors.withAlpha(acc, 0));
		Draw.outline(g, wx, wy, wx + ww, wy + wh, 6, Colors.withAlpha(acc, 140));

		drawRail(g);

		// шапка контента
		Category cat = cat();
		SettingsGroup open = group(openGroupId);
		boolean searching = !query.isBlank();
		String title = searching ? "Поиск" : open != null ? open.title : cat.title;
		String sub = searching ? "по всем настройкам" : open != null ? "" : cat.subtitle;
		int hx = cX;
		if (open != null && !searching) {
			boolean hb = hovered(cX, wy + 10, cX + 16, wy + 30);
			Draw.round(g, cX, wy + 11, cX + 16, wy + 29, 4, hb ? Colors.withAlpha(acc, 80) : UI_CARD);
			Draw.textCentered(g, "‹", cX + 8, wy + 16, hb ? 0xFFFFFFFF : UI_TEXT);
			region(cX, wy + 10, cX + 16, wy + 30, () -> {
				openGroupId = null;
				scroll = 0;
				openColor = null;
			}, null);
			hx += 22;
			Draw.textScaled(g, icon(open), hx, wy + 13, 1.3f, acc, false);
			hx += 16;
		}
		Draw.textScaled(g, title, hx, wy + 11, 1.4f, UI_TEXT, false);
		if (!sub.isEmpty()) Draw.textScaled(g, sub, hx, wy + 26, 0.75f, UI_DIM, false);
		if (open != null && !searching) {
			BoolSetting en = enabledOf(open);
			if (en != null) {
				int tx = hx + Math.round(Draw.width(title) * 1.4f) + 8;
				toggle(g, tx, wy + 14, en.on());
				region(tx - 2, wy + 10, tx + 20, wy + 28, en::toggle, null);
			}
		}
		Draw.gradientH(g, cX, top - 4, cX + cW, top - 3, Colors.withAlpha(acc, 120), Colors.withAlpha(acc, 0));

		// контент с прокруткой
		int viewH = bottom - top;
		scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - viewH)));
		g.enableScissor(cX - 4, top, cX + cW + 4, bottom);
		if (searching) drawSearch(g);
		else if (cat.id.equals("profiles")) drawProfiles(g);
		else if (open != null) drawGroup(g, open);
		else drawCards(g, cat);
		g.disableScissor();
		if (contentH > viewH) {
			int thumbH = Math.max(20, viewH * viewH / contentH);
			int thumbY = top + Math.round((viewH - thumbH) * (scroll / Math.max(1f, contentH - viewH)));
			Draw.round(g, cX + cW + 5, thumbY, cX + cW + 8, thumbY + thumbH, 1, Colors.withAlpha(acc, 160));
		}
		// мягкие края прокрутки
		if (scroll > 0) Draw.gradientV(g, cX - 4, top, cX + cW + 4, top + 8, UI_BG, Colors.withAlpha(UI_BG, 0));

		if (toast != null && System.currentTimeMillis() < toastUntil) {
			int tw = Draw.width(toast) + 20;
			int tx = wx + (ww - tw) / 2, ty = wy + wh - 26;
			Draw.round(g, tx, ty, tx + tw, ty + 18, 4, UI_BG2);
			Draw.outline(g, tx, ty, tx + tw, ty + 18, 4, acc);
			Draw.text(g, toast, tx + 10, ty + 5, UI_TEXT);
		}
	}

	private Category cat() {
		for (Category c : CATEGORIES) if (c.id.equals(category)) return c;
		return CATEGORIES.get(0);
	}

	// ---------------- левая колонка ----------------

	private void drawRail(GuiGraphics g) {
		int acc = accent();
		int x = wx + 8, w = railW - 4;
		Draw.round(g, wx + 4, wy + 4, wx + railW + 4, wy + wh - 4, 5, Colors.withAlpha(0x000000, 0x40));
		// логотип
		Draw.textScaled(g, "✦", x + 4, wy + 11, 1.5f, acc, false);
		Draw.textScaled(g, "Aurora", x + 18, wy + 10, 1.3f, UI_TEXT, false);
		Draw.textScaled(g, "HUD · клиент", x + 18, wy + 23, 0.65f, UI_DIM, false);

		int y = wy + 42;
		int selY = y;
		for (Category c : CATEGORIES) {
			if (c.id.equals(category)) selY = y;
			y += 22;
		}
		if (railY < 0) railY = selY;
		railY += (selY - railY) * 0.35f;
		Draw.round(g, x, Math.round(railY), x + w, Math.round(railY) + 20, 4, Colors.withAlpha(acc, 55));
		Draw.round(g, x, Math.round(railY) + 4, x + 2, Math.round(railY) + 16, 1, acc);

		y = wy + 42;
		for (Category c : CATEGORIES) {
			boolean sel = c.id.equals(category) && query.isBlank();
			boolean hov = hovered(x, y, x + w, y + 20);
			if (hov && !sel) Draw.round(g, x, y, x + w, y + 20, 4, UI_HOVER);
			Draw.textScaled(g, c.icon, x + 8, y + 5, 1.1f, sel ? acc : UI_DIM, false);
			Draw.text(g, c.title, x + 24, y + 6, sel ? 0xFFFFFFFF : UI_TEXT);
			if (!c.id.equals("profiles")) {
				int n = groupsIn(c.id).size();
				String ns = String.valueOf(n);
				Draw.textScaled(g, ns, x + w - 6 - Draw.width(ns) * 0.7f, y + 7, 0.7f, UI_DIM, false);
			}
			String id = c.id;
			region(x, y, x + w, y + 20, () -> {
				category = id;
				openGroupId = null;
				scroll = 0;
				openColor = null;
				if (search != null) search.setValue("");
			}, null);
			y += 22;
		}

		int by = wy + wh - 50;
		button(g, x, by, w, 18, "⤢ Раскладка HUD", false, () -> {
			hud().save();
			minecraft.setScreen(new EditorScreen(this));
		});
		button(g, x, by + 22, w, 18, "✔ Готово", true, this::onClose);
	}

	// ---------------- карточки разделов ----------------

	private void drawCards(GuiGraphics g, Category cat) {
		List<SettingsGroup> list = groupsIn(cat.id);
		int acc = accent();
		int cols = cW >= 440 ? 3 : cW >= 280 ? 2 : 1;
		int gap = 6;
		int cw = (cW - gap * (cols - 1)) / cols, ch = 54;
		int y0 = top + 2 - Math.round(scroll);
		int i = 0;
		if (cat.id.equals("hud")) {
			// быстрые действия
			button(g, cX, y0, 90, 16, "Все включить", false, () -> {
				for (SettingsGroup sg : groupsIn("hud")) if (sg instanceof HudModule m) m.enabled.set(true);
			});
			button(g, cX + 94, y0, 90, 16, "Все выключить", false, () -> {
				for (SettingsGroup sg : groupsIn("hud")) if (sg instanceof HudModule m) m.enabled.set(false);
			});
			y0 += 22;
		}
		for (SettingsGroup sg : list) {
			int col = i % cols, row = i / cols;
			int x = cX + col * (cw + gap), y = y0 + row * (ch + gap);
			i++;
			if (y + ch < top || y > bottom) continue;
			BoolSetting en = enabledOf(sg);
			boolean on = en == null || en.on();
			boolean hov = hovered(x, y, x + cw, y + ch) && mouseY >= top && mouseY < bottom;
			Draw.round(g, x, y + 1, x + cw, y + ch + 1, 5, 0x30000000);
			Draw.round(g, x, y, x + cw, y + ch, 5, hov ? Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), 0.1f), 0xF4) : UI_CARD);
			if (on) Draw.gradientH(g, x + 1, y + 1, x + cw / 2, y + ch - 1, Colors.withAlpha(acc, 28), Colors.withAlpha(acc, 0));
			Draw.outline(g, x, y, x + cw, y + ch, 5, hov ? acc : on ? Colors.withAlpha(acc, 90) : UI_LINE);
			// иконка в кружке
			Draw.disc(g, x + 15, y + 15, 9, on ? Colors.withAlpha(acc, 70) : 0x30FFFFFF);
			Draw.textScaled(g, icon(sg), x + 15, y + 11, 1f, on ? acc : UI_DIM, true);
			String t = sg.title;
			int maxT = cw - 34 - (en != null ? 24 : 0);
			while (Draw.width(t) > maxT && t.length() > 3) t = t.substring(0, t.length() - 2);
			if (!t.equals(sg.title)) t += "…";
			Draw.text(g, t, x + 29, y + 7, on ? 0xFFFFFFFF : UI_DIM);
			// описание в 2 строки
			List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(sg.description == null ? "" : sg.description), Math.round((cw - 12) / 0.7f));
			for (int k = 0; k < Math.min(2, lines.size()); k++) {
				g.pose().pushMatrix();
				g.pose().translate(x + 7, y + 26 + k * 8);
				g.pose().scale(0.7f, 0.7f);
				g.drawString(font, lines.get(k), 0, 0, UI_DIM, false);
				g.pose().popMatrix();
			}
			String id = sg.id;
			region(x, y, x + cw, y + ch, () -> {
				openGroupId = id;
				scroll = 0;
				openColor = null;
			}, en != null ? en::toggle : null);
			if (en != null) {
				int tx = x + cw - 24;
				toggle(g, tx, y + 7, en.on());
				region(tx - 3, y + 3, tx + 21, y + 21, en::toggle, null);
			}
		}
		int rows = (list.size() + cols - 1) / cols;
		contentH = (y0 - (top + 2 - Math.round(scroll))) + rows * (ch + gap) + 4;
		if (list.isEmpty()) {
			Draw.textCentered(g, "Здесь пока пусто", cX + cW / 2, top + 30, UI_DIM);
		}
		Draw.textScaled(g, "ЛКМ по карточке — настройки · ПКМ — вкл/выкл", cX, Math.min(bottom - 6, y0 + rows * (ch + gap) + 4), 0.65f, UI_DIM, false);
	}

	// ---------------- настройки раздела ----------------

	private void drawGroup(GuiGraphics g, SettingsGroup grp) {
		int x = cX + 4, w = cW - 8;
		int y = top + 2 - Math.round(scroll);
		int startY = y;
		if (grp.description != null && !grp.description.isEmpty()) {
			y += wrappedText(g, grp.description, x, y, w, UI_DIM) + 4;
		}
		int bx = x;
		long now = System.currentTimeMillis();
		String resetLabel = now < confirmResetUntil ? "Точно? Ещё раз" : "⟲ Сбросить";
		button(g, bx, y, 84, 15, resetLabel, false, () -> {
			if (System.currentTimeMillis() < confirmResetUntil) {
				grp.resetAll();
				grp.afterLoad();
				confirmResetUntil = 0;
				toast("«" + grp.title + "» сброшено");
			} else confirmResetUntil = System.currentTimeMillis() + 2500;
		});
		bx += 88;
		if (grp.id.equals("perf")) {
			button(g, bx, y, 120, 15, "⚡ Жёсткий пресет", true, () -> toast(kz.alish.aurorahud.perf.VanillaPreset.apply(minecraft, true)));
			bx += 124;
			button(g, bx, y, 120, 15, "◐ Сбалансированный", false, () -> toast(kz.alish.aurorahud.perf.VanillaPreset.apply(minecraft, false)));
			bx += 124;
			if (kz.alish.aurorahud.perf.VanillaPreset.hasBackup()) {
				button(g, bx, y, 110, 15, "↺ Вернуть как было", false, () -> toast(kz.alish.aurorahud.perf.VanillaPreset.restore(minecraft)));
				bx += 114;
			}
			String cost = String.format("Aurora: %.2f мс/кадр (HUD %.2f · мир %.2f) · тик %.2f мс · FPS ~%d%s",
					kz.alish.aurorahud.perf.Prof.total(), kz.alish.aurorahud.perf.Prof.ms(0), kz.alish.aurorahud.perf.Prof.ms(1),
					kz.alish.aurorahud.perf.Prof.ms(2), Math.round(kz.alish.aurorahud.perf.PerfFx.fpsAvg()),
					kz.alish.aurorahud.perf.PerfFx.low() ? " · экономлю" : "");
			Draw.textScaled(g, cost, x, y + 18, 0.7f, UI_DIM, false);
		}
		if (grp.id.equals("build")) {
			button(g, bx, y, 130, 15, "⌂ Открыть стройку", true, () -> minecraft.setScreen(new kz.alish.aurorahud.schem.BuildScreen()));
			bx += 134;
		}
		if (grp.id.equals("dig")) {
			boolean run = kz.alish.aurorahud.dig.Digger.state == kz.alish.aurorahud.dig.Digger.State.RUNNING;
			button(g, bx, y, 120, 15, run ? "⏸ Пауза" : "⛏ Копать область", true, () -> {
				minecraft.setScreen(null);
				kz.alish.aurorahud.dig.Digger.toggle();
			});
			bx += 124;
			button(g, bx, y, 70, 15, "■ Стоп", false, () -> kz.alish.aurorahud.dig.Digger.stop("Копатель остановлен"));
			bx += 74;
			button(g, bx, y, 90, 15, "⌖ Точка 1 тут", false, kz.alish.aurorahud.schem.BuildFx::setPos1);
			bx += 94;
			button(g, bx, y, 90, 15, "⌖ Точка 2 тут", false, kz.alish.aurorahud.schem.BuildFx::setPos2);
			bx += 94;
			Draw.textScaled(g, kz.alish.aurorahud.dig.Digger.statusLine(), x, y + 18, 0.7f, UI_DIM, false);
		}
		if (grp.id.equals("stream")) {
			button(g, bx, y, 120, 15, "▶ Проверить озвучку", true, () -> {
				kz.alish.aurorahud.stream.Tts.applyVoice();
				kz.alish.aurorahud.stream.Tts.say("Проверка озвучки. Привет, чат!");
			});
			bx += 124;
			button(g, bx, y, 130, 15, "💬 Тестовое сообщение", false, kz.alish.aurorahud.stream.TwitchChat::test);
			bx += 134;
			button(g, bx, y, 110, 15, "⏭ Пропустить", false, kz.alish.aurorahud.stream.Tts::skip);
			bx += 114;
			Draw.textScaled(g, "Twitch: " + kz.alish.aurorahud.stream.TwitchChat.status() + "   ·   Голос: " + kz.alish.aurorahud.stream.Tts.voice(),
					x, y + 18, 0.7f, UI_DIM, false);
		}
		if (grp.id.equals("cosmetics")) {
			button(g, bx, y, 130, 15, "🖼 Картинка на плащ…", true, this::pickCape);
			bx += 134;
			button(g, bx, y, 100, 15, "📂 Папка плащей", false, () -> {
				try {
					java.nio.file.Files.createDirectories(kz.alish.aurorahud.cosmetics.CapeImage.dir());
				} catch (Exception ignored) {
				}
				net.minecraft.util.Util.getPlatform().openPath(kz.alish.aurorahud.cosmetics.CapeImage.dir());
			});
			bx += 104;
		}
		if (grp.id.equals("voice")) {
			button(g, bx, y, 110, 15, "♫ Саундборд", true, () -> minecraft.setScreen(new kz.alish.aurorahud.voice.SoundboardScreen()));
			bx += 114;
			if (!kz.alish.aurorahud.voice.VoiceFx.available) {
				Draw.textScaled(g, "Simple Voice Chat не найден", bx, y + 4, 0.75f, 0xFFFF6A6A, false);
			}
		}
		if (grp instanceof HudModule) {
			button(g, bx, y, 110, 15, "⤢ Двигать мышью", false, () -> {
				hud().save();
				minecraft.setScreen(new EditorScreen(this));
			});
		}
		y += grp.id.equals("perf") || grp.id.equals("stream") ? 32 : 22;

		// настройки — на подложке-карточке
		int cardTop = y;
		boolean isModule = grp instanceof HudModule;
		List<Setting<?>> visible = new ArrayList<>();
		for (Setting<?> s : grp.settings) if (!s.hidden && s.visibleIf.getAsBoolean()) visible.add(s);
		Draw.round(g, x - 4, cardTop - 2, x + w + 4, cardTop + Math.max(20, lastCardH), 5, UI_CARD);
		if (isModule) y = section(g, "Основное", x, y, w);
		for (Setting<?> s : visible) {
			if (isModule && s.key.equals("enabled")) continue;
			y = row(g, s, x, y, w);
			if (isModule && s.key.equals("y")) y = section(g, "Настройки модуля", x, y, w);
		}
		lastCardH = y - cardTop + 4;
		contentH = y - startY + 10;
	}

	private int lastCardH = 40;

	// ---------------- поиск ----------------

	private void drawSearch(GuiGraphics g) {
		String q = query.toLowerCase(Locale.ROOT).trim();
		int x = cX + 4, w = cW - 8;
		int y = top + 2 - Math.round(scroll);
		int startY = y;
		int found = 0;
		for (SettingsGroup grp : hud().groups()) {
			boolean groupMatch = grp.title.toLowerCase(Locale.ROOT).contains(q);
			List<Setting<?>> hits = new ArrayList<>();
			for (Setting<?> s : grp.settings) {
				if (s.hidden || !s.visibleIf.getAsBoolean()) continue;
				if (groupMatch || s.label.toLowerCase(Locale.ROOT).contains(q) || (s.hint != null && s.hint.toLowerCase(Locale.ROOT).contains(q))) hits.add(s);
			}
			if (hits.isEmpty()) continue;
			if (groupMatch && hits.size() > 6) hits = hits.subList(0, 6);
			// заголовок группы — кликабельный
			boolean hov = hovered(x - 4, y, x + w + 4, y + 16);
			Draw.round(g, x - 4, y, x + w + 4, y + 16, 4, hov ? Colors.withAlpha(accent(), 60) : Colors.withAlpha(accent(), 30));
			Draw.text(g, icon(grp) + "  " + grp.title, x + 2, y + 4, 0xFFFFFFFF);
			Draw.textRight(g, "открыть ›", x + w, y + 4, UI_DIM);
			String id = grp.id;
			region(x - 4, y, x + w + 4, y + 16, () -> {
				category = categoryOf(id);
				openGroupId = id;
				search.setValue("");
				scroll = 0;
			}, null);
			y += 19;
			for (Setting<?> s : hits) {
				y = row(g, s, x, y, w);
				found++;
			}
			y += 6;
		}
		if (found == 0) Draw.textCentered(g, "Ничего не найдено по «" + query + "»", cX + cW / 2, top + 30, UI_DIM);
		contentH = y - startY + 6;
	}

	private int section(GuiGraphics g, String title, int x, int y, int w) {
		y += 4;
		Draw.textScaled(g, title.toUpperCase(), x, y, 0.7f, accent(), false);
		Draw.rect(g, x + Math.round(Draw.width(title.toUpperCase()) * 0.7f) + 6, y + 3, x + w, y + 4, UI_LINE);
		return y + 10;
	}

	private int row(GuiGraphics g, Setting<?> s, int x, int y, int w) {
		int h = 18;
		boolean visible = y + h > top && y < bottom;
		boolean hov = visible && hovered(x - 2, y, x + w + 2, y + h);
		if (hov) Draw.round(g, x - 3, y, x + w + 3, y + h, 2, UI_HOVER);

		String label = s.label;
		int labelMax = w - 128;
		String shown = label;
		while (Draw.width(shown) > labelMax && shown.length() > 3) shown = shown.substring(0, shown.length() - 2);
		if (!shown.equals(label)) shown = shown + "…";
		Draw.text(g, shown, x, y + 5, UI_TEXT);
		if (s.hint != null) {
			int qx = x + Draw.width(shown) + 3;
			Draw.textScaled(g, "?", qx, y + 5, 0.7f, UI_DIM, false);
		}
		if (visible) tooltipRegion(x, y, x + labelMax + 6, y + h, s.hint != null ? s.hint : (shown.equals(label) ? null : label));

		int cx = x + w - 120; // область управления
		int cw = 120;
		int cy = y + h / 2;

		if (s instanceof BoolSetting b) {
			toggle(g, x + w - 18, cy - 5, b.on());
			if (visible) region(x, y, x + w, y + h, b::toggle, null);
		} else if (s instanceof IntSetting is) {
			float t = (is.i() - is.min) / (float) Math.max(1, is.max - is.min);
			int sw = cw - 40;
			if (visible) slider(g, cx, cy - 1, sw, t, v -> is.set(Math.round(is.min + v * (is.max - is.min))));
			Draw.textRight(g, is.display(), x + w, cy - 4, accent());
			if (visible) region(cx + sw + 6, y, x + w, y + h, () -> is.set(is.i() + 1), () -> is.set(is.i() - 1));
		} else if (s instanceof FloatSetting fs) {
			float t = (fs.f() - fs.min) / Math.max(0.0001f, fs.max - fs.min);
			int sw = cw - 40;
			if (visible) slider(g, cx, cy - 1, sw, t, v -> fs.set(fs.min + v * (fs.max - fs.min)));
			Draw.textRight(g, fs.display(), x + w, cy - 4, accent());
			if (visible) region(cx + sw + 6, y, x + w, y + h, () -> fs.set(fs.f() + fs.step), () -> fs.set(fs.f() - fs.step));
		} else if (s instanceof EnumSetting<?> es) {
			String v = es.e().label();
			int ax = x + w - cw;
			boolean hl = hovered(ax, y, ax + 10, y + h), hr = hovered(x + w - 10, y, x + w, y + h);
			Draw.text(g, "‹", ax + 2, cy - 4, hl ? accent() : UI_DIM);
			Draw.text(g, "›", x + w - 6, cy - 4, hr ? accent() : UI_DIM);
			String vs = v;
			while (Draw.width(vs) > cw - 24 && vs.length() > 3) vs = vs.substring(0, vs.length() - 2);
			if (!vs.equals(v)) vs += "…";
			Draw.textCentered(g, vs, ax + cw / 2, cy - 4, UI_TEXT);
			if (visible) {
				region(ax, y, ax + 12, y + h, () -> es.cycle(-1), () -> es.cycle(1));
				region(ax + 12, y, x + w, y + h, () -> es.cycle(1), () -> es.cycle(-1));
			}
		} else if (s instanceof kz.alish.aurorahud.config.TextSetting ts) {
			String v = ts.s().isEmpty() ? "—" : ts.s().replace('&', '§');
			int bw = Math.min(cw, Draw.width(ts.s()) + 16);
			Draw.round(g, x + w - bw, cy - 6, x + w, cy + 6, 2, hov ? 0x33FFFFFF : 0x1AFFFFFF);
			g.drawString(font, v + "§r", x + w - bw + 4, cy - 4, UI_TEXT, false);
			if (visible) region(x, y, x + w, y + h, () -> minecraft.setScreen(new TextInputScreen(this, ts)), null);
		} else if (s instanceof ColorSetting cs) {
			int col = cs.c();
			int sx = x + w - 36;
			// шахматка под прозрачным цветом
			for (int i = 0; i < 6; i++) Draw.rect(g, sx + i * 6, cy - 5, sx + i * 6 + 3, cy + 5, 0xFF888888);
			Draw.rect(g, sx, cy - 5, sx + 36, cy + 5, col);
			Draw.outline(g, sx - 1, cy - 6, sx + 37, cy + 6, 0, openColor == cs ? accent() : UI_LINE);
			String info = cs.followsTheme() ? "из темы" : String.format("#%08X", col);
			Draw.textRight(g, info, sx - 4, cy - 4, cs.followsTheme() ? accent() : UI_DIM);
			if (visible) region(x, y, x + w, y + h, () -> {
				if (openColor == cs) openColor = null;
				else {
					openColor = cs;
					pickerHue = Colors.toHsv(cs.c())[0];
				}
			}, null);
			if (openColor == cs) return picker(g, cs, x, y + h, w);
		}
		return y + h;
	}

	/** Раскрытая палитра для цвета. */
	private int picker(GuiGraphics g, ColorSetting cs, int x, int y, int w) {
		int col = cs.c();
		float[] hsv = Colors.toHsv(col);
		if (pickerHue < 0) pickerHue = hsv[0];
		int a = Colors.a(col);
		Draw.round(g, x - 3, y, x + w + 3, y + 96, 3, UI_BG);
		y += 4;

		if (cs.themeSlot != null) {
			Draw.text(g, "Брать из темы (" + cs.themeSlot.label + ")", x + 4, y + 1, UI_TEXT);
			toggle(g, x + w - 22, y, cs.followsTheme());
			region(x, y - 2, x + w, y + 11, () -> cs.setFollowTheme(!cs.followsTheme()), null);
			y += 14;
		}

		int lx = x + 4, sx = x + 22, sw = w - 30;
		// оттенок — радуга
		Draw.text(g, "H", lx, y, UI_DIM);
		for (int i = 0; i < sw; i++) Draw.rect(g, sx + i, y + 2, sx + i + 1, y + 6, 0xFF000000 | Colors.hsv(i / (float) sw, 1, 1));
		int hx = sx + Math.round(pickerHue * sw);
		Draw.rect(g, hx - 1, y, hx + 2, y + 8, 0xFFFFFFFF);
		dragRegion(sx - 3, y - 2, sx + sw + 3, y + 10, mx -> {
			pickerHue = (float) Math.max(0, Math.min(0.999, (mx - sx) / sw));
			float s = Math.max(hsv[1], 0.05f);
			cs.setCustom(Colors.withAlpha(Colors.hsv(pickerHue, s, Math.max(hsv[2], 0.1f)), Colors.a(cs.c())));
		});
		y += 12;

		Draw.text(g, "S", lx, y, UI_DIM);
		Draw.gradientH(g, sx, y + 2, sx + sw, y + 6, 0xFF000000 | Colors.hsv(pickerHue, 0, hsv[2]), 0xFF000000 | Colors.hsv(pickerHue, 1, hsv[2]));
		int ssx = sx + Math.round(hsv[1] * sw);
		Draw.rect(g, ssx - 1, y, ssx + 2, y + 8, 0xFFFFFFFF);
		dragRegion(sx - 3, y - 2, sx + sw + 3, y + 10, mx -> {
			float[] cur = Colors.toHsv(cs.c());
			float s = (float) Math.max(0, Math.min(1, (mx - sx) / sw));
			cs.setCustom(Colors.withAlpha(Colors.hsv(pickerHue, s, cur[2]), Colors.a(cs.c())));
		});
		y += 12;

		Draw.text(g, "V", lx, y, UI_DIM);
		Draw.gradientH(g, sx, y + 2, sx + sw, y + 6, 0xFF000000, 0xFF000000 | Colors.hsv(pickerHue, hsv[1], 1));
		int vx = sx + Math.round(hsv[2] * sw);
		Draw.rect(g, vx - 1, y, vx + 2, y + 8, 0xFFFFFFFF);
		dragRegion(sx - 3, y - 2, sx + sw + 3, y + 10, mx -> {
			float[] cur = Colors.toHsv(cs.c());
			float v = (float) Math.max(0, Math.min(1, (mx - sx) / sw));
			cs.setCustom(Colors.withAlpha(Colors.hsv(pickerHue, cur[1], v), Colors.a(cs.c())));
		});
		y += 12;

		Draw.text(g, "A", lx, y, UI_DIM);
		for (int i = 0; i < sw; i += 4) Draw.rect(g, sx + i, y + 2, sx + i + 2, y + 6, 0xFF888888);
		Draw.gradientH(g, sx, y + 2, sx + sw, y + 6, Colors.withAlpha(col, 0), Colors.withAlpha(col, 255));
		int ax = sx + Math.round(a / 255f * sw);
		Draw.rect(g, ax - 1, y, ax + 2, y + 8, 0xFFFFFFFF);
		dragRegion(sx - 3, y - 2, sx + sw + 3, y + 10, mx -> {
			int na = (int) Math.round(Math.max(0, Math.min(1, (mx - sx) / sw)) * 255);
			cs.setCustom(Colors.withAlpha(cs.c(), na));
		});
		y += 14;

		// быстрые цвета: палитра темы + базовые
		Theme.Slot[] slots = Theme.Slot.values();
		int[] extra = {0xFFFFFFFF, 0xFF000000, 0x00000000};
		int n = slots.length + extra.length;
		int cell = Math.max(8, Math.min(12, (w - 8) / n - 2));
		int qx = x + 4;
		for (int i = 0; i < n; i++) {
			int c = i < slots.length ? Theme.get(slots[i]) : extra[i - slots.length];
			int fc = c;
			if (qx + cell > x + w) break;
			if (Colors.a(c) < 255) {
				Draw.rect(g, qx, y, qx + cell / 2, y + cell / 2, 0xFF888888);
				Draw.rect(g, qx + cell / 2, y + cell / 2, qx + cell, y + cell, 0xFF888888);
			}
			Draw.rect(g, qx, y, qx + cell, y + cell, c);
			boolean hv = hovered(qx, y, qx + cell, y + cell);
			Draw.outline(g, qx - 1, y - 1, qx + cell + 1, y + cell + 1, 0, hv ? 0xFFFFFFFF : UI_LINE);
			region(qx, y, qx + cell, y + cell, () -> {
				cs.setCustom(fc);
				pickerHue = Colors.toHsv(fc)[0];
			}, null);
			if (i < slots.length) tooltipRegion(qx, y, qx + cell, y + cell, slots[i].label);
			qx += cell + 2;
		}
		y += cell + 6;
		return y + (cs.themeSlot != null ? 0 : 14);
	}

	// ---------------- профили ----------------

	private void drawProfiles(GuiGraphics g) {
		int x = cX + 4, w = cW - 8, y = top + 4 - Math.round(scroll);
		int startY = y;
		y += wrappedText(g, "Сохрани несколько раскладок (например, для PvP и для строительства) и переключайся между ними. Или поделись настройками через буфер обмена.", x, y, w, UI_DIM) + 6;

		DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());
		for (int i = 1; i <= HudManager.PROFILE_SLOTS; i++) {
			int slot = i;
			boolean exists = Files.exists(hud().profileFile(i));
			String info = "пусто";
			if (exists) {
				try {
					FileTime ft = Files.getLastModifiedTime(hud().profileFile(i));
					info = "сохранён " + fmt.format(ft.toInstant());
				} catch (Exception ignored) {
					info = "сохранён";
				}
			}
			Draw.round(g, x - 3, y, x + w + 3, y + 20, 3, UI_CARD);
			Draw.text(g, "Слот " + i, x + 2, y + 3, UI_TEXT);
			Draw.textScaled(g, info, x + 2, y + 12, 0.7f, exists ? accent() : UI_DIM, false);
			button(g, x + w - 132, y + 3, 64, 14, "Сохранить", false, () -> {
				toast(hud().saveProfile(slot) ? "Сохранено в слот " + slot : "Не удалось сохранить");
			});
			if (exists) {
				button(g, x + w - 64, y + 3, 64, 14, "Загрузить", true, () -> {
					toast(hud().loadProfile(slot) ? "Слот " + slot + " загружен" : "Файл повреждён");
				});
			}
			y += 23;
		}

		y += 6;
		button(g, x, y, w / 2 - 2, 16, "Копировать в буфер", false, () -> {
			minecraft.keyboardHandler.setClipboard(hud().exportString());
			toast("Настройки скопированы — отправь другу");
		});
		button(g, x + w / 2 + 2, y, w / 2 - 2, 16, "Вставить из буфера", false, () -> {
			toast(hud().importString(minecraft.keyboardHandler.getClipboard()) ? "Настройки применены" : "В буфере не настройки Aurora HUD");
		});
		y += 22;
		long now = System.currentTimeMillis();
		button(g, x, y, w, 16, now < confirmResetUntil ? "Точно сбросить ВСЁ? Нажми ещё раз" : "Сбросить всё к стандартным", false, () -> {
			if (System.currentTimeMillis() < confirmResetUntil) {
				hud().resetEverything();
				confirmResetUntil = 0;
				toast("Всё сброшено");
			} else confirmResetUntil = System.currentTimeMillis() + 2500;
		});
		contentH = y + 20 - startY;
	}

	// ---------------- прокрутка ----------------

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (mx >= cX - 4 && mx < cX + cW + 10 && my >= top && my < bottom) {
			scroll -= (float) v * 22;
			return true;
		}
		return super.mouseScrolled(mx, my, h, v);
	}
}
