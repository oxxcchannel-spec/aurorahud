package kz.alish.aurorahud.fx;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Звуковые предупреждения. */
public final class AlertSettings extends SettingsGroup {
	public enum Sound implements Labeled {
		PLING("Плинь (нотный блок)"), BELL("Колокольчик"), CHIME("Звон"), BASS("Бас"), XP("Опыт");
		private final String l;
		Sound(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Звуковые предупреждения", true));
	public final EnumSetting<Sound> sound = add(new EnumSetting<>("sound", "Звук", Sound.PLING));
	public final FloatSetting volume = add(new FloatSetting("volume", "Громкость", 0.6f, 0.05f, 1f, 0.05f).percent());
	public final BoolSetting lowHp = add(new BoolSetting("low_hp", "Мало здоровья", true));
	public final IntSetting lowHpBelow = add(new IntSetting("low_hp_below", "Порог здоровья", 6, 1, 19).suffix(" ед."));
	public final BoolSetting lowFood = add(new BoolSetting("low_food", "Мало еды", true));
	public final IntSetting lowFoodBelow = add(new IntSetting("low_food_below", "Порог еды", 6, 1, 19).suffix(" ед."));
	public final BoolSetting lowDur = add(new BoolSetting("low_dur", "Инструмент/броня скоро сломается", true));
	public final IntSetting lowDurBelow = add(new IntSetting("low_dur_below", "Порог прочности", 5, 1, 50).suffix("%"));
	public final BoolSetting lowAir = add(new BoolSetting("low_air", "Кончается воздух", true));
	public final BoolSetting totemPop = add(new BoolSetting("totem", "Сработал тотем", true));

	public AlertSettings() {
		super("alerts", "Звуки", "Звуковые предупреждения: мало здоровья или еды, ломается инструмент, кончается воздух, сработал тотем.");
		sound.showIf(enabled::on);
		volume.showIf(enabled::on);
		lowHpBelow.showIf(lowHp::on);
		lowFoodBelow.showIf(lowFood::on);
		lowDurBelow.showIf(lowDur::on);
	}
}
