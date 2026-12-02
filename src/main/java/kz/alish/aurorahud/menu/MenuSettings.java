package kz.alish.aurorahud.menu;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.TextSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class MenuSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Оформление меню", true)
			.hint("Главное меню, список серверов, пауза: северное сияние, звёзды, карточка приветствия в цветах темы."));
	public final kz.alish.aurorahud.config.EnumSetting<TitleBg> titleBg = add(new kz.alish.aurorahud.config.EnumSetting<>("title_bg", "Фон главного меню", TitleBg.SCENE)
			.hint("«Сцена» — своя анимированная картина вместо панорамы: небо, сияние, звёзды, луна и горы."));
	public final BoolSetting aurora = add(new BoolSetting("aurora", "Северное сияние", true));
	public final BoolSetting stars = add(new BoolSetting("stars", "Мерцающие звёзды", true));
	public final FloatSetting tint = add(new FloatSetting("tint", "Затемнение фона", 0.45f, 0f, 0.9f, 0.05f).percent());
	public final BoolSetting card = add(new BoolSetting("card", "Карточка приветствия", true));
	public final BoolSetting quickJoin = add(new BoolSetting("quick_join", "Кнопка «Продолжить» — вход на последний сервер", true));
	public final BoolSetting leftLayout = add(new BoolSetting("left_layout", "Главное меню: кнопки колонкой слева", true)
			.hint("Как в клиентах: логотип и кнопки слева, справа — панорама и карточка."));
	public final BoolSetting customTitle = add(new BoolSetting("custom_title", "Свой логотип вместо ванильного", true));
	public final BoolSetting pause = add(new BoolSetting("pause", "Оформлять и меню паузы", true));
	public final TextSetting lastName = add(new TextSetting("last_name", "Последний сервер", "", 64).hide());
	public final TextSetting lastIp = add(new TextSetting("last_ip", "Адрес последнего сервера", "", 128).hide());

	public enum TitleBg implements kz.alish.aurorahud.config.Labeled {
		SCENE("Сцена Aurora"), PANORAMA("Панорама + сияние"), VANILLA("Ванильная панорама");
		private final String label;

		TitleBg(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public MenuSettings() {
		super("menu", "Меню", "Оформление главного меню, списка серверов и паузы + быстрый вход на последний сервер.");
	}
}
