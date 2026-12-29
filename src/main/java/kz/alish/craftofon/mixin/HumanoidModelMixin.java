package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Poses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	/** Броня — отдельная модель: без этого рукава остаются опущенными, когда рука поднята. */
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void craftofon$armor(HumanoidRenderState s, CallbackInfo ci) {
		if (s instanceof AvatarRenderState a && !((Object) this instanceof PlayerModel)) Poses.apply((HumanoidModel<?>) (Object) this, a);
	}
}
