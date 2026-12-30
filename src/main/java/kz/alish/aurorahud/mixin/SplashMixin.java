package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.menu.MenuFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.SplashRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashRenderer.class)
public abstract class SplashMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$splash(GuiGraphicsExtractor g, int w, Font font, float a, CallbackInfo ci) {
		if (MenuFx.ownTitle()) ci.cancel();
	}
}
