package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.perf.PerfFx;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public class NameTagRangeMixin {
	@Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true, require = 0)
	private void aurora$range(Entity e, double distSq, CallbackInfoReturnable<Boolean> cir) {
		if (e instanceof net.minecraft.world.entity.player.Player && kz.alish.aurorahud.stream.Filming.names()) cir.setReturnValue(false);
		else if (PerfFx.hideName(distSq)) cir.setReturnValue(false);
	}
}
