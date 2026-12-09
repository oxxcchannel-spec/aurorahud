package kz.alish.aurorahud.cosmetics;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.config.TextSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Косметика: плащ, объёмные аксессуары, питомец, частицы. Видна только тебе. */
public final class CosmeticsSettings extends SettingsGroup {
	public enum Cape implements Labeled {
		NONE("Нет (как у скина)", null), AMETHYST("Аметист", "amethyst"), AURORA("Аврора", "aurora"), NEBULA("Туманность", "nebula"),
		EMBER("Пламя", "ember"), SAKURA("Сакура", "sakura"), ENDER("Эндер", "ender"), RAINBOW("Радуга", "rainbow"),
		MONO("Монохром «A»", "mono"), CUSTOM("Своя картинка", null);
		private final String l;
		public final String file;
		Cape(String l, String file) { this.l = l; this.file = file; }
		@Override public String label() { return l; }
	}

	public enum Wings implements Labeled {
		NONE("Нет"), ANGEL("Ангельские"), DEMON("Демонические"), DRAGON("Драконьи"), BUTTERFLY("Бабочка"), FAIRY("Фея"), BAT("Летучая мышь");
		private final String l;
		Wings(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Head implements Labeled {
		NONE("Нет"), HALO("Нимб"), CROWN("Корона"), CAT_EARS("Кошачьи ушки"), FOX_EARS("Лисьи ушки"), BUNNY_EARS("Заячьи ушки"), HORNS("Рога"),
		TOP_HAT("Цилиндр"), WITCH_HAT("Шляпа ведьмы"), HEADPHONES("Наушники"), PROPELLER("Кепка с пропеллером");
		private final String l;
		Head(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Back implements Labeled {
		NONE("Нет"), FOX_TAIL("Лисий хвост"), CAT_TAIL("Кошачий хвост"), BACKPACK("Рюкзак"), JETPACK("Джетпак");
		private final String l;
		Back(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Orbit implements Labeled {
		NONE("Нет"), CRYSTALS("Кристаллы"), CUBES("Кубики"), RING("Кольцо у ног"), PLANETS("Планеты");
		private final String l;
		Orbit(String l) { this.l = l; }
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
		NONE("Нет"), SPIRIT("Дух — как тихоня, свой цвет"), CUBE_SLIME("Куб-слизень, свой цвет"), DRAGON("Дракончик, свой цвет"),
		GHOST("Призрак, свой цвет"), ALLAY("Тихоня"), BEE("Пчела"), VEX("Векс"), BAT("Летучая мышь"), PARROT("Попугай"), PHANTOM("Фантом"),
		AXOLOTL("Аксолотль"), FOX("Лиса"), CAT("Кошка"), WOLF("Волк"), SHEEP("Овца"), CHICKEN("Курица"), RABBIT("Кролик"),
		FROG("Лягушка"), SLIME("Слизень"), SNOW_GOLEM("Снеговик"), HAPPY_GHAST("Мини-гаст");
		private final String l;
		Pet(String l) { this.l = l; }
		@Override public String label() { return l; }
		/** Свой питомец из кубиков (его можно красить). */
		public boolean voxel() { return this == SPIRIT || this == CUBE_SLIME || this == DRAGON || this == GHOST; }
	}

	public enum NameStyle implements Labeled {
		SOLID("Один цвет"), GRADIENT("Градиент"), RAINBOW("Радуга (переливается)"), CODES("Коды &-цветов как в чате");
		private final String l;
		NameStyle(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum WoolColor implements Labeled {
		WHITE("Белый"), ORANGE("Оранжевый"), MAGENTA("Пурпурный"), LIGHT_BLUE("Голубой"), YELLOW("Жёлтый"), LIME("Лаймовый"),
		PINK("Розовый"), GRAY("Серый"), LIGHT_GRAY("Светло-серый"), CYAN("Бирюзовый"), PURPLE("Фиолетовый"), BLUE("Синий"),
		BROWN("Коричневый"), GREEN("Зелёный"), RED("Красный"), BLACK("Чёрный");
		private final String l;
		WoolColor(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Косметика включена", true)
			.hint("Твою косметику видят все, у кого стоит Aurora HUD (если включено «Делиться»). Остальные игроки её не видят."));
	public final BoolSetting share = add(new BoolSetting("share", "Делиться косметикой с игроками Aurora", true)
			.hint("Твой ник, UUID и выбранная косметика публикуются в открытый канал сервиса ntfy.sh, оттуда их берут другие клиенты Aurora. Больше ничего не отправляется."));
	public final BoolSetting showOthers = add(new BoolSetting("show_others", "Видеть косметику других игроков Aurora", true));
	public final kz.alish.aurorahud.config.TextSetting channel = add(new kz.alish.aurorahud.config.TextSetting("channel", "Канал (общий или свой код с друзьями)", "public", 40)
			.hint("«public» — все игроки Aurora. Придумай свой код и впиши его друзьям — косметику будете видеть только вы."));
	public final BoolSetting skinColors = add(new BoolSetting("skin_colors", "Ушки и хвост в цвет волос со скина", true)
			.hint("Цвет берётся с макушки скина, серединка ушек — из тона кожи. Выключи, чтобы задать цвета вручную."));
	public final FloatSetting liveliness = add(new FloatSetting("liveliness", "Живость ушек и хвоста", 1f, 0f, 2f, 0.1f).suffix("×")
			.hint("Насколько активно дёргаются ушки и виляет хвост."));
	public final EnumSetting<Cape> cape = add(new EnumSetting<>("cape", "Плащ", Cape.AMETHYST)
			.hint("Работает и на элитрах. «Своя картинка» — кнопка «Картинка на плащ» выше или перетащи файл в это окно."));
	public final EnumSetting<CapeImage.Fit> capeFit = add(new EnumSetting<>("cape_fit", "Как уложить картинку на плащ", CapeImage.Fit.COVER)
			.showIf(() -> cape.e() == Cape.CUSTOM));

	public final EnumSetting<Wings> wings = add(new EnumSetting<>("wings3d", "Крылья", Wings.NONE));
	public final ColorSetting wingsColor = add(new ColorSetting("wings_color", "Крылья: основной цвет", 0xFFF2EEFF));
	public final ColorSetting wingsColor2 = add(new ColorSetting("wings_color2", "Крылья: второй цвет", 0xFFB388FF));
	public final FloatSetting wingsFlap = add(new FloatSetting("wings_flap", "Крылья: взмахи", 1f, 0f, 3f, 0.1f).suffix("×"));
	public final FloatSetting wingsSize = add(new FloatSetting("wings_size", "Крылья: размер", 1f, 0.5f, 1.6f, 0.05f).suffix("×"));

	public final EnumSetting<Head> head = add(new EnumSetting<>("head", "На голове", Head.NONE));
	public final ColorSetting headColor = add(new ColorSetting("head_color", "Голова: основной цвет", 0xFFFFD36E));
	public final ColorSetting headColor2 = add(new ColorSetting("head_color2", "Голова: акцент", 0xFFB388FF));

	public final EnumSetting<Back> back = add(new EnumSetting<>("back", "На спине", Back.NONE));
	public final ColorSetting backColor = add(new ColorSetting("back_color", "Спина: основной цвет", 0xFFE79B5A));
	public final ColorSetting backColor2 = add(new ColorSetting("back_color2", "Спина: второй цвет", 0xFFFFFFFF));

	public final EnumSetting<Orbit> orbit = add(new EnumSetting<>("orbit", "Вокруг тебя", Orbit.NONE));
	public final ColorSetting orbitColor = add(new ColorSetting("orbit_color", "Вокруг: цвет", 0xFFB388FF));
	public final FloatSetting orbitSpeed = add(new FloatSetting("orbit_speed", "Вокруг: скорость", 1f, 0.2f, 3f, 0.1f).suffix("×"));
	public final BoolSetting firstPerson = add(new BoolSetting("first_person", "Показывать аксессуары от 1-го лица", false)
			.hint("Обычно они видны только в F5 — от первого лица кубики загораживают обзор."));

	public final EnumSetting<Trail> trail = add(new EnumSetting<>("trail", "След из частиц", Trail.NONE));
	public final FloatSetting trailDensity = add(new FloatSetting("trail_density", "След: плотность", 0.5f, 0.1f, 2f, 0.1f).suffix("×"));
	public final BoolSetting trailMoving = add(new BoolSetting("trail_moving", "След: только в движении", true));
	public final ColorSetting trailColor = add(new ColorSetting("trail_color", "След: цвет пыльцы", 0xFFB388FF));

	public final EnumSetting<Pet> pet = add(new EnumSetting<>("pet", "Питомец", Pet.NONE)
			.hint("Летает рядом и следует за тобой. Существует только у тебя в игре."));
	public final ColorSetting petBody = add(new ColorSetting("pet_body", "Цвет тела питомца", 0xFFB388FF));
	public final ColorSetting petAccent = add(new ColorSetting("pet_accent", "Цвет глаз и крыльев", 0xFF8EC5FF));
	public final TextSetting petName = add(new TextSetting("pet_name_text", "Имя питомца", "Аметист", 32));
	public final BoolSetting petShowName = add(new BoolSetting("pet_name", "Показывать имя", true));
	public final EnumSetting<NameStyle> petNameStyle = add(new EnumSetting<>("pet_name_style", "Стиль имени", NameStyle.GRADIENT));
	public final ColorSetting petNameColor = add(new ColorSetting("pet_name_color", "Цвет имени", 0xFFD08CFF));
	public final ColorSetting petNameColor2 = add(new ColorSetting("pet_name_color2", "Второй цвет градиента", 0xFF8EC5FF));
	public final BoolSetting petNameBold = add(new BoolSetting("pet_name_bold", "Жирное имя", true));
	public final FloatSetting petSize = add(new FloatSetting("pet_size", "Размер питомца", 0.7f, 0.2f, 1.5f, 0.05f).suffix("×"));
	public final BoolSetting petBaby = add(new BoolSetting("pet_baby", "Детёныш (если бывает)", true));
	public final EnumSetting<WoolColor> petWool = add(new EnumSetting<>("pet_wool", "Цвет шерсти овцы", WoolColor.PURPLE));
	public final BoolSetting petGlow = add(new BoolSetting("pet_glow", "Свечение (контур)", false));
	public final ColorSetting petGlowColor = add(new ColorSetting("pet_glow_color", "Цвет свечения", 0xFFB388FF));
	public final BoolSetting petLeft = add(new BoolSetting("pet_left", "Летает слева (иначе справа)", false));
	public final FloatSetting petDistance = add(new FloatSetting("pet_distance", "Расстояние до тебя", 1.4f, 0.8f, 3f, 0.1f).suffix(" бл"));

	public CosmeticsSettings() {
		super("cosmetics", "Косметика", "Плащ, объёмные крылья, ушки, хвосты, орбиты, питомец и частицы. Видят все игроки с Aurora HUD.");
		java.util.function.BooleanSupplier w = () -> !wings.is(Wings.NONE);
		wingsColor.showIf(w);
		wingsColor2.showIf(w);
		wingsFlap.showIf(w);
		wingsSize.showIf(w);
		headColor.showIf(() -> !head.is(Head.NONE));
		headColor2.showIf(() -> !head.is(Head.NONE));
		backColor.showIf(() -> !back.is(Back.NONE));
		backColor2.showIf(() -> !back.is(Back.NONE));
		orbitColor.showIf(() -> !orbit.is(Orbit.NONE));
		orbitSpeed.showIf(() -> !orbit.is(Orbit.NONE));
		trailDensity.showIf(() -> !trail.is(Trail.NONE));
		trailMoving.showIf(() -> !trail.is(Trail.NONE));
		trailColor.showIf(() -> trail.is(Trail.DUST));
		java.util.function.BooleanSupplier p = () -> !pet.is(Pet.NONE);
		petName.showIf(p);
		petShowName.showIf(p);
		petNameStyle.showIf(() -> !pet.is(Pet.NONE) && petShowName.on());
		petNameColor.showIf(() -> !pet.is(Pet.NONE) && petShowName.on() && !petNameStyle.is(NameStyle.RAINBOW) && !petNameStyle.is(NameStyle.CODES));
		petNameColor2.showIf(() -> !pet.is(Pet.NONE) && petShowName.on() && petNameStyle.is(NameStyle.GRADIENT));
		petNameBold.showIf(() -> !pet.is(Pet.NONE) && petShowName.on());
		petBody.showIf(() -> pet.e().voxel());
		petAccent.showIf(() -> pet.e().voxel());
		petSize.showIf(p);
		petBaby.showIf(() -> !pet.is(Pet.NONE) && !pet.e().voxel());
		petWool.showIf(() -> pet.is(Pet.SHEEP));
		petGlow.showIf(() -> !pet.is(Pet.NONE) && !pet.e().voxel());
		petGlowColor.showIf(() -> !pet.is(Pet.NONE) && petGlow.on());
		petLeft.showIf(p);
		petDistance.showIf(p);
	}
}
