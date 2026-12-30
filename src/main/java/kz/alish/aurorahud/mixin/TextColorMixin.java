package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Тёмно-серые подписи контейнеров (0x404040 и т. п.) не читаются на тёмной панели — перекрашиваем в цвет темы. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class TextColorMixin {
	@ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
	private int aurora$s(int color) {
		return UiStyle.textColor(color);
	}

	@ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
	private int aurora$c(int color) {
		return UiStyle.textColor(color);
	}

	@ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
	private int aurora$f(int color) {
		return UiStyle.textColor(color);
	}

	@ModifyVariable(method = "drawWordWrap(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/FormattedText;IIIIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 3, require = 0)
	private int aurora$w(int color) {
		return UiStyle.textColor(color);
	}
}
