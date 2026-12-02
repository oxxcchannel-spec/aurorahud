package kz.alish.aurorahud.cosmetics;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Косметика: плащ, питомец, частицы. Видна только тебе — сервер о ней не знает. */
public final class CosmeticsSettings extends SettingsGroup {
	public enum Cape implements Labeled {
		NONE("Нет (как у скина)", null), AMETHYST("Аметист", "amethyst"), AURORA("Аврора", "aurora"), NEBULA("Туманность", "nebula"),
		EMBER("Пламя", "ember"), SAKURA("Сакура", "sakura"), ENDER("Эндер", "ender"), RAINBOW("Радуга", "rainbow"),
		MONO("Монохром «A»", "mono"), CUSTOM("Свой (cape.png)", null);
		private final String l;
		public final String file;
		Cape(String l, String file) { this.l = l; this.file = file; }
		@Override public String label() { return l; }
	}

	public enum Trail implements Labeled {
		NONE("Нет"), HEARTS("Сердечки"), NOTES("Ноты"), FLAME("Огонь"), SOUL("Синий огонь"), END_ROD("Искры энда"),
		CHERRY("Лепестки сакуры"), DUST("Пыльца (свой цвет)"), RAINBOW("Радужная пыльца"), ENCHANT("Руны зачарования"),
		SNOW("Снежинки"), GLOW("Светящиеся частицы");
		private final String l;
		Trail(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Pet implements Labeled {
		NONE("Нет"), ALLAY("Тихоня (Allay)"), BEE("Пчела"), VEX("Векс"), BAT("Летучая мышь"), PARROT("Попугай"), PHANTOM_MINI("Фантом");
		private final String l;
		Pet(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Косметика включена", true)
			.hint("Всё это видишь только ты: серверы не передают косметику другим игрокам."));
	public final EnumSetting<Cape> cape = add(new EnumSetting<>("cape", "Плащ", Cape.AMETHYST)
			.hint("Работает и на элитрах. «Свой» — положи картинку 64×32 в config/aurorahud/capes/cape.png."));

	public final EnumSetting<Trail> trail = add(new EnumSetting<>("trail", "След из частиц", Trail.NONE));
	public final FloatSetting trailDensity = add(new FloatSetting("trail_density", "Плотность следа", 0.5f, 0.1f, 2f, 0.1f).suffix("×"));
	public final BoolSetting trailMoving = add(new BoolSetting("trail_moving", "Только когда двигаешься", true));
	public final ColorSetting trailColor = add(new ColorSetting("trail_color", "Цвет пыльцы", 0xFFB388FF));

	public final BoolSetting halo = add(new BoolSetting("halo", "Нимб над головой", false));
	public final ColorSetting haloColor = add(new ColorSetting("halo_color", "Цвет нимба", 0xFFFFE680));
	public final BoolSetting wings = add(new BoolSetting("wings", "Крылья из частиц", false));
	public final ColorSetting wingsColor = add(new ColorSetting("wings_color", "Цвет крыльев", 0xFFB388FF));
	public final BoolSetting aura = add(new BoolSetting("aura", "Аура у ног", false));
	public final ColorSetting auraColor = add(new ColorSetting("aura_color", "Цвет ауры", 0xFF8BE9C7));
	public final BoolSetting thirdPersonOnly = add(new BoolSetting("third_person_only", "Нимб, крылья и аура — только от 3-го лица", true)
			.hint("От первого лица частицы у лица мешают обзору."));

	public final EnumSetting<Pet> pet = add(new EnumSetting<>("pet", "Питомец", Pet.NONE)
			.hint("Летает у плеча и следует за тобой. Существует только у тебя в игре, на сервере его нет."));
	public final BoolSetting petName = add(new BoolSetting("pet_name", "Имя над питомцем", true));
	public final BoolSetting petGlow = add(new BoolSetting("pet_glow", "Свечение питомца", false));
	public final BoolSetting petLeft = add(new BoolSetting("pet_left", "Питомец слева (иначе справа)", false));

	public CosmeticsSettings() {
		super("cosmetics", "Косметика", "Плащ, питомец, след из частиц, нимб, крылья и аура. Видно только тебе.");
		trailDensity.showIf(() -> !trail.is(Trail.NONE));
		trailMoving.showIf(() -> !trail.is(Trail.NONE));
		trailColor.showIf(() -> trail.is(Trail.DUST));
		haloColor.showIf(halo::on);
		wingsColor.showIf(wings::on);
		auraColor.showIf(aura::on);
		petName.showIf(() -> !pet.is(Pet.NONE));
		petGlow.showIf(() -> !pet.is(Pet.NONE));
		petLeft.showIf(() -> !pet.is(Pet.NONE));
	}
}
