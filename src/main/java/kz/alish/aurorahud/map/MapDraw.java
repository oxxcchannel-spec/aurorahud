package kz.alish.aurorahud.map;

import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Общая отрисовка тайлов карты для миникарты и большой карты. */
public final class MapDraw {
	private static int uploadsThisFrame;
	private static long frameStamp;

	private MapDraw() {
	}

	/**
	 * Нарисовать область мира. Экранная точка (sx, sy) соответствует мировой (wx, wz); scale — пикселей на блок.
	 * Рисует в прямоугольнике [x1,y1]-[x2,y2] (обрезка уже должна быть включена вызывающим).
	 */
	public static void tiles(GuiGraphics g, float sx, float sy, double wx, double wz, float scale,
							 int x1, int y1, int x2, int y2, boolean loadNew, int maxUploads) {
		long now = System.nanoTime() / 16_000_000L;
		if (now != frameStamp) {
			frameStamp = now;
			uploadsThisFrame = 0;
		}
		double minWx = wx + (x1 - sx) / scale, maxWx = wx + (x2 - sx) / scale;
		double minWz = wz + (y1 - sy) / scale, maxWz = wz + (y2 - sy) / scale;
		int rx0 = (int) Math.floor(minWx / MapRegion.SIZE), rx1 = (int) Math.floor(maxWx / MapRegion.SIZE);
		int rz0 = (int) Math.floor(minWz / MapRegion.SIZE), rz1 = (int) Math.floor(maxWz / MapRegion.SIZE);
		if ((rx1 - rx0 + 1) * (rz1 - rz0 + 1) > 400) return; // слишком далеко отдалено
		MapStorage st = MapStorage.get();
		int color = Colors.mulAlpha(0xFFFFFFFF, Draw.alpha);
		for (int rx = rx0; rx <= rx1; rx++) {
			for (int rz = rz0; rz <= rz1; rz++) {
				MapRegion r = st.region(rx, rz, false);
				if (r == null && (loadNew || st.existsOnDisk(rx, rz))) r = st.region(rx, rz, true);
				if (r == null || !r.loaded()) continue;
				boolean allow = !r.needsUpload() || uploadsThisFrame < maxUploads;
				if (r.needsUpload() && allow) uploadsThisFrame++;
				Identifier id = r.texture(allow);
				if (id == null) continue;
				float px = sx + (float) ((rx * (double) MapRegion.SIZE - wx) * scale);
				float pz = sy + (float) ((rz * (double) MapRegion.SIZE - wz) * scale);
				g.pose().pushMatrix();
				g.pose().translate(px, pz);
				g.pose().scale(scale, scale);
				g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, MapRegion.SIZE, MapRegion.SIZE, MapRegion.SIZE, MapRegion.SIZE, color);
				g.pose().popMatrix();
			}
		}
	}

	/** Стрелка игрока, повёрнутая по углу (градусы, 0 = вверх, по часовой). */
	public static void arrow(GuiGraphics g, float cx, float cy, float angleDeg, float size, int fill, int outline) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().rotate((float) Math.toRadians(angleDeg));
		int s = Math.round(size);
		for (int row = -s; row <= s; row++) {
			float t = (row + s) / (float) (2 * s);
			int half = Math.round(t * s * 0.8f);
			if (row > s / 2) half = Math.max(0, half - (row - s / 2) * 2);
			Draw.rect(g, -half - 1, row, half + 2, row + 1, outline);
		}
		for (int row = -s + 1; row < s; row++) {
			float t = (row + s) / (float) (2 * s);
			int half = Math.round(t * s * 0.8f) - 1;
			if (row > s / 2) half = Math.max(-1, half - (row - s / 2) * 2);
			if (half >= 0) Draw.rect(g, -half, row, half + 1, row + 1, fill);
		}
		g.pose().popMatrix();
	}

	/** Ромбик метки с буквами. */
	public static void marker(GuiGraphics g, float x, float y, int color, String label, boolean showLabel) {
		int xi = Math.round(x), yi = Math.round(y);
		for (int i = 0; i < 4; i++) Draw.rect(g, xi - i, yi - 3 + i, xi + i + 1, yi - 2 + i, color);
		for (int i = 0; i < 3; i++) Draw.rect(g, xi - 2 + i, yi + 1 + i, xi + 3 - i, yi + 2 + i, color);
		Draw.rect(g, xi, yi - 3, xi + 1, yi + 4, Colors.shade(color, 0.4f));
		if (showLabel && label != null) {
			Draw.textScaled(g, label, x, y + 5, 0.6f, color, true);
		}
	}
}
