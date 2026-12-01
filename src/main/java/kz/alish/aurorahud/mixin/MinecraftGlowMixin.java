package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Подсветка выпавших предметов (контур через стены, как от зелья свечения). */
@Mixin(Minecraft.class)
public class MinecraftGlowMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void aurora$glow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (WorldFx.shouldGlow(entity)) cir.setReturnValue(true);
	}
}
