package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Cam;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** В кадр для друга не попадает интерфейс. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void craftofon$clean(CallbackInfo ci) {
		if (Cam.filming) ci.cancel();
	}
}
