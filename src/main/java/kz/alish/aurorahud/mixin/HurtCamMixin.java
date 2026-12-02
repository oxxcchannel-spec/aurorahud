package kz.alish.aurorahud.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Отключение тряски камеры при получении урона. */
@Mixin(GameRenderer.class)
public class HurtCamMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void aurora$noShake(PoseStack poseStack, float partialTick, CallbackInfo ci) {
		if (WorldFx.noHurtShake()) ci.cancel();
	}
}
