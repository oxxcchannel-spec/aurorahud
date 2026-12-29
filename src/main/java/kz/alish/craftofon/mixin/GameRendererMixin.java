package kz.alish.craftofon.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.craftofon.client.Cam;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	/** Перед обычным кадром — дополнительный, снятый спереди: лицо и всё, что за спиной. */
	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;)V"))
	private void craftofon$selfie(DeltaTracker t, boolean level, CallbackInfo ci) {
		Cam.selfie((GameRenderer) (Object) this, t);
	}

	/** В кадре лица нет покачивания и наклонов камеры: картинка ровная и на ходу. */
	@WrapWithCondition(method = "renderLevel", at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V"), @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V")})
	private boolean craftofon$steady(GameRenderer r, PoseStack p, float t) {
		return !Cam.selfie;
	}

	@Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
	private void craftofon$fov(Camera c, float t, boolean use, CallbackInfoReturnable<Float> cir) {
		if (Cam.selfie) cir.setReturnValue(70f);
	}
}
