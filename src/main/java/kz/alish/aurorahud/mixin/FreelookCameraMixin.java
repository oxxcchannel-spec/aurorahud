package kz.alish.aurorahud.mixin;

import kz.alish.aurorahud.fx.FreelookFx;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Freelook: после того как игра расставила камеру, ставим свой угол и заново
 * отодвигаем камеру за спину уже от этого угла.
 */
@Mixin(Camera.class)
public abstract class FreelookCameraMixin {
	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void move(float zoom, float dy, float dx);

	@Shadow
	protected abstract float getMaxZoom(float maxZoom);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void aurora$freelook(CallbackInfo ci) {
		if (!FreelookFx.active()) return;
		Minecraft mc = Minecraft.getInstance();
		Entity e = mc.getCameraEntity();
		if (e == null) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		float yaw = FreelookFx.yaw(), pitch = FreelookFx.pitch();
		boolean mirror = mc.options.getCameraType().isMirrored();
		setRotation(mirror ? yaw + 180f : yaw, mirror ? -pitch : pitch);
		setPosition(e.getEyePosition(pt));
		if (!mc.options.getCameraType().isFirstPerson()) {
			float dist = 4.0f;
			if (e instanceof LivingEntity le) dist *= le.getScale();
			move(-getMaxZoom(dist), 0f, 0f);
		}
	}
}
