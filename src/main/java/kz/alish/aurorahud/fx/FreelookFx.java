package kz.alish.aurorahud.fx;

import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class FreelookFx {
	public static FreelookSettings settings;
	public static KeyMapping key;
	private static boolean active, toggled;
	private static float yaw, pitch;
	private static CameraType savedCamera;

	private FreelookFx() {
	}

	public static boolean active() {
		return active;
	}

	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	public static void tick(Minecraft mc) {
		if (settings == null || key == null) return;
		boolean want;
		if (!settings.enabled.on() || mc.player == null || mc.gui.screen() != null || !HudManager.get().masterOn()) want = false;
		else if (settings.toggle.on()) {
			while (key.consumeClick()) toggled = !toggled;
			want = toggled;
		} else want = key.isDown();
		if (want && !active) start(mc);
		else if (!want && active) stop(mc);
	}

	private static void start(Minecraft mc) {
		active = true;
		yaw = mc.player.getYRot();
		pitch = mc.player.getXRot();
		if (settings.thirdPerson.on() && mc.options.getCameraType().isFirstPerson()) {
			savedCamera = mc.options.getCameraType();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
	}

	private static void stop(Minecraft mc) {
		active = false;
		toggled = false;
		if (savedCamera != null) {
			mc.options.setCameraType(savedCamera);
			savedCamera = null;
		}
	}

	/** Мышь крутит камеру вместо игрока. Значения — как у Entity.turn (сырые дельты). */
	public static void turn(double dx, double dy) {
		float k = 0.15f * settings.sensitivity.f();
		yaw += (float) dx * k;
		pitch += (float) dy * k * (settings.invertY.on() ? -1 : 1);
		pitch = Math.max(-90f, Math.min(90f, pitch));
	}
}
