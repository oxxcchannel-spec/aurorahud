package kz.alish.auroraphone.mixin;

import kz.alish.auroraphone.client.Cam;
import kz.alish.auroraphone.client.Hand;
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
	private void auroraphone$raise(AvatarRenderState s, CallbackInfo ci) {
		var pl = Minecraft.getInstance().player;
		if (pl == null || s.id != pl.getId() || !Cam.selfie && !Hand.visible()) return;
		PlayerModel m = (PlayerModel) (Object) this;
		ModelPart a = m.leftArm;
		a.xRot = -1.35f + m.head.xRot * 0.8f;
		a.yRot = m.head.yRot + 0.12f;
		a.zRot = 0;
	}
}
