package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.menu.MenuFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LogoRenderer.class)
public abstract class LogoMixin {
	@Inject(method = "renderLogo(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$logo(GuiGraphicsExtractor g, int w, float a, int y, CallbackInfo ci) {
		if (MenuFx.ownTitle()) ci.cancel();
	}
}
