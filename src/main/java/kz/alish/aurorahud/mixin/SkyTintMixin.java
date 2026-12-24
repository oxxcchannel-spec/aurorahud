package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.ambient.AmbientFx;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.SkyRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Свой цвет неба и яркость звёзд. */
@Mixin(SkyRenderer.class)
public class SkyTintMixin {
	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void aurora$sky(ClientLevel level, float pt, Camera camera, SkyRenderState st, CallbackInfo ci) {
		st.skyColor = AmbientFx.sky(st.skyColor);
		st.starBrightness = AmbientFx.stars(st.starBrightness);
	}
}
