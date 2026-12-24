package kz.alish.aurorahud.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.motion.MotionFx;
import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Наклон камеры и отключение тряски при уроне. */
@Mixin(GameRenderer.class)
public class CameraMotionMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"))
	private void aurora$handStart(float pt, boolean sleeping, Matrix4f m, CallbackInfo ci) {
		MotionFx.drawingHand = true;
	}

	@Inject(method = "renderItemInHand", at = @At("RETURN"))
	private void aurora$handEnd(float pt, boolean sleeping, Matrix4f m, CallbackInfo ci) {
		MotionFx.drawingHand = false;
	}

	@Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
	private void aurora$camera(PoseStack ps, float pt, CallbackInfo ci) {
		MotionFx.world(ps, pt);
		if (WorldFx.noHurtShake()) ci.cancel();
	}
}
