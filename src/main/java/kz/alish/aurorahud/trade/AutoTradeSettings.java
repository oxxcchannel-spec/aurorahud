package kz.alish.aurorahud.trade;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class AutoTradeSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Кнопки автоторговли у жителя", true)
			.hint("В окне торговли появляются кнопки: «Авто» — повторять выбранную сделку, «Все» — пройтись по всем сделкам подряд. "
					+ "На некоторых серверах автоматизация запрещена — проверь правила."));
	public final IntSetting delay = add(new IntSetting("delay", "Пауза между действиями", 3, 1, 20).suffix(" тиков")
			.hint("Меньше — быстрее. Слишком быстро сервер может не успевать или посчитать это спамом."));
	public final IntSetting max = add(new IntSetting("max", "Максимум сделок за раз (0 — без ограничения)", 0, 0, 512));
	public final BoolSetting skipLocked = add(new BoolSetting("skip_locked", "В режиме «Все» пропускать закончившиеся сделки", true));

	public AutoTradeSettings() {
		super("autotrade", "Автоторговля", "Автоматически повторяет сделку с жителем, пока хватает предметов, места и сделка не закончилась.");
	}
}
