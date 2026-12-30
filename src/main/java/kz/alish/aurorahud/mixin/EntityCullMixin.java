package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.perf.PerfFx;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class EntityCullMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void aurora$cull(Entity entity, Frustum frustum, double camX, double camY, double camZ, float pt, CallbackInfoReturnable<Boolean> cir) {
		if (PerfFx.cullEntity(entity, camX, camY, camZ)) cir.setReturnValue(false);
	}
}
