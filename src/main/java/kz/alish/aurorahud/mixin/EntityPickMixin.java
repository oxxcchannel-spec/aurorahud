package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.cosmetics.CosmeticsFx;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Питомца нельзя выбрать прицелом и ударить — он не мешает бить мобов. */
@Mixin(Entity.class)
public class EntityPickMixin {
	@Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
	private void aurora$notPickable(CallbackInfoReturnable<Boolean> cir) {
		if (CosmeticsFx.isPet((Entity) (Object) this)) cir.setReturnValue(false);
	}

	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private void aurora$notPushable(CallbackInfoReturnable<Boolean> cir) {
		if (CosmeticsFx.isPet((Entity) (Object) this)) cir.setReturnValue(false);
	}
}
