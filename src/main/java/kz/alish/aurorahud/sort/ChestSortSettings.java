package kz.alish.aurorahud.sort;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class ChestSortSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Сортировка сундуков рядом", true)
			.hint("Клавиша «Сортировать сундуки рядом» или кнопка в окне сундука: мод сам открывает все сундуки и бочки в досягаемости, "
					+ "читает содержимое, считает план и раскладывает предметы по категориям. На некоторых серверах автоматизация запрещена."));
	public final IntSetting clicksPerTick = add(new IntSetting("clicks", "Кликов за тик", 6, 1, 20)
			.hint("Скорость перекладывания. Если сервер откатывает предметы или кикает — уменьши."));
	public final IntSetting openDelay = add(new IntSetting("open_delay", "Пауза после открытия сундука", 3, 1, 20).suffix(" тиков")
			.hint("Сколько ждать, пока сервер пришлёт содержимое."));
	public final BoolSetting newChestPerCategory = add(new BoolSetting("category_chests", "Каждой категории — свой сундук (если влезает)", true));
	public final BoolSetting arrange = add(new BoolSetting("arrange", "Упорядочить внутри сундука и объединить неполные стаки", true));
	public final BoolSetting includeBarrels = add(new BoolSetting("barrels", "Сортировать и бочки", true));
	public final BoolSetting chatReport = add(new BoolSetting("chat_report", "Сводка и план в чат", true));

	public ChestSortSettings() {
		super("chest_sort", "Сортировка сундуков", "Сортирует все сундуки рядом: считывает содержимое, считает план и раскладывает предметы по категориям.");
	}
}
