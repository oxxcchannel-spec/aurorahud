package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Низкий огонь: опускаем пламя на экране или прячем совсем. */
@Mixin(ScreenEffectRenderer.class)
public abstract class FireOverlayMixin {
	@Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
	private static void aurora$fireHead(CallbackInfo ci, @Local(argsOnly = true) PoseStack ps) {
		float off = WorldFx.fireOffset();
		if (off < 0) {
			ci.cancel();
			return;
		}
		ps.pushPose();
		ps.translate(0, -off, 0);
	}

	@Inject(method = "submitFire", at = @At("RETURN"))
	private static void aurora$fireTail(CallbackInfo ci, @Local(argsOnly = true) PoseStack ps) {
		if (WorldFx.fireOffset() >= 0) ps.popPose();
	}
}
