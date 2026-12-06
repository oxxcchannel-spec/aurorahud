package kz.alish.aurorahud.extras;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class ExtrasSettings extends SettingsGroup {
	public enum TimeMode implements Labeled {
		OFF("Как на сервере"), MORNING("Утро"), DAY("День"), SUNSET("Закат"), NIGHT("Ночь"), CUSTOM("Своё");
		private final String label;

		TimeMode(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public final BoolSetting damageNumbers = add(new BoolSetting("damage_numbers", "Цифры урона", true)
			.hint("Над существом всплывает, сколько оно потеряло здоровья. Сильный удар — крупнее и ярче."));
	public final BoolSetting heals = add(new BoolSetting("heals", "Показывать и лечение (+)", false).showIf(damageNumbers::on));
	public final FloatSetting damageScale = add(new FloatSetting("damage_scale", "Размер цифр", 1f, 0.5f, 2f, 0.05f).suffix("×").showIf(damageNumbers::on));

	public final BoolSetting healthBars = add(new BoolSetting("health_bars", "Полоски здоровья над существами", true));
	public final BoolSetting hbPlayers = add(new BoolSetting("hb_players", "…и над игроками", true).showIf(healthBars::on));
	public final BoolSetting hbOnlyDamaged = add(new BoolSetting("hb_only_damaged", "Только раненые и цель под прицелом", true).showIf(healthBars::on));
	public final IntSetting hbRange = add(new IntSetting("hb_range", "Дальность полосок", 24, 6, 64).suffix(" бл").showIf(healthBars::on));
	public final BoolSetting hbNumbers = add(new BoolSetting("hb_numbers", "Числа здоровья на полоске", true).showIf(healthBars::on));

	public final BoolSetting trajectories = add(new BoolSetting("trajectories", "Траектория снарядов", true)
			.hint("Лук при натяжении, заряженный арбалет, трезубец, жемчуг, снежки, яйца, зелья и пузырьки опыта: линия полёта и точка падения."));
	public final BoolSetting trajectoryEntities = add(new BoolSetting("trajectory_entities", "Подсвечивать попадание в существо", true).showIf(trajectories::on));

	public final EnumSetting<TimeMode> time = add(new EnumSetting<>("time", "Время суток (только у тебя)", TimeMode.OFF)
			.hint("Меняет только картинку на твоём экране: небо, солнце, освещение. Сервер и другие игроки этого не видят."));
	public final IntSetting customTime = add(new IntSetting("custom_time", "Своё время", 6000, 0, 23999).showIf(() -> time.e() == TimeMode.CUSTOM));
	public final BoolSetting clearWeather = add(new BoolSetting("clear_weather", "Всегда ясно (без дождя и снега)", false));

	public ExtrasSettings() {
		super("extras", "Плюшки", "Цифры урона, полоски здоровья, траектории, своё время суток и погода.");
	}
}
