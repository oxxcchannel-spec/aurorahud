package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Cam;
import kz.alish.craftofon.client.Hand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
	/** Со стороны видно, что рука с телефоном поднята. */
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void craftofon$raise(AvatarRenderState s, CallbackInfo ci) {
		var pl = Minecraft.getInstance().player;
		if (pl == null || s.id != pl.getId() || !Cam.selfie && !Hand.visible()) return;
		PlayerModel m = (PlayerModel) (Object) this;
		ModelPart a = m.leftArm;
		a.xRot = -1.35f + m.head.xRot * 0.8f;
		a.yRot = m.head.yRot + 0.12f;
		a.zRot = 0;
		if (!Cam.selfie || Cam.pose == 0) return;
		ModelPart b = m.rightArm;
		b.xRot = 0;
		b.yRot = 0;
		if (Cam.pose == 1) b.zRot = 2.6f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 130.0);
		else {
			b.zRot = 2.9f;
			a.xRot = a.yRot = 0;
			a.zRot = -2.9f;
		}
	}
}
