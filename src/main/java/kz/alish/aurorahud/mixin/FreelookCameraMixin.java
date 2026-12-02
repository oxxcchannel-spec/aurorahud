package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.fx.FreelookFx;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Камера смотрит туда, куда крутит freelook. Позиция за спиной считается уже от нового угла. */
@Mixin(Camera.class)
public class FreelookCameraMixin {
	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 0), index = 0)
	private float aurora$yaw(float yaw) {
		return FreelookFx.active() ? FreelookFx.yaw() : yaw;
	}

	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 0), index = 1)
	private float aurora$pitch(float pitch) {
		return FreelookFx.active() ? FreelookFx.pitch() : pitch;
	}
}
