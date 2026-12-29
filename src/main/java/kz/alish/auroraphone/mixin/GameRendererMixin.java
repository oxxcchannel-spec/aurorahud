package kz.alish.auroraphone.mixin;

import kz.alish.auroraphone.client.Cam;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** Перед обычным кадром — дополнительный, снятый спереди: лицо и всё, что за спиной. */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
	private void auroraphone$selfie(DeltaTracker t, boolean level, CallbackInfo ci) {
		Cam.selfie((GameRenderer) (Object) this, t);
	}

	@Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
	private void auroraphone$fov(Camera c, float t, boolean use, CallbackInfoReturnable<Float> cir) {
		if (Cam.selfie) cir.setReturnValue(70f);
	}
}
