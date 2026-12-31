package kz.alish.craftofon.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Рисование в стиле самой игры: её шрифт, кнопки, предметы и блоки. */
public final class Mc {
	private static final Map<String, ItemStack> ITEMS = new HashMap<>();
	private static final Map<String, Identifier> IDS = new HashMap<>();

	private Mc() {
	}

	public static Font font() {
		return Minecraft.getInstance().font;
	}

	private static Identifier id(String p) {
		return IDS.computeIfAbsent(p, Identifier::withDefaultNamespace);
	}

	public static void rect(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
		g.fill(x1, y1, x2, y2, c);
	}

	/** На сколько точек срезан ряд у скруглённого угла. */
	public static int cut(int r, int row) {
		double d = r - row - 0.5;
		return (int) Math.round(r - Math.sqrt(r * r - d * d));
	}

	/** Прямоугольник со скруглёнными углами. */
	public static void rr(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		grad(g, x1, y1, x2, y2, r, c, c);
	}

	private static int mix(int a, int b, float t) {
		int r = 0;
		for (int s = 0; s < 32; s += 8) r |= Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * t) << s;
		return r;
	}

	/** То же с переходом цвета сверху вниз. */
	public static void grad(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int top, int low) {
		int h = y2 - y1;
		if (h <= 0 || x2 <= x1) return;
		r = Math.min(r, Math.min(h, x2 - x1) / 2);
		for (int i = 0; i < r; ) {
			int c = cut(r, i), e = i + 1;
			while (e < r && cut(r, e) == c) e++;
			g.fill(x1 + c, y1 + i, x2 - c, y1 + e, top == low ? top : mix(top, low, (i + e) / 2f / h));
			g.fill(x1 + c, y2 - e, x2 - c, y2 - i, top == low ? top : mix(top, low, 1 - (i + e) / 2f / h));
			i = e;
		}
		if (y2 - r <= y1 + r) return;
		if (top == low) g.fill(x1, y1 + r, x2, y2 - r, top);
		else g.fillGradient(x1, y1 + r, x2, y2 - r, mix(top, low, r / (float) h), mix(top, low, 1 - r / (float) h));
	}

	/** Тонкая рамка по скруглённому краю. */
	public static void ring(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		r = Math.min(r, Math.min(y2 - y1, x2 - x1) / 2);
		int at = r == 0 ? 0 : cut(r, 0);
		g.fill(x1 + at, y1, x2 - at, y1 + 1, c);
		g.fill(x1 + at, y2 - 1, x2 - at, y2, c);
		for (int i = 1; i < r; i++) {
			int a = cut(r, i), b = Math.max(cut(r, i - 1), a + 1);
			g.fill(x1 + a, y1 + i, x1 + b, y1 + i + 1, c);
			g.fill(x2 - b, y1 + i, x2 - a, y1 + i + 1, c);
			g.fill(x1 + a, y2 - i - 1, x1 + b, y2 - i, c);
			g.fill(x2 - b, y2 - i - 1, x2 - a, y2 - i, c);
		}
		int m = Math.max(1, r);
		g.fill(x1, y1 + m, x1 + 1, y2 - m, c);
		g.fill(x2 - 1, y1 + m, x2, y2 - m, c);
	}

	/** Закрасить уголки снаружи скругления: картинка под ними кажется скруглённой. */
	public static void corners(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		for (int i = 0; i < r; i++) {
			int a = cut(r, i);
			if (a == 0) break;
			g.fill(x1, y1 + i, x1 + a, y1 + i + 1, c);
			g.fill(x2 - a, y1 + i, x2, y1 + i + 1, c);
			g.fill(x1, y2 - i - 1, x1 + a, y2 - i, c);
			g.fill(x2 - a, y2 - i - 1, x2, y2 - i, c);
		}
	}

	/** Корпус телефона: скруглённая рамка с бликом и чёрным экраном внутри; b — толщина рамки. */
	public static void phone(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int b, int c) {
		grad(g, x1, y1, x2, y2, 8, shade(c, 0.12f), shade(c, -0.16f));
		ring(g, x1, y1, x2, y2, 8, shade(c, 0.4f));
		ring(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, 8, shade(c, -0.3f));
		rr(g, x1 + b - 2, y1 + b - 2, x2 - b + 2, y2 - b + 2, 8, 0xFF08080B);
	}

	/** Вдавленная рамка, как у ячейки: внутри x1…x2, y1…y2. */
	public static void inset(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int fill) {
		g.fill(x1 - 1, y1 - 1, x2, y1, 0xFF373737);
		g.fill(x1 - 1, y1, x1, y2, 0xFF373737);
		g.fill(x1, y2, x2 + 1, y2 + 1, 0xFFFFFFFF);
		g.fill(x2, y1, x2 + 1, y2, 0xFFFFFFFF);
		if (fill != 0) g.fill(x1, y1, x2, y2, fill);
	}

	public static void frame(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c) {
		g.fill(x1, y1, x2, y1 + 1, c);
		g.fill(x1, y2 - 1, x2, y2, c);
		g.fill(x1, y1 + 1, x1 + 1, y2 - 1, c);
		g.fill(x2 - 1, y1 + 1, x2, y2 - 1, c);
	}

	public static void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, id(name), x, y, w, h);
	}

	public static void button(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, boolean hover, boolean on) {
		sprite(g, !on ? "widget/button_disabled" : hover ? "widget/button_highlighted" : "widget/button", x1, y1, x2 - x1, y2 - y1);
	}

	/** Светлее или темнее: k от −1 до 1. */
	public static int shade(int c, float k) {
		int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, t = k > 0 ? 255 : 0;
		float a = Math.abs(k);
		return c & 0xFF000000 | (int) (r + (t - r) * a) << 16 | (int) (g + (t - g) * a) << 8 | (int) (b + (t - b) * a);
	}

	/** Цветная кнопка: скруглённая, с мягким переходом и бликом сверху. */
	public static void bevel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c, boolean hover) {
		bevel(g, x1, y1, x2, y2, c, hover, Math.max(2, Math.min(8, Math.min(x2 - x1, y2 - y1) / 4)));
	}

	public static void bevel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c, boolean hover, int r) {
		if (hover) c = shade(c, 0.14f);
		grad(g, x1, y1, x2, y2, r, shade(c, 0.17f), shade(c, -0.17f));
		int a = cut(Math.min(r, (y2 - y1) / 2), 0);
		g.fill(x1 + a, y1, x2 - a, y1 + 1, 0x48FFFFFF);
		g.fill(x1 + a, y2 - 1, x2 - a, y2, 0x40000000);
		if (hover) ring(g, x1, y1, x2, y2, r, 0xD0FFFFFF);
	}

	/** Блок 16×16 с подкраской; size — размер на экране. */
	public static void block(GuiGraphicsExtractor g, String name, int x, int y, int size, int tint) {
		Identifier t = IDS.computeIfAbsent("block:" + name, k -> Identifier.withDefaultNamespace("textures/block/" + name + ".png"));
		g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, 0, 0, size, size, 16, 16, 16, 16, tint);
	}

	/** Замостить область блоком. */
	public static void tile(GuiGraphicsExtractor g, String name, int x1, int y1, int x2, int y2, int tint) {
		Identifier t = IDS.computeIfAbsent("block:" + name, k -> Identifier.withDefaultNamespace("textures/block/" + name + ".png"));
		for (int y = y1; y < y2; y += 16) for (int x = x1; x < x2; x += 16) {
			int w = Math.min(16, x2 - x), h = Math.min(16, y2 - y);
			g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, 0, 0, w, h, w, h, 16, 16, tint);
		}
	}

	/** Страница книги из самой игры, 146 пикселей в ширину, любой высоты до 180. */
	public static void book(GuiGraphicsExtractor g, int x, int y, int h) {
		Identifier t = id("textures/gui/book.png");
		int low = Math.min(h / 2, 24);
		g.blit(RenderPipelines.GUI_TEXTURED, t, x, y, 20, 1, 146, h - low, 256, 256);
		g.blit(RenderPipelines.GUI_TEXTURED, t, x, y + h - low, 20, 181 - low, 146, low, 256, 256);
	}

	public static void item(GuiGraphicsExtractor g, String name, int x, int y) {
		g.item(ITEMS.computeIfAbsent(name, k -> new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(k)))), x, y);
	}

	public static int width(String s) {
		return font().width(s);
	}

	public static String fit(String s, int max) {
		if (width(s) <= max) return s;
		int n = s.length();
		while (n > 1 && width(s.substring(0, n) + "…") > max) n--;
		return s.substring(0, n).stripTrailing() + "…";
	}

	/** align: 0 — слева, 1 — по центру, 2 — справа. */
	public static void text(GuiGraphicsExtractor g, String s, int x, int y, int c, int align, boolean shadow) {
		int w = align == 0 ? 0 : width(s);
		g.text(font(), s, x - (align == 1 ? w / 2 : w), y, c, shadow);
	}

	public static void white(GuiGraphicsExtractor g, String s, int x, int y, int align) {
		text(g, s, x, y, 0xFFFFFFFF, align, true);
	}

	public static void big(GuiGraphicsExtractor g, String s, int cx, int y, int k, int c) {
		g.pose().pushMatrix();
		g.pose().translate(cx - width(s) * k / 2f, y);
		g.pose().scale(k, k);
		g.text(font(), s, 0, 0, c, true);
		g.pose().popMatrix();
	}

	public static List<FormattedCharSequence> wrap(String s, int max) {
		return font().split(Component.literal(s), max);
	}

	/** Картинка с сохранением пропорций: заполняет область, лишнее обрезается по краям. */
	public static void cover(GuiGraphicsExtractor g, Identifier id, int tw, int th, int x, int y, int w, int h) {
		if (tw <= 0 || th <= 0) return;
		float k = Math.max(w / (float) tw, h / (float) th);
		int uw = Math.max(1, Math.round(w / k)), vh = Math.max(1, Math.round(h / k));
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, (tw - uw) / 2f, (th - vh) / 2f, w, h, uw, vh, tw, th, 0xFFFFFFFF);
	}
}
