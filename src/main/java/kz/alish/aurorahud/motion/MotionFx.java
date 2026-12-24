package kz.alish.aurorahud.motion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.music.Beat;
import kz.alish.aurorahud.render.Anim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Все плавные движения рук и камеры считаются раз в кадр здесь. */
public final class MotionFx {
	public static MotionSettings hands;
	public static CameraSettings camera;

	private static long lastNs;
	private static float lastYaw = Float.NaN, lastPitch;
	private static final Anim.Spring SWAY_X = new Anim.Spring(), SWAY_Y = new Anim.Spring(), DROP = new Anim.Spring(), SIDE = new Anim.Spring(), DIP = new Anim.Spring();
	private static float roll, walk, turnSpeed;
	private static double fallSpeed;
	private static boolean ground = true;
	/** Сейчас рисуется рука: наклон камеры на неё не действует. */
	public static boolean drawingHand;

	private MotionFx() {
	}

	private static boolean handsOn() {
		return hands != null && hands.enabled.on() && HudManager.get().masterOn();
	}

	private static boolean cameraOn() {
		return camera != null && camera.enabled.on() && HudManager.get().masterOn();
	}

	private static int frames;

	/** Сколько кадров посчитано (0 — миксин камеры не сработал). */
	public static int frames() {
		return frames;
	}

	private static void frame(float pt) {
		frames++;
		long now = System.nanoTime();
		float dt = (now - lastNs) / 1e9f;
		if (dt < 0.0004f) return;
		lastNs = now;
		dt = Math.min(dt, 0.08f);
		LocalPlayer p = Minecraft.getInstance().player;
		if (p == null) return;
		float yaw = p.getViewYRot(pt), pitch = p.getViewXRot(pt);
		if (Float.isNaN(lastYaw)) {
			lastYaw = yaw;
			lastPitch = pitch;
		}
		float vy = Mth.clamp(Mth.wrapDegrees(yaw - lastYaw) / dt, -900, 900), vp = Mth.clamp((pitch - lastPitch) / dt, -900, 900);
		lastYaw = yaw;
		lastPitch = pitch;
		SWAY_X.update(vy / 900f, 90, 13, dt);
		SWAY_Y.update(vp / 900f, 90, 13, dt);
		Vec3 v = p.getDeltaMovement();
		double yr = Math.toRadians(yaw);
		float side = (float) (-(v.x * Math.cos(yr) + v.z * Math.sin(yr)));
		SIDE.update(Mth.clamp(side * 4, -1, 1), 70, 13, dt);
		DROP.update(Mth.clamp((float) -v.y * (p.onGround() ? 0 : 1), -0.7f, 0.9f), 80, 11, dt);
		float hv = (float) Math.min(1, Math.hypot(v.x, v.z) * 5);
		walk = Anim.approach(walk, p.onGround() ? hv : 0, 7, dt);
		if (!p.onGround()) fallSpeed = Math.min(fallSpeed, v.y);
		if (p.onGround() && !ground && fallSpeed < -0.35) DIP.vel -= (float) Math.min(5.5, -fallSpeed * 4.2);
		if (p.onGround()) fallSpeed = 0;
		ground = p.onGround();
		DIP.update(0, 150, 16, dt);
		turnSpeed = Anim.approach(turnSpeed, vy / 300f, 6, dt);
		float target = 0;
		if (cameraOn()) {
			target = side * 9f * camera.strafe.f() + Mth.clamp(turnSpeed, -1.5f, 1.5f) * 1.4f * camera.turn.f();
			if (p.isFallFlying()) target += Mth.clamp(turnSpeed, -2f, 2f) * 7f * camera.fly.f();
		}
		roll = Anim.approach(roll, Mth.clamp(target, -16, 16), 9, dt);
	}

	/** Наклон камеры в градусах (нужен и подписям поверх мира). */
	public static float roll() {
		return cameraOn() ? roll : 0;
	}

	public static float dip() {
		return cameraOn() ? Mth.clamp(DIP.pos, -0.5f, 0.2f) * 0.55f * camera.land.f() : 0;
	}

	public static void world(PoseStack ps, float pt) {
		if (drawingHand) return;
		frame(pt);
		if (!cameraOn()) return;
		float d = dip();
		if (d != 0) ps.translate(0, -d, 0);
		if (Math.abs(roll) > 0.01f) ps.mulPose(Axis.ZP.rotationDegrees(roll));
	}

	/** Приближение на ударах музыки (множитель угла обзора). */
	public static float fov() {
		return Beat.settings != null && Beat.settings.camera.on() ? 1 - Beat.pulse() * 0.012f : 1;
	}

	/** Заменяем ли обычный взмах своим. */
	public static boolean ownSwing(boolean empty) {
		return handsOn() && !empty && !hands.swing.is(MotionSettings.Swing.VANILLA);
	}

	/** side: 1 — правая рука, -1 — левая. */
	public static void hand(PoseStack ps, int side, float swing, boolean empty, boolean using) {
		if (!handsOn()) return;
		MotionSettings s = hands;
		float t = (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000f;
		float px = side * 0.56f, py = -0.52f, pz = -0.72f;
		float k = using ? 0.35f : 1f;
		float sw = s.sway.f() * k, mv = s.move.f() * k, id = s.idle.f() * k;
		float bobX = Mth.sin(t * 7.2f) * 0.012f * walk * mv, bobY = Math.abs(Mth.cos(t * 7.2f)) * 0.014f * walk * mv;
		float brX = Mth.sin(t * 1.1f + side) * 0.006f * id, brY = Mth.sin(t * 1.7f) * 0.009f * id;
		ps.translate(side * s.x.f() - SWAY_X.pos * 0.16f * sw - SIDE.pos * 0.035f * mv + bobX + brX,
				s.y.f() + SWAY_Y.pos * 0.13f * sw + DROP.pos * 0.07f * mv - bobY + brY - Math.max(0, -DIP.pos) * 0.12f * mv, -s.z.f());
		ps.translate(px, py, pz);
		ps.mulPose(Axis.YP.rotationDegrees(-SWAY_X.pos * 15 * sw));
		ps.mulPose(Axis.XP.rotationDegrees(-SWAY_Y.pos * 12 * sw + DROP.pos * 7 * mv));
		ps.mulPose(Axis.ZP.rotationDegrees(SWAY_X.pos * 9 * sw + SIDE.pos * 4 * mv + side * s.tilt.i() + Mth.sin(t * 1.1f) * 0.7f * id));
		if (!empty && swing > 0 && !s.swing.is(MotionSettings.Swing.VANILLA)) swing(ps, s.swing.e(), side, swing);
		float z = empty ? 1 : s.size.f();
		if (z != 1) ps.scale(z, z, z);
		ps.translate(-px, -py, -pz);
	}

	private static void swing(PoseStack ps, MotionSettings.Swing type, int side, float p) {
		// быстрый удар и плавный возврат
		float hit = p < 0.35f ? Anim.easeOutCubic(p / 0.35f) : 1 - ease((p - 0.35f) / 0.65f);
		float wind = Mth.sin((float) Math.PI * Math.min(1, p / 0.18f)) * 0.25f;
		switch (type) {
			case SLASH -> {
				ps.translate(-side * 0.42f * hit, 0.16f * wind + 0.05f * hit, -0.18f * hit);
				ps.mulPose(Axis.YP.rotationDegrees(side * 38 * hit));
				ps.mulPose(Axis.ZP.rotationDegrees(side * (62 * hit - 26 * wind)));
				ps.mulPose(Axis.XP.rotationDegrees(-42 * hit));
			}
			case STAB -> {
				ps.translate(-side * 0.22f * hit, 0.12f * hit, -0.62f * hit + 0.3f * wind);
				ps.mulPose(Axis.XP.rotationDegrees(-52 * hit));
				ps.mulPose(Axis.YP.rotationDegrees(side * 10 * hit));
			}
			case SMOOTH -> {
				float h = Mth.sin((float) Math.PI * ease(p));
				ps.translate(-side * 0.16f * h, -0.06f * h, -0.22f * h);
				ps.mulPose(Axis.XP.rotationDegrees(-48 * h));
				ps.mulPose(Axis.ZP.rotationDegrees(side * 12 * h));
			}
			case SPIN -> {
				ps.translate(-side * 0.2f * hit, 0.08f * hit, -0.2f * hit);
				ps.mulPose(Axis.XP.rotationDegrees(-360 * ease(p)));
			}
			default -> {
			}
		}
	}

	private static float ease(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}
}
