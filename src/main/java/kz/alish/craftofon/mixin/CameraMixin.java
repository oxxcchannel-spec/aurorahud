package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Cam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class CameraMixin {
	/** Фронтальная камера — на вытянутой руке, а не в четырёх блоках. */
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float craftofon$near(float d) {
		return Cam.selfie ? Cam.dist : d;
	}
}
