package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.render.Colors;
import org.joml.Matrix4f;

/** Отрисовка кубиков с затенением граней — косметика выглядит объёмной, «как из блоков». */
public final class Voxel {
	private Voxel() {
	}

	public static void cube(VertexConsumer v, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
		int top = c, side = Colors.shade(c, -0.15f), front = Colors.shade(c, -0.25f), bottom = Colors.shade(c, -0.4f);
		// -Z
		v.addVertex(m, x0, y0, z0).setColor(front);
		v.addVertex(m, x0, y1, z0).setColor(front);
		v.addVertex(m, x1, y1, z0).setColor(front);
		v.addVertex(m, x1, y0, z0).setColor(front);
		// +Z
		v.addVertex(m, x1, y0, z1).setColor(front);
		v.addVertex(m, x1, y1, z1).setColor(front);
		v.addVertex(m, x0, y1, z1).setColor(front);
		v.addVertex(m, x0, y0, z1).setColor(front);
		// -X
		v.addVertex(m, x0, y0, z1).setColor(side);
		v.addVertex(m, x0, y1, z1).setColor(side);
		v.addVertex(m, x0, y1, z0).setColor(side);
		v.addVertex(m, x0, y0, z0).setColor(side);
		// +X
		v.addVertex(m, x1, y0, z0).setColor(side);
		v.addVertex(m, x1, y1, z0).setColor(side);
		v.addVertex(m, x1, y1, z1).setColor(side);
		v.addVertex(m, x1, y0, z1).setColor(side);
		// верх
		v.addVertex(m, x0, y1, z0).setColor(top);
		v.addVertex(m, x0, y1, z1).setColor(top);
		v.addVertex(m, x1, y1, z1).setColor(top);
		v.addVertex(m, x1, y1, z0).setColor(top);
		// низ
		v.addVertex(m, x0, y0, z1).setColor(bottom);
		v.addVertex(m, x0, y0, z0).setColor(bottom);
		v.addVertex(m, x1, y0, z0).setColor(bottom);
		v.addVertex(m, x1, y0, z1).setColor(bottom);
	}

	/** Куб по центру и размеру. */
	public static void cubeC(VertexConsumer v, Matrix4f m, float cx, float cy, float cz, float sx, float sy, float sz, int c) {
		cube(v, m, cx - sx / 2, cy - sy / 2, cz - sz / 2, cx + sx / 2, cy + sy / 2, cz + sz / 2, c);
	}

	/**
	 * Плоская пиксельная картинка из строк: символ → цвет по палитре (пробел/точка — пусто).
	 * Рисуется в плоскости XY: столбцы идут по +X (или -X при mirror), строки сверху вниз.
	 */
	public static void sprite(VertexConsumer v, Matrix4f m, String[] rows, int[] palette, float px, float depth, boolean mirror) {
		int h = rows.length;
		for (int r = 0; r < h; r++) {
			String row = rows[r];
			for (int col = 0; col < row.length(); col++) {
				char ch = row.charAt(col);
				if (ch == ' ' || ch == '.') continue;
				int idx = ch - '1';
				if (idx < 0 || idx >= palette.length) continue;
				float x0 = col * px, x1 = x0 + px;
				if (mirror) {
					float t = -x1;
					x1 = -x0;
					x0 = t;
				}
				float y1 = (h - r) * px, y0 = y1 - px;
				cube(v, m, x0, y0, -depth / 2, x1, y1, depth / 2, palette[idx]);
			}
		}
	}

	/** Рамка из 12 рёбер-брусков (подсветка блоков). */
	public static void boxEdges(VertexConsumer v, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, float t, int c) {
		cube(v, m, x0 - t, y0 - t, z0 - t, x1 + t, y0 + t, z0 + t, c);
		cube(v, m, x0 - t, y0 - t, z1 - t, x1 + t, y0 + t, z1 + t, c);
		cube(v, m, x0 - t, y1 - t, z0 - t, x1 + t, y1 + t, z0 + t, c);
		cube(v, m, x0 - t, y1 - t, z1 - t, x1 + t, y1 + t, z1 + t, c);
		cube(v, m, x0 - t, y0 - t, z0 - t, x0 + t, y0 + t, z1 + t, c);
		cube(v, m, x1 - t, y0 - t, z0 - t, x1 + t, y0 + t, z1 + t, c);
		cube(v, m, x0 - t, y1 - t, z0 - t, x0 + t, y1 + t, z1 + t, c);
		cube(v, m, x1 - t, y1 - t, z0 - t, x1 + t, y1 + t, z1 + t, c);
		cube(v, m, x0 - t, y0 - t, z0 - t, x0 + t, y1 + t, z0 + t, c);
		cube(v, m, x1 - t, y0 - t, z0 - t, x1 + t, y1 + t, z0 + t, c);
		cube(v, m, x0 - t, y0 - t, z1 - t, x0 + t, y1 + t, z1 + t, c);
		cube(v, m, x1 - t, y0 - t, z1 - t, x1 + t, y1 + t, z1 + t, c);
	}
}
