package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.extras.ExtrasFx;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientClockManager.class)
public abstract class ClientTimeMixin {
	@Inject(method = "getTotalTicks", at = @At("HEAD"), cancellable = true)
	private void aurora$time(CallbackInfoReturnable<Long> cir) {
		long t = ExtrasFx.timeOverride();
		if (t >= 0) cir.setReturnValue(t);
	}
}
