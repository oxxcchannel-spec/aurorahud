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

	/** Кошачье ухо: 6×5 полупикселей, толщина 2→1. */
	private static void drawCat(VertexConsumer v, Matrix4f m, int outer, int inner, int tip, int dark) {
		int[] widths = {6, 5, 4, 3, 2, 1};
		for (int r = 0; r < widths.length; r++) {
			float hw = widths[r] * U / 2;
			float d = r < 2 ? U * 1.6f : U * 1.1f;
			int c = r >= 4 ? tip : (r == 0 ? dark : outer);
			Voxel.cube(v, m, -hw, r * U, -d, hw, (r + 1) * U, d * 0.6f, c);
		}
		// серединка спереди (+Z), чуть выступает
		int[] iw = {4, 3, 2, 1};
		for (int r = 0; r < iw.length; r++) {
			float hw = iw[r] * U / 2;
			float z0 = (r < 2 ? U * 1.6f : U * 1.1f) * 0.6f;
			Voxel.cube(v, m, -hw, (r + 0.4f) * U, z0 - 0.002f, hw, (r + 1.3f) * U, z0 + 0.012f, inner);
		}
	}

	/** Лисье ухо: выше и острее, чёрный кончик, белая серединка. */
	private static void drawFox(VertexConsumer v, Matrix4f m, int outer, int inner, int tip, int dark) {
		int[] widths = {6, 6, 5, 4, 4, 3, 2, 1};
		for (int r = 0; r < widths.length; r++) {
			float hw = widths[r] * U / 2;
			float d = r < 3 ? U * 1.6f : U * 1.1f;
			int c = r >= 6 ? tip : (r == 0 ? dark : outer);
			Voxel.cube(v, m, -hw, r * U, -d, hw, (r + 1) * U, d * 0.6f, c);
		}
		int[] iw = {4, 4, 3, 2, 1};
		for (int r = 0; r < iw.length; r++) {
			float hw = iw[r] * U / 2;
			float z0 = (r < 3 ? U * 1.6f : U * 1.1f) * 0.6f;
			Voxel.cube(v, m, -hw, (r + 0.5f) * U, z0 - 0.002f, hw, (r + 1.4f) * U, z0 + 0.012f, inner);
		}
	}
}
