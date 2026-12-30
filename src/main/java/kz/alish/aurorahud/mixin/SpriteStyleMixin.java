package kz.alish.aurorahud.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Стандартные спрайты интерфейса (поля ввода, вкладки, ячейки книги рецептов, полосы прокрутки) —
 * в стиле темы. Работает и для элементов других модов, если они используют ванильные спрайты.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class SpriteStyleMixin {
	@Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
			at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$sprite(RenderPipeline p, Identifier id, int x, int y, int w, int h, CallbackInfo ci) {
		if (UiStyle.sprite((GuiGraphicsExtractor) (Object) this, id, x, y, w, h)) ci.cancel();
	}

	@Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
			at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$spriteTinted(RenderPipeline p, Identifier id, int x, int y, int w, int h, int color, CallbackInfo ci) {
		if (UiStyle.sprite((GuiGraphicsExtractor) (Object) this, id, x, y, w, h)) ci.cancel();
	}
}
