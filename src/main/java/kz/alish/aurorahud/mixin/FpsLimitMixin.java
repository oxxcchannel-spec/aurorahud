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
		if (kz.alish.aurorahud.perf.FpsCheck.running()) {
			// 260 — «без ограничения»
			cir.setReturnValue(260);
			return;
		}
		int l = PerfFx.fpsLimit(cir.getReturnValue());
		if (l > 0) cir.setReturnValue(l);
	}
}
