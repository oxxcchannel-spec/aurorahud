package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Poses;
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
		Poses.apply((PlayerModel) (Object) this, s);
	}
}
