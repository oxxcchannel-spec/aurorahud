package kz.alish.auroraphone.render;

import kz.alish.auroraphone.AuroraPhone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Примитивы рисования интерфейса телефона. */
public final class Draw {
	public static float alpha = 1f;
	private static final Style UI = Style.EMPTY.withFont(new FontDescription.Resource(AuroraPhone.id("golos"))).withoutShadow();
	private static final Style BOLD = Style.EMPTY.withFont(new FontDescription.Resource(AuroraPhone.id("golos_bold"))).withoutShadow();
	private static final Map<String, Identifier> ICONS = new HashMap<>();

	private record Line(FormattedCharSequence seq, int width) {
	}

	private static final class Lru extends LinkedHashMap<String, Line> {
		Lru() {
			super(256, 0.75f, true);
		}

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Line> e) {
			return size() > 800;
		}
	}

	private static final Lru LINES = new Lru(), BOLDS = new Lru();

	private Draw() {
	}

	public static void clearCache() {
		LINES.clear();
		BOLDS.clear();
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	private static Line line(String s, boolean bold) {
		return (bold ? BOLDS : LINES).computeIfAbsent(s, k -> {
			FormattedCharSequence q = Component.literal(k).withStyle(bold ? BOLD : UI).getVisualOrderText();
			return new Line(q, font().width(q));
		});
	}

	public static int col(int c) {
		return alpha >= 0.999f ? c : Colors.mulAlpha(c, alpha);
	}

	public static void rect(GuiGraphics g, int x1, int y1, int x2, int y2, int c) {
		if (x2 > x1 && y2 > y1 && Colors.a(col(c)) > 0) g.fill(x1, y1, x2, y2, col(c));
	}

	public static void gradient(GuiGraphics g, int x1, int y1, int x2, int y2, int top, int bottom) {
		if (x2 > x1 && y2 > y1) g.fillGradient(x1, y1, x2, y2, col(top), col(bottom));
	}

	public static void round(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int c) {
		if (x2 <= x1 || y2 <= y1) return;
		r = Math.min(r, Math.min(x2 - x1, y2 - y1) / 2);
		if (r <= 0) rect(g, x1, y1, x2, y2, c);
		else if (Colors.a(col(c)) > 0) Shapes.round(g, x1, y1, x2, y2, r, col(c));
	}

	public static void outline(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int c) {
		if (x2 - x1 > 2 && y2 - y1 > 2 && Colors.a(col(c)) > 0) Shapes.outline(g, x1, y1, x2, y2, Math.min(r, Math.min(x2 - x1, y2 - y1) / 2), col(c));
	}

	public static void disc(GuiGraphics g, float cx, float cy, float r, int c) {
		if (Colors.a(col(c)) > 0) Shapes.disc(g, cx, cy, r, col(c));
	}

	private static void put(GuiGraphics g, Line l, float x, float y, float k, int c, int align) {
		int cc = col(c);
		if (Colors.a(cc) < 6) return;
		g.pose().pushMatrix();
		g.pose().translate(x - (align == 0 ? 0 : align == 1 ? l.width * k / 2f : l.width * k), y);
		g.pose().scale(k, k);
		g.drawString(font(), l.seq, 0, 0, cc, false);
		g.pose().popMatrix();
	}

	/** align: 0 — слева, 1 — по центру, 2 — справа. */
	public static void text(GuiGraphics g, String s, float x, float y, float k, int c, int align) {
		put(g, line(s, false), x, y, k, c, align);
	}

	public static void bold(GuiGraphics g, String s, float x, float y, float k, int c, int align) {
		put(g, line(s, true), x, y, k, c, align);
	}

	public static float width(String s, float k) {
		return line(s, false).width * k;
	}

	public static String fit(String s, float max, float k) {
		if (width(s, k) <= max) return s;
		int n = s.length();
		while (n > 1 && width(s.substring(0, n) + "…", k) > max) n--;
		return s.substring(0, n).stripTrailing() + "…";
	}

	public static List<FormattedCharSequence> wrap(String s, float max, float k) {
		return font().split(Component.literal(s).withStyle(UI), Math.max(10, (int) (max / k)));
	}

	public static void seq(GuiGraphics g, FormattedCharSequence q, float x, float y, float k, int c) {
		put(g, new Line(q, 0), x, y, k, c, 0);
	}

	public static int width(FormattedCharSequence q) {
		return font().width(q);
	}

	public static void icon(GuiGraphics g, String name, float cx, float cy, float size, int c) {
		Identifier id = ICONS.computeIfAbsent(name, k -> {
			Identifier i = AuroraPhone.id("icon/" + k);
			Minecraft mc = Minecraft.getInstance();
			try (var in = mc.getResourceManager().open(AuroraPhone.id("textures/icon/" + k + ".png"))) {
				mc.getTextureManager().register(i, new Shapes.Smooth("icon " + k, com.mojang.blaze3d.platform.NativeImage.read(in)));
			} catch (Exception e) {
				AuroraPhone.LOG.warn("Нет иконки {}", k);
			}
			return i;
		});
		if (Colors.a(col(c)) < 6) return;
		g.pose().pushMatrix();
		g.pose().translate(cx - size / 2, cy - size / 2);
		g.pose().scale(size / 64f, size / 64f);
		g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, 64, 64, 64, 64, 64, 64, col(c));
		g.pose().popMatrix();
	}

	/** Картинка с сохранением пропорций: заполняет область, лишнее обрезается по краям. */
	public static void cover(GuiGraphics g, Identifier id, int tw, int th, int x, int y, int w, int h) {
		if (tw <= 0 || th <= 0) return;
		float k = Math.max(w / (float) tw, h / (float) th);
		int uw = Math.max(1, Math.round(w / k)), vh = Math.max(1, Math.round(h / k));
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, (tw - uw) / 2f, (th - vh) / 2f, w, h, uw, vh, tw, th, col(0xFFFFFFFF));
	}
}
