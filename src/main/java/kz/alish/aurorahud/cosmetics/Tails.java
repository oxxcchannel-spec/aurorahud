package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix4f;

/**
 * Хвосты — цепочка перекрывающихся кубиков по плавной кривой (как раньше, это смотрится живо),
 * плюс поведение: виляет волной, отстаёт при повороте, покачивается при ходьбе, на бегу стелется,
 * при приседании опускается, при уроне виляет сильнее.
 */
final class Tails {
	private Tails() {
	}

	static void draw(VertexConsumer v, PoseStack ps, Look l, float t, float drop, float z, Player p, CosmeticsRender.Anim a, boolean fox) {
		float live = l.liveliness;
		int c1, c2;
		if (l.skinColors) {
			int[] sc = SkinColors.of(p);
			c1 = sc[0];
			c2 = fox ? 0xFFF4F1EA : Colors.lerp(sc[0], 0xFFFFFFFF, 0.55f);
		} else {
			c1 = l.backColor;
			c2 = l.backColor2;
		}
		boolean sneak = p.isCrouching();
		float walk = Math.max(0, Math.min(1, Math.abs(a.speed) / 3.2f));
		float sprint = Math.max(0, Math.min(1, (Math.abs(a.speed) - 4.0f) / 1.6f));
		float hurt = a.wagBoost;
		float turnLag = Math.max(-0.22f, Math.min(0.22f, -a.turn * 0.0009f));
		float air = Math.max(-1, Math.min(1, -a.vspeed / 8f));

		Matrix4f m = ps.last().pose();
		int n = fox ? 14 : 20;
		float baseY = 0.72f - drop;
		float wagSpeed = (fox ? 2.4f : 3.6f) + walk * 1.4f + hurt * 6f;
		float wagAmp = (fox ? 0.11f : 0.15f) * live * (1 + hurt * 1.5f) * (1 - sprint * 0.4f);
		for (int i = 0; i < n; i++) {
			float k = i / (float) (n - 1);
			float back, up, size;
			int c;
			if (fox) {
				back = 0.02f + k * (0.5f + sprint * 0.1f);
				up = (float) Math.sin(k * 1.4f) * 0.3f * (1 - sprint * 0.5f) - 0.05f;
				size = 0.09f + (float) Math.sin(k * Math.PI) * 0.11f;
				c = k > 0.76f ? c2 : Colors.lerp(c1, Colors.shade(c1, 0.06f), k);
			} else {
				back = 0.02f + k * (0.42f + sprint * 0.12f);
				up = (k * k * 0.55f - 0.06f * k) * (1 - sprint * 0.55f);
				size = 0.058f - k * 0.008f;
				boolean tip = k > 0.86f;
				if (tip) size *= 1.12f;
				c = tip ? c2 : (i % 5 == 3 ? Colors.shade(c1, -0.14f) : c1);
			}
			if (sneak) up = up * 0.25f - k * 0.12f;
			up += air * k * k * 0.18f;
			up += (float) Math.sin(t * 9.5f - k * 2) * 0.018f * k * walk * live;
			float wag = (float) Math.sin(t * wagSpeed - k * 1.8f) * k * wagAmp + turnLag * k * k;
			Voxel.cubeC(v, m, wag, baseY + up, z - back, size, size, size, c);
			// пушистость лисьего хвоста — клочья вокруг
			if (fox && i % 2 == 1 && k > 0.12f && k < 0.9f) {
				float f = size * 0.45f;
				Voxel.cubeC(v, m, wag + size * 0.42f, baseY + up + size * 0.2f, z - back, f, f, f, Colors.shade(c, 0.08f));
				Voxel.cubeC(v, m, wag - size * 0.42f, baseY + up - size * 0.1f, z - back, f, f, f, Colors.shade(c, 0.08f));
			}
		}
	}
}
