package kz.alish.aurorahud.map;

import kz.alish.aurorahud.fx.FreelookFx;
import kz.alish.aurorahud.fx.ZoomFx;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Перевод мировых координат в экранные (для подписей поверх мира). Настраивается раз в кадр. */
public final class Projector {
	public double camX, camY, camZ;
	private double fx, fy, fz, rx, ry, rz, ux, uy, uz, f, aspect, rollC = 1, rollS, dip;
	public int w, h;
	private static float real;
	private static long realAt;

	/** Настоящий угол обзора этого кадра: с бегом, зумом и водой. */
	public static void fov(float v) {
		real = v;
		realAt = System.currentTimeMillis();
	}

	/** Куда смотрит камера. */
	public Vec3 look() {
		return new Vec3(fx, fy, fz);
	}

	/** Точек экрана на единицу наклона луча: чем шире обзор, тем меньше. */
	public double focal() {
		return f * h / 2.0;
	}

	/** Место в мире под точкой экрана, которая на (ox, oy) от центра, на глубине d. */
	public Vec3 at(double ox, double oy, double d) {
		double a = ox / focal(), b = -oy / focal();
		return new Vec3(camX + (fx + rx * a + ux * b) * d, camY + (fy + ry * a + uy * b) * d, camZ + (fz + rz * a + uz * b) * d);
	}

	public void setup(Minecraft mc, int w, int h) {
		this.w = w;
		this.h = h;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		camX = cam.x;
		camY = cam.y;
		camZ = cam.z;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Entity ce = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
		float yawDeg = ce.getViewYRot(pt), pitchDeg = ce.getViewXRot(pt);
		if (FreelookFx.active()) {
			yawDeg = FreelookFx.yaw();
			pitchDeg = FreelookFx.pitch();
		}
		if (mc.options.getCameraType().isMirrored()) {
			yawDeg += 180;
			pitchDeg = -pitchDeg;
		}
		double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
		fx = -Math.sin(yaw) * Math.cos(pitch);
		fy = -Math.sin(pitch);
		fz = Math.cos(yaw) * Math.cos(pitch);
		rx = -Math.cos(yaw);
		ry = 0;
		rz = -Math.sin(yaw);
		ux = ry * fz - rz * fy;
		uy = rz * fx - rx * fz;
		uz = rx * fy - ry * fx;
		double fov = Math.toRadians(System.currentTimeMillis() - realAt < 1000 && real > 1 ? real : mc.options.fov().get() / Math.max(1f, ZoomFx.currentDivisor()));
		f = 1 / Math.tan(fov / 2);
		aspect = w / (double) h;
		double roll = Math.toRadians(kz.alish.aurorahud.motion.MotionFx.roll());
		rollC = Math.cos(roll);
		rollS = Math.sin(roll);
		dip = kz.alish.aurorahud.motion.MotionFx.dip();
	}

	/** {sx, sy, depth}; depth < 0.1 — точка за спиной (тогда sx/sy указывают направление). */
	public double[] project(double x, double y, double z) {
		double dx = x - camX, dy = y - camY, dz = z - camZ;
		double vx = dx * rx + dy * ry + dz * rz, vy = dx * ux + dy * uy + dz * uz;
		// тот же наклон, что у камеры, — подписи не отстают от мира
		double cx = vx * rollC - vy * rollS, cy = vx * rollS + vy * rollC - dip, cz = dx * fx + dy * fy + dz * fz;
		if (cz < 0.1) {
			return new double[]{w / 2.0 + (cx >= 0 ? 1 : -1) * w, h / 2.0 + (cy >= 0 ? -1 : 1) * h * 0.2, cz};
		}
		return new double[]{w / 2.0 + (cx / cz) * f / aspect * (w / 2.0), h / 2.0 - (cy / cz) * f * (h / 2.0), cz};
	}
}
