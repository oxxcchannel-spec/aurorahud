package kz.alish.aurorahud.perf;

import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ThreadLocalRandom;

public final class PerfFx {
	public static PerfSettings settings;

	private PerfFx() {
	}

	private static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	public static boolean eco() {
		return on() && settings.ecoHud.on();
	}

	/** Свой лимит FPS или -1 (оставить ванильный). */
	public static int fpsLimit(int vanilla) {
		if (!on()) return -1;
		Minecraft mc = Minecraft.getInstance();
		int lim = -1;
		if (settings.fpsUnfocused.i() > 0 && !mc.isWindowActive()) lim = settings.fpsUnfocused.i();
		else if (settings.fpsMenu.i() > 0 && mc.screen != null && mc.level != null) lim = settings.fpsMenu.i();
		if (lim < 0) return -1;
		return Math.min(lim, vanilla);
	}

	/** true — частицу не создавать. */
	public static boolean skipParticle(double x, double y, double z) {
		if (!on()) return false;
		if (settings.particleDensity.f() < 0.999f && ThreadLocalRandom.current().nextFloat() > settings.particleDensity.f()) return true;
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
		double r = settings.particleRange.i();
		double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
		return dx * dx + dy * dy + dz * dz > r * r;
	}

	/** true — сущность не рисовать. */
	public static boolean cullEntity(Entity e, double camX, double camY, double camZ) {
		if (!on() || e instanceof Player) return false;
		int r;
		if (e instanceof ItemEntity) r = settings.itemRange.i();
		else if (e instanceof ExperienceOrb) r = settings.orbRange.i();
		else if (e instanceof HangingEntity || e instanceof ArmorStand) r = settings.decorRange.i();
		else if (e instanceof Projectile) r = settings.projectileRange.i();
		else if (e instanceof Mob) {
			r = settings.mobRange.i();
			if (r >= 128) return false;
		} else return false;
		double dx = e.getX() - camX, dy = e.getY() - camY, dz = e.getZ() - camZ;
		return dx * dx + dy * dy + dz * dz > (double) r * r;
	}
}
