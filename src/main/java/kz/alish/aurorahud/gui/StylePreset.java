package kz.alish.aurorahud.gui;

import kz.alish.aurorahud.hud.GeneralSettings;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;

/** Готовые стили и наборы эффектов — всё в один клик. */
public enum StylePreset {
	GLASS("Тёмное стекло", Theme.Preset.GLASS, Draw.PanelStyle.GLASS, 6, true, true),
	NIGHT("Фиолетовая ночь", Theme.Preset.VIOLET_NIGHT, Draw.PanelStyle.GLASS, 5, true, true),
	NEON("Неон", Theme.Preset.NEON, Draw.PanelStyle.GLASS, 4, true, true),
	SAKURA("Сакура", Theme.Preset.SAKURA, Draw.PanelStyle.GLASS, 8, true, true),
	DEEP("Глубина", Theme.Preset.DEEP_SEA, Draw.PanelStyle.GLASS, 6, true, true),
	EMBER("Угли", Theme.Preset.EMBER, Draw.PanelStyle.GLASS, 5, true, true),
	MINIMAL("Минимал", Theme.Preset.MINIMAL, Draw.PanelStyle.NONE, 4, true, true),
	PIXEL("Пиксельный", Theme.Preset.PARCHMENT, Draw.PanelStyle.SOLID, 2, false, false);

	public final String title;
	public final Theme.Preset theme;
	public final Draw.PanelStyle panel;
	public final int radius;
	public final boolean smooth, font;

	StylePreset(String title, Theme.Preset theme, Draw.PanelStyle panel, int radius, boolean smooth, boolean font) {
		this.title = title;
		this.theme = theme;
		this.panel = panel;
		this.radius = radius;
		this.smooth = smooth;
		this.font = font;
	}

	public void apply() {
		HudManager h = HudManager.get();
		h.theme.preset.set(theme);
		h.theme.applyPreset();
		h.general.panelStyle.set(panel);
		h.general.radius.set(radius);
		h.general.smoothShapes.set(smooth);
		h.general.fontStyle.set(font ? GeneralSettings.FontStyle.SMOOTH : GeneralSettings.FontStyle.MINECRAFT);
		h.save();
	}

	public boolean active() {
		HudManager h = HudManager.get();
		return h.theme.preset.is(theme) && h.general.panelStyle.is(panel) && h.general.smoothShapes.on() == smooth;
	}

	/** Сколько эффектов включать. */
	public enum Level {
		MAX("Максимум красоты", "Всё включено"), MID("Сбалансированно", "Красиво и легко"), LOW("Слабый ПК", "Самое нужное"), PVP("PvP", "Ничего не отвлекает");
		public final String title, sub;

		Level(String title, String sub) {
			this.title = title;
			this.sub = sub;
		}

		public void apply() {
			HudManager h = HudManager.get();
			var a = kz.alish.aurorahud.ambient.AmbientFx.settings;
			var b = kz.alish.aurorahud.music.Beat.settings;
			var m = kz.alish.aurorahud.music.Music.settings;
			var c = kz.alish.aurorahud.motion.MotionFx.camera;
			var hd = kz.alish.aurorahud.motion.MotionFx.hands;
			boolean max = this == MAX, low = this == LOW, pvp = this == PVP;
			a.enabled.set(!pvp);
			a.aurora.set(!low);
			a.motes.set(!low);
			a.leaves.set(!low);
			a.ripples.set(!low);
			a.amount.set(max ? 1.6f : low ? 0.4f : 1f);
			a.auroraPower.set(max ? 1f : 0.7f);
			b.enabled.set(!pvp && !low);
			b.power.set(max ? 1f : 0.6f);
			b.rings.set(!low);
			b.camera.set(max);
			m.karaoke.set(!pvp);
			m.sky.set(max);
			m.depth.set(low ? 0f : 0.6f);
			c.enabled.set(!pvp);
			hd.enabled.set(!pvp);
			h.general.blur.set(!low);
			h.general.panelShadow.set(!low);
			h.save();
		}
	}
}
