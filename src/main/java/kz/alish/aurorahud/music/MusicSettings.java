package kz.alish.aurorahud.music;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.render.Theme;

/** Подключение к плееру и текст песни в мире. */
public final class MusicSettings extends SettingsGroup {
	public enum Source implements Labeled {
		SPOTIFY("Только Spotify", "spotify"), PREFER("Сначала Spotify", "prefer"), ANY("Любой плеер", "any");
		private final String l;
		public final String id;
		Source(String l, String id) { this.l = l; this.id = id; }
		@Override public String label() { return l; }
	}

	public enum LyricFont implements Labeled {
		MONTSERRAT("Montserrat", "montserrat"), MINECRAFT("Minecraft", null), RUBIK("Rubik", "rubik"), COMFORTAA("Comfortaa", "comfortaa"),
		UNBOUNDED("Unbounded", "unbounded"), RUSSO("Russo One", "russo"), CAVEAT("Рукописный", "caveat");
		private final String l;
		public final String id;
		LyricFont(String l, String id) { this.l = l; this.id = id; }
		@Override public String label() { return l; }
	}

	public enum Tint implements Labeled {
		COVER("По обложке"), THEME("Из темы"), CUSTOM("Свой"), RAINBOW("Радуга");
		private final String l;
		Tint(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Включено", true));
	public final EnumSetting<Source> source = add(new EnumSetting<>("source", "Откуда брать музыку", Source.PREFER)
			.hint("«Сначала Spotify» — если Spotify молчит, покажу YouTube, Яндекс Музыку или другой плеер."));
	public final IntSetting offset = add(new IntSetting("offset", "Сдвиг текста", 0, -5000, 5000).suffix(" мс"));
	{
		offset.hint("Плюс — текст появляется раньше, минус — позже. Подстрой, если слова не совпадают с голосом.");
	}
	public final EnumSetting<Tint> tint = add(new EnumSetting<>("tint", "Цвет текста и эффектов", Tint.COVER)
			.hint("«По обложке» берёт яркий цвет с обложки трека."));
	public final ColorSetting color = add(new ColorSetting("color", "Свой цвет", Theme.Slot.ACCENT));
	public final EnumSetting<LyricFont> font = add(new EnumSetting<>("font", "Шрифт текста в мире", LyricFont.MONTSERRAT));

	public final BoolSetting karaoke = add(new BoolSetting("karaoke", "Караоке перед тобой", true));
	public final FloatSetting kSize = add(new FloatSetting("k_size", "Караоке: размер", 1f, 0.3f, 3f, 0.05f).suffix("×"));
	public final FloatSetting kDist = add(new FloatSetting("k_dist", "Караоке: расстояние", 6f, 2.5f, 16f, 0.5f).suffix(" бл"));
	public final FloatSetting kHeight = add(new FloatSetting("k_height", "Караоке: высота", 1.1f, -3f, 5f, 0.1f).suffix(" бл"));
	public final FloatSetting kSide = add(new FloatSetting("k_side", "Караоке: сдвиг вбок", 0f, -6f, 6f, 0.1f).suffix(" бл"));
	public final IntSetting kLines = add(new IntSetting("k_lines", "Караоке: строк до и после", 1, 0, 3));
	public final FloatSetting kLag = add(new FloatSetting("k_lag", "Караоке: плавность за взглядом", 0.5f, 0f, 1f, 0.05f).percent());
	public final BoolSetting kThrough = add(new BoolSetting("k_through", "Караоке: видно сквозь блоки", false));

	public final BoolSetting ground = add(new BoolSetting("ground", "Слова на блоках и земле", false));
	public final FloatSetting gSize = add(new FloatSetting("g_size", "На блоках: размер", 1f, 0.4f, 3f, 0.05f).suffix("×"));
	public final IntSetting gLife = add(new IntSetting("g_life", "На блоках: сколько держатся", 7, 2, 40).suffix(" сек"));
	public final FloatSetting gDist = add(new FloatSetting("g_dist", "На блоках: как далеко", 4.5f, 2f, 12f, 0.5f).suffix(" бл"));
	public final BoolSetting gWalls = add(new BoolSetting("g_walls", "На блоках: писать и на стенах", true));

	public final BoolSetting sky = add(new BoolSetting("sky", "Огромные буквы в небе", false));
	public final FloatSetting sSize = add(new FloatSetting("s_size", "В небе: размер", 1f, 0.4f, 3f, 0.05f).suffix("×"));
	public final IntSetting sHeight = add(new IntSetting("s_height", "В небе: высота над горизонтом", 24, 5, 70).suffix("°"));

	public final BoolSetting translit = add(new BoolSetting("upper", "ЗАГЛАВНЫМИ БУКВАМИ", false));
	public final FloatSetting depth = add(new FloatSetting("depth", "Объём букв", 0.6f, 0f, 1.5f, 0.05f).percent());
	public final FloatSetting opacity = add(new FloatSetting("opacity", "Непрозрачность", 1f, 0.2f, 1f, 0.05f).percent());
	public final BoolSetting stopGameMusic = add(new BoolSetting("stop_game_music", "Глушить музыку Minecraft", true)
			.hint("Пока играет твой трек, музыка самой игры выключается."));
	public final BoolSetting toast = add(new BoolSetting("toast", "Название при смене трека", true)
			.hint("Плашка сверху. Появляется, если карточка «Сейчас играет» выключена."));

	public MusicSettings() {
		super("music", "Spotify и текст песен", "Берёт трек из Windows: вход в аккаунт не нужен. Текст песни появляется прямо в мире.");
		color.showIf(() -> tint.is(Tint.CUSTOM));
		for (var s : new kz.alish.aurorahud.config.Setting<?>[]{kSize, kDist, kHeight, kSide, kLines, kLag, kThrough}) s.visibleIf = karaoke::on;
		for (var s : new kz.alish.aurorahud.config.Setting<?>[]{gSize, gLife, gDist, gWalls}) s.visibleIf = ground::on;
		for (var s : new kz.alish.aurorahud.config.Setting<?>[]{sSize, sHeight}) s.visibleIf = sky::on;
	}

	public boolean anyWorld() {
		return karaoke.on() || ground.on() || sky.on();
	}
}
