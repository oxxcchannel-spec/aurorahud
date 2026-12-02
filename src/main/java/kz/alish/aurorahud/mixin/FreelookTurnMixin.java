package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.fx.FreelookFx;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пока работает freelook, мышь не поворачивает игрока. */
@Mixin(Entity.class)
public class FreelookTurnMixin {
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void aurora$freelook(double dx, double dy, CallbackInfo ci) {
		if (FreelookFx.active() && (Object) this == Minecraft.getInstance().player) {
			FreelookFx.turn(dx, dy);
			ci.cancel();
		}
	}
}
