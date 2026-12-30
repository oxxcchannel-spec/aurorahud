package kz.alish.aurorahud.render;

import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Примитивы рисования поверх GuiGraphicsExtractor. Все цвета проходят через {@link #alpha},
 * поэтому прозрачность модуля и затухание HUD работают для всего сразу.
 */
public final class Draw {
	public enum PanelStyle implements Labeled {
		GLASS("Стекло"), SOLID("Сплошной"), OUTLINE("Только рамка"), UNDERLINE("Подчёркивание"), NONE("Без фона");

		private final String label;

		PanelStyle(String l) {
			this.label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	/** Множитель прозрачности текущего модуля (0..1). */
	public static float alpha = 1f;
	public static boolean textShadow = true;
	public static PanelStyle panelStyle = PanelStyle.GLASS;
	public static int radius = 2;
	public static boolean panelShadow = true;
	/** Свечение панелей в такт музыке (0 — нет). */
	public static int panelGlow = 0;
	/** Гладкие углы и шрифт; выключено — «пиксельный» вид. */
	public static boolean smoothShapes = true;
	public static boolean smoothFont = true;

	private static final Style UI_STYLE = Style.EMPTY.withFont(new FontDescription.Resource(AuroraHud.id("golos"))).withoutShadow();
	private static final Style BOLD_STYLE = Style.EMPTY.withFont(new FontDescription.Resource(AuroraHud.id("golos_bold"))).withoutShadow();

	private record Line(FormattedCharSequence seq, int width) {
	}

	private static final class Lru extends LinkedHashMap<String, Line> {
		Lru() {
			super(256, 0.75f, true);
		}

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Line> e) {
			return size() > 1500;
		}
	}

	private static final Lru UI_LINES = new Lru(), BOLD_LINES = new Lru();

	private static Line line(String s, boolean bold) {
		return (bold ? BOLD_LINES : UI_LINES).computeIfAbsent(s, k -> {
			FormattedCharSequence q = Component.literal(k).withStyle(bold ? BOLD_STYLE : UI_STYLE).getVisualOrderText();
			return new Line(q, font().width(q));
		});
	}

	/** Сбросить ширины строк (после перезагрузки ресурсов). */
	public static void clearTextCache() {
		UI_LINES.clear();
		BOLD_LINES.clear();
	}

	/** Обычный текст → компонент в шрифте интерфейса (для переноса строк и подсказок). */
	public static Component ui(String s) {
		return smoothFont ? Component.literal(s).withStyle(UI_STYLE) : Component.literal(s);
	}

	private Draw() {
	}

	public static Font font() {
		return Minecraft.getInstance().font;
	}

	public static int col(int c) {
		return alpha >= 0.999f ? c : Colors.mulAlpha(c, alpha);
	}

	// ---------- прямоугольники ----------

	public static void rect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
		if (x2 <= x1 || y2 <= y1 || Colors.a(c) == 0) return;
		g.fill(x1, y1, x2, y2, col(c));
	}

	public static void rectWH(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
		rect(g, x, y, x + w, y + h, c);
	}

	public static void gradientV(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int top, int bottom) {
		if (x2 <= x1 || y2 <= y1) return;
		g.fillGradient(x1, y1, x2, y2, col(top), col(bottom));
	}

	/** Горизонтальный градиент полосками по 1px. */
	public static void gradientH(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int left, int right) {
		int w = x2 - x1;
		if (w <= 0 || y2 <= y1) return;
		for (int i = 0; i < w; i++) {
			float t = w == 1 ? 0 : i / (float) (w - 1);
			rect(g, x1 + i, y1, x1 + i + 1, y2, Colors.lerp(left, right, t));
		}
	}

	/** Прямоугольник со скруглёнными углами (радиус в пикселях GUI). */
	public static void round(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		int w = x2 - x1, h = y2 - y1;
		if (w <= 0 || h <= 0) return;
		r = Math.min(r, Math.min(w, h) / 2);
		if (r <= 0) {
			rect(g, x1, y1, x2, y2, c);
			return;
		}
		if (smoothShapes) {
			int cc = col(c);
			if (Colors.a(cc) > 0) Shapes.round(g, x1, y1, x2, y2, r, cc);
			return;
		}
		rect(g, x1, y1 + r, x2, y2 - r, c);
		for (int i = 0; i < r; i++) {
			int inset = inset(r, i);
			rect(g, x1 + inset, y1 + i, x2 - inset, y1 + i + 1, c);
			rect(g, x1 + inset, y2 - i - 1, x2 - inset, y2 - i, c);
		}
	}

	private static int inset(int r, int row) {
		double dy = r - row - 0.5;
		return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
	}

	/** Контур 1px со срезанными углами. */
	public static void outline(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		if (x2 - x1 < 2 || y2 - y1 < 2) return;
		int sr = Math.min(r, Math.min(x2 - x1, y2 - y1) / 2);
		if (smoothShapes && sr > 0) {
			int cc = col(c);
			if (Colors.a(cc) > 0) Shapes.outline(g, x1, y1, x2, y2, sr, cc);
			return;
		}
		int k = Math.min(r, 2);
		rect(g, x1 + k, y1, x2 - k, y1 + 1, c);
		rect(g, x1 + k, y2 - 1, x2 - k, y2, c);
		rect(g, x1, y1 + k, x1 + 1, y2 - k, c);
		rect(g, x2 - 1, y1 + k, x2, y2 - k, c);
		if (k == 2) {
			rect(g, x1 + 1, y1 + 1, x1 + 2, y1 + 2, c);
			rect(g, x2 - 2, y1 + 1, x2 - 1, y1 + 2, c);
			rect(g, x1 + 1, y2 - 2, x1 + 2, y2 - 1, c);
			rect(g, x2 - 2, y2 - 2, x2 - 1, y2 - 1, c);
		}
	}

	/** Панель в глобальном стиле (стекло / сплошная / рамка / подчёркивание / нет). */
	public static void panel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
		panel(g, x1, y1, x2, y2, Theme.get(Theme.Slot.PANEL), Theme.get(Theme.Slot.BORDER));
	}

	public static void panel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int bg, int border) {
		if (panelGlow != 0 && smoothShapes) Shapes.glow(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 6, panelGlow);
		if (panelShadow && panelStyle != PanelStyle.NONE && panelStyle != PanelStyle.UNDERLINE) {
			if (smoothShapes) Shapes.glow(g, x1 + 2, y1 + 3, x2 - 2, y2 + 1, 5, 0x50000000);
			else round(g, x1 + 1, y1 + 2, x2 + 1, y2 + 2, radius, 0x33000000);
		}
		switch (panelStyle) {
			case GLASS -> {
				round(g, x1, y1, x2, y2, radius, bg);
				// блик сверху — ощущение стекла
				rect(g, x1 + Math.max(1, radius), y1 + 1, x2 - Math.max(1, radius), y1 + 2, Colors.withAlpha(0xFFFFFF, 18));
				outline(g, x1, y1, x2, y2, radius, border);
			}
			case SOLID -> round(g, x1, y1, x2, y2, radius, Colors.withAlpha(bg, Math.max(Colors.a(bg), 0xE0)));
			case OUTLINE -> outline(g, x1, y1, x2, y2, radius, Colors.a(border) == 0 ? Colors.withAlpha(0xFFFFFF, 90) : border);
			case UNDERLINE -> rect(g, x1, y2 - 1, x2, y2, Colors.a(border) == 0 ? Theme.get(Theme.Slot.ACCENT) : Colors.withAlpha(border, 255));
			case NONE -> {
			}
		}
	}

	// ---------- окружности ----------

	/**
	 * Кольцо (или его часть). start — угол начала в долях оборота (0 = верх, по часовой),
	 * sweep — доля окружности 0..1. Рисуется строками, поэтому дешёвое.
	 */
	public static void ring(GuiGraphicsExtractor g, float cx, float cy, float radius, float thickness, float start, float sweep, int c) {
		if (sweep <= 0 || Colors.a(c) == 0) return;
		sweep = Math.min(1f, sweep);
		float rOut = radius, rIn = Math.max(0, radius - thickness);
		int y0 = (int) Math.floor(cy - rOut), y1 = (int) Math.ceil(cy + rOut);
		int x0 = (int) Math.floor(cx - rOut), x1 = (int) Math.ceil(cx + rOut);
		boolean full = sweep >= 0.999f;
		for (int y = y0; y < y1; y++) {
			int runStart = Integer.MIN_VALUE;
			for (int x = x0; x <= x1; x++) {
				boolean inside = false;
				if (x < x1) {
					float dx = x + 0.5f - cx, dy = y + 0.5f - cy;
					float d = (float) Math.sqrt(dx * dx + dy * dy);
					if (d <= rOut && d >= rIn) {
						if (full) inside = true;
						else {
							// угол от верха по часовой: atan2(dx, -dy)
							float ang = (float) (Math.atan2(dx, -dy) / (Math.PI * 2));
							if (ang < 0) ang += 1;
							float rel = ang - start;
							rel -= (float) Math.floor(rel);
							inside = rel <= sweep;
						}
					}
				}
				if (inside && runStart == Integer.MIN_VALUE) runStart = x;
				else if (!inside && runStart != Integer.MIN_VALUE) {
					rect(g, runStart, y, x, y + 1, c);
					runStart = Integer.MIN_VALUE;
				}
			}
		}
	}

	public static void disc(GuiGraphicsExtractor g, float cx, float cy, float radius, int c) {
		if (smoothShapes) {
			int cc = col(c);
			if (Colors.a(cc) > 0) Shapes.disc(g, cx, cy, radius, cc);
			return;
		}
		ring(g, cx, cy, radius, radius + 1, 0, 1, c);
	}

	// ---------- текст ----------

	public static void text(GuiGraphicsExtractor g, String s, int x, int y, int c) {
		int cc = col(c);
		if (Colors.a(cc) < 4) return; // почти прозрачный текст не рисуем
		if (smoothFont) smooth(g, line(s, false).seq, x, y, cc);
		else g.text(font(), s, x, y, cc, textShadow);
	}

	/** Гладкий шрифт с тонкой мягкой тенью: обычная тень игры для него слишком грубая. */
	private static void smooth(GuiGraphicsExtractor g, FormattedCharSequence q, int x, int y, int c) {
		if (textShadow) {
			g.pose().pushMatrix();
			g.pose().translate(0.4f, 0.5f);
			g.text(font(), q, x, y, Colors.withAlpha(0x0A0612, Colors.a(c) * 3 / 4), false);
			g.pose().popMatrix();
		}
		g.text(font(), q, x, y, c, false);
	}

	/** Жирный текст (заголовки). */
	public static void bold(GuiGraphicsExtractor g, String s, float x, float y, float scale, int c, boolean centered) {
		int cc = col(c);
		if (Colors.a(cc) < 4) return;
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		int dx = centered ? -boldWidth(s) / 2 : 0;
		if (smoothFont) smooth(g, line(s, true).seq, dx, 0, cc);
		else g.text(font(), s, dx, 0, cc, textShadow);
		g.pose().popMatrix();
	}

	public static int boldWidth(String s) {
		return smoothFont ? line(s, true).width : font().width(s);
	}

	/** Обрезать строку под ширину, добавив «…». */
	public static String fit(String s, int max) {
		if (width(s) <= max) return s;
		int n = s.length();
		while (n > 1 && width(s.substring(0, n) + "…") > max) n--;
		return s.substring(0, n).stripTrailing() + "…";
	}

	public static void textCentered(GuiGraphicsExtractor g, String s, int cx, int y, int c) {
		text(g, s, cx - width(s) / 2, y, c);
	}

	public static void textRight(GuiGraphicsExtractor g, String s, int rightX, int y, int c) {
		text(g, s, rightX - width(s), y, c);
	}

	/** Текст с масштабом (для крупных заголовков и мелких подписей). */
	public static void textScaled(GuiGraphicsExtractor g, String s, float x, float y, float scale, int c, boolean centered) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(scale, scale);
		int w = width(s);
		text(g, s, centered ? -w / 2 : 0, 0, c);
		g.pose().popMatrix();
	}

	public static int width(String s) {
		return smoothFont ? line(s, false).width : font().width(s);
	}

	// ---------- предметы и спрайты ----------

	public static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
		if (stack == null || stack.isEmpty()) return;
		g.item(stack, x, y);
	}

	public static void sprite(GuiGraphicsExtractor g, Identifier sprite, int x, int y, int w, int h) {
		int c = col(0xFFFFFFFF);
		if (Colors.a(c) < 4) return;
		g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h, c);
	}

	/** Короткая запись чисел: 12.5 → «12.5», 12.0 → «12». */
	public static String num(float v) {
		float r = Math.round(v * 10) / 10f;
		if (Math.abs(r - Math.round(r)) < 0.05f) return Integer.toString(Math.round(r));
		return String.format(java.util.Locale.ROOT, "%.1f", r);
	}

	public static String time(int ticks) {
		int s = Math.max(0, ticks / 20);
		if (s >= 3600) return (s / 3600) + "ч";
		return (s / 60) + ":" + String.format("%02d", s % 60);
	}
}
