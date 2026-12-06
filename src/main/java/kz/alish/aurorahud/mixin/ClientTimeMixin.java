package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.extras.ExtrasFx;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Своё время суток — только на клиенте. */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientTimeMixin {
	@Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$time(CallbackInfoReturnable<Long> cir) {
		long t = ExtrasFx.timeOverride();
		if (t >= 0) cir.setReturnValue(t);
	}
}
