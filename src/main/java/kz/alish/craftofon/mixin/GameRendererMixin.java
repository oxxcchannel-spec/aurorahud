package kz.alish.craftofon.mixin;

import kz.alish.craftofon.client.Cam;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** Перед обычным кадром — дополнительный, снятый спереди: лицо и всё, что за спиной. */
	@Inject(method = "update", at = @At("HEAD"))
	private void craftofon$selfie(DeltaTracker t, CallbackInfo ci) {
		if (!Cam.filming) Cam.selfie((GameRenderer) (Object) this, t);
	}

	/** В кадре лица нет покачивания и наклонов камеры: картинка ровная и на ходу. */
	@Inject(method = {"bobHurt", "bobView"}, at = @At("HEAD"), cancellable = true)
	private void craftofon$steady(CallbackInfo ci) {
		if (Cam.selfie) ci.cancel();
	}
}
