package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import kz.alish.aurorahud.ambient.AmbientFx;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogTintMixin {
	@Inject(method = "computeFogColor", at = @At("RETURN"))
	private void aurora$fog(CallbackInfo ci, @Local(argsOnly = true) Camera camera, @Local(argsOnly = true) Vector4f color) {
		if (camera.getFluidInCamera() == FogType.NONE || camera.getFluidInCamera() == FogType.ATMOSPHERIC) AmbientFx.fog(color);
	}
}
