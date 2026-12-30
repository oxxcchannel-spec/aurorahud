package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.fx.ZoomFx;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererFovMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void aurora$zoom(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Float> cir) {
		float d = ZoomFx.divisor();
		float k = useFovSetting ? kz.alish.aurorahud.motion.MotionFx.fov() : 1f;
		if (d > 1.001f || k < 0.9999f) cir.setReturnValue(cir.getReturnValue() / d * k);
		if (useFovSetting) kz.alish.aurorahud.map.Projector.fov(cir.getReturnValue());
	}
}
