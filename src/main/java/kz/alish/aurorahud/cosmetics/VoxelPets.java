package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kz.alish.aurorahud.render.Colors;
import org.joml.Matrix4f;

/** Питомцы из кубиков: модель смотрит по +Z, основание в (0,0,0), высота ~0.55 блока при размере 1. */
public final class VoxelPets {
	private VoxelPets() {
	}

	public static void draw(VertexConsumer v, PoseStack ps, CosmeticsSettings.Pet type, int body, int accent, float t) {
		switch (type) {
			case SPIRIT -> spirit(v, ps, body, accent, t);
			case CUBE_SLIME -> slime(v, ps, body, accent, t);
			case DRAGON -> dragon(v, ps, body, accent, t);
			case GHOST -> ghost(v, ps, body, accent, t);
			default -> {
			}
		}
	}

	private static void spirit(VertexConsumer v, PoseStack ps, int c1, int c2, float t) {
		Matrix4f m = ps.last().pose();
		int dark = Colors.shade(c1, -0.2f), light = Colors.shade(c1, 0.25f);
		Voxel.cubeC(v, m, 0, 0.17f, 0, 0.16f, 0.2f, 0.12f, dark);
		Voxel.cubeC(v, m, 0, 0.06f, 0, 0.1f, 0.06f, 0.08f, Colors.shade(c1, -0.35f));
		Voxel.cubeC(v, m, 0, 0.4f, 0, 0.26f, 0.25f, 0.24f, light);
		// глаза светятся акцентом
		Voxel.cubeC(v, m, 0.06f, 0.41f, 0.123f, 0.045f, 0.06f, 0.01f, c2);
		Voxel.cubeC(v, m, -0.06f, 0.41f, 0.123f, 0.045f, 0.06f, 0.01f, c2);
		// ручки машут
		float arm = (float) Math.sin(t * 3) * 0.03f;
		Voxel.cubeC(v, m, 0.11f, 0.2f + arm, 0.01f, 0.05f, 0.12f, 0.05f, dark);
		Voxel.cubeC(v, m, -0.11f, 0.2f - arm, 0.01f, 0.05f, 0.12f, 0.05f, dark);
		// крылышки
		float flap = 25 + (float) Math.sin(t * 10) * 25;
		int wing = Colors.withAlpha(c2, 150);
		for (int side = -1; side <= 1; side += 2) {
			ps.pushPose();
			ps.translate(side * 0.03f, 0.24f, -0.07f);
			ps.mulPose(Axis.YP.rotationDegrees(side * flap));
			Matrix4f wm = ps.last().pose();
			float x0 = side > 0 ? 0 : -0.22f, x1 = side > 0 ? 0.22f : 0;
			Voxel.cube(v, wm, x0, -0.06f, -0.005f, x1, 0.14f, 0.005f, wing);
			ps.popPose();
		}
	}

	private static void slime(VertexConsumer v, PoseStack ps, int c1, int c2, float t) {
		float squish = 1f + (float) Math.sin(t * 4) * 0.08f;
		ps.pushPose();
		ps.scale(1f / (float) Math.sqrt(squish), squish, 1f / (float) Math.sqrt(squish));
		Matrix4f m = ps.last().pose();
		Voxel.cubeC(v, m, 0, 0.14f, 0, 0.18f, 0.16f, 0.18f, Colors.shade(c1, -0.35f));
		Voxel.cubeC(v, m, 0.07f, 0.31f, 0.2f, 0.07f, 0.07f, 0.01f, 0xFF15101C);
		Voxel.cubeC(v, m, -0.07f, 0.31f, 0.2f, 0.07f, 0.07f, 0.01f, 0xFF15101C);
		Voxel.cubeC(v, m, 0.085f, 0.325f, 0.205f, 0.025f, 0.025f, 0.005f, c2);
		Voxel.cubeC(v, m, -0.055f, 0.325f, 0.205f, 0.025f, 0.025f, 0.005f, c2);
		Voxel.cubeC(v, m, 0.02f, 0.2f, 0.2f, 0.05f, 0.03f, 0.01f, 0xFF15101C);
		Voxel.cubeC(v, m, 0, 0.25f, 0, 0.4f, 0.4f, 0.4f, Colors.withAlpha(c1, 150));
		ps.popPose();
	}

	private static void dragon(VertexConsumer v, PoseStack ps, int c1, int c2, float t) {
		Matrix4f m = ps.last().pose();
		int belly = Colors.shade(c1, 0.3f);
		Voxel.cubeC(v, m, 0, 0.2f, 0, 0.18f, 0.16f, 0.32f, c1);
		Voxel.cubeC(v, m, 0, 0.15f, 0.02f, 0.14f, 0.04f, 0.26f, belly);
		Voxel.cubeC(v, m, 0, 0.3f, 0.17f, 0.09f, 0.14f, 0.09f, c1);
		Voxel.cubeC(v, m, 0, 0.38f, 0.25f, 0.15f, 0.13f, 0.17f, c1);
		Voxel.cubeC(v, m, 0, 0.35f, 0.36f, 0.09f, 0.07f, 0.08f, Colors.shade(c1, -0.1f));
		Voxel.cubeC(v, m, 0.05f, 0.47f, 0.2f, 0.03f, 0.07f, 0.03f, c2);
		Voxel.cubeC(v, m, -0.05f, 0.47f, 0.2f, 0.03f, 0.07f, 0.03f, c2);
		Voxel.cubeC(v, m, 0.077f, 0.4f, 0.3f, 0.01f, 0.03f, 0.03f, c2);
		Voxel.cubeC(v, m, -0.077f, 0.4f, 0.3f, 0.01f, 0.03f, 0.03f, c2);
		// лапки
		for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2)
			Voxel.cubeC(v, m, sx * 0.07f, 0.08f, sz * 0.1f, 0.05f, 0.08f, 0.05f, Colors.shade(c1, -0.2f));
		// хвост
		for (int i = 1; i <= 5; i++) {
			float k = i / 5f;
			float sway = (float) Math.sin(t * 3 - k * 2) * 0.06f * k;
			float s = 0.1f - k * 0.06f;
			Voxel.cubeC(v, m, sway, 0.2f + k * 0.04f, -0.16f - k * 0.22f, s, s, 0.09f, i == 5 ? c2 : c1);
		}
		// крылья (машут вверх-вниз)
		float flap = (float) Math.sin(t * 6) * 35;
		int wing = Colors.withAlpha(c2, 220);
		for (int side = -1; side <= 1; side += 2) {
			ps.pushPose();
			ps.translate(side * 0.09f, 0.28f, 0.02f);
			ps.mulPose(Axis.ZP.rotationDegrees(side * (15 + flap)));
			Matrix4f wm = ps.last().pose();
			float x0 = side > 0 ? 0 : -0.32f, x1 = side > 0 ? 0.32f : 0;
			Voxel.cube(v, wm, x0, -0.005f, -0.12f, x1, 0.005f, 0.1f, wing);
			Voxel.cube(v, wm, x0, 0, 0.08f, x1, 0.02f, 0.11f, c1);
			ps.popPose();
		}
	}

	private static void ghost(VertexConsumer v, PoseStack ps, int c1, int c2, float t) {
		ps.pushPose();
		// плавное покачивание и лёгкий наклон
		ps.translate(0, Math.sin(t * 2.2f) * 0.025f, 0);
		ps.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * 1.3f) * 4f));
		Matrix4f m = ps.last().pose();
		int body = Colors.withAlpha(Colors.lerp(c1, 0xFFFFFFFF, 0.15f), 205);
		int shade = Colors.withAlpha(Colors.shade(c1, -0.12f), 205);
		boolean blink = (t % 4.2f) > 4.05f;
		float face = 0.158f;
		// 1) лицо — ПЕРВЫМ и чуть впереди тела: глаза видны с любого ракурса и не тонут в прозрачном теле
		float eyeH = blink ? 0.012f : 0.085f;
		Voxel.cube(v, m, 0.04f, 0.37f - eyeH / 2, face, 0.1f, 0.37f + eyeH / 2, face + 0.012f, 0xFF15101C);
		Voxel.cube(v, m, -0.1f, 0.37f - eyeH / 2, face, -0.04f, 0.37f + eyeH / 2, face + 0.012f, 0xFF15101C);
		if (!blink) {
			// блики в глазах
			Voxel.cube(v, m, 0.072f, 0.385f, face + 0.012f, 0.09f, 0.403f, face + 0.016f, 0xFFFFFFFF);
			Voxel.cube(v, m, -0.068f, 0.385f, face + 0.012f, -0.05f, 0.403f, face + 0.016f, 0xFFFFFFFF);
		}
		// румянец и ротик
		int blush = Colors.withAlpha(Colors.lerp(c2, 0xFFFF8FB0, 0.6f), 230);
		Voxel.cube(v, m, 0.095f, 0.315f, face, 0.135f, 0.335f, face + 0.008f, blush);
		Voxel.cube(v, m, -0.135f, 0.315f, face, -0.095f, 0.335f, face + 0.008f, blush);
		float mouth = 0.02f + (float) Math.max(0, Math.sin(t * 1.7f)) * 0.018f;
		Voxel.cube(v, m, -0.025f, 0.3f - mouth / 2, face, 0.025f, 0.3f + mouth / 2, face + 0.01f, Colors.withAlpha(c2, 255));
		// 2) тело: округлая «капля» из слоёв
		Voxel.cubeC(v, m, 0, 0.535f, 0, 0.16f, 0.04f, 0.16f, body);
		Voxel.cubeC(v, m, 0, 0.495f, 0, 0.25f, 0.05f, 0.24f, body);
		Voxel.cubeC(v, m, 0, 0.43f, 0, 0.3f, 0.09f, 0.29f, body);
		Voxel.cubeC(v, m, 0, 0.3f, 0, 0.32f, 0.18f, 0.31f, body);
		Voxel.cubeC(v, m, 0, 0.195f, 0, 0.3f, 0.05f, 0.29f, shade);
		// 3) волнистый подол: 5 язычков сужаются и колышутся
		for (int i = 0; i < 5; i++) {
			float x = -0.12f + i * 0.06f;
			float ph = t * 3.6f + i * 1.25f;
			float h1 = 0.07f + (float) Math.sin(ph) * 0.025f;
			float sx = (float) Math.sin(ph * 0.7f) * 0.012f;
			Voxel.cube(v, m, x - 0.028f + sx, 0.17f - h1, -0.135f, x + 0.028f + sx, 0.175f, 0.135f, shade);
			float h2 = 0.04f + (float) Math.sin(ph + 1) * 0.02f;
			Voxel.cube(v, m, x - 0.016f + sx * 2, 0.17f - h1 - h2, -0.08f, x + 0.016f + sx * 2, 0.17f - h1 + 0.005f, 0.08f, body);
		}
		// 4) ручки машут
		float wave = (float) Math.sin(t * 2.8f) * 0.035f;
		Voxel.cubeC(v, m, 0.185f, 0.31f + wave, 0.02f, 0.06f, 0.05f, 0.08f, body);
		Voxel.cubeC(v, m, -0.185f, 0.31f - wave, 0.02f, 0.06f, 0.05f, 0.08f, body);
		// 5) мягкое свечение вокруг — последним, чтобы просвечивало всё внутри
		float pulse = 0.5f + 0.5f * (float) Math.sin(t * 2.4f);
		int aura = Colors.withAlpha(Colors.lerp(c1, c2, 0.35f), Math.round(26 + pulse * 22));
		Voxel.cubeC(v, m, 0, 0.36f, 0, 0.4f, 0.42f, 0.38f, aura);
		ps.popPose();
	}
}
