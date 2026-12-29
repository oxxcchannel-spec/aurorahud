package kz.alish.auroraphone.mixin;

import kz.alish.auroraphone.client.Cam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class CameraMixin {
	/** Фронтальная камера — на вытянутой руке, а не в четырёх блоках. */
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float auroraphone$near(float d) {
		return Cam.selfie ? 1.5f : d;
	}
}
