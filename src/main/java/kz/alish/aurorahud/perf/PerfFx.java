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

	// ---------------- экономный режим Aurora и AFK
	private static float fpsAvg = 60;
	private static long lastInput = System.currentTimeMillis();
	private static double lastMx = -1, lastMy = -1;
	private static float lastYaw, lastPitch;

	/** Aurora сейчас должен экономить (FPS ниже порога). */
	public static boolean low() {
		return on() && settings.adaptive.on() && fpsAvg < settings.adaptiveFps.i();
	}

	public static float fpsAvg() {
		return fpsAvg;
	}

	public static int cosmeticsRange() {
		int r = on() ? settings.cosmeticsRange.i() : 96;
		return low() ? Math.min(r, 16) : r;
	}

	public static void tick(Minecraft mc) {
		fpsAvg = fpsAvg * 0.9f + mc.getFps() * 0.1f;
		double mx = mc.mouseHandler.xpos(), my = mc.mouseHandler.ypos();
		boolean moved = mx != lastMx || my != lastMy;
		if (mc.player != null && (mc.player.getYRot() != lastYaw || mc.player.getXRot() != lastPitch)) moved = true;
		if (mc.options.keyUp.isDown() || mc.options.keyDown.isDown() || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown()
				|| mc.options.keyJump.isDown() || mc.options.keyAttack.isDown() || mc.options.keyUse.isDown()) moved = true;
		if (moved) lastInput = System.currentTimeMillis();
		lastMx = mx;
		lastMy = my;
		if (mc.player != null) {
			lastYaw = mc.player.getYRot();
			lastPitch = mc.player.getXRot();
		}
	}

	private static boolean afk() {
		return settings.fpsAfk.i() > 0 && System.currentTimeMillis() - lastInput > settings.afkSeconds.i() * 1000L;
	}

	/** true — блок-сущность (сундук, табличка…) не рисовать. */
	public static boolean cullBlockEntity(net.minecraft.world.level.block.entity.BlockEntity be) {
		if (!on() || settings.blockEntityRange.i() >= 128) return false;
		if (be instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity) return false;
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
		double r = settings.blockEntityRange.i();
		return be.getBlockPos().distToCenterSqr(cam) > r * r;
	}

	public static boolean hideName(double distSq) {
		if (!on() || settings.nameRange.i() >= 64) return false;
		return distSq > (double) settings.nameRange.i() * settings.nameRange.i();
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
		else if (mc.level != null && afk()) lim = settings.fpsAfk.i();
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
