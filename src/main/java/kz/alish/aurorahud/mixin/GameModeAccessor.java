package kz.alish.aurorahud.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MultiPlayerGameMode.class)
public interface GameModeAccessor {
	@Accessor("destroyProgress")
	float aurora$getDestroyProgress();

	@Accessor("isDestroying")
	boolean aurora$isDestroying();

	@Accessor("destroyBlockPos")
	BlockPos aurora$getDestroyBlockPos();
}
