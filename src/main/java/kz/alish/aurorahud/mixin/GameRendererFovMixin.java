package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.fx.ZoomFx;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class GameRendererFovMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void aurora$zoom(CallbackInfoReturnable<Float> cir) {
		float d = ZoomFx.divisor(), k = kz.alish.aurorahud.motion.MotionFx.fov();
		if (d > 1.001f || k < 0.9999f) cir.setReturnValue(cir.getReturnValue() / d * k);
		kz.alish.aurorahud.map.Projector.fov(cir.getReturnValue());
	}

	@Inject(method = "calculateHudFov", at = @At("RETURN"), cancellable = true)
	private void aurora$hands(CallbackInfoReturnable<Float> cir) {
		float d = ZoomFx.divisor();
		if (d > 1.001f) cir.setReturnValue(cir.getReturnValue() / d);
	}
}
