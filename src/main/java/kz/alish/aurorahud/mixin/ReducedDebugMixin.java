package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.stream.Filming;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** В режиме съёмки F3 без координат. */
@Mixin(Minecraft.class)
public class ReducedDebugMixin {
	@Inject(method = "showOnlyReducedInfo", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$reduced(CallbackInfoReturnable<Boolean> cir) {
		if (Filming.coords()) cir.setReturnValue(true);
	}
}
