package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Фон книги рецептов — панелью темы вместо серой текстуры. */
@Mixin(RecipeBookComponent.class)
public abstract class RecipeBookStyleMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"))
	private void aurora$bg(GuiGraphicsExtractor g, RenderPipeline p, Identifier tex, int x, int y, float u, float v, int w, int h, int tw, int th,
						   Operation<Void> original) {
		if (UiStyle.containers() && w >= 100 && h >= 100) {
			UiStyle.panel(g, x, y, w, h);
			return;
		}
		original.call(g, p, tex, x, y, u, v, w, h, tw, th);
	}
}
