package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ui.UiStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Фон контейнеров в стиле Aurora вместо ванильной текстуры. */
@Mixin({ContainerScreen.class, ShulkerBoxScreen.class, HopperScreen.class, DispenserScreen.class, CraftingScreen.class,
		AbstractFurnaceScreen.class, BrewingStandScreen.class, InventoryScreen.class})
public abstract class ContainerBgMixin {
	@Inject(method = "renderBg", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$bg(GuiGraphicsExtractor g, float pt, int mx, int my, CallbackInfo ci) {
		if (UiStyle.containerBg((AbstractContainerScreen<?>) (Object) this, g, mx, my)) ci.cancel();
	}
}
