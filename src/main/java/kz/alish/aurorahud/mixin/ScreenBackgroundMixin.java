package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.menu.MenuFx;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Наш фон поверх панорамы/размытия, но под кнопками. */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {
	@Inject(method = "renderBackground", at = @At("TAIL"), require = 0)
	private void aurora$bg(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
		MenuFx.screenBackground((Screen) (Object) this, g);
	}
}
