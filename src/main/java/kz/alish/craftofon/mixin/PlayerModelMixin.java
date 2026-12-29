package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Cam;
import kz.alish.craftofon.client.Holding;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
	/** Рука с телефоном: согнута перед собой, а для селфи вытянута. Так видят и другие. */
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void craftofon$raise(AvatarRenderState s, CallbackInfo ci) {
		int how = Holding.of(s.id);
		if (how == 0) return;
		PlayerModel m = (PlayerModel) (Object) this;
		ModelPart a = m.leftArm, b = m.rightArm;
		float breath = 0.03f * (float) Math.sin(s.ageInTicks * 0.09f);
		a.xRot = (how == 1 ? -1.15f : -1.4f) + m.head.xRot * 0.8f + breath;
		a.yRot = m.head.yRot + (how == 1 ? 0.35f : 0.12f);
		a.zRot = 0;
		if (how < 3) return;
		b.xRot = b.yRot = 0;
		if (how == 3) b.zRot = 2.6f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 130.0);
		else {
			b.zRot = 2.9f;
			// со стороны левая рука держит телефон, а на самом снимке подняты обе
			if (!Cam.selfie) return;
			a.xRot = a.yRot = 0;
			a.zRot = -2.9f;
		}
	}
}
