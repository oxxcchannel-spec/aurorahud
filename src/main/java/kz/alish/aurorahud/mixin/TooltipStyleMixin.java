package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TooltipRenderUtil.class)
public abstract class TooltipStyleMixin {
	@Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true, require = 0)
	private static void aurora$tooltip(GuiGraphicsExtractor g, int x, int y, int w, int h, Identifier style, CallbackInfo ci) {
		// у предметов со своим стилем подсказки (особые тултипы из ресурспаков) оставляем ваниль
		if (!UiStyle.tooltips() || style != null) return;
		UiStyle.tooltip(g, x, y, w, h);
		ci.cancel();
	}
}
