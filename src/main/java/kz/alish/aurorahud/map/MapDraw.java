package kz.alish.aurorahud.map;

import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
	public static void tiles(GuiGraphicsExtractor g, int layer, float sx, float sy, double wx, double wz, float scale,
							 int x1, int y1, int x2, int y2, boolean loadNew, int maxUploads) {
		boolean cave = layer != MapDepth.SURFACE;
		// под пещерами тускло видна поверхность — так проще понять, где ты
		if (cave && !MapDepth.nether(MapStorage.get().dimension()) && (MapScanner.settings == null || MapScanner.settings.caveBackdrop.on())) {
			float a = Draw.alpha;
			Draw.alpha = a * 0.16f;
			tiles(g, MapDepth.SURFACE, sx, sy, wx, wz, scale, x1, y1, x2, y2, false, maxUploads);
			Draw.alpha = a;
		}
		layer(g, layer, sx, sy, wx, wz, scale, x1, y1, x2, y2, loadNew, maxUploads);
	}

	private static void layer(GuiGraphicsExtractor g, int layer, float sx, float sy, double wx, double wz, float scale,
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
				MapRegion r = st.region(layer, rx, rz, false);
				if (r == null && (loadNew || st.existsOnDisk(layer, rx, rz))) r = st.region(layer, rx, rz, true);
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
	public static void arrow(GuiGraphicsExtractor g, float cx, float cy, float angleDeg, float size, int fill, int outline) {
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
	public static void marker(GuiGraphicsExtractor g, float x, float y, int color, String label, boolean showLabel) {
		int xi = Math.round(x), yi = Math.round(y);
		for (int i = 0; i < 4; i++) Draw.rect(g, xi - i, yi - 3 + i, xi + i + 1, yi - 2 + i, color);
		for (int i = 0; i < 3; i++) Draw.rect(g, xi - 2 + i, yi + 1 + i, xi + 3 - i, yi + 2 + i, color);
		Draw.rect(g, xi, yi - 3, xi + 1, yi + 4, Colors.shade(color, 0.4f));
		if (showLabel && label != null) {
			Draw.textScaled(g, label, x, y + 5, 0.6f, color, true);
		}
	}

	/** Метка-значок: кружок цвета метки с иконкой внутри и подписью снизу. */
	public static void badge(GuiGraphicsExtractor g, float x, float y, int color, String icon, String label, boolean showLabel, float size) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size, size);
		Draw.disc(g, 0, 0, 6.5f, 0xD0000000);
		Draw.disc(g, 0, 0, 5.5f, color);
		Draw.disc(g, -1.2f, -1.4f, 2.5f, Colors.withAlpha(0xFFFFFF, 45));
		Draw.textScaled(g, icon, 0.5f, -3f, 0.75f, 0xFFFFFFFF, true);
		if (showLabel && label != null && !label.isEmpty()) {
			int tw = Math.round(Draw.width(label) * 0.7f);
			Draw.rect(g, -tw / 2 - 2, 7, tw / 2 + 3, 14, 0x90000000);
			Draw.textScaled(g, label, 0.5f, 7.5f, 0.7f, color, true);
		}
		g.pose().popMatrix();
	}

	/**
	 * Зона: полупрозрачная заливка, рамка и подпись по центру. Возвращает прямоугольник подписи
	 * {x1, y1, x2, y2} в экранных координатах (для наведения), или null, если подпись не поместилась.
	 */
	public static int[] zone(GuiGraphicsExtractor g, Zone z, float sx, float sy, double wx, double wz, float scale, boolean label, float maxText) {
		float x1 = sx + (float) ((z.x1 - wx) * scale), y1 = sy + (float) ((z.z1 - wz) * scale);
		float x2 = sx + (float) ((z.x2 + 1 - wx) * scale), y2 = sy + (float) ((z.z2 + 1 - wz) * scale);
		int ix1 = Math.round(x1), iy1 = Math.round(y1), ix2 = Math.max(ix1 + 1, Math.round(x2)), iy2 = Math.max(iy1 + 1, Math.round(y2));
		if (z.fill) Draw.rect(g, ix1, iy1, ix2, iy2, Colors.withAlpha(z.color, 48));
		int edge = Colors.withAlpha(z.color, 210);
		// пунктирная рамка, чтобы зона читалась поверх любого ландшафта
		dashH(g, ix1, ix2, iy1, edge);
		dashH(g, ix1, ix2, iy2 - 1, edge);
		dashV(g, iy1, iy2, ix1, edge);
		dashV(g, iy1, iy2, ix2 - 1, edge);
		if (!label) return null;
		String text = z.label();
		float w = ix2 - ix1, h = iy2 - iy1;
		float ts = Math.min(maxText, Math.min((w - 6) / Math.max(1, Draw.width(text)), (h - 4) / 9f));
		if (ts < 0.45f) {
			// мелкая зона — подпись над ней
			ts = Math.min(maxText, 0.6f);
			float cx = (ix1 + ix2) / 2f;
			int tw = Math.round(Draw.width(text) * ts);
			int ly = Math.round(iy1 - 9 * ts - 3);
			Draw.rect(g, Math.round(cx) - tw / 2 - 2, ly - 1, Math.round(cx) + tw / 2 + 2, Math.round(ly + 9 * ts + 1), 0x90000000);
			Draw.textScaled(g, text, cx, ly, ts, z.color, true);
			return new int[]{Math.round(cx) - tw / 2 - 2, ly - 1, Math.round(cx) + tw / 2 + 2, Math.round(ly + 9 * ts + 1)};
		}
		float cx = (ix1 + ix2) / 2f, cy = (iy1 + iy2) / 2f - 4.5f * ts;
		int tw = Math.round(Draw.width(text) * ts);
		Draw.rect(g, Math.round(cx) - tw / 2 - 3, Math.round(cy) - 2, Math.round(cx) + tw / 2 + 3, Math.round(cy + 9 * ts + 1), 0x80000000);
		Draw.textScaled(g, text, cx, cy, ts, Colors.shade(z.color, 0.25f), true);
		return new int[]{Math.round(cx) - tw / 2 - 3, Math.round(cy) - 2, Math.round(cx) + tw / 2 + 3, Math.round(cy + 9 * ts + 1)};
	}

	private static void dashH(GuiGraphicsExtractor g, int x1, int x2, int y, int c) {
		for (int x = x1; x < x2; x += 6) Draw.rect(g, x, y, Math.min(x2, x + 4), y + 1, c);
	}

	private static void dashV(GuiGraphicsExtractor g, int y1, int y2, int x, int c) {
		for (int y = y1; y < y2; y += 6) Draw.rect(g, x, y, x + 1, Math.min(y2, y + 4), c);
	}
}
