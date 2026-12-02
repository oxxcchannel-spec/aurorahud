package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Цвет контура подсвеченного предмета = цвет его редкости. */
@Mixin(Entity.class)
public class EntityTeamColorMixin {
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void aurora$color(CallbackInfoReturnable<Integer> cir) {
		int c = kz.alish.aurorahud.cosmetics.CosmeticsFx.petGlowColor((Entity) (Object) this);
		if (c == -1) c = WorldFx.glowColor((Entity) (Object) this);
		if (c != -1) cir.setReturnValue(c);
	}
}
