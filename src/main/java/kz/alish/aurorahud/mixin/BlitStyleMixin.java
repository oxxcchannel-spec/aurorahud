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
 * Большие текстуры интерфейса: фон любого контейнера (зачарование, наковальня, жители, маяк…),
 * разделители и фоны списков в настройках. Заменяются панелями темы.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class BlitStyleMixin {
	@Inject(method = "blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V",
			at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$blit(RenderPipeline p, Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
		if (UiStyle.texture((GuiGraphicsExtractor) (Object) this, id, x, y, w, h)) ci.cancel();
	}

	@Inject(method = "blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIII)V",
			at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$blitColor(RenderPipeline p, Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th, int color, CallbackInfo ci) {
		if (UiStyle.texture((GuiGraphicsExtractor) (Object) this, id, x, y, w, h)) ci.cancel();
	}

	@Inject(method = "blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIIIII)V",
			at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$blitUv(RenderPipeline p, Identifier id, int x, int y, float u, float v, int w, int h, int uw, int vh, int tw, int th, CallbackInfo ci) {
		if (UiStyle.texture((GuiGraphicsExtractor) (Object) this, id, x, y, w, h)) ci.cancel();
	}
}
