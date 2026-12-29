package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class FilmingSettings extends SettingsGroup {
	public final BoolSetting active = add(new BoolSetting("active", "Режим съёмки включён", false)
			.hint("Прячет всё, по чему зрители могут найти твою базу. Быстро переключается клавишей F7 и запоминается после перезапуска."));
	public final BoolSetting coords = add(new BoolSetting("coords", "Прятать координаты (инфо-панель и F3)", true));
	public final BoolSetting map = add(new BoolSetting("map", "Прятать миникарту, карту, метки, зоны и путь", true));
	public final BoolSetting server = add(new BoolSetting("server", "Прятать панель сервера", true));
	public final BoolSetting names = add(new BoolSetting("names", "Прятать ники над головами игроков", false));

	public FilmingSettings() {
		super("filming", "Спрятать координаты", "Режим съёмки: одна клавиша — и на стриме не видно координат, карты и меток.");
	}
}
