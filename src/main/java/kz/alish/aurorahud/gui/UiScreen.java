package kz.alish.aurorahud.gui;

import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

/**
 * Мини-фреймворк «немедленного режима»: во время отрисовки виджеты регистрируют
 * кликабельные области, а обработчики мыши просто ищут область под курсором.
 * Так весь интерфейс рисуется своими примитивами и полностью следует теме.
 */
public abstract class UiScreen extends Screen {
	protected record Region(int x1, int y1, int x2, int y2, Runnable left, Runnable right, DoubleConsumer drag, String tooltip) {
		boolean contains(double x, double y) {
			return x >= x1 && x < x2 && y >= y1 && y < y2;
		}
	}

	protected final List<Region> regions = new ArrayList<>();
	protected DoubleConsumer activeDrag;
	protected int mouseX, mouseY;
	private String tooltip;

	// палитра интерфейса настроек
	// палитра интерфейса — пересчитывается из темы каждый кадр (см. refreshPalette)
	protected static int UI_BG = 0xE6101316;
	protected static int UI_BG2 = 0xF0181C20;
	protected static int UI_LINE = 0x22FFFFFF;
	protected static int UI_TEXT = 0xFFE8EAED;
	protected static int UI_DIM = 0xFF9AA0A6;
	protected static int UI_HOVER = 0x18FFFFFF;
	protected static int UI_CARD = 0xF0181C20;

	protected static void refreshPalette() {
		int panel = Theme.get(Theme.Slot.PANEL);
		UI_BG = Colors.withAlpha(Colors.shade(panel, -0.45f), 0xF4);
		UI_BG2 = Colors.withAlpha(Colors.shade(panel, -0.2f), 0xF6);
		UI_CARD = Colors.withAlpha(Colors.shade(panel, -0.05f), 0xF0);
		UI_LINE = Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 0x45);
		UI_TEXT = Colors.withAlpha(Theme.get(Theme.Slot.TEXT), 255);
		UI_DIM = Colors.withAlpha(Theme.get(Theme.Slot.TEXT_DIM), 255);
		UI_HOVER = Colors.withAlpha(Theme.get(Theme.Slot.ACCENT), 0x1C);
	}

	protected UiScreen(Component title) {
		super(title);
	}

	protected static int accent() {
		return Colors.withAlpha(Theme.get(Theme.Slot.ACCENT), 255);
	}

	protected boolean hovered(int x1, int y1, int x2, int y2) {
		return mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
	}

	protected void region(int x1, int y1, int x2, int y2, Runnable left, Runnable right) {
		regions.add(new Region(x1, y1, x2, y2, left, right, null, null));
	}

	protected void dragRegion(int x1, int y1, int x2, int y2, DoubleConsumer drag) {
		regions.add(new Region(x1, y1, x2, y2, null, null, drag, null));
	}

	protected void tooltipRegion(int x1, int y1, int x2, int y2, String tip) {
		if (tip != null && hovered(x1, y1, x2, y2)) tooltip = tip;
	}

	// ---------- виджеты ----------

	protected void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean primary, Runnable onClick) {
		boolean hov = hovered(x, y, x + w, y + h);
		int bg = primary ? Colors.mulAlpha(accent(), hov ? 0.6f : 0.4f) : (hov ? Colors.withAlpha(accent(), 0x30) : UI_CARD);
		Draw.round(g, x, y, x + w, y + h, 3, bg);
		Draw.outline(g, x, y, x + w, y + h, 3, primary || hov ? accent() : UI_LINE);
		Draw.textCentered(g, label, x + w / 2, y + (h - 8) / 2, primary || hov ? 0xFFFFFFFF : UI_TEXT);
		region(x, y, x + w, y + h, onClick, null);
	}

	protected void toggle(GuiGraphics g, int x, int y, boolean on) {
		int w = 18, h = 10;
		Draw.round(g, x, y, x + w, y + h, 5, on ? accent() : Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), 0.25f), 0xFF));
		int kx = on ? x + w - 9 : x + 1;
		Draw.round(g, kx, y + 1, kx + 8, y + 9, 4, on ? 0xFFFFFFFF : 0xFFB8B0C8);
	}

	/** Ползунок: t — положение 0..1, onDrag получает новое t. */
	protected void slider(GuiGraphics g, int x, int y, int w, float t, java.util.function.Consumer<Float> onDrag) {
		t = Math.max(0, Math.min(1, t));
		boolean hov = hovered(x - 2, y - 4, x + w + 2, y + 6);
		Draw.round(g, x, y - 1, x + w, y + 3, 2, Colors.withAlpha(Colors.shade(Theme.get(Theme.Slot.PANEL), 0.2f), 0xFF));
		Draw.gradientH(g, x, y - 1, x + Math.round(w * t), y + 3, Colors.withAlpha(accent(), 140), accent());
		int kx = x + Math.round(w * t);
		Draw.round(g, kx - 3, y - 3, kx + 4, y + 5, 3, hov ? 0xFFFFFFFF : 0xFFDADCE0);
		int fx = x, fw = w;
		dragRegion(x - 4, y - 5, x + w + 4, y + 7, mx -> onDrag.accept((float) Math.max(0, Math.min(1, (mx - fx) / fw))));
	}

	protected int wrappedText(GuiGraphics g, String s, int x, int y, int w, int color) {
		List<FormattedCharSequence> lines = font.split(Component.literal(s), w);
		for (FormattedCharSequence l : lines) {
			g.drawString(font, l, x, y, color, false);
			y += 10;
		}
		return lines.size() * 10;
	}

	// ---------- общий цикл ----------

	protected abstract void draw(GuiGraphics g);

	@Override
	public void render(GuiGraphics g, int mx, int my, float partial) {
		mouseX = mx;
		mouseY = my;
		regions.clear();
		tooltip = null;
		float oldAlpha = Draw.alpha;
		Draw.alpha = 1f;
		refreshPalette();
		draw(g);
		Draw.alpha = oldAlpha;
		super.render(g, mx, my, partial);
		if (tooltip != null) {
			g.setTooltipForNextFrame(font, font.split(Component.literal(tooltip), 220), mx, my);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		double x = e.x(), y = e.y();
		int button = e.button();
		for (int i = regions.size() - 1; i >= 0; i--) {
			Region r = regions.get(i);
			if (!r.contains(x, y)) continue;
			if (button == 0 && r.drag != null) {
				activeDrag = r.drag;
				activeDrag.accept(x);
				return true;
			}
			if (button == 0 && r.left != null) {
				r.left.run();
				return true;
			}
			if (button == 1 && r.right != null) {
				r.right.run();
				return true;
			}
		}
		return onEmptyClick(x, y, button) || super.mouseClicked(e, doubleClick);
	}

	protected boolean onEmptyClick(double x, double y, int button) {
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (activeDrag != null) {
			activeDrag.accept(e.x());
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (activeDrag != null) {
			activeDrag = null;
			onDragEnd();
			return true;
		}
		return super.mouseReleased(e);
	}

	protected void onDragEnd() {
	}
}
