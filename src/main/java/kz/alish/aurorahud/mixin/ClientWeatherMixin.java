package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.extras.ExtrasFx;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** «Всегда ясно» — только на клиенте (серверный мир не трогаем). */
@Mixin(Level.class)
public abstract class ClientWeatherMixin {
	@Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$rain(float pt, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientLevel && ExtrasFx.clearWeather()) cir.setReturnValue(0f);
	}

	@Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$thunder(float pt, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ClientLevel && ExtrasFx.clearWeather()) cir.setReturnValue(0f);
	}
}
