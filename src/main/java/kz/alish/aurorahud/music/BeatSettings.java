package kz.alish.aurorahud.music;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Мир в такт музыке. */
public final class BeatSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Включено", true));
	public final FloatSetting power = add(new FloatSetting("power", "Сила", 0.7f, 0.1f, 1.5f, 0.05f).percent());
	public final BoolSetting hud = add(new BoolSetting("hud", "HUD пульсирует", true));
	public final BoolSetting rings = add(new BoolSetting("rings", "Волны по земле от игрока", true));
	public final BoolSetting particles = add(new BoolSetting("particles", "Искры на ударах", true));
	public final BoolSetting outline = add(new BoolSetting("outline", "Обводка блока светится", true));
	public final BoolSetting aurora = add(new BoolSetting("aurora", "Полярное сияние качается", true));
	public final BoolSetting camera = add(new BoolSetting("camera", "Камера слегка дышит", false)
			.hint("Едва заметное приближение на ударах. Выключи, если укачивает."));

	public BeatSettings() {
		super("beat", "Мир в такт музыке", "Частицы, свечение и HUD отзываются на удары трека.");
		for (var s : settings) if (s != enabled) s.visibleIf = enabled::on;
	}
}
