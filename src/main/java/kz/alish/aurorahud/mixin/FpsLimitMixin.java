package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.perf.PerfFx;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FramerateLimitTracker.class)
public class FpsLimitMixin {
	@Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
	private void aurora$limit(CallbackInfoReturnable<Integer> cir) {
		int l = PerfFx.fpsLimit(cir.getReturnValue());
		if (l > 0) cir.setReturnValue(l);
	}
}
