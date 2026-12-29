package kz.alish.craftofon.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.craftofon.client.Cam;
import kz.alish.craftofon.client.Hand;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class ItemInHandRendererMixin {
	@Shadow
	@Final
	private EntityRenderDispatcher entityRenderDispatcher;

	/** В начале: в конце метода игра уже отправила руки на экран. */
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void craftofon$phone(float t, PoseStack p, SubmitNodeCollector c, LocalPlayer pl, int light, CallbackInfo ci) {
		if (Cam.clean) {
			ci.cancel();
			return;
		}
		Hand.render(p, c, pl, entityRenderDispatcher, light);
	}

	/** Пока в левой руке телефон, другой предмет в ней не рисуется. */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void craftofon$busy(AbstractClientPlayer pl, float t, float pitch, InteractionHand h, float swing, ItemStack s, float equip, PoseStack p, SubmitNodeCollector c, int light, CallbackInfo ci) {
		HumanoidArm arm = h == InteractionHand.MAIN_HAND ? pl.getMainArm() : pl.getMainArm().getOpposite();
		if (arm == HumanoidArm.LEFT && Hand.visible()) ci.cancel();
	}
}
