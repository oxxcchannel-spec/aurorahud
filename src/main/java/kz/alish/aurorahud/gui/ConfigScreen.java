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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Экран настроек. HUD за ним виден вживую — любое изменение сразу заметно. */
public class ConfigScreen extends UiScreen {
	private static String selectedId = "general";
	private static boolean profilesView;

	private final Screen parent;
	private float sideScroll, panelScroll;
	private int sideContentH, panelContentH;
	private ColorSetting openColor;
	private float pickerHue = -1;
	private String toast;
	private long toastUntil;
	private long confirmResetUntil;

	// геометрия (считается в draw)
	private int sideX, sideW, panelX, panelW, top, bottom;

	public ConfigScreen(Screen parent) {
		this(parent, null);
	}

	public ConfigScreen(Screen parent, String focusId) {
		super(Component.literal("Aurora HUD"));
		this.parent = parent;
		if (focusId != null) {
			selectedId = focusId;
			profilesView = false;
		}
	}

	private HudManager hud() {
		return HudManager.get();
	}

	private SettingsGroup selected() {
		for (SettingsGroup g : hud().groups()) if (g.id.equals(selectedId)) return g;
		return hud().general;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		// без размытия: мир и HUD остаются видны для живого превью
		if (minecraft == null || minecraft.level == null) super.renderBackground(g, mx, my, partial);
	}

	@Override
	public void onClose() {
		hud().save();
		if (minecraft != null) minecraft.setScreen(parent);
	}

	private void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 2500;
	}

	@Override
	protected void draw(GuiGraphics g) {
		hud().general.applyToDraw();
		sideX = 6;
		sideW = 140;
		panelX = sideX + sideW + 4;
		panelW = Math.min(280, width - panelX - 6);
		top = 32;
		bottom = height - 6;

		drawHeader(g);
		drawSidebar(g);
		if (profilesView) drawProfiles(g);
		else drawPanel(g);

		if (toast != null && System.currentTimeMillis() < toastUntil) {
			int tw = Draw.width(toast) + 16;
			int tx = panelX + panelW + 10;
			if (tx + tw > width - 4) tx = width - 4 - tw;
			Draw.round(g, tx, height - 26, tx + tw, height - 8, 3, UI_BG2);
			Draw.outline(g, tx, height - 26, tx + tw, height - 8, 3, accent());
			Draw.text(g, toast, tx + 8, height - 21, UI_TEXT);
		}
	}

	// ---------------- шапка ----------------

	private void drawHeader(GuiGraphics g) {
		int x2 = panelX + panelW;
		Draw.round(g, sideX, 6, x2, 28, 3, UI_BG);
		Draw.rect(g, sideX + 6, 11, sideX + 8, 23, accent());
		Draw.text(g, "Aurora HUD", sideX + 12, 10, UI_TEXT);
		Draw.textScaled(g, "живое превью — изменения видны сразу", sideX + 12, 20, 0.7f, UI_DIM, false);

		int bx = x2 - 4;
		bx -= 50;
		button(g, bx, 10, 50, 14, "Готово", true, this::onClose);
		bx -= 64;
		button(g, bx, 10, 60, 14, profilesView ? "Настройки" : "Профили", false, () -> profilesView = !profilesView);
		bx -= 74;
		if (bx > sideX + 90) {
			button(g, bx, 10, 70, 14, "Раскладка", false, () -> {
				hud().save();
				minecraft.setScreen(new EditorScreen(this));
			});
		}
	}

	// ---------------- список модулей ----------------

	private void drawSidebar(GuiGraphics g) {
		Draw.round(g, sideX, top, sideX + sideW, bottom, 3, UI_BG);
		int viewH = bottom - top - 8;
		sideScroll = Math.max(0, Math.min(sideScroll, Math.max(0, sideContentH - viewH)));
		g.enableScissor(sideX, top + 4, sideX + sideW, bottom - 4);
		int y = top + 4 - Math.round(sideScroll);
		int startY = y;
		List<SettingsGroup> groups = hud().groups();
		boolean modulesHeader = false;
		for (SettingsGroup grp : groups) {
			if (grp instanceof HudModule && !modulesHeader) {
				modulesHeader = true;
				y += 4;
				Draw.textScaled(g, "МОДУЛИ", sideX + 8, y, 0.7f, UI_DIM, false);
				y += 9;
			}
			int rowH = 16;
			boolean sel = !profilesView && grp.id.equals(selectedId);
			boolean hov = hovered(sideX + 3, y, sideX + sideW - 3, y + rowH) && mouseY >= top && mouseY < bottom;
			if (sel) {
				Draw.round(g, sideX + 3, y, sideX + sideW - 3, y + rowH, 2, Colors.mulAlpha(accent(), 0.22f));
				Draw.rect(g, sideX + 3, y + 3, sideX + 5, y + rowH - 3, accent());
			} else if (hov) Draw.round(g, sideX + 3, y, sideX + sideW - 3, y + rowH, 2, UI_HOVER);

			boolean rowVisible = y + rowH > top + 4 && y < bottom - 4;
			String id = grp.id;
			// сначала вся строка, потом переключатель: последний зарегистрированный регион имеет приоритет
			if (rowVisible) {
				region(sideX + 3, y, sideX + sideW - 3, y + rowH, () -> {
					selectedId = id;
					profilesView = false;
					panelScroll = 0;
					openColor = null;
				}, null);
			}
			int textColor = UI_TEXT;
			if (grp instanceof HudModule m) {
				if (!m.enabled.on()) textColor = UI_DIM;
				int tx = sideX + sideW - 26;
				toggle(g, tx, y + 3, m.enabled.on());
				if (rowVisible) region(tx - 2, y, tx + 20, y + rowH, () -> m.enabled.toggle(), null);
			}
			Draw.text(g, grp.title, sideX + 10, y + 4, textColor);
			y += rowH + 1;
		}
		sideContentH = y - startY + 4;
		g.disableScissor();
	}

	// ---------------- настройки группы ----------------

	private void drawPanel(GuiGraphics g) {
		SettingsGroup grp = selected();
		Draw.round(g, panelX, top, panelX + panelW, bottom, 3, UI_BG);
		int viewH = bottom - top - 8;
		panelScroll = Math.max(0, Math.min(panelScroll, Math.max(0, panelContentH - viewH)));
		g.enableScissor(panelX, top + 4, panelX + panelW, bottom - 4);
		int x = panelX + 8, w = panelW - 16;
		int y = top + 6 - Math.round(panelScroll);
		int startY = y;

		Draw.textScaled(g, grp.title, x, y, 1.25f, UI_TEXT, false);
		y += 14;
		y += wrappedText(g, grp.description, x, y, w, UI_DIM) + 4;

		// кнопки группы
		int bx = x;
		long now = System.currentTimeMillis();
		String resetLabel = now < confirmResetUntil ? "Точно? Ещё раз" : "Сбросить";
		button(g, bx, y, 80, 13, resetLabel, false, () -> {
			if (System.currentTimeMillis() < confirmResetUntil) {
				grp.resetAll();
				grp.afterLoad();
				confirmResetUntil = 0;
				toast("«" + grp.title + "» сброшено");
			} else confirmResetUntil = System.currentTimeMillis() + 2500;
		});
		bx += 84;
		if (grp instanceof HudModule) {
			button(g, bx, y, 100, 13, "Двигать мышью", false, () -> {
				hud().save();
				minecraft.setScreen(new EditorScreen(this));
			});
		}
		y += 18;

		boolean isModule = grp instanceof HudModule;
		if (isModule) y = section(g, "Основное", x, y, w);
		for (Setting<?> s : grp.settings) {
			if (s.hidden || !s.visibleIf.getAsBoolean()) continue;
			y = row(g, s, x, y, w);
			if (isModule && s.key.equals("y")) y = section(g, "Настройки модуля", x, y, w);
		}
		panelContentH = y - startY + 8;
		g.disableScissor();

		// полоса прокрутки
		if (panelContentH > viewH) {
			int trackH = bottom - top - 8;
			int thumbH = Math.max(16, trackH * viewH / panelContentH);
			int thumbY = top + 4 + Math.round((trackH - thumbH) * (panelScroll / Math.max(1f, panelContentH - viewH)));
			Draw.rect(g, panelX + panelW - 3, thumbY, panelX + panelW - 1, thumbY + thumbH, 0x55FFFFFF);
		}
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
		Draw.round(g, x - 3, y, x + w + 3, y + 96, 2, 0x22000000);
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
		Draw.round(g, panelX, top, panelX + panelW, bottom, 3, UI_BG);
		int x = panelX + 8, w = panelW - 16, y = top + 6;
		Draw.textScaled(g, "Профили", x, y, 1.25f, UI_TEXT, false);
		y += 14;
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
			Draw.round(g, x - 3, y, x + w + 3, y + 20, 2, 0x14FFFFFF);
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
	}

	// ---------------- прокрутка ----------------

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (mx >= sideX && mx < sideX + sideW) {
			sideScroll -= (float) v * 18;
			return true;
		}
		if (mx >= panelX && mx < panelX + panelW) {
			panelScroll -= (float) v * 18;
			return true;
		}
		return super.mouseScrolled(mx, my, h, v);
	}
}
