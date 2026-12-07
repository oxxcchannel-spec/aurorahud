package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/**
 * Кошачьи и лисьи ушки: многослойная пиксельная модель (внешняя часть, кромка, внутренняя часть с пушком)
 * и живая анимация — покачивание, случайные подёргивания, реакция на бег, приседание и урон.
 */
final class Ears {
	private static final float PX = 0.021f;

	private static final String[] CAT_OUT = {
			"    3    ",
			"   333   ",
			"   313   ",
			"  31113  ",
			"  11111  ",
			" 3111113 ",
			" 1111111 ",
			"311111113",
			"111111111"};
	private static final String[] CAT_IN = {
			"         ",
			"         ",
			"    2    ",
			"   222   ",
			"   242   ",
			"  22422  ",
			"  24442  ",
			" 2244422 ",
			"         "};
	private static final String[] FOX_OUT = {
			"    3    ",
			"    3    ",
			"   333   ",
			"   313   ",
			"  31113  ",
			"  11111  ",
			"  11111  ",
			" 1111111 ",
			" 1111111 ",
			"111111111",
			"111111111"};
	private static final String[] FOX_IN = {
			"         ",
			"         ",
			"         ",
			"    2    ",
			"   242   ",
			"   242   ",
			"  22422  ",
			"  24442  ",
			" 2244422 ",
			" 2244422 ",
			"         "};

	private Ears() {
	}

	private static float hash(int n) {
		n = (n << 13) ^ n;
		return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
	}

	/** Угол подёргивания уха: короткие резкие взмахи в случайные моменты. */
	private static float twitch(float t, int side, float live) {
		float period = 2.6f + (side > 0 ? 1.1f : 0f);
		int cycle = (int) Math.floor(t / period);
		if (hash(cycle * 7 + side * 131) < 0.35f) return 0; // в этот раз не дёргается
		float offset = hash(cycle * 13 + side * 17) * (period - 0.6f);
		float local = t - cycle * period - offset;
		if (local < 0 || local > 0.32f) return 0;
		// двойной взмах: быстрый — и отскок поменьше
		float k = local / 0.32f;
		return (float) (Math.sin(k * Math.PI * 2) * Math.exp(-k * 2.2)) * 26 * live;
	}

	static void draw(VertexConsumer v, PoseStack ps, Look l, float t, float top, Player p, CosmeticsRender.Anim a, boolean fox) {
		float live = l.liveliness;
		int outer = l.headColor;
		int inner = l.headColor2;
		int edge = fox ? 0xFF2B211E : Colors.shade(outer, -0.28f);
		int tuft = Colors.lerp(outer, 0xFFFFFFFF, fox ? 0.85f : 0.7f);
		int[] pal = {outer, inner, edge, tuft};
		String[] out = fox ? FOX_OUT : CAT_OUT, in = fox ? FOX_IN : CAT_IN;
		int cols = out[0].length();
		float w = cols * PX;

		boolean sneak = p.isCrouching();
		float run = Math.max(0, Math.min(1, a.speed / 5.5f));
		float hurt = a.wagBoost;

		for (int side = -1; side <= 1; side += 2) {
			float tw = twitch(t, side, live);
			float sway = (float) Math.sin(t * 1.3f + side * 1.7f) * 3f * live;
			float flutter = (float) Math.sin(t * 22 + side) * 2.2f * run * live;
			// наклон наружу (ось Z), назад/вперёд (ось X), разворот (ось Y)
			float roll = -side * ((fox ? 9 : 13) + sway + tw + (sneak ? 22 : 0) + flutter);
			float tilt = 7 - run * 28 - (sneak ? 26 : 0) - hurt * 42 - Math.abs(tw) * 0.25f;
			float yaw = side * (14 + (sneak ? 18 : 0) - tw * 0.4f);

			ps.pushPose();
			ps.translate(side * 0.152f, top - 0.012f, -0.035f);
			ps.mulPose(Axis.YP.rotationDegrees(yaw));
			ps.mulPose(Axis.ZP.rotationDegrees(roll));
			ps.mulPose(Axis.XP.rotationDegrees(tilt));
			// основание уха — переходит в голову
			Matrix4f m = ps.last().pose();
			Voxel.cube(v, m, -w / 2 - 0.004f, -0.018f, -0.03f, w / 2 + 0.004f, 0.004f, 0.03f, Colors.shade(outer, -0.08f));
			ps.translate(-w / 2, 0, 0);
			Voxel.sprite(v, ps.last().pose(), out, pal, PX, 0.042f, false);
			// внутренняя часть: отдельный тонкий слой спереди — объём и другой цвет
			ps.translate(0, 0, 0.027f);
			Voxel.sprite(v, ps.last().pose(), in, pal, PX, 0.012f, false);
			// пушок, торчащий изнутри
			Matrix4f fm = ps.last().pose();
			float fz = 0.012f;
			for (int i = 0; i < 3; i++) {
				float fx = w / 2 + (i - 1) * PX * 1.2f;
				float fy = PX * (1.2f + i % 2) + (float) Math.sin(t * 3 + i + side) * 0.002f;
				float fh = PX * (1.6f + (i == 1 ? 0.8f : 0));
				Voxel.cube(v, fm, fx - PX * 0.4f, fy, fz - 0.002f, fx + PX * 0.4f, fy + fh, fz + 0.01f, tuft);
			}
			ps.popPose();
		}
	}
}
