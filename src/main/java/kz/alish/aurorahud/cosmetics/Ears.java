package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/**
 * Кошачьи и лисьи ушки в масштабе пикселей скина: треугольник «лесенкой» прямо на углах головы,
 * розовая (или светлая) серединка, тёмный кончик. Ухо вращается от основания: покачивается,
 * часто подёргивается, прижимается на бегу, при приседании и уроне.
 */
final class Ears {
	/** Половина пикселя скина (голова 8 px = 0.469 блока с учётом масштаба модели). */
	private static final float U = 0.469f / 16f;

	private Ears() {
	}

	private static float hash(int n) {
		n = (n << 13) ^ n;
		return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
	}

	/** Подёргивание: короткий резкий взмах с отскоком в случайный момент (примерно раз в 1.5–3 с). */
	private static float twitch(float t, int side) {
		float period = 1.6f + (side > 0 ? 0.7f : 0f);
		int cycle = (int) Math.floor(t / period);
		if (hash(cycle * 7 + side * 131) < 0.25f) return 0;
		float offset = hash(cycle * 13 + side * 17) * (period - 0.5f);
		float local = t - cycle * period - offset;
		if (local < 0 || local > 0.4f) return 0;
		float k = local / 0.4f;
		return (float) (Math.sin(k * Math.PI * 2.5) * Math.exp(-k * 2.5));
	}

	static void draw(VertexConsumer v, PoseStack ps, Look l, float t, float top, Player p, CosmeticsRender.Anim a, boolean fox) {
		float live = l.liveliness;
		int outer, inner;
		if (l.skinColors) {
			int[] sc = SkinColors.of(p);
			outer = sc[0];
			inner = fox ? Colors.lerp(sc[0], 0xFFFFFFFF, 0.8f) : Colors.lerp(sc[1], 0xFFFF9EB8, 0.55f);
		} else {
			outer = l.headColor;
			inner = l.headColor2;
		}
		int tip = fox ? 0xFF2B211E : Colors.shade(outer, -0.3f);
		int dark = Colors.shade(outer, -0.12f);

		boolean sneak = p.isCrouching();
		float run = Math.max(0, Math.min(1, Math.abs(a.speed) / 5.5f));
		float hurt = a.wagBoost;

		for (int side = -1; side <= 1; side += 2) {
			float tw = twitch(t, side) * live;
			float sway = (float) Math.sin(t * 1.9f + side * 1.3f) * 4f * live;
			float flutter = (float) Math.sin(t * 24 + side) * 3f * run * live;
			float roll = -side * ((fox ? 6 : 9) + sway + tw * 24 + (sneak ? 28 : 0) + flutter);
			float tilt = 4 - run * 30 - (sneak ? 22 : 0) - hurt * 48 - Math.abs(tw) * 10;
			float yaw = side * (10 + (sneak ? 20 : 0)) + side * tw * 8;

			ps.pushPose();
			// основание уха — на углу макушки, чуть назад от центра
			ps.translate(side * 5.2f * U, top, -0.6f * U);
			ps.mulPose(Axis.YP.rotationDegrees(yaw));
			ps.mulPose(Axis.ZP.rotationDegrees(roll));
			ps.mulPose(Axis.XP.rotationDegrees(tilt));
			Matrix4f m = ps.last().pose();
			if (fox) drawFox(v, m, outer, inner, tip, dark);
			else drawCat(v, m, outer, inner, tip, dark);
			ps.popPose();
		}
	}

	/** Кошачье ухо: 8 рядов, толстое у основания, пушок изнутри и по краям. */
	private static void drawCat(VertexConsumer v, Matrix4f m, int outer, int inner, int tip, int dark) {
		int[] widths = {7, 6, 6, 5, 4, 3, 2, 1};
		ear(v, m, widths, 2, outer, inner, tip, dark, Colors.lerp(inner, 0xFFFFFFFF, 0.55f));
	}

	/** Лисье ухо: выше и острее, чёрный кончик, белая пушистая серединка. */
	private static void drawFox(VertexConsumer v, Matrix4f m, int outer, int inner, int tip, int dark) {
		int[] widths = {7, 7, 6, 6, 5, 4, 3, 2, 1, 1};
		ear(v, m, widths, 3, outer, inner, tip, dark, 0xFFFFFFFF);
	}

	private static void ear(VertexConsumer v, Matrix4f m, int[] widths, int tipRows, int outer, int inner, int tip, int dark, int fur) {
		int rows = widths.length;
		for (int r = 0; r < rows; r++) {
			float hw = widths[r] * U / 2;
			float k = r / (float) rows;
			float back = U * (2.6f - k * 1.6f), front = U * (1.2f - k * 0.6f);
			int c = r >= rows - tipRows ? tip : (r == 0 ? dark : outer);
			Voxel.cube(v, m, -hw, r * U, -back, hw, (r + 1) * U, front, c);
			if (widths[r] > 2) Voxel.cube(v, m, -hw + U * 0.5f, r * U, -back - U * 0.5f, hw - U * 0.5f, (r + 1) * U, -back, Colors.shade(c, -0.06f));
		}
		for (int r = 0; r < rows - tipRows; r++) {
			int w = widths[r] - 2;
			if (w <= 0) continue;
			float hw = w * U / 2;
			float k = r / (float) rows;
			float front = U * (1.2f - k * 0.6f);
			Voxel.cube(v, m, -hw, (r + 0.3f) * U, front - 0.002f, hw, (r + 1.2f) * U, front + 0.014f, inner);
		}
		float[][] tufts = {{0f, 0.6f, 1.6f, 1.6f}, {-1.2f, 0.4f, 1.3f, 1.3f}, {1.2f, 0.4f, 1.3f, 1.3f}, {-0.6f, 2.0f, 1.1f, 1.2f},
				{0.6f, 2.2f, 1.1f, 1.2f}, {0f, 3.2f, 0.9f, 1.0f}};
		for (float[] tf : tufts) {
			float x = tf[0] * U, y = tf[1] * U, w = tf[2] * U / 2, hgt = tf[3] * U;
			Voxel.cube(v, m, x - w, y, U * 0.9f, x + w, y + hgt, U * 1.9f, fur);
		}
		float bw = widths[0] * U / 2;
		Voxel.cube(v, m, -bw - U * 0.6f, 0, -U * 1.6f, -bw + U * 0.4f, U * 1.4f, U * 0.6f, Colors.shade(outer, 0.06f));
		Voxel.cube(v, m, bw - U * 0.4f, 0, -U * 1.6f, bw + U * 0.6f, U * 1.4f, U * 0.6f, Colors.shade(outer, 0.06f));
	}
}
