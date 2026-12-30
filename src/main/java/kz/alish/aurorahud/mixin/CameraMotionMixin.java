package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.motion.MotionFx;
import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class CameraMotionMixin {
	@Inject(method = "render3dHud", at = @At("HEAD"))
	private void aurora$handStart(CallbackInfo ci) {
		MotionFx.drawingHand = true;
	}

	@Inject(method = "render3dHud", at = @At("RETURN"))
	private void aurora$handEnd(CallbackInfo ci) {
		MotionFx.drawingHand = false;
	}

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void aurora$camera(CallbackInfo ci, @Local(argsOnly = true) PoseStack ps) {
		MotionFx.world(ps, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
		if (WorldFx.noHurtShake()) ci.cancel();
	}
}
