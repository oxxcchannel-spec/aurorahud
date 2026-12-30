package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.extras.ExtrasFx;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
public abstract class ClientTimeMixin {
	@Inject(method = {"getTotalTicks", "totalTicks"}, at = @At("HEAD"), cancellable = true)
	private void aurora$time(CallbackInfoReturnable<Long> cir) {
		long t = ExtrasFx.timeOverride();
		if (t >= 0) cir.setReturnValue(t);
	}
}
