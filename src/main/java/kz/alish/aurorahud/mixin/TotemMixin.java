package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.combat.CombatFx;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class TotemMixin {
	@Inject(method = "handleEntityEvent", at = @At("HEAD"), require = 0)
	private void aurora$totem(byte id, CallbackInfo ci) {
		if (id == 35 && ((LivingEntity) (Object) this).level().isClientSide()) {
			kz.alish.aurorahud.stream.Moments.totem((LivingEntity) (Object) this);
			CombatFx.onTotem((LivingEntity) (Object) this);
		}
	}
}
