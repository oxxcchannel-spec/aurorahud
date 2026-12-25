package kz.alish.aurorahud.gui;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Setting;
import kz.alish.aurorahud.config.TextSetting;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.music.Music;
import kz.alish.aurorahud.music.MusicModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Icons;
import kz.alish.aurorahud.render.Shapes;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Меню Aurora 2.0: стеклянное окно, слева разделы, на главной — готовые стили и быстрые переключатели,
 * внутри раздела — настройки с живым просмотром. Поиск находит любую настройку.
 */
public class ConfigScreen extends UiScreen {
	private record Category(String id, String icon, String title, String subtitle) {
	}

	private static final List<Category> CATEGORIES = List.of(
			new Category("home", "home", "Главная", "Стили, наборы и быстрые переключатели"),
			new Category("music", "music", "Музыка", "Spotify, текст песен и мир в такт"),
			new Category("hud", "hud", "HUD", "Всё, что на экране во время игры"),
			new Category("world", "world", "Мир", "Живой мир, время, погода, обводка блоков"),
			new Category("anim", "anim", "Движение", "Руки, камера, зум и обзор"),
			new Category("combat", "combat", "Бой", "Прицел, урон, хитбоксы, комбо"),
			new Category("map", "map", "Карта", "Карта, миникарта, метки, компас"),
			new Category("cosmetics", "cosmetics", "Косметика", "Плащи, крылья, ушки, питомцы"),
			new Category("ui", "ui", "Интерфейс", "Тема, инвентарь, меню игры"),
			new Category("tools", "tools", "Инструменты", "Стройка, склад, голос, скорость игры"),
			new Category("stream", "stream", "Стрим", "Чат Twitch, моменты для нарезок, режим съёмки"),
			new Category("profiles", "profiles", "Профили", "Сохранить, загрузить, поделиться"));

	private static final Map<String, String> GROUP_CAT = new HashMap<>();
	private static final Map<String, String> ICONS = new HashMap<>();

	private static void cat(String cat, String... ids) {
		for (String id : ids) GROUP_CAT.put(id, cat);
	}

	static {
		cat("music", "music", "beat", "music_hud");
		cat("world", "ambient", "world", "extras", "alerts", "screen_fx");
		cat("anim", "hands", "camera", "zoom", "freelook");
		cat("combat", "combat", "combat_hud", "combo", "damage_dir", "crosshair", "target", "consumables");
		cat("map", "map", "markers", "minimap", "nearby", "compass", "route");
		cat("cosmetics", "cosmetics");
		cat("ui", "general", "theme", "ui_style", "inventory", "menu", "vanilla_ui");
		cat("tools", "build", "build_hud", "chest_sort", "autotrade", "voice", "voice_hud", "perf", "performance");
		cat("stream", "stream", "moments", "filming");
		String[][] ic = {{"music", "lyrics"}, {"beat", "beat"}, {"music_hud", "music"}, {"ambient", "ambient"}, {"world", "outline"}, {"extras", "extras"},
				{"alerts", "alerts"}, {"screen_fx", "screenfx"}, {"hands", "hands"}, {"camera", "camera"}, {"zoom", "zoom"}, {"freelook", "freelook"},
				{"combat", "combat"}, {"combat_hud", "combat"}, {"combo", "combo"}, {"damage_dir", "damage"}, {"crosshair", "crosshair"}, {"target", "target"},
				{"consumables", "consum"}, {"map", "map"}, {"markers", "marker"}, {"minimap", "minimap"}, {"nearby", "nearby"}, {"compass", "compass"},
				{"cosmetics", "cosmetics"}, {"general", "general"}, {"theme", "theme"}, {"ui_style", "ui"}, {"inventory", "inventory"}, {"menu", "menu"},
				{"vanilla_ui", "vanilla"}, {"build", "build"}, {"build_hud", "build"}, {"chest_sort", "sort"}, {"autotrade", "trade"}, {"voice", "voice"},
				{"voice_hud", "voice"}, {"perf", "perf"}, {"performance", "perf"}, {"stream", "stream"}, {"health", "health"}, {"food", "food"}, {"armor", "armor"},
				{"air", "air"}, {"xp", "xp"}, {"mount", "mount"}, {"hotbar", "hotbar"}, {"effects", "effects"}, {"equipment", "equipment"}, {"info", "info"},
				{"clock", "clock"}, {"session", "session"}, {"keystrokes", "keys"}, {"server", "server"}, {"block_info", "block"}, {"flight", "flight"},
				{"moments", "stream"}, {"filming", "camera"}, {"route", "marker"}, {"biome_title", "biome"}, {"pickup_feed", "pickup"}};
		for (String[] p : ic) ICONS.put(p[0], p[1]);
	}

	/** Настройки места и показа есть у каждого модуля — держим их отдельным блоком. */
	private static final Set<String> PLACE = new HashSet<>(List.of("visibility", "scale", "opacity", "anchor", "x", "y", "hide_vanilla"));

	private static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("aurorahud")
			.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");

	private static String category = "home";
	private static String openGroupId;

	private final Screen parent;
	private EditBox search;
	private String query = "";
	private float scroll, scrollTo;
	private int contentH;
	private ColorSetting openColor;
	private float pickerHue = -1;
	private String toast;
	private long toastUntil;
	private long confirmResetUntil;
	private float page;

	private EnumSetting<?> drop;
	private int dropX, dropY, dropW;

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

	/** Открыть меню на нужном разделе. */
	public static ConfigScreen at(String cat) {
		category = cat;
		openGroupId = null;
		return new ConfigScreen(null);
	}

	private static HudManager hud() {
		return HudManager.get();
	}

	private static String categoryOf(String groupId) {
		return GROUP_CAT.getOrDefault(groupId, "hud");
	}

	private static String icon(SettingsGroup g) {
		return ICONS.getOrDefault(g.id, "layers");
	}

	private List<SettingsGroup> groupsIn(String cat) {
		List<SettingsGroup> l = new ArrayList<>();
		for (SettingsGroup g : hud().groups()) {
			String c = GROUP_CAT.getOrDefault(g.id, g instanceof HudModule ? "hud" : "world");
			// в «HUD» видны все модули экрана, даже если они есть и в другом разделе
			if (c.equals(cat) || cat.equals("hud") && g instanceof HudModule) l.add(g);
		}
		if (cat.equals("hud")) l.sort((a, b) -> Boolean.compare(on(b), on(a)));
		return l;
	}

	private static boolean on(SettingsGroup g) {
		BoolSetting b = enabledOf(g);
		return b == null || b.on();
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

	// ---------------------------------------------------------------- окно

	@Override
	protected void init() {
		super.init();
		layout();
		search = new EditBox(font, 0, 0, 130, 12, Component.literal("Поиск"));
		search.setBordered(false);
		search.setHint(Draw.ui("Поиск настроек"));
		search.setMaxLength(40);
		search.setValue(query);
		search.setResponder(v -> {
			query = v;
			scroll = scrollTo = 0;
		});
		addRenderableWidget(search);
	}

	private void layout() {
		ww = Math.min(width - 16, 760);
		wh = Math.min(height - 14, 450);
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
		railW = ww < 520 ? 34 : 122;
		cX = wx + railW + 14;
		cW = wx + ww - 14 - cX;
		top = wy + 44;
		bottom = wy + wh - 10;
	}

	@Override
	public void resize(int w, int h) {
		query = search != null ? search.getValue() : query;
		super.resize(w, h);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		glassBackground(g, mx, my, partial);
	}

	@Override
	public void onClose() {
		hud().save();
		if (minecraft != null) minecraft.setScreen(parent);
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.isEscape() && drop != null) {
			drop = null;
			return true;
		}
		// Esc сначала возвращает назад, а потом закрывает меню
		if (e.isEscape() && (openGroupId != null || !query.isBlank())) {
			if (!query.isBlank()) search.setValue("");
			else back();
			return true;
		}
		return super.keyPressed(e);
	}

	private void go(String cat, String grp) {
		category = cat;
		openGroupId = grp;
		scroll = scrollTo = 0;
		openColor = null;
		drop = null;
		page = 0;
		if (search != null && !query.isEmpty()) search.setValue("");
	}

	private void back() {
		go(category, null);
	}

	private void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 2600;
	}

	private Category cat() {
		for (Category c : CATEGORIES) if (c.id.equals(category)) return c;
		return CATEGORIES.get(0);
	}

	@Override
	protected void draw(GuiGraphics g) {
		hud().general.applyToDraw();
		if (Draw.smoothFont) Draw.textShadow = false;
		layout();
		int acc = accent();
		page = kz.alish.aurorahud.render.Anim.approach(page, 1, 13, dt);
		scroll = kz.alish.aurorahud.render.Anim.approach(scroll, scrollTo, 18, dt);

		window(g, wx, wy, wx + ww, wy + wh, acc);
		drawRail(g);

		Category cat = cat();
		SettingsGroup open = group(openGroupId);
		boolean searching = !query.isBlank();
		int hx = cX;
		if (open != null && !searching) {
			iconButton(g, "back", cX + 9, wy + 22, 9, false, UI_TEXT, "Назад (Esc)", this::back);
			hx += 24;
			Draw.round(g, hx, wy + 12, hx + 20, wy + 32, 6, Colors.withAlpha(acc, 46));
			Icons.center(g, icon(open), hx + 10, wy + 22, 12, acc);
			hx += 27;
		}
		String title = searching ? "Поиск" : open != null ? open.title : cat.title;
		String sub = searching ? "по всем настройкам" : open != null ? open.description : cat.subtitle;
		int searchW = Math.min(150, cW / 3);
		int titleMax = cX + cW - searchW - 14 - hx;
		Draw.bold(g, title, hx, wy + 12, 1.35f, 0xFFFFFFFF, false);
		if (sub != null && !sub.isEmpty()) Draw.textScaled(g, Draw.fit(sub, Math.round(titleMax / 0.78f)), hx, wy + 26, 0.78f, UI_DIM, false);
		if (open != null && !searching) {
			BoolSetting en = enabledOf(open);
			if (en != null) {
				int tx = hx + Math.round(Draw.boldWidth(title) * 1.35f) + 8;
				toggle(g, "head" + open.id, tx, wy + 12, en.on());
				region(tx - 3, wy + 8, tx + 24, wy + 26, en::toggle, null);
			}
		}
		// поиск
		int sx = cX + cW - searchW;
		boolean focus = search != null && search.isFocused();
		Draw.round(g, sx, wy + 13, sx + searchW, wy + 31, 9, focus ? 0x2CFFFFFF : 0x18FFFFFF);
		Draw.outline(g, sx, wy + 13, sx + searchW, wy + 31, 9, focus ? Colors.withAlpha(acc, 0xB0) : UI_LINE);
		Icons.draw(g, "search", sx + 6, wy + 17, 10, UI_DIM);
		if (search != null) {
			search.setX(sx + 20);
			search.setY(wy + 18);
			search.setWidth(searchW - 26);
		}

		// содержимое
		int viewH = bottom - top;
		scrollTo = Math.max(0, Math.min(scrollTo, Math.max(0, contentH - viewH)));
		SettingsGroup shown = searching ? null : open;
		int pw = shown instanceof HudModule && cW > 400 ? 164 : 0;
		if (pw > 0) preview(g, (HudModule) shown, cX + cW - pw, top, pw);
		int full = cW;
		cW -= pw > 0 ? pw + 12 : 0;
		g.enableScissor(cX - 5, top - 2, cX + cW + 5, bottom);
		float old = Draw.alpha;
		Draw.alpha = 0.25f + 0.75f * page;
		g.pose().pushMatrix();
		g.pose().translate(0, (1 - page) * 9);
		if (searching) drawSearch(g);
		else if (open != null) drawGroup(g, open);
		else switch (cat.id) {
				case "home" -> drawHome(g);
				case "profiles" -> drawProfiles(g);
				default -> drawCards(g, cat);
			}
		g.pose().popMatrix();
		Draw.alpha = old;
		g.disableScissor();
		if (contentH > viewH) {
			int th = Math.max(22, viewH * viewH / contentH);
			int ty = top + Math.round((viewH - th) * (scroll / Math.max(1f, contentH - viewH)));
			int bx = cX + cW + 6;
			Draw.round(g, bx, ty, bx + 3, ty + th, 1, 0x50FFFFFF);
		}
		cW = full;

		if (drop != null) drawDrop(g);
		float ta = anim("toast", toast != null && System.currentTimeMillis() < toastUntil, 12);
		if (toast != null && ta > 0.02f) {
			int tw = Draw.width(toast) + 24, tx = wx + (ww - tw) / 2, ty = wy + wh - 20 - Math.round(12 * ta);
			Draw.alpha = ta;
			Shapes.glow(g, tx + 4, ty + 4, tx + tw - 4, ty + 18, 10, 0xA0000000);
			Draw.round(g, tx, ty, tx + tw, ty + 20, 10, UI_BG2);
			Draw.outline(g, tx, ty, tx + tw, ty + 20, 10, Colors.withAlpha(acc, 0xA0));
			Draw.text(g, toast, tx + 12, ty + 6, 0xFFFFFFFF);
			Draw.alpha = 1;
		}
	}

	private void drawRail(GuiGraphics g) {
		int acc = accent();
		boolean slim = railW < 60;
		int x = wx + 6, w = railW - 4;
		Icons.center(g, "aurora", x + 13, wy + 22, 15, acc);
		if (!slim) {
			Draw.bold(g, "Aurora", x + 26, wy + 13, 1.25f, 0xFFFFFFFF, false);
			Draw.textScaled(g, "версия " + VERSION, x + 26, wy + 26, 0.7f, UI_DIM, false);
		}
		int y0 = wy + (slim ? 36 : 42), by = wy + wh - (slim ? 44 : 50);
		int rh = Math.max(11, Math.min(25, (by - y0 - 2) / CATEGORIES.size()));
		int sel = 0;
		for (int i = 0; i < CATEGORIES.size(); i++) if (CATEGORIES.get(i).id.equals(category)) sel = i;
		float sy = glide("rail", y0 + sel * rh, 18);
		if (query.isBlank()) {
			Draw.round(g, x, Math.round(sy), x + w, Math.round(sy) + rh - 2, 6, Colors.withAlpha(acc, 58));
			Draw.round(g, x, Math.round(sy) + rh / 2 - 5, x + 2, Math.round(sy) + rh / 2 + 3, 1, acc);
		}
		for (int i = 0; i < CATEGORIES.size(); i++) {
			Category c = CATEGORIES.get(i);
			int y = y0 + i * rh;
			boolean s = i == sel && query.isBlank();
			float hv = anim("r" + c.id, hovered(x, y, x + w, y + rh - 2), 14);
			if (!s && hv > 0.02f) Draw.round(g, x, y, x + w, y + rh - 2, 6, Colors.withAlpha(0xFFFFFF, Math.round(18 * hv)));
			Icons.center(g, c.icon, x + 13, y + (rh - 2) / 2f, Math.min(11, rh - 3), s ? 0xFFFFFFFF : Colors.lerp(UI_DIM, 0xFFFFFFFF, hv));
			if (!slim) Draw.text(g, c.title, x + 26, y + (rh - 2) / 2 - 4, s ? 0xFFFFFFFF : Colors.lerp(UI_TEXT, 0xFFFFFFFF, hv));
			else tooltipRegion(x, y, x + w, y + rh - 2, c.title);
			region(x, y, x + w, y + rh - 2, () -> go(c.id, null), null);
		}
		if (slim) {
			iconButton(g, "move", x + 13, by + 10, 9, false, UI_TEXT, "Двигать HUD мышью", this::editor);
			iconButton(g, "check", x + 13, by + 32, 9, true, acc, "Готово", this::onClose);
		} else {
			button(g, x, by, w, 18, "Двигать HUD", false, this::editor);
			button(g, x, by + 22, w, 18, "Готово", true, this::onClose);
		}
	}

	private void editor() {
		hud().save();
		minecraft.setScreen(new EditorScreen(this));
	}

	// ---------------------------------------------------------------- главная

	private int caption(GuiGraphics g, String t, int y) {
		Draw.bold(g, t, cX, y, 1f, UI_TEXT, false);
		return y + 14;
	}

	private void card(GuiGraphics g, String key, int x, int y, int w, int h, boolean active) {
		boolean over = hovered(x, y, x + w, y + h) && mouseY >= top && mouseY < bottom;
		float hv = anim("c" + key, over, 13), on = anim("ca" + key, active, 13);
		int acc = accent();
		if (hv > 0.02f) Shapes.glow(g, x + 4, y + 4, x + w - 4, y + h - 2, 9, Colors.withAlpha(acc, Math.round(46 * hv)));
		Draw.round(g, x, y, x + w, y + h, 8, Colors.lerp(UI_CARD, Colors.withAlpha(acc, 0x30), Math.max(hv * 0.6f, on * 0.7f)));
		Draw.outline(g, x, y, x + w, y + h, 8, Colors.lerp(UI_LINE, Colors.withAlpha(acc, 0xC0), Math.max(hv * 0.7f, on)));
	}

	private void drawHome(GuiGraphics g) {
		int y = top - Math.round(scroll), start = y;
		int acc = accent();
		// музыка
		Music.Track t = Music.track();
		int mc = t != null ? Music.color() : acc;
		card(g, "np", cX, y, cW, 44, false);
		if (t != null) Draw.round(g, cX, y, cX + cW, y + 44, 8, Colors.withAlpha(mc, 24));
		MusicModule.coverArt(g, cX + 6, y + 6, 32, mc);
		int bw = 92, tx = cX + 46, tw = cW - 46 - bw - 10;
		if (t != null) {
			Draw.bold(g, fitBold(t.title(), tw), tx, y + 10, 1f, 0xFFFFFFFF, false);
			Draw.text(g, Draw.fit(t.artist().isEmpty() ? t.appName() : t.artist(), tw), tx, y + 24, UI_DIM);
		} else {
			Draw.bold(g, "Музыка", tx, y + 10, 1f, 0xFFFFFFFF, false);
			Draw.text(g, Draw.fit(Music.on() ? "Включи трек в Spotify — он появится здесь" : "Выключена в разделе «Музыка»", tw), tx, y + 24, UI_DIM);
		}
		region(cX, y, cX + cW, y + 44, () -> minecraft.setScreen(new kz.alish.aurorahud.music.MusicScreen(this)), null);
		int px = cX + cW - bw / 2 - 4;
		if (t != null) {
			iconButton(g, "prev", px - 28, y + 22, 9, false, UI_TEXT, "Предыдущий", Music::prev);
			iconButton(g, Music.playing() ? "pause" : "play", px, y + 22, 12, true, mc, null, Music::toggle);
			iconButton(g, "next", px + 28, y + 22, 9, false, UI_TEXT, "Следующий", Music::next);
		} else iconButton(g, "right", cX + cW - 18, y + 22, 9, false, UI_TEXT, "Открыть плеер", () -> minecraft.setScreen(new kz.alish.aurorahud.music.MusicScreen(this)));
		y += 56;

		// стили
		y = caption(g, "Готовые стили", y);
		StylePreset[] st = StylePreset.values();
		int cols = Math.max(2, Math.min(4, cW / 112)), gap = 7, cw = (cW - gap * (cols - 1)) / cols, ch = 58;
		for (int i = 0; i < st.length; i++) {
			int x = cX + i % cols * (cw + gap), cy = y + i / cols * (ch + gap);
			styleCard(g, st[i], x, cy, cw, ch);
		}
		y += (st.length + cols - 1) / cols * (ch + gap) + 5;

		// наборы
		y = caption(g, "Сколько эффектов", y);
		StylePreset.Level[] lv = StylePreset.Level.values();
		cols = cW >= 380 ? 4 : 2;
		cw = (cW - gap * (cols - 1)) / cols;
		String[] li = {"cosmetics", "check", "perf", "combat"};
		for (int i = 0; i < lv.length; i++) {
			int x = cX + i % cols * (cw + gap), cy = y + i / cols * 41;
			StylePreset.Level l = lv[i];
			card(g, "lv" + i, x, cy, cw, 34, false);
			Icons.center(g, li[i], x + 14, cy + 17, 12, acc);
			Draw.text(g, Draw.fit(l.title, cw - 30), x + 26, cy + 8, 0xFFFFFFFF);
			Draw.textScaled(g, Draw.fit(l.sub, Math.round((cw - 30) / 0.75f)), x + 26, cy + 20, 0.75f, UI_DIM, false);
			region(x, cy, x + cw, cy + 34, () -> {
				l.apply();
				toast("Включено: " + l.title);
			}, null);
		}
		y += (lv.length + cols - 1) / cols * 41 + 5;

		// быстрые переключатели
		y = caption(g, "Быстрое включение", y);
		Object[][] q = {{"HUD", "hud", hud().general.master, "general"}, {"Караоке в мире", "lyrics", Music.settings.karaoke, "music"},
				{"Слова на блоках", "layers", Music.settings.ground, "music"}, {"Буквы в небе", "aurora", Music.settings.sky, "music"},
				{"Мир в такт", "beat", kz.alish.aurorahud.music.Beat.settings.enabled, "beat"}, {"Живой мир", "ambient", kz.alish.aurorahud.ambient.AmbientFx.settings.enabled, "ambient"},
				{"Живые руки", "hands", kz.alish.aurorahud.motion.MotionFx.hands.enabled, "hands"}, {"Движение камеры", "camera", kz.alish.aurorahud.motion.MotionFx.camera.enabled, "camera"}};
		cols = cW >= 330 ? 2 : 1;
		cw = (cW - gap * (cols - 1)) / cols;
		for (int i = 0; i < q.length; i++) {
			int x = cX + i % cols * (cw + gap), cy = y + i / cols * 27;
			BoolSetting b = (BoolSetting) q[i][2];
			String grp = (String) q[i][3];
			card(g, "q" + i, x, cy, cw, 22, false);
			Icons.center(g, (String) q[i][1], x + 13, cy + 11, 11, b.on() ? acc : UI_DIM);
			Draw.text(g, Draw.fit((String) q[i][0], cw - 58), x + 25, cy + 7, UI_TEXT);
			toggle(g, "qt" + i, x + cw - 26, cy + 6, b.on());
			region(x, cy, x + cw, cy + 22, b::toggle, () -> go(categoryOf(grp), grp));
			tooltipRegion(x, cy, x + cw, cy + 22, "Правая кнопка — все настройки");
		}
		y += (q.length + cols - 1) / cols * 27 + 6;
		String cost = String.format("FPS %d · мод тратит %.2f мс на кадр", Math.round(kz.alish.aurorahud.perf.PerfFx.fpsAvg()), kz.alish.aurorahud.perf.Prof.total());
		Draw.textScaled(g, cost, cX, y, 0.78f, UI_DIM, false);
		contentH = y + 12 - start;
	}

	private static String fitBold(String s, int max) {
		while (Draw.boldWidth(s) > max && s.length() > 2) s = s.substring(0, s.length() - 2).stripTrailing() + "…";
		return s;
	}

	private void styleCard(GuiGraphics g, StylePreset p, int x, int y, int w, int h) {
		card(g, "st" + p.name(), x, y, w, h, p.active());
		int[] c = p.theme.colors;
		int panel = Colors.withAlpha(c[0], 0xF0), border = c[1], a = c[2] | 0xFF000000;
		int mx = x + 6, my = y + 6, mw = w - 12, mh = h - 24;
		boolean sm = Draw.smoothShapes;
		Draw.smoothShapes = p.smooth;
		int r = Math.min(6, p.radius);
		if (p.panel != Draw.PanelStyle.NONE) {
			Draw.round(g, mx, my, mx + mw, my + mh, r, panel);
			Draw.outline(g, mx, my, mx + mw, my + mh, r, border);
		}
		Draw.round(g, mx + 5, my + 5, mx + 15, my + 15, Math.min(4, r), Colors.withAlpha(a, 110));
		Draw.round(g, mx + 19, my + 6, mx + 19 + (mw - 26) * 3 / 4, my + 9, 1, c[3]);
		Draw.round(g, mx + 19, my + 11, mx + 19 + (mw - 26) / 2, my + 14, 1, c[4]);
		int by = my + mh - 11, bw = (mw - 13) / 2;
		Draw.round(g, mx + 5, by, mx + 5 + bw, by + 5, Math.min(2, r), Colors.shade(c[5] | 0xFF000000, -0.6f));
		Draw.round(g, mx + 5, by, mx + 5 + bw * 3 / 4, by + 5, Math.min(2, r), c[5]);
		Draw.round(g, mx + 8 + bw, by, mx + 8 + 2 * bw, by + 5, Math.min(2, r), Colors.shade(a, -0.6f));
		Draw.round(g, mx + 8 + bw, by, mx + 8 + bw + bw * 3 / 5, by + 5, Math.min(2, r), a);
		Draw.smoothShapes = sm;
		Draw.textCentered(g, Draw.fit(p.title, w - 8), x + w / 2, y + h - 14, p.active() ? 0xFFFFFFFF : UI_TEXT);
		region(x, y, x + w, y + h, () -> {
			p.apply();
			toast("Стиль: " + p.title);
		}, null);
	}

	// ---------------------------------------------------------------- карточки раздела

	private void drawCards(GuiGraphics g, Category cat) {
		List<SettingsGroup> list = groupsIn(cat.id);
		int acc = accent();
		int cols = cW >= 470 ? 3 : cW >= 290 ? 2 : 1, gap = 8;
		int cw = (cW - gap * (cols - 1)) / cols, ch = 58;
		int start = top - Math.round(scroll), y0 = start;
		if (cat.id.equals("music")) {
			button(g, cX, y0, Math.min(cW, 150), 20, "Открыть плеер", true, () -> minecraft.setScreen(new kz.alish.aurorahud.music.MusicScreen(this)));
			Draw.text(g, Draw.fit("Состояние: " + Music.status(), cW - 162), cX + 160, y0 + 6, UI_DIM);
			y0 += 28;
		}
		if (cat.id.equals("hud")) {
			button(g, cX, y0, 110, 18, "Двигать мышью", true, this::editor);
			button(g, cX + 116, y0, 90, 18, "Включить все", false, () -> all(true));
			button(g, cX + 212, y0, 90, 18, "Выключить все", false, () -> all(false));
			y0 += 26;
		}
		for (int i = 0; i < list.size(); i++) {
			SettingsGroup sg = list.get(i);
			int x = cX + i % cols * (cw + gap), y = y0 + i / cols * (ch + gap);
			if (y + ch < top || y > bottom) continue;
			BoolSetting en = enabledOf(sg);
			boolean on = en == null || en.on();
			card(g, sg.id, x, y, cw, ch, false);
			Draw.round(g, x + 7, y + 7, x + 25, y + 25, 6, on ? Colors.withAlpha(acc, 54) : 0x16FFFFFF);
			Icons.center(g, icon(sg), x + 16, y + 16, 11, on ? acc : UI_DIM);
			Draw.text(g, Draw.fit(sg.title, cw - 34 - (en != null ? 26 : 4)), x + 31, y + 12, on ? 0xFFFFFFFF : UI_DIM);
			var lines = font.split(Draw.ui(sg.description == null ? "" : sg.description), Math.round((cw - 16) / 0.75f));
			for (int k = 0; k < Math.min(2, lines.size()); k++) {
				g.pose().pushMatrix();
				g.pose().translate(x + 8, y + 32 + k * 9);
				g.pose().scale(0.75f, 0.75f);
				g.drawString(font, lines.get(k), 0, 0, Draw.col(UI_DIM), false);
				g.pose().popMatrix();
			}
			region(x, y, x + cw, y + ch, () -> go(category, sg.id), en != null ? en::toggle : null);
			if (en != null) {
				toggle(g, "ct" + sg.id, x + cw - 27, y + 11, en.on());
				region(x + cw - 32, y + 5, x + cw - 3, y + 27, en::toggle, null);
			}
		}
		int rows = (list.size() + cols - 1) / cols;
		contentH = y0 - start + rows * (ch + gap);
	}

	private void all(boolean v) {
		for (HudModule m : hud().modules()) m.enabled.set(v);
	}

	// ---------------------------------------------------------------- просмотр модуля

	private void preview(GuiGraphics g, HudModule m, int x, int y, int w) {
		int h = 118;
		Draw.round(g, x, y, x + w, y + h, 9, 0x50000000);
		Draw.outline(g, x, y, x + w, y + h, 9, UI_LINE);
		HudContext ctx = hud().ctx;
		if (minecraft.player != null && ctx.mc != null && m.positionable()) {
			boolean ed = ctx.editing;
			ctx.editing = true;
			boolean shadow = Draw.textShadow;
			Draw.textShadow = hud().general.textShadow.on();
			g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
			g.pose().pushMatrix();
			try {
				int mw = Math.max(1, m.width(ctx)), mh = Math.max(1, m.height(ctx));
				float k = Math.min(1.6f, Math.min((w - 16f) / mw, (h - 16f) / mh));
				g.pose().translate(x + (w - mw * k) / 2f, y + (h - mh * k) / 2f);
				g.pose().scale(k, k);
				m.render(g, ctx);
			} catch (RuntimeException e) {
				kz.alish.aurorahud.AuroraHud.LOGGER.debug("Просмотр {}", m.id, e);
			}
			g.pose().popMatrix();
			g.disableScissor();
			Draw.alpha = 1f;
			Draw.textShadow = shadow;
			ctx.editing = ed;
		} else Draw.textCentered(g, m.positionable() ? "Просмотр — в игре" : "Эффект на весь экран", x + w / 2, y + h / 2 - 4, UI_DIM);
		button(g, x, y + h + 8, w, 18, "Двигать мышью", false, this::editor);
		wrappedText(g, "Правая кнопка мыши по строке возвращает обычное значение.", x + 2, y + h + 34, w - 4, UI_DIM);
	}

	// ---------------------------------------------------------------- настройки

	private int chip(GuiGraphics g, int x, int y, String label, boolean primary, Runnable r) {
		int w = Draw.width(label) + 18;
		button(g, x, y, w, 18, label, primary, r);
		return x + w + 6;
	}

	private void drawGroup(GuiGraphics g, SettingsGroup grp) {
		int x = cX, w = cW, y = top - Math.round(scroll), start = y;
		int bx = x;
		boolean sure = System.currentTimeMillis() < confirmResetUntil;
		switch (grp.id) {
			case "music" -> {
				bx = chip(g, bx, y, "Открыть плеер", true, () -> minecraft.setScreen(new kz.alish.aurorahud.music.MusicScreen(this)));
			}
			case "perf" -> {
				bx = chip(g, bx, y, "Проверить FPS", true, () -> {
					if (minecraft.level == null) {
						toast("Сначала зайди в мир");
						return;
					}
					var mc = minecraft;
					mc.setScreen(null);
					kz.alish.aurorahud.perf.FpsCheck.start(mc);
				});
				bx = chip(g, bx, y, "Жёсткий пресет", false, () -> toast(kz.alish.aurorahud.perf.VanillaPreset.apply(minecraft, true)));
				bx = chip(g, bx, y, "Сбалансированный", false, () -> toast(kz.alish.aurorahud.perf.VanillaPreset.apply(minecraft, false)));
				if (kz.alish.aurorahud.perf.VanillaPreset.hasBackup()) bx = chip(g, bx, y, "Вернуть", false, () -> toast(kz.alish.aurorahud.perf.VanillaPreset.restore(minecraft)));
			}
			case "build" -> bx = chip(g, bx, y, "Открыть стройку", true, () -> minecraft.setScreen(new kz.alish.aurorahud.schem.BuildScreen()));
			case "stream" -> {
				bx = chip(g, bx, y, "Проверить озвучку", true, () -> {
					kz.alish.aurorahud.stream.Tts.applyVoice();
					kz.alish.aurorahud.stream.Tts.say("Проверка озвучки. Привет, чат!");
				});
				bx = chip(g, bx, y, "Тест чата", false, kz.alish.aurorahud.stream.TwitchChat::test);
				bx = chip(g, bx, y, "Пропустить", false, kz.alish.aurorahud.stream.Tts::skip);
			}
			case "cosmetics" -> {
				bx = chip(g, bx, y, "Картинка на плащ", true, this::pickCape);
				bx = chip(g, bx, y, "Папка плащей", false, () -> {
					try {
						Files.createDirectories(kz.alish.aurorahud.cosmetics.CapeImage.dir());
					} catch (Exception ignored) {
					}
					net.minecraft.util.Util.getPlatform().openPath(kz.alish.aurorahud.cosmetics.CapeImage.dir());
				});
			}
			case "moments" -> bx = chip(g, bx, y, "Папка с метками", false, () -> {
				try {
					Files.createDirectories(kz.alish.aurorahud.stream.Moments.folder());
				} catch (Exception ignored) {
				}
				net.minecraft.util.Util.getPlatform().openPath(kz.alish.aurorahud.stream.Moments.folder());
			});
			case "voice" -> bx = chip(g, bx, y, "Саундборд", true, () -> minecraft.setScreen(new kz.alish.aurorahud.voice.SoundboardScreen()));
			default -> {
			}
		}
		chip(g, bx, y, sure ? "Точно? Ещё раз" : "Сбросить", false, () -> {
			if (System.currentTimeMillis() < confirmResetUntil) {
				grp.resetAll();
				grp.afterLoad();
				confirmResetUntil = 0;
				toast("«" + grp.title + "» — как было");
			} else confirmResetUntil = System.currentTimeMillis() + 2500;
		});
		y += 25;
		String note = switch (grp.id) {
			case "music" -> "Состояние: " + Music.status() + (kz.alish.aurorahud.music.Lyrics.status().isEmpty() ? "" : " · " + kz.alish.aurorahud.music.Lyrics.status());
			case "stream" -> "Twitch: " + kz.alish.aurorahud.stream.TwitchChat.status() + " · Голос: " + kz.alish.aurorahud.stream.Tts.voice();
			case "perf" -> String.format("Мод: %.2f мс на кадр · HUD %.2f · мир %.2f · FPS %d%s", kz.alish.aurorahud.perf.Prof.total(), kz.alish.aurorahud.perf.Prof.ms(0),
					kz.alish.aurorahud.perf.Prof.ms(1), Math.round(kz.alish.aurorahud.perf.PerfFx.fpsAvg()), kz.alish.aurorahud.perf.PerfFx.low() ? " · экономлю" : "");
			case "voice" -> kz.alish.aurorahud.voice.VoiceFx.available ? "" : "Simple Voice Chat не найден — без него раздел не работает.";
			default -> "";
		};
		if (!note.isEmpty()) {
			Draw.text(g, Draw.fit(note, w), x, y, UI_DIM);
			y += 14;
		}

		boolean module = grp instanceof HudModule;
		List<Setting<?>> own = new ArrayList<>(), place = new ArrayList<>();
		for (Setting<?> s : grp.settings) {
			if (s.hidden || !s.visibleIf.getAsBoolean() || s.key.equals("enabled")) continue;
			(module && PLACE.contains(s.key) ? place : own).add(s);
		}
		y = block(g, own, x, y, w, "own");
		if (!place.isEmpty()) {
			y = caption(g, "Место и показ", y + 4);
			y = block(g, place, x, y, w, "place");
		}
		contentH = y - start + 6;
	}

	private int block(GuiGraphics g, List<Setting<?>> list, int x, int y, int w, String key) {
		if (list.isEmpty()) return y;
		int h = Math.round(glide("block" + key + openGroupId, blockH.getOrDefault(key + openGroupId, list.size() * 22 + 6), 25));
		Draw.round(g, x, y, x + w, y + h, 9, UI_CARD);
		Draw.outline(g, x, y, x + w, y + h, 9, UI_LINE);
		int cy = y + 3;
		for (int i = 0; i < list.size(); i++) {
			if (i > 0) Draw.rect(g, x + 9, cy, x + w - 9, cy + 1, 0x0EFFFFFF);
			cy = row(g, list.get(i), x + 9, cy, w - 18);
		}
		blockH.put(key + openGroupId, cy + 3 - y);
		return cy + 11;
	}

	private final Map<String, Integer> blockH = new HashMap<>();

	private void drawSearch(GuiGraphics g) {
		String q = query.toLowerCase(Locale.ROOT).trim();
		int x = cX, w = cW, y = top - Math.round(scroll), start = y, found = 0;
		for (SettingsGroup grp : hud().groups()) {
			boolean gm = grp.title.toLowerCase(Locale.ROOT).contains(q);
			List<Setting<?>> hits = new ArrayList<>();
			for (Setting<?> s : grp.settings) {
				if (s.hidden || !s.visibleIf.getAsBoolean()) continue;
				if (gm || s.label.toLowerCase(Locale.ROOT).contains(q) || s.hint != null && s.hint.toLowerCase(Locale.ROOT).contains(q)) hits.add(s);
			}
			if (hits.isEmpty()) continue;
			if (gm && hits.size() > 5) hits = hits.subList(0, 5);
			float hv = anim("s" + grp.id, hovered(x, y, x + w, y + 18), 14);
			Icons.draw(g, icon(grp), x + 2, y + 4, 10, accent());
			Draw.bold(g, grp.title, x + 17, y + 5, 1f, Colors.lerp(UI_TEXT, 0xFFFFFFFF, hv), false);
			Draw.textRight(g, "открыть", x + w - 12, y + 5, Colors.lerp(UI_DIM, accent(), hv));
			Icons.draw(g, "right", x + w - 11, y + 4, 10, Colors.lerp(UI_DIM, accent(), hv));
			region(x, y, x + w, y + 18, () -> go(categoryOf(grp.id), grp.id), null);
			y = block(g, hits, x, y + 19, w, "search" + grp.id);
			found += hits.size();
		}
		if (found == 0) {
			Icons.center(g, "search", cX + cW / 2f, top + 50, 24, UI_DIM);
			Draw.textCentered(g, "По запросу «" + query + "» ничего нет", cX + cW / 2, top + 72, UI_DIM);
		}
		contentH = y - start + 4;
	}

	private int row(GuiGraphics g, Setting<?> s, int x, int y, int w) {
		int h = 22;
		boolean vis = y + h > top && y < bottom;
		boolean inView = mouseY >= top && mouseY < bottom && drop == null;
		float hv = vis ? anim("w" + s.key + s.label, inView && hovered(x - 5, y, x + w + 5, y + h), 16) : 0;
		if (hv > 0.02f) Draw.round(g, x - 5, y + 1, x + w + 5, y + h - 1, 6, Colors.withAlpha(0xFFFFFF, Math.round(14 * hv)));
		int cw = Math.min(150, Math.max(96, w * 2 / 5));
		int lm = s instanceof BoolSetting ? w - 34 : w - cw - 12;
		String shown = Draw.fit(s.label, lm - (s.hint != null ? 10 : 0));
		int ty = y + 7, cy = y + h / 2;
		if (vis) {
			Draw.text(g, shown, x, ty, Colors.lerp(UI_TEXT, 0xFFFFFFFF, hv));
			if (s.hint != null) Icons.draw(g, "info", x + Draw.width(shown) + 4, ty, 8, Colors.withAlpha(UI_DIM, 150));
			if (inView) tooltipRegion(x, y, x + lm, y + h, s.hint != null ? s.hint : shown.equals(s.label) ? null : s.label);
		}
		int cx = x + w - cw, vw = 42;
		if (s instanceof BoolSetting b) {
			if (vis) {
				toggle(g, "v" + s.key + s.label, x + w - 19, cy - 5, b.on());
				region(x - 5, y, x + w + 5, y + h, b::toggle, b::reset);
			}
		} else if (s instanceof IntSetting is) {
			if (vis) {
				float t = (is.i() - is.min) / (float) Math.max(1, is.max - is.min);
				region(x, y, x + w, y + h, null, is::reset);
				slider(g, cx, cy, cw - vw - 6, t, v -> is.set(Math.round(is.min + v * (is.max - is.min))));
				value(g, is.display(), x + w - vw, y, vw, h, () -> is.set(is.i() + 1), () -> is.set(is.i() - 1));
			}
		} else if (s instanceof FloatSetting fs) {
			if (vis) {
				float t = (fs.f() - fs.min) / Math.max(0.0001f, fs.max - fs.min);
				region(x, y, x + w, y + h, null, fs::reset);
				slider(g, cx, cy, cw - vw - 6, t, v -> fs.set(fs.min + v * (fs.max - fs.min)));
				value(g, fs.display(), x + w - vw, y, vw, h, () -> fs.set(fs.f() + fs.step), () -> fs.set(fs.f() - fs.step));
			}
		} else if (s instanceof EnumSetting<?> es) {
			if (vis) {
				boolean open = drop == es;
				Draw.round(g, cx, cy - 8, x + w, cy + 8, 6, open ? Colors.withAlpha(accent(), 0x44) : 0x18FFFFFF);
				Draw.outline(g, cx, cy - 8, x + w, cy + 8, 6, open || hv > 0.5f ? Colors.withAlpha(accent(), 0x90) : UI_LINE);
				Draw.text(g, Draw.fit(es.e().label(), cw - 24), cx + 7, cy - 4, 0xFFFFFFFF);
				Icons.draw(g, "down", x + w - 14, cy - 5, 10, UI_DIM);
				region(x - 5, y, x + w + 5, y + h, () -> {
					drop = open ? null : es;
					dropX = cx;
					dropY = cy + 10;
					dropW = cw;
				}, es::reset);
			}
		} else if (s instanceof TextSetting ts) {
			if (vis) {
				Draw.round(g, cx, cy - 8, x + w, cy + 8, 6, 0x18FFFFFF);
				Draw.outline(g, cx, cy - 8, x + w, cy + 8, 6, hv > 0.5f ? Colors.withAlpha(accent(), 0x90) : UI_LINE);
				String v = ts.s().isEmpty() ? "пусто" : ts.s().replace('&', '§');
				Draw.text(g, Draw.fit(v, cw - 12), cx + 6, cy - 4, ts.s().isEmpty() ? UI_DIM : UI_TEXT);
				region(x - 5, y, x + w + 5, y + h, () -> minecraft.setScreen(new TextInputScreen(this, ts)), ts::reset);
			}
		} else if (s instanceof ColorSetting cs) {
			int col = cs.c();
			if (vis) {
				int sx = x + w - 34;
				checker(g, sx, cy - 6, 34, 12);
				Draw.round(g, sx, cy - 6, x + w, cy + 6, 4, col);
				Draw.outline(g, sx, cy - 6, x + w, cy + 6, 4, openColor == cs ? 0xFFFFFFFF : 0x50FFFFFF);
				Draw.textRight(g, cs.followsTheme() ? "из темы" : String.format("#%06X", col & 0xFFFFFF), sx - 6, cy - 4, cs.followsTheme() ? accent() : UI_DIM);
				region(x - 5, y, x + w + 5, y + h, () -> {
					openColor = openColor == cs ? null : cs;
					pickerHue = Colors.toHsv(cs.c())[0];
				}, cs::reset);
			}
			if (openColor == cs) return picker(g, cs, x, y + h, w);
		}
		return y + h;
	}

	private void value(GuiGraphics g, String v, int x, int y, int w, int h, Runnable up, Runnable down) {
		boolean hov = hovered(x, y, x + w, y + h);
		Draw.round(g, x, y + 4, x + w, y + h - 4, 5, hov ? Colors.withAlpha(accent(), 0x40) : 0x14FFFFFF);
		int tw = Draw.width(v);
		float k = tw > w - 4 ? (w - 4f) / tw : 1;
		Draw.textScaled(g, v, x + w / 2f, y + h / 2f - 4 * k, k, 0xFFFFFFFF, true);
		region(x, y, x + w, y + h, up, down);
		tooltipRegion(x, y, x + w, y + h, "Левая кнопка — больше, правая — меньше");
	}

	private static void checker(GuiGraphics g, int x, int y, int w, int h) {
		Draw.round(g, x, y, x + w, y + h, 4, 0xFF6A6A6A);
		for (int i = 0; i < w / 6; i++) Draw.rect(g, x + 3 + i * 6, y + (i % 2) * h / 2, x + 6 + i * 6, y + (i % 2) * h / 2 + h / 2, 0xFF9A9A9A);
	}

	private void drawDrop(GuiGraphics g) {
		var vals = drop.values();
		int rh = 17, h = vals.length * rh + 6, w = Math.max(dropW, 90);
		for (var v : vals) w = Math.max(w, Draw.width(v.label()) + 30);
		int x = Math.min(dropX, wx + ww - w - 8), y = dropY + h > wy + wh - 6 ? Math.max(wy + 6, dropY - 20 - h) : dropY;
		region(0, 0, width, height, () -> drop = null, () -> drop = null);
		Shapes.glow(g, x + 4, y + 6, x + w - 4, y + h, 14, 0xC0000000);
		Draw.round(g, x, y, x + w, y + h, 8, UI_BG2);
		Draw.outline(g, x, y, x + w, y + h, 8, Colors.withAlpha(accent(), 0x80));
		EnumSetting<?> es = drop;
		for (int i = 0; i < vals.length; i++) {
			int ry = y + 3 + i * rh;
			boolean sel = es.e() == vals[i], hv = hovered(x + 3, ry, x + w - 3, ry + rh);
			if (hv || sel) Draw.round(g, x + 3, ry, x + w - 3, ry + rh, 5, hv ? Colors.withAlpha(accent(), 0x50) : 0x16FFFFFF);
			Draw.text(g, vals[i].label(), x + 9, ry + 4, sel || hv ? 0xFFFFFFFF : UI_TEXT);
			if (sel) Icons.draw(g, "check", x + w - 16, ry + 3, 10, accent());
			int k = i;
			region(x + 3, ry, x + w - 3, ry + rh, () -> {
				es.cycle(k - es.e().ordinal());
				drop = null;
			}, null);
		}
	}

	/** Палитра: квадрат насыщенности и яркости, оттенок, прозрачность. */
	private int picker(GuiGraphics g, ColorSetting cs, int x, int y, int w) {
		int col = cs.c(), a = Colors.a(col);
		float[] hsv = Colors.toHsv(col);
		if (pickerHue < 0) pickerHue = hsv[0];
		y += 2;
		if (cs.themeSlot != null) {
			Draw.text(g, "Брать цвет из темы", x + 4, y + 3, UI_TEXT);
			toggle(g, "follow", x + w - 19, y + 2, cs.followsTheme());
			region(x, y, x + w, y + 14, () -> cs.setFollowTheme(!cs.followsTheme()), null);
			y += 18;
		}
		int sw = Math.min(150, w * 2 / 5), sh = 66;
		for (int i = 0; i < sw; i += 2)
			g.fillGradient(x + i, y, Math.min(x + sw, x + i + 2), y + sh, Draw.col(0xFF000000 | Colors.hsv(pickerHue, i / (float) sw, 1)), Draw.col(0xFF000000));
		Draw.disc(g, x + hsv[1] * sw, y + (1 - hsv[2]) * sh, 4.5f, 0xFFFFFFFF);
		Draw.disc(g, x + hsv[1] * sw, y + (1 - hsv[2]) * sh, 3.2f, col | 0xFF000000);
		int fy = y;
		dragRegion(x, y, x + sw, y + sh, mx -> cs.setCustom(Colors.withAlpha(Colors.hsv(pickerHue, clamp((float) (mx - x) / sw),
				Math.max(0.02f, 1 - clamp((mouseY - fy) / (float) sh))), Colors.a(cs.c()))));
		int rx = x + sw + 12, rw = w - sw - 14;
		Draw.text(g, "Оттенок", rx, y, UI_DIM);
		for (int i = 0; i < rw; i += 2) Draw.rect(g, rx + i, y + 11, Math.min(rx + rw, rx + i + 2), y + 17, 0xFF000000 | Colors.hsv(i / (float) rw, 1, 1));
		Draw.disc(g, rx + pickerHue * rw, y + 14, 4.5f, 0xFFFFFFFF);
		dragRegion(rx - 3, y + 8, rx + rw + 3, y + 20, mx -> {
			pickerHue = Math.min(0.999f, clamp((float) (mx - rx) / rw));
			float[] c = Colors.toHsv(cs.c());
			cs.setCustom(Colors.withAlpha(Colors.hsv(pickerHue, Math.max(c[1], 0.05f), Math.max(c[2], 0.1f)), Colors.a(cs.c())));
		});
		Draw.text(g, "Непрозрачность  " + Math.round(a / 2.55f) + "%", rx, y + 24, UI_DIM);
		Draw.gradientH(g, rx, y + 35, rx + rw, y + 41, Colors.withAlpha(col, 0), Colors.withAlpha(col, 255));
		Draw.outline(g, rx, y + 35, rx + rw, y + 41, 2, 0x30FFFFFF);
		Draw.disc(g, rx + a / 255f * rw, y + 38, 4.5f, 0xFFFFFFFF);
		dragRegion(rx - 3, y + 32, rx + rw + 3, y + 44, mx -> cs.setCustom(Colors.withAlpha(cs.c(), Math.round(clamp((float) (mx - rx) / rw) * 255))));
		Theme.Slot[] sl = {Theme.Slot.ACCENT, Theme.Slot.HEALTH, Theme.Slot.ABSORB, Theme.Slot.GOOD, Theme.Slot.AIR, Theme.Slot.XP, Theme.Slot.TEXT};
		int qx = rx + 5;
		for (Theme.Slot s : sl) {
			if (qx + 6 > rx + rw) break;
			int c = Theme.get(s) | 0xFF000000;
			boolean hv = hovered(qx - 5, y + 51, qx + 6, y + 62);
			Draw.disc(g, qx, y + 57, hv ? 6 : 5, c);
			region(qx - 5, y + 51, qx + 6, y + 62, () -> {
				cs.setCustom(c);
				pickerHue = Colors.toHsv(c)[0];
			}, null);
			tooltipRegion(qx - 5, y + 51, qx + 6, y + 62, s.label);
			qx += 15;
		}
		return y + sh + 8;
	}

	private static float clamp(float v) {
		return Math.max(0, Math.min(1, v));
	}

	// ---------------------------------------------------------------- профили

	private void drawProfiles(GuiGraphics g) {
		int x = cX, w = cW, y = top - Math.round(scroll), start = y;
		y += wrappedText(g, "Разные наборы для боя, стройки и стрима. Клавиша F6 переключает их по кругу, а изменения остаются в том профиле, который включён.", x, y, w, UI_DIM) + 6;
		DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault());
		if (java.util.stream.IntStream.rangeClosed(1, HudManager.PROFILE_SLOTS).noneMatch(i -> Files.exists(hud().profileFile(i)))) {
			button(g, x, y, w, 20, "Создать готовые наборы: PvP, Стройка, Стрим", true, () -> {
				hud().readyProfiles();
				toast("Готово. Переключай клавишей F6");
			});
			y += 28;
		}
		int act = hud().activeProfile();
		for (int i = act == 0 && !Files.exists(hud().profileFile(0)) ? 1 : 0; i <= HudManager.PROFILE_SLOTS; i++) {
			int slot = i;
			Path f = hud().profileFile(i);
			boolean ex = Files.exists(f);
			String info = "пусто";
			if (ex) {
				try {
					info = "сохранён " + fmt.format(Files.getLastModifiedTime(f).toInstant());
				} catch (Exception e) {
					info = "сохранён";
				}
			}
			card(g, "pr" + i, x, y, w, 28, false);
			Icons.center(g, "profiles", x + 15, y + 14, 12, ex ? accent() : UI_DIM);
			boolean cur = act == slot;
			if (cur) info = "сейчас включён";
			Draw.text(g, Draw.fit(hud().profileName(i), w - 240), x + 28, y + 6, cur ? accent() : UI_TEXT);
			if (ex) region(x, y, x + 26 + Draw.width(hud().profileName(i)) + 10, y + 28, () -> minecraft.setScreen(new TextInputScreen(this, "Название профиля", hud().profileName(slot), 24, t -> hud().renameProfile(slot, t))), null);
			Draw.textScaled(g, info, x + 28, y + 17, 0.75f, UI_DIM, false);
			button(g, x + w - 76, y + 5, 70, 18, "Сохранить", false, () -> toast(hud().saveProfile(slot) ? "Сохранено: " + hud().profileName(slot) : "Не удалось сохранить"));
			if (ex && !cur) button(g, x + w - 152, y + 5, 70, 18, "Включить", true, () -> toast(hud().switchProfile(slot) ? "Включён: " + hud().profileName(slot) : "Файл повреждён"));
			y += 34;
		}
		y = caption(g, "Поделиться", y + 4);
		int half = (w - 8) / 2;
		button(g, x, y, half, 20, "Скопировать настройки", false, () -> {
			minecraft.keyboardHandler.setClipboard(hud().exportString());
			toast("Скопировано — отправь другу");
		});
		button(g, x + half + 8, y, half, 20, "Вставить настройки", false, () ->
				toast(hud().importString(minecraft.keyboardHandler.getClipboard()) ? "Настройки применены" : "В буфере нет настроек Aurora"));
		y += 28;
		Path old = hud().dataDir().resolve("backup-1.x.json");
		if (Files.exists(old)) {
			button(g, x, y, w, 20, "Вернуть настройки из версии 1", false, () -> {
				try {
					toast(hud().importString(Files.readString(old)) ? "Прежние настройки вернулись" : "Файл повреждён");
				} catch (Exception e) {
					toast("Не получилось прочитать файл");
				}
			});
			y += 28;
		}
		button(g, x, y, w, 20, System.currentTimeMillis() < confirmResetUntil ? "Точно сбросить всё? Нажми ещё раз" : "Сбросить всё", false, () -> {
			if (System.currentTimeMillis() < confirmResetUntil) {
				hud().resetEverything();
				confirmResetUntil = 0;
				toast("Все настройки сброшены");
			} else confirmResetUntil = System.currentTimeMillis() + 2500;
		});
		contentH = y + 26 - start;
	}

	// ---------------------------------------------------------------- плащ

	private void pickCape() {
		new Thread(() -> {
			String f = kz.alish.aurorahud.cosmetics.CapeImage.pickFile();
			minecraft.execute(() -> {
				if (f == null) return;
				if (f.startsWith("\0")) toast("Перетащи картинку прямо в это окно");
				else applyCape(Path.of(f));
			});
		}, "Aurora cape picker").start();
	}

	private void applyCape(Path p) {
		var cs = kz.alish.aurorahud.cosmetics.CosmeticsFx.settings;
		String err = kz.alish.aurorahud.cosmetics.CapeImage.importImage(p, cs.capeFit.e());
		if (err != null) {
			toast(err);
			return;
		}
		cs.cape.set(kz.alish.aurorahud.cosmetics.CosmeticsSettings.Cape.CUSTOM);
		hud().save();
		toast("Картинка на плаще. Смотри в F5");
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		for (Path p : files)
			if (kz.alish.aurorahud.cosmetics.CapeImage.isImage(p)) {
				applyCape(p);
				return;
			}
		toast("Нужна картинка: PNG, JPG, BMP или GIF");
	}

	// ---------------------------------------------------------------- мышь

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		// клики по прокрученному содержимому за пределами окна не считаются
		if (drop == null && e.x() >= cX - 5 && e.x() < cX + cW + 5 && (e.y() >= bottom && e.y() < wy + wh || e.y() >= wy + 36 && e.y() < top - 2)) return true;
		return super.mouseClicked(e, dbl);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (drop != null) {
			drop = null;
			return true;
		}
		if (mx >= cX - 5 && mx < wx + ww && my >= top && my < bottom) {
			scrollTo -= (float) v * 34;
			return true;
		}
		return super.mouseScrolled(mx, my, h, v);
	}
}
