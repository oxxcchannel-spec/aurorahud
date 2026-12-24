package kz.alish.aurorahud.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kz.alish.aurorahud.motion.MotionFx;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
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
@Mixin(ItemInHandRenderer.class)
public abstract class HandMotionMixin {
	@Unique
	private boolean aurora$pushed;

	@Inject(method = "renderArmWithItem", at = @At("HEAD"))
	private void aurora$before(AbstractClientPlayer player, float pt, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip,
							   PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
		ps.pushPose();
		aurora$pushed = true;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		boolean using = player.isUsingItem() && player.getUsedItemHand() == hand;
		MotionFx.hand(ps, arm == HumanoidArm.RIGHT ? 1 : -1, swing, stack.isEmpty(), using);
	}

	@Inject(method = "renderArmWithItem", at = @At("RETURN"))
	private void aurora$after(AbstractClientPlayer player, float pt, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip,
							  PoseStack ps, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (aurora$pushed) ps.popPose();
		aurora$pushed = false;
	}

	/** Свой взмах включён — обычный гасим, чтобы они не складывались. */
	@ModifyVariable(method = "applyItemArmAttackTransform", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float aurora$swing(float v) {
		return MotionFx.ownSwing(false) ? 0f : v;
	}

	@ModifyVariable(method = "swingArm", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float aurora$swingArm(float v) {
		return MotionFx.ownSwing(false) ? 0f : v;
	}
}
