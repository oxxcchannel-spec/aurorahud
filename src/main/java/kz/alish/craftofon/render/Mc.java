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

	/** Выпуклая панель, как у сундука. */
	public static void panel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
		g.fill(x1 + 1, y1, x2 - 1, y2, 0xFF000000);
		g.fill(x1, y1 + 1, x2, y2 - 1, 0xFF000000);
		g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xFFC6C6C6);
		g.fill(x1 + 1, y1 + 1, x2 - 2, y1 + 3, 0xFFFFFFFF);
		g.fill(x1 + 1, y1 + 1, x1 + 3, y2 - 2, 0xFFFFFFFF);
		g.fill(x1 + 2, y2 - 3, x2 - 1, y2 - 1, 0xFF555555);
		g.fill(x2 - 3, y1 + 2, x2 - 1, y2 - 1, 0xFF555555);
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

	/** Цветная выпуклая кнопка в духе игры. */
	public static void bevel(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int c, boolean hover) {
		if (hover) c = shade(c, 0.18f);
		g.fill(x1 + 1, y1, x2 - 1, y2, 0xFF000000);
		g.fill(x1, y1 + 1, x2, y2 - 1, 0xFF000000);
		g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, c);
		g.fill(x1 + 1, y1 + 1, x2 - 1, y1 + 2, shade(c, 0.35f));
		g.fill(x1 + 1, y1 + 1, x1 + 2, y2 - 1, shade(c, 0.2f));
		g.fill(x1 + 1, y2 - 3, x2 - 1, y2 - 1, shade(c, -0.3f));
		g.fill(x2 - 2, y1 + 2, x2 - 1, y2 - 1, shade(c, -0.2f));
		if (hover) frame(g, x1, y1, x2, y2, 0xFFFFFFFF);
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
