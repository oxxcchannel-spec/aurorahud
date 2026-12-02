package kz.alish.aurorahud.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int aurora$getLeftPos();

	@Accessor("topPos")
	int aurora$getTopPos();

	@Accessor("imageWidth")
	int aurora$getImageWidth();

	@Accessor("imageHeight")
	int aurora$getImageHeight();

	@Accessor("titleLabelX")
	int aurora$getTitleLabelX();

	@Accessor("titleLabelY")
	int aurora$getTitleLabelY();

	@Accessor("inventoryLabelX")
	int aurora$getInventoryLabelX();

	@Accessor("inventoryLabelY")
	int aurora$getInventoryLabelY();

	@Accessor("playerInventoryTitle")
	net.minecraft.network.chat.Component aurora$getPlayerInventoryTitle();

	@Accessor("hoveredSlot")
	Slot aurora$getHoveredSlot();
}
