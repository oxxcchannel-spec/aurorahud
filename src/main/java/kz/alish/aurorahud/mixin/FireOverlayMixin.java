package kz.alish.aurorahud.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.world.WorldFx;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Низкий огонь: опускаем пламя на экране или прячем совсем. */
@Mixin(ScreenEffectRenderer.class)
public class FireOverlayMixin {
	@Inject(method = "renderFire", at = @At("HEAD"), cancellable = true)
	private static void aurora$fireHead(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
		float off = WorldFx.fireOffset();
		if (off < 0) {
			ci.cancel();
			return;
		}
		poseStack.pushPose();
		poseStack.translate(0, -off, 0);
	}

	@Inject(method = "renderFire", at = @At("RETURN"))
	private static void aurora$fireTail(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
		if (WorldFx.fireOffset() >= 0) poseStack.popPose();
	}
}
