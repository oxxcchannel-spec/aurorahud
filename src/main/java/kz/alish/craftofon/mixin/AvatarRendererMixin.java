package kz.alish.craftofon.mixin;

import kz.alish.craftofon.render.MaskLayer;
import kz.alish.craftofon.render.PhoneLayer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("RETURN"))
	private void craftofon$phone(EntityRendererProvider.Context c, boolean slim, CallbackInfo ci) {
		((LivingEntityRendererAccess) this).craftofon$add(new PhoneLayer((RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this));
		((LivingEntityRendererAccess) this).craftofon$add(new MaskLayer((RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this));
	}
}
