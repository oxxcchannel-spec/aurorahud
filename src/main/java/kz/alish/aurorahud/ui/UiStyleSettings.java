package kz.alish.aurorahud.ui;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class UiStyleSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Стиль Aurora для всего интерфейса", true)
			.hint("Инвентарь, сундуки, печи, кнопки, подсказки и меню — в цветах темы, как худ. Выключи, чтобы вернуть ванильный вид."));
	public final BoolSetting containers = add(new BoolSetting("containers", "Инвентарь, сундуки, печи, раздатчики, верстак, зельеварка", true));
	public final BoolSetting buttons = add(new BoolSetting("buttons", "Кнопки и ползунки", true));
	public final BoolSetting tooltips = add(new BoolSetting("tooltips", "Подсказки предметов", true));
	public final BoolSetting backgrounds = add(new BoolSetting("backgrounds", "Фон всех меню (сияние, звёзды)", true)
			.hint("Главное меню, пауза, список серверов, настройки игры."));
	public final FloatSetting opacity = add(new FloatSetting("opacity", "Плотность панелей инвентаря", 0.94f, 0.5f, 1f, 0.02f).percent());
	public final IntSetting radius = add(new IntSetting("radius", "Скругление", 4, 0, 8).suffix(" px"));
	public final BoolSetting fillInfo = add(new BoolSetting("fill_info", "Счётчик занятых ячеек в заголовке", true));
	public final BoolSetting hotbarMark = add(new BoolSetting("hotbar_mark", "Выделять ячейки хотбара", true));

	public UiStyleSettings() {
		super("ui_style", "Вид инвентаря и кнопок", "Единый стиль для инвентаря, сундуков, кнопок и подсказок.");
	}
}
