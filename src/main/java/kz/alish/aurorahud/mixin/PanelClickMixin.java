package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.stream.WorldPanels;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Щелчок по панели вопроса не бьёт, не ломает и не ставит блоки. */
@Mixin(Minecraft.class)
public class PanelClickMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void aurora$attack(CallbackInfoReturnable<Boolean> cir) {
		if (WorldPanels.press((Minecraft) (Object) this, true)) cir.setReturnValue(false);
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void aurora$mine(boolean down, CallbackInfo ci) {
		if (down && WorldPanels.press((Minecraft) (Object) this, false)) ci.cancel();
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void aurora$use(CallbackInfo ci) {
		if (WorldPanels.press((Minecraft) (Object) this, true)) ci.cancel();
	}
}
