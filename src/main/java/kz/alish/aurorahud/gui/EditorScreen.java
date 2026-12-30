package kz.alish.aurorahud.gui;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Редактор раскладки: HUD рисуется в режиме превью, модули таскаются мышью,
 * прилипают к краям/центру/друг к другу, масштабируются колёсиком.
 */
public class EditorScreen extends UiScreen {
	private static final int SNAP = 5;

	private final Screen parent;
	private HudModule dragging, selectedModule;
	private float grabX, grabY;
	private boolean gridOn;
	private final List<int[]> guides = new ArrayList<>(); // {vertical?1:0, coord}
	private boolean showHelp = true;
	private static int panelX = Integer.MIN_VALUE, panelY;
	private boolean panelDrag;
	private float pgx, pgy;

	public EditorScreen(Screen parent) {
		super(Component.literal("Aurora HUD — раскладка"));
		this.parent = parent;
	}

	private HudManager hud() {
		return HudManager.get();
	}

	@Override
	protected void init() {
		hud().editing = true;
		gridOn = hud().general.grid.i() > 0;
	}

	@Override
	public void removed() {
		hud().editing = false;
		hud().save();
	}

	@Override
	public void onClose() {
		hud().editing = false;
		hud().save();
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (minecraft == null || minecraft.level == null) super.extractBackground(g, mx, my, partial);
		else Draw.rect(g, 0, 0, width, height, 0x30000000);
	}

	private HudContext ctx() {
		return hud().ctx;
	}

	private List<HudModule> movable() {
		List<HudModule> l = new ArrayList<>();
		for (HudModule m : hud().modules()) if (m.enabled.on() && m.positionable()) l.add(m);
		return l;
	}

	private HudModule moduleAt(double x, double y) {
		HudModule best = null;
		float bestArea = Float.MAX_VALUE;
		for (HudModule m : movable()) {
			float w = m.scaledW(ctx()), h = m.scaledH(ctx());
			if (x >= m.screenX && x < m.screenX + w && y >= m.screenY && y < m.screenY + h) {
				// при перекрытии выбираем меньший — чтобы прицел внутри большого модуля тоже ловился
				if (w * h < bestArea) {
					bestArea = w * h;
					best = m;
				}
			}
		}
		return best;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		hud().general.applyToDraw();
		int accent = hud().general.editorColor.c() | 0xFF000000;

		// сетка
		int grid = Math.max(4, hud().general.grid.i() == 0 ? 8 : hud().general.grid.i());
		if (gridOn) {
			for (int x = 0; x < width; x += grid) Draw.rect(g, x, 0, x + 1, height, 0x10FFFFFF);
			for (int y = 0; y < height; y += grid) Draw.rect(g, 0, y, width, y + 1, 0x10FFFFFF);
		}
		// центральные оси (едва заметно)
		Draw.rect(g, width / 2, 0, width / 2 + 1, height, 0x14FFFFFF);
		Draw.rect(g, 0, height / 2, width, height / 2 + 1, 0x14FFFFFF);

		HudModule hover = dragging != null ? dragging : moduleAt(mouseX, mouseY);
		for (HudModule m : movable()) {
			int x1 = Math.round(m.screenX), y1 = Math.round(m.screenY);
			int x2 = Math.round(m.screenX + m.scaledW(ctx())), y2 = Math.round(m.screenY + m.scaledH(ctx()));
			boolean hl = m == hover || m == selectedModule;
			if (hl) Draw.rect(g, x1, y1, x2, y2, Colors.withAlpha(accent, 40));
			int oc = hl ? accent : Colors.withAlpha(accent, 110);
			dashed(g, x1 - 1, y1 - 1, x2 + 1, y2 + 1, oc, hl);
			if (hl) {
				String label = m.title + "  " + Draw.num(m.scale.f()) + "×";
				int lw = Draw.width(label) + 6;
				int ly = y1 - 12 < 0 ? y2 + 2 : y1 - 12;
				Draw.rect(g, x1 - 1, ly, x1 - 1 + lw, ly + 11, 0xDD000000);
				Draw.text(g, label, x1 + 2, ly + 2, accent);
			}
		}

		// направляющие прилипания
		for (int[] gd : guides) {
			if (gd[0] == 1) Draw.rect(g, gd[1], 0, gd[1] + 1, height, Colors.withAlpha(0xFF4FD1FF, 200));
			else Draw.rect(g, 0, gd[1], width, gd[1] + 1, Colors.withAlpha(0xFF4FD1FF, 200));
		}

		drawToolbar(g, accent);
	}

	private void dashed(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c, boolean solid) {
		if (solid) {
			Draw.outline(g, x1, y1, x2, y2, 0, c);
			return;
		}
		for (int x = x1; x < x2; x += 4) {
			Draw.rect(g, x, y1, Math.min(x + 2, x2), y1 + 1, c);
			Draw.rect(g, x, y2 - 1, Math.min(x + 2, x2), y2, c);
		}
		for (int y = y1; y < y2; y += 4) {
			Draw.rect(g, x1, y, x1 + 1, Math.min(y + 2, y2), c);
			Draw.rect(g, x2 - 1, y, x2, Math.min(y + 2, y2), c);
		}
	}

	private void drawToolbar(GuiGraphicsExtractor g, int accent) {
		// нижняя панель: скрытые модули + кнопки
		List<HudModule> hidden = new ArrayList<>();
		for (HudModule m : hud().modules()) if (!m.enabled.on() && m.positionable()) hidden.add(m);

		int barW = Math.min(width - 20, 420);
		if (panelX == Integer.MIN_VALUE) {
			panelX = (width - barW) / 2;
			panelY = height / 2 + 28;
		}
		if (!showHelp && hidden.isEmpty()) {
			button(g, width - 74, 4, 70, 14, "Готово", true, this::onClose);
			button(g, width - 148, 4, 70, 14, "Подсказки", false, () -> showHelp = true);
			return;
		}

		int h = 8;
		if (showHelp) h += 64;
		if (!hidden.isEmpty()) h += 26;
		h += 20;
		panelX = Math.max(0, Math.min(panelX, width - barW));
		panelY = Math.max(0, Math.min(panelY, height - h));
		int bx = panelX, by = panelY;
		Draw.round(g, bx, by, bx + barW, by + h, 3, UI_BG);
		Draw.outline(g, bx, by, bx + barW, by + h, 3, Colors.withAlpha(accent, 120));
		int y = by + 6;
		// за верхнюю полоску панель можно перетащить
		Draw.textRight(g, "≡ перетащить", bx + barW - 6, y, UI_DIM);
		region(bx, by, bx + barW, by + 16, () -> {
			panelDrag = true;
			pgx = mouseX - panelX;
			pgy = mouseY - panelY;
		}, null);
		if (showHelp) {
			Draw.text(g, "Редактор раскладки", bx + 8, y, accent);
			y += 12;
			String[] lines = {
					"ЛКМ — тащить модуль   ·   колёсико — масштаб",
					"ПКМ — настройки модуля   ·   Del — скрыть модуль",
					"R — вернуть модуль на место   ·   стрелки — сдвиг на 1px",
					"S — прилипание: " + (hud().general.snap.on() ? "вкл" : "выкл") + "   ·   G — сетка: " + (gridOn ? "вкл" : "выкл")
			};
			for (String l : lines) {
				Draw.text(g, l, bx + 8, y, UI_DIM);
				y += 11;
			}
			y += 4;
		}
		if (!hidden.isEmpty()) {
			Draw.textScaled(g, "СКРЫТЫЕ МОДУЛИ — НАЖМИ, ЧТОБЫ ВЕРНУТЬ", bx + 8, y, 0.7f, UI_DIM, false);
			y += 9;
			int cx = bx + 8;
			for (HudModule m : hidden) {
				int w = Draw.width(m.title) + 10;
				if (cx + w > bx + barW - 8) break;
				boolean hv = hovered(cx, y, cx + w, y + 13);
				Draw.round(g, cx, y, cx + w, y + 13, 2, hv ? 0x33FFFFFF : 0x1AFFFFFF);
				Draw.text(g, m.title, cx + 5, y + 3, hv ? UI_TEXT : UI_DIM);
				region(cx, y, cx + w, y + 13, () -> m.enabled.set(true), null);
				cx += w + 4;
			}
			y += 17;
		}
		int bw = (barW - 24) / 3;
		button(g, bx + 8, y, bw, 14, showHelp ? "Скрыть подсказки" : "Подсказки", false, () -> showHelp = !showHelp);
		button(g, bx + 12 + bw, y, bw, 14, "Все настройки", false, () -> minecraft.gui.setScreen(new ConfigScreen(this)));
		button(g, bx + 16 + bw * 2, y, bw, 14, "Готово", true, this::onClose);
	}

	// ---------------- мышь ----------------

	@Override
	protected boolean onEmptyClick(double x, double y, int button) {
		HudModule m = moduleAt(x, y);
		if (m == null) {
			selectedModule = null;
			return false;
		}
		selectedModule = m;
		if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			dragging = m;
			grabX = (float) x - m.screenX;
			grabY = (float) y - m.screenY;
			return true;
		}
		if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) {
			hud().save();
			minecraft.gui.setScreen(new ConfigScreen(this, m.id));
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (panelDrag) {
			panelX = Math.round((float) e.x() - pgx);
			panelY = Math.round((float) e.y() - pgy);
			return true;
		}
		if (dragging != null) {
			move(dragging, (float) e.x() - grabX, (float) e.y() - grabY);
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		panelDrag = false;
		if (dragging != null) {
			dragging = null;
			guides.clear();
			return true;
		}
		return super.mouseReleased(e);
	}

	private void move(HudModule m, float nx, float ny) {
		HudContext c = ctx();
		float w = m.scaledW(c), h = m.scaledH(c);
		guides.clear();
		if (gridOn) {
			int gs = Math.max(4, hud().general.grid.i() == 0 ? 8 : hud().general.grid.i());
			nx = Math.round(nx / gs) * gs;
			ny = Math.round(ny / gs) * gs;
		}
		if (hud().general.snap.on()) {
			// кандидаты по X: левый край, центр, правый край модуля → к линиям экрана и других модулей
			List<Float> xs = new ArrayList<>(List.of(0f, width / 2f, (float) width));
			List<Float> ys = new ArrayList<>(List.of(0f, height / 2f, (float) height));
			for (HudModule o : movable()) {
				if (o == m) continue;
				float ow = o.scaledW(c), oh = o.scaledH(c);
				xs.add(o.screenX);
				xs.add(o.screenX + ow / 2);
				xs.add(o.screenX + ow);
				ys.add(o.screenY);
				ys.add(o.screenY + oh / 2);
				ys.add(o.screenY + oh);
			}
			float[] sx = snap(nx, w, xs);
			if (sx != null) {
				nx = sx[0];
				guides.add(new int[]{1, Math.round(sx[1])});
			}
			float[] sy = snap(ny, h, ys);
			if (sy != null) {
				ny = sy[0];
				guides.add(new int[]{0, Math.round(sy[1])});
			}
		}
		m.moveTo(nx, ny, c);
		m.screenX = nx;
		m.screenY = ny;
	}

	/** @return {новая координата, линия} или null. */
	private static float[] snap(float pos, float size, List<Float> lines) {
		float best = SNAP + 1;
		float[] res = null;
		float[] offs = {0, size / 2, size};
		for (float line : lines) {
			for (float o : offs) {
				float d = Math.abs(pos + o - line);
				if (d < best) {
					best = d;
					res = new float[]{line - o, line};
				}
			}
		}
		return res;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		HudModule m = moduleAt(mx, my);
		if (m != null) {
			// масштабируем относительно центра модуля, чтобы он не «уплывал»
			HudContext c = ctx();
			float cx = m.screenX + m.scaledW(c) / 2, cy = m.screenY + m.scaledH(c) / 2;
			m.scale.set(m.scale.f() + (v > 0 ? 0.05f : -0.05f));
			float nx = cx - m.scaledW(c) / 2, ny = cy - m.scaledH(c) / 2;
			m.moveTo(nx, ny, c);
			m.screenX = nx;
			m.screenY = ny;
			return true;
		}
		return super.mouseScrolled(mx, my, h, v);
	}

	// ---------------- клавиатура ----------------

	@Override
	public boolean keyPressed(KeyEvent e) {
		int key = e.key();
		HudModule target = selectedModule != null ? selectedModule : moduleAt(mouseX, mouseY);
		switch (key) {
			case InputConstants.KEY_S -> {
				hud().general.snap.toggle();
				return true;
			}
			case InputConstants.KEY_G -> {
				gridOn = !gridOn;
				return true;
			}
			case InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE -> {
				if (target != null) {
					target.enabled.set(false);
					if (target == selectedModule) selectedModule = null;
				}
				return true;
			}
			case InputConstants.KEY_R -> {
				if (target != null) {
					target.anchor.reset();
					target.offX.reset();
					target.offY.reset();
					target.scale.reset();
				}
				return true;
			}
			case InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT, InputConstants.KEY_UP, InputConstants.KEY_DOWN -> {
				if (target != null) {
					int dx = key == InputConstants.KEY_LEFT ? -1 : key == InputConstants.KEY_RIGHT ? 1 : 0;
					int dy = key == InputConstants.KEY_UP ? -1 : key == InputConstants.KEY_DOWN ? 1 : 0;
					target.offX.set(target.offX.i() + dx);
					target.offY.set(target.offY.i() + dy);
				}
				return true;
			}
			default -> {
				return super.keyPressed(e);
			}
		}
	}
}
