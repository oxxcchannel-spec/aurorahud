package kz.alish.craftofon.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.craftofon.client.Cam;
import kz.alish.craftofon.client.Hand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class ItemInHandRendererMixin {
	@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void craftofon$phone(CallbackInfo ci, @Local(argsOnly = true) PoseStack p, @Local(argsOnly = true) SubmitNodeCollector c) {
		if (Cam.clean) {
			ci.cancel();
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer pl = mc.player;
		if (pl != null) Hand.render(p, c, pl, mc.getEntityRenderDispatcher(), mc.getEntityRenderDispatcher().getPackedLightCoords(pl, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)));
	}

	/** Пока в левой руке телефон, другой предмет в ней не рисуется. */
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void craftofon$busy(CallbackInfo ci, @Local(argsOnly = true) InteractionHand h) {
		LocalPlayer pl = Minecraft.getInstance().player;
		if (pl == null) return;
		HumanoidArm arm = h == InteractionHand.MAIN_HAND ? pl.getMainArm() : pl.getMainArm().getOpposite();
		if (arm == HumanoidArm.LEFT && Hand.visible()) ci.cancel();
	}
}
