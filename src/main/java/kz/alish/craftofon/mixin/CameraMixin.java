package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Cam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class CameraMixin {
	/** Фронтальная камера — на вытянутой руке, а не в четырёх блоках. */
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float craftofon$near(float d) {
		return Cam.selfie ? Cam.dist : d;
	}

	@Inject(method = "calculateFov", at = @At("HEAD"), cancellable = true)
	private void craftofon$fov(CallbackInfoReturnable<Float> cir) {
		if (Cam.selfie) cir.setReturnValue(70f);
	}
}
