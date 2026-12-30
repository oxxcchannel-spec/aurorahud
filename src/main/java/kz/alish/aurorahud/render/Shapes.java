package kz.alish.aurorahud.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Гладкие формы для интерфейса: круги, кольца и мягкие тени. Маска создаётся один раз ровно под
 * нужный размер в пикселях экрана, поэтому углы ровные при любом масштабе интерфейса.
 */
public final class Shapes {
	/** Текстура со сглаживанием при растягивании. */
	public static final class Smooth extends DynamicTexture {
		public Smooth(String name, NativeImage img) {
			super(() -> name, img);
			this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		}
	}

	private static final Map<Integer, Identifier> DISCS = new HashMap<>();
	private static final Map<Integer, Identifier> RINGS = new HashMap<>();
	private static Identifier shadow;
	private static final int SH = 64;

	private Shapes() {
	}

	/** Сколько пикселей экрана в одной единице текущей системы координат. */
	public static float pixelScale(GuiGraphicsExtractor g) {
		var m = g.pose();
		float s = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01());
		return Math.max(0.25f, s * Minecraft.getInstance().getWindow().getGuiScale());
	}

	private static float cover(float d) {
		return Math.max(0f, Math.min(1f, d + 0.5f));
	}

	private static Identifier register(String name, NativeImage img) {
		Identifier id = AuroraHud.id("dyn/" + name);
		Minecraft.getInstance().getTextureManager().register(id, new Smooth("aurora " + name, img));
		return id;
	}

	private static Identifier disc(int r) {
		return DISCS.computeIfAbsent(r, k -> {
			NativeImage img = new NativeImage(2 * r, 2 * r, false);
			for (int y = 0; y < 2 * r; y++)
				for (int x = 0; x < 2 * r; x++) {
					float d = r - (float) Math.hypot(x + 0.5 - r, y + 0.5 - r);
					img.setPixel(x, y, (Math.round(cover(d) * 255) << 24) | 0xFFFFFF);
				}
			return register("disc_" + r, img);
		});
	}

	private static Identifier ringTex(int r, int t) {
		return RINGS.computeIfAbsent(r * 1000 + t, k -> {
			NativeImage img = new NativeImage(2 * r, 2 * r, false);
			for (int y = 0; y < 2 * r; y++)
				for (int x = 0; x < 2 * r; x++) {
					float h = (float) Math.hypot(x + 0.5 - r, y + 0.5 - r);
					float a = Math.min(cover(r - h), cover(h - (r - t)));
					img.setPixel(x, y, (Math.round(a * 255) << 24) | 0xFFFFFF);
				}
			return register("ring_" + r + "_" + t, img);
		});
	}

	private static Identifier shadowTex() {
		if (shadow == null) {
			NativeImage img = new NativeImage(2 * SH, 2 * SH, false);
			for (int y = 0; y < 2 * SH; y++)
				for (int x = 0; x < 2 * SH; x++) {
					float d = 1f - (float) Math.hypot(x + 0.5 - SH, y + 0.5 - SH) / SH;
					d = Math.max(0, Math.min(1, d));
					float a = d * d * (3 - 2 * d);
					img.setPixel(x, y, (Math.round(a * 255) << 24) | 0xFFFFFF);
				}
			shadow = register("shadow", img);
		}
		return shadow;
	}

	private static void quad(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h, float u, float v, int uw, int vh, int size, int c) {
		if (w <= 0 || h <= 0) return;
		g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, u, v, w, h, uw, vh, size, size, c);
	}

	private static int radiusPx(GuiGraphicsExtractor g, int r) {
		return Math.max(1, Math.min(160, Math.round(r * pixelScale(g))));
	}

	/** Скруглённый прямоугольник; цвет уже с учётом общей прозрачности. */
	static void round(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		int p = radiusPx(g, r);
		Identifier id = disc(p);
		g.fill(x1 + r, y1, x2 - r, y2, c);
		g.fill(x1, y1 + r, x1 + r, y2 - r, c);
		g.fill(x2 - r, y1 + r, x2, y2 - r, c);
		corners(g, id, x1, y1, x2, y2, r, p, c);
	}

	private static void corners(GuiGraphicsExtractor g, Identifier id, int x1, int y1, int x2, int y2, int r, int p, int c) {
		quad(g, id, x1, y1, r, r, 0, 0, p, p, 2 * p, c);
		quad(g, id, x2 - r, y1, r, r, p, 0, p, p, 2 * p, c);
		quad(g, id, x1, y2 - r, r, r, 0, p, p, p, 2 * p, c);
		quad(g, id, x2 - r, y2 - r, r, r, p, p, p, p, 2 * p, c);
	}

	/** Тонкая рамка толщиной 1 единицу. */
	static void outline(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int c) {
		int p = radiusPx(g, r);
		int t = Math.max(1, Math.min(p, Math.round(pixelScale(g))));
		g.fill(x1 + r, y1, x2 - r, y1 + 1, c);
		g.fill(x1 + r, y2 - 1, x2 - r, y2, c);
		g.fill(x1, y1 + r, x1 + 1, y2 - r, c);
		g.fill(x2 - 1, y1 + r, x2, y2 - r, c);
		corners(g, ringTex(p, t), x1, y1, x2, y2, r, p, c);
	}

	/** Круг с дробным центром. */
	static void disc(GuiGraphicsExtractor g, float cx, float cy, float r, int c) {
		int p = Math.max(1, Math.min(160, Math.round(r * pixelScale(g))));
		g.pose().pushMatrix();
		g.pose().translate(cx - r, cy - r);
		float k = r * 2 / 64f;
		g.pose().scale(k, k);
		quad(g, disc(p), 0, 0, 64, 64, 0, 0, 2 * p, 2 * p, 2 * p, c);
		g.pose().popMatrix();
	}

	/** Мягкая тень или свечение вокруг прямоугольника. */
	public static void glow(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int size, int color) {
		int c = Draw.col(color);
		if (Colors.a(c) < 2 || size <= 0) return;
		Identifier id = shadowTex();
		int s = size, in = Math.min(s, Math.min(x2 - x1, y2 - y1) / 2);
		int ax = x1 + in, ay = y1 + in, bx = x2 - in, by = y2 - in;
		int k = s + in;
		quad(g, id, ax - k, ay - k, k, k, 0, 0, SH, SH, 2 * SH, c);
		quad(g, id, bx, ay - k, k, k, SH, 0, SH, SH, 2 * SH, c);
		quad(g, id, ax - k, by, k, k, 0, SH, SH, SH, 2 * SH, c);
		quad(g, id, bx, by, k, k, SH, SH, SH, SH, 2 * SH, c);
		quad(g, id, ax, ay - k, bx - ax, k, SH, 0, 0, SH, 2 * SH, c);
		quad(g, id, ax, by, bx - ax, k, SH, SH, 0, SH, 2 * SH, c);
		quad(g, id, ax - k, ay, k, by - ay, 0, SH, SH, 0, 2 * SH, c);
		quad(g, id, bx, ay, k, by - ay, SH, SH, SH, 0, 2 * SH, c);
		if (bx > ax && by > ay) g.fill(ax, ay, bx, by, c);
	}
}
