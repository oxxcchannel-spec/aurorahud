package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import kz.alish.aurorahud.ambient.AmbientFx;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Свой цвет неба и яркость звёзд. */
@Mixin(SkyRenderer.class)
public abstract class SkyTintMixin {
	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void aurora$sky(CallbackInfo ci, @Local(argsOnly = true) SkyRenderState st) {
		int was = Colors.argb(255, Math.round(st.skyColor.x() * 255), Math.round(st.skyColor.y() * 255), Math.round(st.skyColor.z() * 255)), c = AmbientFx.sky(was);
		if (c != was) st.skyColor = new Vector4f(Colors.r(c) / 255f, Colors.g(c) / 255f, Colors.b(c) / 255f, st.skyColor.w());
		st.starBrightness = AmbientFx.stars(st.starBrightness);
	}
}
