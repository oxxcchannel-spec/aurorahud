package kz.alish.craftofon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.craftofon.client.Cam;
import kz.alish.craftofon.client.Holding;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Телефон в левой руке игрока: свой со стороны и у всех, у кого есть мод. */
public final class PhoneLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	/** Рука вытянута вперёд: верх телефона — вверх, экран — к лицу владельца. */
	private static final Quaternionf TURN = new Quaternionf().setFromNormalized(new Matrix3f(-1, 0, 0, 0, 0, -1, 0, -1, 0));

	public PhoneLayer(RenderLayerParent<AvatarRenderState, PlayerModel> p) {
		super(p);
	}

	@Override
	public void submit(PoseStack ps, SubmitNodeCollector n, int light, AvatarRenderState s, float yaw, float pitch) {
		// на своём селфи телефон не виден: он и снимает
		if (s.isInvisible || Holding.of(s.id) == 0 || Cam.selfie && Holding.mine(s.id)) return;
		ps.pushPose();
		getParentModel().translateToHand(s, HumanoidArm.LEFT, ps);
		ps.translate(1 / 16f, 9.6f / 16f, -4.2f / 16f);
		ps.rotate(TURN);
		float k = 5f / 16 / Phone3D.W;
		ps.scale(k, k, k);
		Phone3D.body(ps, n, light, 250, Holding.mine(s.id) ? kz.alish.craftofon.client.Look.body() : 0xFF2C2C34);
		Phone3D.wall(ps, n, "amethyst_block", -78, -92, 78, 115, 1, 0xFFFFFFFF);
		ps.popPose();
	}
}
