package kz.alish.aurorahud.ambient;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Живой мир: только картинка на твоём экране, на сервер ничего не уходит. */
public final class AmbientSettings extends SettingsGroup {
	public enum AuroraColor implements Labeled {
		CLASSIC("Зелёно-фиолетовое"), VIOLET("Фиолетовое"), ICE("Ледяное"), SUNSET("Закатное"), MUSIC("Цвет музыки");
		private final String l;
		AuroraColor(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Включено", true));
	public final BoolSetting aurora = add(new BoolSetting("aurora", "Полярное сияние ночью", true));
	public final EnumSetting<AuroraColor> auroraColor = add(new EnumSetting<>("aurora_color", "Сияние: цвет", AuroraColor.CLASSIC));
	public final FloatSetting auroraPower = add(new FloatSetting("aurora_power", "Сияние: яркость", 0.7f, 0.1f, 1.5f, 0.05f).percent());
	public final BoolSetting stars = add(new BoolSetting("stars", "Падающие звёзды", true));
	public final FloatSetting starLight = add(new FloatSetting("star_light", "Яркость звёзд", 1.3f, 0.5f, 2f, 0.05f).suffix("×"));
	public final BoolSetting fireflies = add(new BoolSetting("fireflies", "Светлячки ночью у травы", true));
	public final BoolSetting motes = add(new BoolSetting("motes", "Пылинки в пещерах", true));
	public final BoolSetting leaves = add(new BoolSetting("leaves", "Больше падающих листьев", true));
	public final BoolSetting ripples = add(new BoolSetting("ripples", "Круги на воде", true)
			.hint("От тебя, когда идёшь по воде, и от капель дождя."));
	public final BoolSetting footprints = add(new BoolSetting("footprints", "Следы на песке и снегу", true));
	public final BoolSetting dust = add(new BoolSetting("dust", "Пыль при беге и приземлении", true));
	public final BoolSetting breath = add(new BoolSetting("breath", "Пар изо рта на холоде", true));
	public final FloatSetting amount = add(new FloatSetting("amount", "Количество частиц", 1f, 0.2f, 3f, 0.1f).suffix("×")
			.hint("На слабой видеокарте уменьши до 0.5×."));

	public final BoolSetting sky = add(new BoolSetting("sky", "Свой цвет неба", false));
	public final ColorSetting skyColor = add(new ColorSetting("sky_color", "Небо: цвет", 0xFF8A6BE8));
	public final FloatSetting skyPower = add(new FloatSetting("sky_power", "Небо: сила", 0.6f, 0.05f, 1f, 0.05f).percent());
	public final BoolSetting fog = add(new BoolSetting("fog", "Свой цвет горизонта и тумана", false));
	public final ColorSetting fogColor = add(new ColorSetting("fog_color", "Туман: цвет", 0xFFC8A6FF));
	public final FloatSetting fogPower = add(new FloatSetting("fog_power", "Туман: сила", 0.6f, 0.05f, 1f, 0.05f).percent());

	public AmbientSettings() {
		super("ambient", "Живой мир", "Сияние, светлячки, следы, круги на воде и свой цвет неба. Видишь это только ты.");
		for (var s : settings) if (s != enabled) s.visibleIf = enabled::on;
		auroraColor.showIf(() -> enabled.on() && aurora.on());
		auroraPower.showIf(() -> enabled.on() && aurora.on());
		skyColor.showIf(() -> enabled.on() && sky.on());
		skyPower.showIf(() -> enabled.on() && sky.on());
		fogColor.showIf(() -> enabled.on() && fog.on());
		fogPower.showIf(() -> enabled.on() && fog.on());
	}
}
