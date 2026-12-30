package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSliderButton.class)
public abstract class SliderStyleMixin {
	@Shadow
	protected double value;

	@Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$slider(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
		if (!UiStyle.buttons()) return;
		AbstractWidget w = (AbstractWidget) (Object) this;
		UiStyle.slider(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), value, w.active, w.isHoveredOrFocused(), w.getMessage());
		ci.cancel();
	}
}
