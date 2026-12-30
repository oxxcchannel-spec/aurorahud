package kz.alish.aurorahud.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.motion.MotionFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Живые руки: свои движения вокруг обычной отрисовки предмета. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HandMotionMixin {
	@Unique
	private float aurora$swing;

	/** Свой взмах включён — обычный гасим, чтобы они не складывались. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private float aurora$attack(float v, @Local(argsOnly = true) ItemStack stack) {
		aurora$swing = v;
		return !stack.isEmpty() && MotionFx.ownSwing(false) ? 0f : v;
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void aurora$before(CallbackInfo ci, @Local(argsOnly = true) PoseStack ps, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) InteractionHand hand) {
		ps.pushPose();
		var player = Minecraft.getInstance().player;
		if (player == null) return;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		boolean using = player.isUsingItem() && player.getUsedItemHand() == hand;
		MotionFx.hand(ps, arm == HumanoidArm.RIGHT ? 1 : -1, aurora$swing, stack.isEmpty(), using);
	}

	@Inject(method = "submitArmWithItem", at = @At("RETURN"))
	private void aurora$after(CallbackInfo ci, @Local(argsOnly = true) PoseStack ps) {
		ps.popPose();
	}
}
