package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.fx.ZoomFx;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseScrollMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void aurora$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		if (kz.alish.aurorahud.stream.WorldPanels.scroll(vertical) || ZoomFx.onScroll(vertical)) ci.cancel();
	}
}
