package kz.alish.craftofon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Объёмный телефон. Размеры — в точках экрана телефона: 176 в ширину, h в высоту, толщина 24.
 * Начало координат — середина лицевой стороны, экран смотрит на +Z.
 */
public final class Phone3D {
	public static final int W = 176, DEPTH = 24, BRIGHT = 0xF000F0;
	private static final Identifier PLAIN = block("white_concrete");

	private Phone3D() {
	}

	public static Identifier block(String n) {
		return Identifier.withDefaultNamespace("textures/block/" + n + ".png");
	}

	private static void v(VertexConsumer c, PoseStack.Pose p, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz) {
		c.addVertex(p, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}

	/** Прямоугольник, смотрящий на зрителя (+Z); u, v — часть картинки. */
	public static void face(VertexConsumer c, PoseStack.Pose p, float x1, float y1, float x2, float y2, float z, float u1, float v1, float u2, float v2, int color, int light) {
		v(c, p, x1, y1, z, u1, v2, color, light, 0, 0, 1);
		v(c, p, x2, y1, z, u2, v2, color, light, 0, 0, 1);
		v(c, p, x2, y2, z, u2, v1, color, light, 0, 0, 1);
		v(c, p, x1, y2, z, u1, v1, color, light, 0, 0, 1);
	}

	/** Коробка со всеми шестью сторонами. */
	public static void box(VertexConsumer c, PoseStack.Pose p, float x1, float y1, float z1, float x2, float y2, float z2, float u1, float v1, float u2, float v2, int k, int l) {
		face(c, p, x1, y1, x2, y2, z2, u1, v1, u2, v2, k, l);
		v(c, p, x2, y1, z1, u1, v2, k, l, 0, 0, -1);
		v(c, p, x1, y1, z1, u2, v2, k, l, 0, 0, -1);
		v(c, p, x1, y2, z1, u2, v1, k, l, 0, 0, -1);
		v(c, p, x2, y2, z1, u1, v1, k, l, 0, 0, -1);
		v(c, p, x2, y1, z2, u1, v2, k, l, 1, 0, 0);
		v(c, p, x2, y1, z1, u2, v2, k, l, 1, 0, 0);
		v(c, p, x2, y2, z1, u2, v1, k, l, 1, 0, 0);
		v(c, p, x2, y2, z2, u1, v1, k, l, 1, 0, 0);
		v(c, p, x1, y1, z1, u1, v2, k, l, -1, 0, 0);
		v(c, p, x1, y1, z2, u2, v2, k, l, -1, 0, 0);
		v(c, p, x1, y2, z2, u2, v1, k, l, -1, 0, 0);
		v(c, p, x1, y2, z1, u1, v1, k, l, -1, 0, 0);
		v(c, p, x1, y2, z2, u1, v2, k, l, 0, 1, 0);
		v(c, p, x2, y2, z2, u2, v2, k, l, 0, 1, 0);
		v(c, p, x2, y2, z1, u2, v1, k, l, 0, 1, 0);
		v(c, p, x1, y2, z1, u1, v1, k, l, 0, 1, 0);
		v(c, p, x1, y1, z1, u1, v2, k, l, 0, -1, 0);
		v(c, p, x2, y1, z1, u2, v2, k, l, 0, -1, 0);
		v(c, p, x2, y1, z2, u2, v1, k, l, 0, -1, 0);
		v(c, p, x1, y1, z2, u1, v1, k, l, 0, -1, 0);
	}

	/** Корпус: рамка, скос, боковые кнопки, камера и эмблема сзади. */
	public static void body(PoseStack ps, SubmitNodeCollector n, int light, int h) {
		float t = h / 2f, x = W / 2f;
		n.submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(PLAIN), (p, c) -> {
			box(c, p, -x, -t, -DEPTH, x, t, 0, 0, 0, 1, 1, 0xFFE4E4E4, light);
			// скос рамки, как у окон игры
			face(c, p, -x, t - 5, x, t, 0.4f, 0, 0, 1, 0.1f, 0xFFFFFFFF, light);
			face(c, p, -x, -t, -x + 5, t, 0.4f, 0, 0, 0.1f, 1, 0xFFFFFFFF, light);
			face(c, p, -x, -t, x, -t + 5, 0.5f, 0, 0, 1, 0.1f, 0xFF707070, light);
			face(c, p, x - 5, -t, x, t - 5, 0.5f, 0, 0, 0.1f, 1, 0xFF707070, light);
			// тёмный поясок посередине боков
			box(c, p, -x - 0.6f, -t - 0.6f, -DEPTH * 0.62f, x + 0.6f, t + 0.6f, -DEPTH * 0.38f, 0, 0, 1, 1, 0xFF5A5A62, light);
			// кнопки громкости и питания
			box(c, p, x, t - 62, -17, x + 5, t - 36, -7, 0, 0, 1, 1, 0xFF9A9AA2, light);
			box(c, p, -x - 5, t - 50, -17, -x, t - 34, -7, 0, 0, 1, 1, 0xFF9A9AA2, light);
			box(c, p, -x - 5, t - 72, -17, -x, t - 56, -7, 0, 0, 1, 1, 0xFF9A9AA2, light);
			// блок камер
			box(c, p, 18, t - 66, -DEPTH - 7, 74, t - 12, -DEPTH, 0, 0, 1, 1, 0xFF3A3A42, light);
			box(c, p, 24, t - 36, -DEPTH - 10, 44, t - 18, -DEPTH - 7, 0, 0, 1, 1, 0xFF101014, light);
			box(c, p, 24, t - 60, -DEPTH - 10, 44, t - 42, -DEPTH - 7, 0, 0, 1, 1, 0xFF101014, light);
			box(c, p, 52, t - 32, -DEPTH - 8, 64, t - 20, -DEPTH - 7, 0, 0, 1, 1, 0xFFFFF4C0, BRIGHT);
		});
		n.submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(block("emerald_block")), (p, c) -> box(c, p, -20, -22, -DEPTH - 3, 20, 18, -DEPTH, 0, 0, 1, 1, 0xFFFFFFFF, light));
	}

	/** Картинка на экране; tw, th — её размер, лишнее обрезается по краям. */
	public static void picture(PoseStack ps, SubmitNodeCollector n, Identifier tex, int tw, int th, float x1, float y1, float x2, float y2, float z, int color) {
		float k = Math.max((x2 - x1) / tw, (y2 - y1) / th), u = (x2 - x1) / k / tw / 2, v = (y2 - y1) / k / th / 2;
		n.submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(tex), (p, c) -> face(c, p, x1, y1, x2, y2, z, 0.5f - u, 0.5f - v, 0.5f + u, 0.5f + v, color, BRIGHT));
	}

	/** Экран, выложенный блоком. */
	public static void wall(PoseStack ps, SubmitNodeCollector n, String block, float x1, float y1, float x2, float y2, float z, int color) {
		n.submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(block(block)), (p, c) -> {
			for (float y = y1; y < y2; y += 32) for (float x = x1; x < x2; x += 32) {
				float w = Math.min(32, x2 - x), h = Math.min(32, y2 - y);
				face(c, p, x, y, x + w, y + h, z, 0, 0, w / 32, h / 32, color, BRIGHT);
			}
		});
	}
}
