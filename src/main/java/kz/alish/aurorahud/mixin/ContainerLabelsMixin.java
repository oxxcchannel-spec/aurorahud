package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Подписи контейнеров светлым текстом (ванильный тёмно-серый не читается на тёмной панели). */
@Mixin({AbstractContainerScreen.class, InventoryScreen.class})
public abstract class ContainerLabelsMixin {
	@Inject(method = "renderLabels", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$labels(GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
		if (UiStyle.labels((AbstractContainerScreen<?>) (Object) this, g)) ci.cancel();
	}
}
