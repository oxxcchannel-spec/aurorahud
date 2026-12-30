package kz.alish.aurorahud.fx;

import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ZoomFx {
	public static ZoomSettings settings;
	public static KeyMapping key;
	private static boolean toggled, wasActive, savedSmooth;
	private static float current = 1f, extra = 1f;
	private static long last = -1;

	private ZoomFx() {
	}

	public static boolean active() {
		if (settings == null || !settings.enabled.on() || key == null) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null) return false;
		return settings.toggle.on() ? toggled : key.isDown();
	}

	/** Вызывается каждый тик: переключение и кинокамера. */
	public static void tick(Minecraft mc) {
		if (settings == null || key == null) return;
		if (settings.toggle.on()) {
			while (key.consumeClick()) toggled = !toggled;
		}
		boolean a = active();
		if (a && !wasActive) {
			extra = 1f;
			if (settings.cinematic.on()) {
				savedSmooth = mc.options.smoothCamera;
				mc.options.smoothCamera = true;
			}
		} else if (!a && wasActive && settings.cinematic.on()) {
			mc.options.smoothCamera = savedSmooth;
		}
		wasActive = a;
	}

	/** Делитель FOV (1 — без зума). */
	public static float divisor() {
		long now = System.nanoTime();
		float dt = last < 0 ? 0 : Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		float target = active() ? settings.factor.f() * extra : 1f;
		current = settings != null && settings.smooth.on() ? Anim.approach(current, target, 14f, dt) : target;
		return Math.max(1f, current);
	}

	/** Текущий делитель FOV без обновления анимации. */
	public static float currentDivisor() {
		return Math.max(1f, current);
	}

	/** @return true — прокрутка съедена зумом. */
	public static boolean onScroll(double amount) {
		if (!active() || !settings.scroll.on() || amount == 0) return false;
		extra *= amount > 0 ? 1.15f : 1f / 1.15f;
		extra = Math.max(0.3f, Math.min(4f, extra));
		return true;
	}

	public static boolean hidesHud() {
		return settings != null && settings.hideHud.on() && current > 1.05f;
	}

	public static void renderOverlay(GuiGraphicsExtractor g) {
		if (settings == null || !settings.vignette.on() || current < 1.05f) return;
		float k = Math.min(1f, (current - 1f) / 2f);
		int w = g.guiWidth(), h = g.guiHeight();
		int band = Math.round(Math.min(w, h) * 0.22f);
		int c = Colors.withAlpha(0x000000, Math.round(150 * k));
		Draw.alpha = 1f;
		Draw.gradientV(g, 0, 0, w, band, c, 0);
		Draw.gradientV(g, 0, h - band, w, h, 0, c);
		for (int i = 0; i < band; i += 2) {
			float t = 1f - i / (float) band;
			int cc = Colors.mulAlpha(c, t * t);
			Draw.rect(g, i, 0, i + 2, h, cc);
			Draw.rect(g, w - i - 2, 0, w - i, h, cc);
		}
	}
}
