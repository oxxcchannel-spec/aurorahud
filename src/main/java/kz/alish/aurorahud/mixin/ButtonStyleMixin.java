package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Фон всех стандартных кнопок — в стиле темы. Текст и иконки рисует ванила. */
@Mixin(AbstractButton.class)
public abstract class ButtonStyleMixin {
	@Inject(method = "renderDefaultSprite", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$button(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!UiStyle.buttons()) return;
		AbstractWidget w = (AbstractWidget) (Object) this;
		UiStyle.button(g, w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.active, w.isHoveredOrFocused());
		ci.cancel();
	}
}
