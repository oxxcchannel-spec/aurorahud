package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.menu.MenuFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Вместо панорамы — своя сцена (главное меню и все меню до входа в мир). */
@Mixin(PanoramaRenderer.class)
public abstract class PanoramaMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$panorama(GuiGraphicsExtractor g, int w, int h, boolean spin, CallbackInfo ci) {
		if (MenuFx.replacePanorama(g, w, h)) ci.cancel();
	}

	@Inject(method = "render", at = @At("TAIL"), require = 0)
	private void aurora$after(GuiGraphicsExtractor g, int w, int h, boolean spin, CallbackInfo ci) {
		MenuFx.afterPanorama(g, w, h);
	}
}
