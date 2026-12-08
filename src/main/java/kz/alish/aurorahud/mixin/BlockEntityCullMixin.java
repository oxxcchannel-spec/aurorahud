package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.perf.PerfFx;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Дальние сундуки, таблички, баннеры, головы — не рисуем. */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityCullMixin {
	@Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
	private <E extends BlockEntity> void aurora$cull(E be, float pt, ModelFeatureRenderer.CrumblingOverlay crumbling,
			CallbackInfoReturnable<BlockEntityRenderState> cir) {
		if (PerfFx.cullBlockEntity(be)) cir.setReturnValue(null);
	}
}
