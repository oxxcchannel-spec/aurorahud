package kz.alish.aurorahud.gui;

import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
	/** Плавные состояния элементов (наведение, переключатели) по ключу. */
	private final java.util.HashMap<String, Float> anims = new java.util.HashMap<>();
	protected float dt;
	private long lastNs;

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
		boolean glass = kz.alish.aurorahud.hud.HudManager.get().general.blur.on();
		UI_BG = Colors.withAlpha(Colors.shade(panel, -0.25f), glass ? 0xB4 : 0xF2);
		UI_BG2 = Colors.withAlpha(Colors.shade(panel, 0.04f), 0xF6);
		UI_CARD = Colors.withAlpha(Colors.lerp(0xFFFFFFFF, Theme.get(Theme.Slot.ACCENT) | 0xFF000000, 0.35f), 0x12);
		UI_LINE = Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 0x2A);
		UI_TEXT = Colors.withAlpha(Theme.get(Theme.Slot.TEXT), 255);
		UI_DIM = Colors.withAlpha(Theme.get(Theme.Slot.TEXT_DIM), 255);
		UI_HOVER = Colors.withAlpha(Theme.get(Theme.Slot.ACCENT), 0x1C);
	}

	protected UiScreen(Component title) {
		super(title);
	}

	/** Свой цвет элементов на этом экране (0 — из темы). */
	protected int tint;
	private static int current;

	protected static int accent() {
		if (current != 0) return current;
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

	/** Плавное 0..1 для ключа. */
	protected float anim(String key, boolean on, float speed) {
		float v = anims.getOrDefault(key, on ? 1f : 0f);
		v = kz.alish.aurorahud.render.Anim.approach(v, on ? 1 : 0, speed, dt);
		anims.put(key, v);
		return v;
	}

	/** Плавное число, стремящееся к цели. */
	protected float glide(String key, float target, float speed) {
		float v = anims.getOrDefault(key, target);
		v = kz.alish.aurorahud.render.Anim.approach(v, target, speed, dt);
		anims.put(key, v);
		return v;
	}

	protected void setAnim(String key, float v) {
		anims.put(key, v);
	}

	/** Матовое стекло: размытый мир под окном. */
	protected void glassBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		if (minecraft == null || minecraft.level == null) {
			super.extractBackground(g, mx, my, partial);
			return;
		}
		if (kz.alish.aurorahud.hud.HudManager.get().general.blur.on()) extractBlurredBackground(g);
		g.fillGradient(0, 0, width, height, 0x38080512, 0x70080512);
	}

	/** Окно: мягкая тень, стекло, тонкая рамка и отсвет акцента сверху. */
	protected void window(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int accent) {
		int r = 12;
		kz.alish.aurorahud.render.Shapes.glow(g, x1 + 8, y1 + 12, x2 - 8, y2 + 2, 22, 0x90000000);
		Draw.round(g, x1, y1, x2, y2, r, UI_BG);
		kz.alish.aurorahud.render.Shapes.glow(g, x1 + 70, y1 + 34, x2 - 70, y1 + 36, 32, Colors.withAlpha(accent, 16));
		Draw.outline(g, x1, y1, x2, y2, r, Colors.withAlpha(Theme.get(Theme.Slot.BORDER), 0x40));
		Draw.rect(g, x1 + r, y1 + 1, x2 - r, y1 + 2, 0x1EFFFFFF);
	}

	// ---------- виджеты ----------

	protected void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean primary, Runnable onClick) {
		float hv = anim("b" + label + w, hovered(x, y, x + w, y + h), 14);
		int r = Math.min(6, h / 2);
		int acc = accent();
		if (primary) {
			if (hv > 0.02f) kz.alish.aurorahud.render.Shapes.glow(g, x + 3, y + 3, x + w - 3, y + h - 1, 7, Colors.withAlpha(acc, Math.round(80 * hv)));
			Draw.round(g, x, y, x + w, y + h, r, Colors.lerp(Colors.shade(acc, -0.38f), Colors.shade(acc, -0.22f), hv));
		} else {
			Draw.round(g, x, y, x + w, y + h, r, Colors.lerp(Colors.withAlpha(0xFFFFFF, 0x14), Colors.withAlpha(acc, 0x4A), hv));
			Draw.outline(g, x, y, x + w, y + h, r, Colors.lerp(UI_LINE, Colors.withAlpha(acc, 0xA0), hv));
		}
		Draw.textCentered(g, Draw.fit(label, w - 4), x + w / 2, y + (h - 8) / 2, Colors.lerp(primary ? 0xFFFFFFFF : UI_TEXT, 0xFFFFFFFF, hv));
		region(x, y, x + w, y + h, onClick, null);
	}

	/** Круглая кнопка с иконкой. */
	protected void iconButton(GuiGraphicsExtractor g, String icon, int cx, int cy, int r, boolean filled, int color, String tip, Runnable onClick) {
		float hv = anim("i" + icon + cx, hovered(cx - r, cy - r, cx + r, cy + r), 14);
		if (filled) {
			kz.alish.aurorahud.render.Shapes.glow(g, cx - r + 3, cy - r + 3, cx + r - 3, cy + r - 3, 8, Colors.withAlpha(color, 60 + Math.round(70 * hv)));
			Draw.disc(g, cx, cy, r + hv, color);
			kz.alish.aurorahud.render.Icons.center(g, icon, cx + (icon.equals("play") ? 1 : 0), cy, r * 1.05f, 0xFF14101C);
		} else {
			if (hv > 0.02f) Draw.disc(g, cx, cy, r, Colors.withAlpha(0xFFFFFF, Math.round(34 * hv)));
			kz.alish.aurorahud.render.Icons.center(g, icon, cx, cy, r * 1.2f, Colors.lerp(color, 0xFFFFFFFF, hv * 0.6f));
		}
		region(cx - r, cy - r, cx + r, cy + r, onClick, null);
		tooltipRegion(cx - r, cy - r, cx + r, cy + r, tip);
	}

	protected void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		toggle(g, "t" + x + ":" + y, x, y, on);
	}

	protected void toggle(GuiGraphicsExtractor g, String key, int x, int y, boolean on) {
		int w = 19, h = 10;
		float t = anim(key, on, 16);
		Draw.round(g, x, y, x + w, y + h, 5, Colors.lerp(0x30FFFFFF, accent(), t));
		Draw.disc(g, x + 5 + (w - 10) * t, y + 5, 3.6f, Colors.lerp(0xFFC9C2D8, 0xFFFFFFFF, t));
	}

	/** Ползунок: t — положение 0..1, onDrag получает новое t. */
	protected void slider(GuiGraphicsExtractor g, int x, int y, int w, float t, java.util.function.Consumer<Float> onDrag) {
		t = Math.max(0, Math.min(1, t));
		boolean hov = hovered(x - 2, y - 5, x + w + 2, y + 7);
		int acc = accent();
		Draw.round(g, x, y - 1, x + w, y + 2, 1, 0x2EFFFFFF);
		int kx = x + Math.round(w * t);
		if (kx > x + 1) Draw.round(g, x, y - 1, kx, y + 2, 1, acc);
		if (hov) Draw.disc(g, kx, y + 0.5f, 6.5f, Colors.withAlpha(acc, 70));
		Draw.disc(g, kx, y + 0.5f, 3.8f, 0xFFFFFFFF);
		dragRegion(x - 4, y - 6, x + w + 4, y + 8, mx -> onDrag.accept((float) Math.max(0, Math.min(1, (mx - x) / w))));
	}

	protected int wrappedText(GuiGraphicsExtractor g, String s, int x, int y, int w, int color) {
		List<FormattedCharSequence> lines = font.split(Draw.ui(s), w);
		for (FormattedCharSequence l : lines) {
			g.text(font, l, x, y, color, false);
			y += 10;
		}
		return lines.size() * 10;
	}

	// ---------- общий цикл ----------

	protected abstract void draw(GuiGraphicsExtractor g);

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
		mouseX = mx;
		mouseY = my;
		long now = System.nanoTime();
		dt = Math.min(0.1f, (now - lastNs) / 1e9f);
		lastNs = now;
		regions.clear();
		tooltip = null;
		float oldAlpha = Draw.alpha;
		Draw.alpha = 1f;
		refreshPalette();
		boolean shadow = Draw.textShadow;
		if (Draw.smoothFont) Draw.textShadow = false; // гладкому шрифту тень в меню только мешает
		current = tint;
		draw(g);
		current = 0;
		Draw.textShadow = shadow;
		Draw.alpha = oldAlpha;
		super.extractRenderState(g, mx, my, partial);
		if (tooltip != null) {
			g.setTooltipForNextFrame(font, font.split(Draw.ui(tooltip), 220), mx, my);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
		double x = e.x(), y = e.y();
		int button = e.button();
		for (int i = regions.size() - 1; i >= 0; i--) {
			Region r = regions.get(i);
			if (!r.contains(x, y)) continue;
			if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && r.drag != null) {
				activeDrag = r.drag;
				activeDrag.accept(x);
				return true;
			}
			if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && r.left != null) {
				r.left.run();
				return true;
			}
			if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT && r.right != null) {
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
