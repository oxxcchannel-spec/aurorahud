package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import kz.alish.aurorahud.menu.MenuFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.Panorama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Вместо панорамы — своя сцена (главное меню и все меню до входа в мир). */
@Mixin(Panorama.class)
public abstract class PanoramaMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void aurora$panorama(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
		if (MenuFx.replacePanorama(g, g.guiWidth(), g.guiHeight())) ci.cancel();
	}

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void aurora$after(CallbackInfo ci, @Local(argsOnly = true) GuiGraphicsExtractor g) {
		MenuFx.afterPanorama(g, g.guiWidth(), g.guiHeight());
	}
}
