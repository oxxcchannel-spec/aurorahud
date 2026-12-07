package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/**
 * Хвосты из шарнирных сегментов: каждый поворачивается отдельно, поэтому изгиб плавный.
 * Поза зависит от движения (стоит — трубой, идёт — дугой, бежит — вытянут, присел — опущен, падает — задран),
 * по хвосту бежит волна, при повороте он отстаёт, при уроне виляет сильнее.
 */
final class Tails {
	private Tails() {
	}

	private record Pose(float start, float stepBase, float stepTip, float tipFrom) {
	}

	private static Pose blend(Pose a, Pose b, float k) {
		k = Math.max(0, Math.min(1, k));
		return new Pose(a.start + (b.start - a.start) * k, a.stepBase + (b.stepBase - a.stepBase) * k,
				a.stepTip + (b.stepTip - a.stepTip) * k, a.tipFrom + (b.tipFrom - a.tipFrom) * k);
	}

	static void draw(VertexConsumer v, PoseStack ps, Look l, float t, float drop, float z, Player p, CosmeticsRender.Anim a, boolean fox) {
		float live = l.liveliness;
		int c1 = l.backColor, c2 = l.backColor2;
		boolean sneak = p.isCrouching();
		float walk = Math.max(0, Math.min(1, Math.abs(a.speed) / 3.2f));
		float sprint = Math.max(0, Math.min(1, (Math.abs(a.speed) - 4.0f) / 1.6f));
		float air = Math.max(0, Math.min(1, (-a.vspeed - 2f) / 6f));
		float hurt = a.wagBoost;

		// позы: старт (наклон первого сегмента), шаг у основания, шаг у кончика, откуда начинается «кончик»
		Pose stand, walkP, runP, sneakP, airP;
		int n;
		float len;
		if (fox) {
			n = 12;
			len = 0.056f;
			stand = new Pose(-52, 7, 11, 0.6f);
			walkP = new Pose(-30, 4, 6, 0.6f);
			runP = new Pose(-6, 1, 2, 0.7f);
			sneakP = new Pose(-76, 3, 5, 0.6f);
			airP = new Pose(20, 4, 6, 0.6f);
		} else {
			n = 18;
			len = 0.038f;
			stand = new Pose(58, 1.5f, 17, 0.66f);
			walkP = new Pose(-22, 6, 9, 0.6f);
			runP = new Pose(4, 0.8f, 2, 0.8f);
			sneakP = new Pose(-72, 4, 7, 0.6f);
			airP = new Pose(70, 1, 10, 0.7f);
		}
		Pose pose = blend(stand, walkP, walk);
		pose = blend(pose, runP, sprint);
		pose = blend(pose, airP, air);
		if (sneak) pose = blend(pose, sneakP, 0.85f);

		float omega = (fox ? 1.6f : 2.4f) + walk * 1.6f + hurt * 5f;
		float swayAmp = (fox ? 1.4f : 1.9f) * live * (1 + hurt * 1.8f) * (1 - sprint * 0.5f);
		float turnLag = Math.max(-4.5f, Math.min(4.5f, -a.turn * 0.012f));
		float bob = (float) Math.sin(t * 9.5f) * 1.6f * walk * live;

		ps.pushPose();
		ps.translate(0, 0.73f - drop, z + 0.03f);
		// пушистое основание
		Matrix4f bm = ps.last().pose();
		float bw = fox ? 0.12f : 0.085f;
		Voxel.cube(v, bm, -bw / 2, -bw / 2, -0.03f, bw / 2, bw / 2, 0.02f, Colors.shade(c1, -0.05f));

		for (int i = 0; i < n; i++) {
			float k = i / (float) (n - 1);
			float yaw = (float) Math.sin(t * omega - i * (fox ? 0.38f : 0.48f)) * swayAmp * (0.5f + k * 1.6f) + turnLag * (0.4f + k);
			float pitch = i == 0 ? pose.start : (k < pose.tipFrom ? pose.stepBase : pose.stepTip);
			if (i > 0) pitch += bob * k * 0.3f;
			ps.mulPose(Axis.YP.rotationDegrees(yaw));
			ps.mulPose(Axis.XP.rotationDegrees(pitch));
			Matrix4f m = ps.last().pose();

			if (fox) {
				// пушистый лисий хвост: толстый в середине, белый кончик, клочья шерсти вокруг
				float w = 0.1f + (float) Math.pow(Math.sin(k * Math.PI * 0.92 + 0.12), 0.8) * 0.13f;
				if (k > 0.9f) w *= 0.75f;
				int col = k > 0.74f ? Colors.lerp(c1, c2, Math.min(1, (k - 0.74f) / 0.08f)) : Colors.lerp(c1, Colors.shade(c1, 0.08f), k);
				Voxel.cube(v, m, -w / 2, -w / 2, -len * 1.3f, w / 2, w / 2, 0, col);
				int fluff = Colors.shade(col, 0.1f);
				float fw = w * 0.42f;
				for (int f = 0; f < 4; f++) {
					double ang = f * Math.PI / 2 + i * 0.7;
					float ox = (float) Math.cos(ang) * w * 0.38f, oy = (float) Math.sin(ang) * w * 0.38f;
					float wob = (float) Math.sin(t * 2.2f + i + f) * 0.006f;
					Voxel.cube(v, m, ox - fw / 2 + wob, oy - fw / 2, -len * 1.15f, ox + fw / 2 + wob, oy + fw / 2, -len * 0.15f, fluff);
				}
			} else {
				// кошачий: плавное сужение, полоски, светлый кончик с пушком
				float w = 0.074f + (0.05f - 0.074f) * k;
				boolean tip = k > 0.86f;
				if (tip) w *= 1.12f;
				int col = tip ? c2 : (i % 4 == 2 ? Colors.shade(c1, -0.2f) : Colors.lerp(c1, Colors.shade(c1, -0.08f), k));
				Voxel.cube(v, m, -w / 2, -w / 2, -len * 1.3f, w / 2, w / 2, 0, col);
				if (i == n - 1) {
					float fw = w * 0.55f;
					Voxel.cube(v, m, -fw / 2, -fw / 2, -len * 2.0f, fw / 2, fw / 2, -len * 1.2f, Colors.shade(c2, 0.1f));
				}
			}
			ps.translate(0, 0, -len);
		}
		ps.popPose();
	}
}
