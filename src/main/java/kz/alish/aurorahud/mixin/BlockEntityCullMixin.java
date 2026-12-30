package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import kz.alish.aurorahud.perf.PerfFx;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityCullMixin {
	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
	private void aurora$cull(CallbackInfoReturnable<Object> cir, @Local(argsOnly = true) BlockEntity be) {
		if (PerfFx.cullBlockEntity(be)) cir.setReturnValue(null);
	}
}
