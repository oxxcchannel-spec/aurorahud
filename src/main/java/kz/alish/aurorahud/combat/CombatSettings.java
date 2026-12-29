package kz.alish.aurorahud.combat;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.render.Theme;

public final class CombatSettings extends SettingsGroup {
	public enum HitSound implements Labeled {
		OFF("Выкл"), ORB("Опыт"), PLING("Нотный блок"), CHIME("Аметист"), CRIT("Крит-удар"), BELL("Колокол");
		private final String label;

		HitSound(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public enum KillFx implements Labeled {
		OFF("Выкл"), SOULS("Души"), HEARTS("Сердечки"), FLAMES("Пламя"), STARS("Звёзды"), BLOOD("Красные искры");
		private final String label;

		KillFx(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	// ---- хитбоксы
	public final BoolSetting hitboxes = add(new BoolSetting("hitboxes", "Хитбоксы", false)
			.hint("Как F3+B, но красиво и без остального отладочного мусора. Клавиша переключения — в настройках управления (Aurora HUD)."));
	public final BoolSetting hbPlayers = add(new BoolSetting("hb_players", "…игроков", true).showIf(hitboxes::on));
	public final BoolSetting hbHostile = add(new BoolSetting("hb_hostile", "…враждебных мобов", true).showIf(hitboxes::on));
	public final BoolSetting hbPassive = add(new BoolSetting("hb_passive", "…мирных мобов", false).showIf(hitboxes::on));
	public final BoolSetting hbItems = add(new BoolSetting("hb_items", "…предметов и снарядов", false).showIf(hitboxes::on));
	public final ColorSetting hbPlayerColor = add(new ColorSetting("hb_player_color", "Цвет: игроки", Theme.Slot.ACCENT).showIf(hitboxes::on));
	public final ColorSetting hbHostileColor = add(new ColorSetting("hb_hostile_color", "Цвет: враждебные", 0xFFFF5A6E).showIf(hitboxes::on));
	public final ColorSetting hbPassiveColor = add(new ColorSetting("hb_passive_color", "Цвет: мирные", 0xFF7CE38B).showIf(hitboxes::on));
	public final ColorSetting hbItemColor = add(new ColorSetting("hb_item_color", "Цвет: предметы", 0xFFFFD166).showIf(hitboxes::on));
	public final FloatSetting hbThickness = add(new FloatSetting("hb_thickness2", "Толщина линий", 1.3f, 0.4f, 4f, 0.1f).suffix("×").showIf(hitboxes::on));
	public final BoolSetting hbFill = add(new BoolSetting("hb_fill", "Полупрозрачная заливка", true).showIf(hitboxes::on));
	public final BoolSetting hbGlow = add(new BoolSetting("hb_glow", "Свечение контура", true).showIf(hitboxes::on));
	public final BoolSetting hbHurt = add(new BoolSetting("hb_hurt", "Вспышка при ударе", true).showIf(hitboxes::on));
	public final BoolSetting hbHealth = add(new BoolSetting("hb_health", "Цвет по здоровью (зелёный → красный)", false).showIf(hitboxes::on));
	public final BoolSetting hbLook = add(new BoolSetting("hb_look", "Направление взгляда", true).showIf(hitboxes::on));
	public final BoolSetting hbEyes = add(new BoolSetting("hb_eyes", "Линия уровня глаз", true).showIf(hitboxes::on));
	public final BoolSetting hbTarget = add(new BoolSetting("hb_target", "Подсветить цель под прицелом", true).showIf(hitboxes::on));
	public final IntSetting hbRange = add(new IntSetting("hb_range", "Дальность хитбоксов", 48, 8, 128).suffix(" бл").showIf(hitboxes::on));

	// ---- цифры урона и полоски (перенесено из «Плюшек»)
	public final BoolSetting damageNumbers = add(new BoolSetting("damage_numbers", "Цифры урона", true)
			.hint("Над существом всплывает, сколько оно потеряло здоровья. Сильный удар — крупнее и ярче."));
	public final BoolSetting heals = add(new BoolSetting("heals", "Показывать и лечение (+)", false).showIf(damageNumbers::on));
	public final FloatSetting damageScale = add(new FloatSetting("damage_scale", "Размер цифр", 1f, 0.5f, 2f, 0.05f).suffix("×").showIf(damageNumbers::on));
	public final BoolSetting healthBars = add(new BoolSetting("health_bars", "Полоски здоровья над существами", true));
	public final BoolSetting hbarPlayers = add(new BoolSetting("hbar_players", "…и над игроками", true).showIf(healthBars::on));
	public final BoolSetting hbarOnlyDamaged = add(new BoolSetting("hbar_only_damaged", "Только раненые и цель под прицелом", true).showIf(healthBars::on));
	public final IntSetting hbarRange = add(new IntSetting("hbar_range", "Дальность полосок", 24, 6, 64).suffix(" бл").showIf(healthBars::on));
	public final BoolSetting hbarNumbers = add(new BoolSetting("hbar_numbers", "Числа здоровья на полоске", true).showIf(healthBars::on));
	public final BoolSetting trajectories = add(new BoolSetting("trajectories", "Траектория снарядов", true)
			.hint("Лук при натяжении, заряженный арбалет, трезубец, жемчуг, снежки, яйца, зелья и пузырьки опыта: линия полёта и точка падения."));
	public final BoolSetting trajectoryEntities = add(new BoolSetting("trajectory_entities", "Подсвечивать попадание в существо", true).showIf(trajectories::on));

	// ---- удары
	public final BoolSetting hitColorOn = add(new BoolSetting("hit_color_on", "Свой цвет вспышки урона", false)
			.hint("Существа при ударе вспыхивают не красным, а выбранным цветом."));
	public final ColorSetting hitColor = add(new ColorSetting("hit_color", "Цвет вспышки", Theme.Slot.ACCENT).showIf(hitColorOn::on));
	public final IntSetting hitAlpha = add(new IntSetting("hit_alpha", "Сила вспышки", 70, 10, 100).suffix("%").showIf(hitColorOn::on));
	public final EnumSetting<HitSound> hitSound = add(new EnumSetting<>("hit_sound", "Звук попадания", HitSound.OFF));
	public final FloatSetting hitSoundVolume = add(new FloatSetting("hit_sound_volume", "Громкость звука", 0.6f, 0.1f, 1f, 0.05f).percent()
			.showIf(() -> hitSound.e() != HitSound.OFF));
	public final EnumSetting<KillFx> killFx = add(new EnumSetting<>("kill_fx", "Эффект убийства", KillFx.SOULS)
			.hint("Частицы, когда существо, которое ты бил, погибает. Видишь только ты."));
	public final BoolSetting totemAlerts = add(new BoolSetting("totem_alerts", "Оповещения о тотемах", true)
			.hint("Когда у игрока рядом срабатывает тотем бессмертия — надпись и счётчик, сколько тотемов он потратил."));

	public CombatSettings() {
		super("combat", "Хитбоксы и цифры урона", "Хитбоксы, дистанция удара, цифры урона, полоски здоровья, траектории, тотемы, звуки ударов.");
	}
}
