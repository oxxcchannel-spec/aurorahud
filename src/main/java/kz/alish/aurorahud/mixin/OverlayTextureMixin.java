package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.combat.CombatFx;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Запоминаем текстуру красной вспышки урона, чтобы перекрашивать её в цвет из настроек. */
@Mixin(OverlayTexture.class)
public abstract class OverlayTextureMixin {
	@Shadow
	@Final
	private DynamicTexture texture;

	@Inject(method = "<init>", at = @At("TAIL"), require = 0)
	private void aurora$init(CallbackInfo ci) {
		CombatFx.overlay = texture;
	}
}
