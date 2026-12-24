package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ambient.AmbientFx;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Свой цвет горизонта. Под водой, в лаве и снегу не вмешиваемся. */
@Mixin(FogRenderer.class)
public class FogTintMixin {
	@Inject(method = "computeFogColor", at = @At("RETURN"))
	private void aurora$fog(Camera camera, float pt, ClientLevel level, int distance, float darken, CallbackInfoReturnable<Vector4f> cir) {
		if (camera.getFluidInCamera() == FogType.NONE || camera.getFluidInCamera() == FogType.ATMOSPHERIC) AmbientFx.fog(cir.getReturnValue());
	}
}
