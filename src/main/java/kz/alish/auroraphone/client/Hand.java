package kz.alish.auroraphone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Quaternionf;

/** Левая рука, которая держит телефон. Телефон рисует интерфейс, рука подстраивается под его место на экране. */
public final class Hand {
	/** Куда смотрит низ телефона: центр и ширина в долях экрана. */
	private static float cx, cy, w;
	private static long at;

	private Hand() {
	}

	/** Вызывается каждый кадр, пока телефон в руке: x, y — где ладонь, width — ширина телефона, в долях окна. */
	static void hold(float x, float y, float width) {
		cx = x;
		cy = y;
		w = width;
		at = System.nanoTime();
	}

	public static boolean visible() {
		return System.nanoTime() - at < 300_000_000L;
	}

	public static void render(PoseStack p, SubmitNodeCollector c, LocalPlayer pl, EntityRenderDispatcher d, int light) {
		if (!visible() || pl.isInvisible() || pl.isScoping()) return;
		var win = Minecraft.getInstance().getWindow();
		float aspect = win.getWidth() / (float) Math.max(1, win.getHeight()), z = 1f, half = 0.7f * z;
		// ладонь чуть позади телефона, предплечье уходит вниз и влево за край экрана
		float x = (cx * 2 - 1) * aspect * half, y = (1 - cy * 2) * half, s = w * 2 * aspect * half * 2.5f;
		p.pushPose();
		p.translate(x, y, -z);
		p.mulPose(new Quaternionf().rotationTo(0, 1, 0, 0.42f, 0.86f, -0.3f));
		p.scale(s, s, s);
		p.translate(-6 / 16f, -11 / 16f, 0);
		d.getPlayerRenderer(pl).renderLeftHand(p, c, light, pl.getSkin().body().texturePath(), pl.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
		p.popPose();
	}
}
