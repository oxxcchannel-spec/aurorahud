package kz.alish.aurorahud.voice;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Icons;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.List;

/** Панель звуков: онлайн с Myinstants, избранное и свои файлы. Звук слышат все рядом через голосовой чат. */
public class SoundboardScreen extends UiScreen {
	private record Tab(String id, String title) {
	}

	private static final List<Tab> TABS = List.of(new Tab("fav", "★ Избранное"), new Tab("", "Популярное"), new Tab("/memes", "Мемы"), new Tab("/tiktok%20trends", "TikTok"), new Tab("/games", "Игры"),
			new Tab("/reactions", "Реакции"), new Tab("/sound%20effects", "Эффекты"), new Tab("/movies", "Кино"), new Tab("files", "Мои файлы"));
	private static String tab = null;
	private static String query = "";

	private final Screen parent;
	private EditBox search;
	private long typedAt;
	private String asked = query;
	private float scroll, scrollTo;
	private int contentH, wx, wy, ww, wh, top, bottom;
	private List<Path> files;
	private long refreshed;
	private String loading, toast;
	private long toastUntil;

	public SoundboardScreen() {
		this(null);
	}

	public SoundboardScreen(Screen parent) {
		super(Component.literal("Звуки"));
		this.parent = parent;
		if (tab == null) tab = OnlineSounds.favorites().isEmpty() ? "" : "fav";
	}

	/** Для проверок. */
	public static void open(String t, String q) {
		tab = t;
		query = q;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		HudManager.get().save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	protected void init() {
		super.init();
		minecraft.textInputManager().onTextInputFocusChange(this, true);
		search = new EditBox(font, 0, 0, 130, 12, Component.literal("Поиск"));
		search.setBordered(false);
		search.setHint(Draw.ui("Найти звук: смех, bruh…"));
		search.setMaxLength(50);
		search.setValue(query);
		search.setResponder(v -> {
			query = v;
			typedAt = System.currentTimeMillis();
		});
		addRenderableWidget(search);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		glassBackground(g, mx, my, partial);
	}

	private void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 2600;
	}

	private void play(OnlineSounds.Item i, boolean solo) {
		loading = i.path();
		OnlineSounds.load(i, p -> {
			// пока качалось, могли нажать другой звук
			if (!i.path().equals(loading)) return;
			loading = null;
			if (minecraft.gui.screen() == this) VoiceFx.play(p, i.name(), solo);
		}, e -> {
			if (i.path().equals(loading)) loading = null;
			toast(e);
		});
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		int acc = accent();
		ww = Math.min(width - 16, 620);
		wh = Math.min(height - 14, 380);
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
		window(g, wx, wy, wx + ww, wy + wh, acc);
		if (parent != null) iconButton(g, "back", wx + 18, wy + 22, 9, false, UI_TEXT, "Назад (Esc)", this::onClose);
		else Icons.center(g, "volume", wx + 20, wy + 22, 14, acc);
		Draw.bold(g, "Звуки", wx + 34, wy + 11, 1.35f, 0xFFFFFFFF, false);
		boolean ok = VoiceFx.available;
		int searchW = Math.min(190, ww / 3);
		Draw.textScaled(g, Draw.fit(ok ? "Нажал — слышат все рядом. Правая кнопка — только ты" : "Без Simple Voice Chat звук слышишь только ты", Math.round((ww - searchW - 90) / 0.78f)), wx + 34, wy + 26, 0.78f, ok ? UI_DIM : 0xFFFFB060, false);
		// поиск
		int sx = wx + ww - searchW - 40;
		boolean focus = search.isFocused();
		Draw.round(g, sx, wy + 13, sx + searchW, wy + 31, 9, focus ? 0x2CFFFFFF : 0x18FFFFFF);
		Draw.outline(g, sx, wy + 13, sx + searchW, wy + 31, 9, focus ? Colors.withAlpha(acc, 0xB0) : UI_LINE);
		Icons.draw(g, "search", sx + 6, wy + 17, 10, UI_DIM);
		search.setX(sx + 20);
		search.setY(wy + 18);
		search.setWidth(searchW - 40);
		if (!query.isEmpty()) iconButton(g, "close", sx + searchW - 11, wy + 22, 7, false, UI_DIM, "Очистить", () -> search.setValue(""));
		iconButton(g, "close", wx + ww - 20, wy + 22, 9, false, UI_TEXT, "Закрыть", () -> minecraft.gui.setScreen(null));
		// поиск уходит на сайт, когда печатать перестали
		if (!asked.equals(query) && System.currentTimeMillis() - typedAt > 450) {
			asked = query;
			scroll = scrollTo = 0;
		}
		boolean searching = !asked.isBlank();
		int x = wx + 12, y = wy + 42;
		for (Tab t : TABS) {
			int w = Draw.width(t.title) + 14;
			if (x + w > wx + ww - 12) {
				x = wx + 12;
				y += 20;
			}
			boolean on = !searching && t.id.equals(tab);
			float hv = anim("tab" + t.id, hovered(x, y, x + w, y + 16), 14);
			Draw.round(g, x, y, x + w, y + 16, 8, on ? Colors.shade(acc, -0.3f) : Colors.lerp(0x14FFFFFF, 0x30FFFFFF, hv));
			Draw.textCentered(g, t.title, x + w / 2, y + 4, on ? 0xFFFFFFFF : UI_TEXT);
			region(x, y, x + w, y + 16, () -> {
				tab = t.id;
				search.setValue("");
				asked = "";
				scroll = scrollTo = 0;
			}, null);
			x += w + 5;
		}
		top = y + 22;
		bottom = wy + wh - 40;
		scrollTo = Math.max(0, Math.min(scrollTo, Math.max(0, contentH - (bottom - top))));
		scroll = kz.alish.aurorahud.render.Anim.approach(scroll, scrollTo, 18, dt);
		g.enableScissor(wx + 6, top - 2, wx + ww - 6, bottom);
		if (!searching && tab.equals("files")) files(g);
		else if (!searching && tab.equals("fav")) {
			List<OnlineSounds.Item> l = OnlineSounds.favorites();
			if (l.isEmpty()) empty(g, "star", "Здесь пока пусто", "Нажми звёздочку у звука — он останется тут и будет играть даже без интернета");
			grid(g, List.copyOf(l), true);
		} else {
			OnlineSounds.Feed f = OnlineSounds.feed(searching ? asked.strip().toLowerCase() : tab);
			grid(g, f.items, false);
			if (f.items.isEmpty()) {
				if (f.error != null) {
					empty(g, "warn", f.error, "Проверь интернет и попробуй ещё раз");
					button(g, wx + ww / 2 - 45, top + 84, 90, 18, "Ещё раз", true, () -> OnlineSounds.retry(f));
				} else if (f.loading) empty(g, "volume", "Загружаю…", "");
				else empty(g, "search", "Ничего не нашлось", "Попробуй короче или по-английски");
			} else if (!f.done && f.error == null && scrollTo + (bottom - top) > contentH - 70) OnlineSounds.more(f);
		}
		g.disableScissor();
		int view = bottom - top;
		if (contentH > view) {
			int th = Math.max(22, view * view / contentH), ty = top + Math.round((view - th) * (scroll / Math.max(1f, contentH - view)));
			Draw.round(g, wx + ww - 9, ty, wx + ww - 6, ty + th, 1, 0x50FFFFFF);
		}
		footer(g, acc);
		if (toast != null && System.currentTimeMillis() < toastUntil) {
			int tw = Draw.width(toast) + 24, tx = wx + (ww - tw) / 2, ty = bottom - 26;
			Draw.round(g, tx, ty, tx + tw, ty + 20, 10, UI_BG2);
			Draw.outline(g, tx, ty, tx + tw, ty + 20, 10, Colors.withAlpha(acc, 0xA0));
			Draw.text(g, toast, tx + 12, ty + 6, 0xFFFFFFFF);
		}
	}

	private void empty(GuiGraphicsExtractor g, String icon, String a, String b) {
		contentH = 0;
		Icons.center(g, icon, wx + ww / 2f, top + 34, 22, UI_DIM);
		Draw.textCentered(g, a, wx + ww / 2, top + 54, UI_TEXT);
		Draw.textScaled(g, b, wx + ww / 2f, top + 68, 0.8f, UI_DIM, true);
	}

	/** Клетка со звуком. Возвращает, видна ли она. */
	private boolean cell(GuiGraphicsExtractor g, String key, int x, int y, int w, String name, int color, boolean now, boolean busy, Runnable left, Runnable right) {
		int h = 30;
		if (y + h < top || y > bottom) return false;
		boolean in = mouseY >= top && mouseY < bottom;
		float hv = anim("c" + key, in && hovered(x, y, x + w, y + h), 14);
		Draw.round(g, x, y, x + w, y + h, 8, now ? Colors.withAlpha(accent(), 0x46) : Colors.lerp(UI_CARD, Colors.withAlpha(accent(), 0x34), hv));
		Draw.outline(g, x, y, x + w, y + h, 8, now ? Colors.withAlpha(accent(), 0xD0) : Colors.lerp(UI_LINE, Colors.withAlpha(accent(), 0x90), hv));
		// кнопка как на сайте: цветная, вдавливается
		float cy = y + 15 + (now ? 1 : 0);
		Draw.disc(g, x + 16, cy + 1.5f, 9, Colors.shade(color, -0.45f));
		Draw.disc(g, x + 16, now ? cy + 1 : cy, 9, Colors.lerp(color, 0xFFFFFFFF, 0.18f * hv));
		if (busy) Draw.textCentered(g, "…", x + 16, y + 9, 0xFFFFFFFF);
		else Icons.center(g, now ? "pause" : "play", x + 16 + (now ? 0 : 0.5f), cy, 8, 0xE0FFFFFF);
		var lines = font.split(Draw.ui(name), Math.round((w - 48) / 0.85f));
		int n = Math.min(2, lines.size());
		for (int k = 0; k < n; k++) {
			g.pose().pushMatrix();
			g.pose().translate(x + 30, y + 15 - n * 4.5f + k * 9);
			g.pose().scale(0.85f, 0.85f);
			g.text(font, lines.get(k), 0, 0, Draw.col(now ? 0xFFFFFFFF : UI_TEXT), false);
			g.pose().popMatrix();
		}
		if (in) {
			region(x, Math.max(top, y), x + w, Math.min(bottom, y + h), left, right);
			if (lines.size() > 2) tooltipRegion(x, y, x + w, y + h, name);
		}
		return true;
	}

	private void grid(GuiGraphicsExtractor g, List<OnlineSounds.Item> l, boolean numbers) {
		if (l.isEmpty()) return;
		int gap = 6, cols = Math.max(2, (ww - 24) / 145), w = (ww - 24 - gap * (cols - 1)) / cols, y0 = top - Math.round(scroll);
		for (int i = 0; i < l.size(); i++) {
			OnlineSounds.Item s = l.get(i);
			int x = wx + 12 + i % cols * (w + gap), y = y0 + i / cols * 36;
			boolean now = s.name().equals(VoiceFx.playingName);
			if (!cell(g, s.path(), x, y, w, (numbers && i < 9 ? i + 1 + ". " : "") + s.name(), s.color(), now, s.path().equals(loading), () -> {
				if (now) VoiceFx.stop();
				else play(s, false);
			}, () -> play(s, true))) continue;
			boolean fav = OnlineSounds.favorite(s), in = mouseY >= top && mouseY < bottom;
			Icons.center(g, "star", x + w - 11, y + 15, 10, fav ? 0xFFFFC83A : in && hovered(x + w - 20, y, x + w, y + 30) ? 0xFFFFFFFF : 0x50FFFFFF);
			if (in) {
				region(x + w - 21, Math.max(top, y), x + w, Math.min(bottom, y + 30), () -> OnlineSounds.toggleFavorite(s), null);
				tooltipRegion(x + w - 21, y, x + w, y + 30, fav ? "Убрать из избранного" : "В избранное");
			}
		}
		contentH = (l.size() + cols - 1) / cols * 36;
	}

	private void files(GuiGraphicsExtractor g) {
		if (files == null || System.currentTimeMillis() - refreshed > 2000) {
			files = VoiceFx.soundFiles();
			refreshed = System.currentTimeMillis();
		}
		int y0 = top - Math.round(scroll);
		button(g, wx + 12, y0, 130, 18, "Открыть папку", false, () -> com.mojang.blaze3d.Blaze3D.openPath(VoiceFx.folder()));
		Draw.textScaled(g, "Положи туда MP3 или WAV — они появятся здесь", wx + 150, y0 + 6, 0.8f, UI_DIM, false);
		int gap = 6, cols = Math.max(2, (ww - 24) / 145), w = (ww - 24 - gap * (cols - 1)) / cols;
		for (int i = 0; i < files.size(); i++) {
			Path f = files.get(i);
			String n = VoiceFx.displayName(f);
			boolean now = n.equals(VoiceFx.playingName);
			cell(g, "f" + n, wx + 12 + i % cols * (w + gap), y0 + 26 + i / cols * 36, w, n, 0xFF000000 | java.awt.Color.HSBtoRGB((n.hashCode() & 255) / 255f, 0.65f, 0.85f), now, false, () -> {
				if (now) VoiceFx.stop();
				else VoiceFx.play(f, n, false);
			}, () -> VoiceFx.play(f, n, true));
		}
		contentH = 26 + (files.size() + cols - 1) / cols * 36;
	}

	private void footer(GuiGraphicsExtractor g, int acc) {
		int y = wy + wh - 32;
		Draw.rect(g, wx + 12, y - 4, wx + ww - 12, y - 3, 0x18FFFFFF);
		String now = VoiceFx.playingName;
		button(g, wx + 12, y + 3, 56, 18, "Стоп", now != null, () -> {
			loading = null;
			VoiceFx.stop();
		});
		int vw = Math.min(150, (ww - 180) / 3);
		Draw.text(g, Draw.fit(now == null ? "Ничего не играет" : now, ww - 100 - vw * 2 - 30), wx + 76, y + 8, now == null ? UI_DIM : 0xFFFFFFFF);
		VoiceSettings s = VoiceFx.settings;
		if (s == null) return;
		volume(g, "Друзьям", s.soundboardVolume, wx + ww - 12 - vw * 2 - 14, y, vw);
		volume(g, "Мне", s.sbLocalVolume, wx + ww - 12 - vw, y, vw);
	}

	private void volume(GuiGraphicsExtractor g, String name, FloatSetting f, int x, int y, int w) {
		Draw.textScaled(g, name, x, y + 1, 0.8f, UI_DIM, false);
		Draw.textScaled(g, f.display(), x + w - Draw.width(f.display()) * 0.8f, y + 1, 0.8f, UI_TEXT, false);
		slider(g, x, y + 16, w, (f.f() - f.min) / (f.max - f.min), v -> f.set(f.min + v * (f.max - f.min)));
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scrollTo -= (float) v * 40;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.isEscape() && !query.isEmpty()) {
			search.setValue("");
			return true;
		}
		// 1–9 — избранные звуки
		int n = e.key() - InputConstants.KEY_1;
		if (!search.isFocused() && n >= 0 && n < 9) {
			if (n < OnlineSounds.favorites().size()) play(OnlineSounds.favorites().get(n), false);
			return true;
		}
		return super.keyPressed(e);
	}

	/** Можно просто начать печатать — это поиск. */
	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!search.isFocused() && e.isAllowedChatCharacter() && !Character.isDigit(e.codepoint()) && e.codepoint() != ' ') setFocused(search);
		return super.charTyped(e);
	}
}
