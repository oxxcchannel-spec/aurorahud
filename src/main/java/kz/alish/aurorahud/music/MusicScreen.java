package kz.alish.aurorahud.music;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.gui.ConfigScreen;
import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Icons;
import kz.alish.aurorahud.render.Shapes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Большой плеер: обложка, управление и весь текст песни. Клик по строке перематывает туда. */
public class MusicScreen extends UiScreen {
	private final Screen parent;
	private float scroll;
	private float manual;
	private long manualUntil;
	private Float dragPos;

	public MusicScreen(Screen parent) {
		super(Component.literal("Музыка"));
		this.parent = parent;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		glassBackground(g, mx, my, partial);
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
	protected void onDragEnd() {
		if (dragPos != null) Music.seek(Math.round(dragPos * Music.duration()));
		dragPos = null;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		int ww = Math.min(width - 20, 620), wh = Math.min(height - 16, 340), wx = (width - ww) / 2, wy = (height - wh) / 2;
		int acc = tint = Music.color();
		window(g, wx, wy, wx + ww, wy + wh, acc);
		Shapes.glow(g, wx + 40, wy + 40, wx + ww / 3, wy + wh / 2, 60, Colors.withAlpha(acc, 34 + Math.round(40 * Beat.pulse())));
		iconButton(g, "close", wx + ww - 17, wy + 17, 9, false, UI_TEXT, "Закрыть", this::onClose);
		iconButton(g, "general", wx + ww - 39, wy + 17, 9, false, UI_TEXT, "Все настройки музыки", () -> minecraft.gui.setScreen(new ConfigScreen(this, "music")));

		Music.Track t = Music.track();
		int lw = Math.max(150, Math.min(210, ww * 2 / 5)), lx = wx + 18;
		int cs = Math.min(lw - 30, wh - 190), cx = lx + (lw - cs) / 2, cy = wy + 20;
		Shapes.glow(g, cx + 6, cy + 12, cx + cs - 6, cy + cs + 4, 16, 0x90000000);
		MusicModule.coverArt(g, cx, cy, cs, acc);
		int y = cy + cs + 12, mid = lx + lw / 2;
		if (t == null) {
			Draw.bold(g, "Ничего не играет", mid, y, 1.1f, 0xFFFFFFFF, true);
			int k = 0;
			for (FormattedCharSequence l : font.split(Draw.ui(Music.on() ? "Включи трек в приложении Spotify. Вход в аккаунт не нужен." : "Музыка выключена в настройках."), lw - 10)) {
				g.text(font, l, mid - font.width(l) / 2, y + 16 + 11 * k++, UI_DIM, false);
			}
			Draw.textCentered(g, Draw.fit(Music.status(), lw), mid, y + 20 + 11 * k, Colors.withAlpha(UI_DIM, 160));
		} else {
			title(g, t.title(), lx, y, lw);
			Draw.textCentered(g, Draw.fit(t.artist().isEmpty() ? t.appName() : t.artist(), lw), mid, y + 16, UI_DIM);
		}
		// полоса
		long dur = Music.duration(), pos = dragPos != null ? Math.round(dragPos * dur) : Music.position();
		y += 34;
		if (t != null) {
			slider(g, lx + 4, y + 4, lw - 8, dur > 0 ? pos / (float) dur : 0, v -> dragPos = v);
			Draw.textScaled(g, MusicModule.time(pos), lx + 4, y + 12, 0.75f, UI_DIM, false);
			String e = MusicModule.time(dur);
			Draw.textScaled(g, e, lx + lw - 4 - Draw.width(e) * 0.75f, y + 12, 0.75f, UI_DIM, false);
		}
		int by = y + 34;
		iconButton(g, "shuffle", mid - 66, by, 9, false, Music.shuffle() ? acc : UI_DIM, "Вперемешку", () -> Music.shuffle(!Music.shuffle()));
		iconButton(g, "prev", mid - 34, by, 11, false, UI_TEXT, "Предыдущий", Music::prev);
		iconButton(g, Music.playing() ? "pause" : "play", mid, by, 15, true, acc, null, Music::toggle);
		iconButton(g, "next", mid + 34, by, 11, false, UI_TEXT, "Следующий", Music::next);
		iconButton(g, "lyrics", mid + 66, by, 9, false, Music.settings.karaoke.on() ? acc : UI_DIM, "Караоке в мире", Music.settings.karaoke::toggle);
		if (Music.volume() >= 0 && by + 32 < wy + wh - 6) {
			Icons.draw(g, "volume", lx + 14, by + 22, 10, UI_DIM);
			slider(g, lx + 30, by + 27, lw - 46, Music.volume(), Music::volume);
		}

		// текст
		int rx = lx + lw + 22, rw = wx + ww - 20 - rx, top = wy + 34, bottom = wy + wh - 44;
		lyrics(g, rx, top, rw, bottom, acc);
		// режимы и сдвиг
		int ty = wy + wh - 32, x = rx;
		x = mode(g, "Караоке", Music.settings.karaoke, x, ty, acc);
		x = mode(g, "Блоки", Music.settings.ground, x, ty, acc);
		x = mode(g, "Небо", Music.settings.sky, x, ty, acc);
		int ox = wx + ww - 20;
		int off = Music.settings.offset.i();
		String os = off == 0 ? "0 мс" : (off > 0 ? "+" : "") + off + " мс";
		if (ox - 86 > x) {
			button(g, ox - 18, ty, 18, 18, "+", false, () -> Music.settings.offset.set(Music.settings.offset.i() + 100));
			Draw.textCentered(g, os, ox - 42, ty + 5, UI_TEXT);
			button(g, ox - 84, ty, 18, 18, "−", false, () -> Music.settings.offset.set(Music.settings.offset.i() - 100));
			tooltipRegion(ox - 84, ty, ox, ty + 18, "Сдвиг текста: плюс — раньше, минус — позже");
		}
	}

	private void title(GuiGraphicsExtractor g, String s, int x, int y, int w) {
		float k = 1.25f;
		int tw = Math.round(Draw.boldWidth(s) * k);
		if (tw > w) {
			k = Math.max(0.95f, w / (float) Draw.boldWidth(s));
			while (Draw.boldWidth(s) * k > w && s.length() > 2) s = s.substring(0, s.length() - 2).stripTrailing() + "…";
		}
		Draw.bold(g, s, x + w / 2f, y, k, 0xFFFFFFFF, true);
	}

	private int mode(GuiGraphicsExtractor g, String label, BoolSetting b, int x, int y, int acc) {
		int w = Draw.width(label) + 16;
		float t = anim("m" + label, b.on(), 14), hv = anim("mh" + label, hovered(x, y, x + w, y + 18), 14);
		Draw.round(g, x, y, x + w, y + 18, 9, Colors.lerp(Colors.withAlpha(0xFFFFFF, 0x14 + Math.round(12 * hv)), Colors.withAlpha(acc, 0x66), t));
		Draw.outline(g, x, y, x + w, y + 18, 9, Colors.lerp(UI_LINE, Colors.withAlpha(acc, 0xD0), t));
		Draw.text(g, label, x + 8, y + 5, Colors.lerp(UI_DIM, 0xFFFFFFFF, Math.max(t, hv)));
		region(x, y, x + w, y + 18, b::toggle, null);
		return x + w + 6;
	}

	private void lyrics(GuiGraphicsExtractor g, int x, int top, int w, int bottom, int acc) {
		Lyrics.Song song = Lyrics.song();
		if (song == null || song.lines().isEmpty()) {
			String s = Music.track() == null ? "Здесь появится текст песни" : Lyrics.status().isEmpty() ? "текста для этой песни нет" : Lyrics.status();
			Icons.center(g, "lyrics", x + w / 2f, (top + bottom) / 2f - 16, 26, Colors.withAlpha(UI_DIM, 120));
			Draw.textCentered(g, Draw.fit(s, w), x + w / 2, (top + bottom) / 2 + 6, UI_DIM);
			return;
		}
		long now = Lyrics.time();
		int cur = song.at(now);
		float k = 1.25f;
		List<Lyrics.Line> ls = song.lines();
		int y = 0, curY = 0, curH = 14;
		int[] ys = new int[ls.size()];
		@SuppressWarnings("unchecked") List<FormattedCharSequence>[] sp = new List[ls.size()];
		for (int i = 0; i < ls.size(); i++) {
			sp[i] = font.split(Draw.ui(ls.get(i).text()), Math.round(w / k));
			ys[i] = y;
			if (i == cur) {
				curY = y;
				curH = Math.round(sp[i].size() * 13);
			}
			y += Math.round(sp[i].size() * 13) + 8;
		}
		boolean man = System.currentTimeMillis() < manualUntil;
		float target = man ? manual : curY + curH / 2f - (bottom - top) * 0.42f;
		scroll = Anim.approach(scroll, target, man ? 18 : 6, dt);
		if (!man) manual = scroll;
		manual = Math.max(-20, Math.min(manual, y - (bottom - top) + 20));
		g.enableScissor(x - 4, top, x + w + 4, bottom);
		for (int i = 0; i < ls.size(); i++) {
			float ly = top + ys[i] - scroll;
			int h = Math.round(sp[i].size() * 13) + 8;
			if (ly + h < top || ly > bottom) continue;
			float on = anim("ly" + i, i == cur, 10);
			boolean hov = hovered(x, Math.round(ly) - 3, x + w, Math.round(ly) + h - 4) && mouseY >= top && mouseY < bottom;
			float fade = Math.max(0.12f, Math.min(1, Math.min(ly - top + 26, bottom - ly) / 46f));
			int base = i < cur ? 0x78E8E0FF : 0xB0E8E0FF;
			int c = Colors.mulAlpha(Colors.lerp(hov ? 0xFFFFFFFF : base, Colors.lerp(acc, 0xFFFFFFFF, 0.3f), on), fade);
			for (int r = 0; r < sp[i].size(); r++) {
				g.pose().pushMatrix();
				g.pose().translate(x + 4 * on, ly + r * 13);
				g.pose().scale(k, k);
				if (Colors.a(c) > 5) g.text(font, sp[i].get(r), 0, 0, c, false);
				g.pose().popMatrix();
			}
			long at = ls.get(i).start();
			region(x, Math.max(top, Math.round(ly) - 3), x + w, Math.min(bottom, Math.round(ly) + h - 4), () -> {
				Music.seek(Math.max(0, at - Music.settings.offset.i()));
				manualUntil = 0;
			}, null);
		}
		g.disableScissor();
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (System.currentTimeMillis() >= manualUntil) manual = scroll;
		manual -= (float) v * 26;
		manualUntil = System.currentTimeMillis() + 3500;
		return true;
	}
}
