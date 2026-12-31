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

	public final EnumSetting<TimeMode> time = add(new EnumSetting<>("time", "Время суток (только у тебя)", TimeMode.OFF)
			.hint("Меняет только картинку на твоём экране: небо, солнце, освещение. Сервер и другие игроки этого не видят."));
	public final IntSetting customTime = add(new IntSetting("custom_time", "Своё время", 6000, 0, 23999).showIf(() -> time.e() == TimeMode.CUSTOM));
	public final BoolSetting invMove = add(new BoolSetting("inv_move", "Ходить с открытым инвентарём и сундуком", false)
			.hint("Работает в инвентаре, сундуках, печках и т.п. Не мешает печатать в поле поиска. Некоторые античиты на серверах это не любят."));
	public final BoolSetting autoRefill = add(new BoolSetting("auto_refill", "Автодобор: кончились блоки в руке — взять такие же", false)
			.hint("Сразу подтягивает такой же предмет из хотбара или инвентаря в тот же слот. На серверах сначала проверь правила."));
	public final BoolSetting autoRefillAll = add(new BoolSetting("auto_refill_all", "…и для остальных предметов (еда, жемчуг, зелья)", true).showIf(autoRefill::on));
	public final BoolSetting autoTool = add(new BoolSetting("auto_tool", "Автоинструмент при ломании блоков", false)
			.hint("Начал ломать — в руку встаёт самый быстрый подходящий инструмент из хотбара. На серверах сначала проверь правила."));
	public final BoolSetting autoToolBack = add(new BoolSetting("auto_tool_back", "…потом вернуть прежний слот", true).showIf(autoTool::on));
	public final BoolSetting autoToolInventory = add(new BoolSetting("auto_tool_inv", "…искать и в инвентаре (не только в хотбаре)", false).showIf(autoTool::on));
	public final IntSetting autoToolKeep = add(new IntSetting("auto_tool_keep", "Не брать инструмент, если прочности осталось меньше", 5, 0, 50).showIf(autoTool::on));
	public final BoolSetting screenshotClipboard = add(new BoolSetting("screenshot_clipboard", "Скриншот (F2) сразу в буфер обмена", true)
			.hint("Файл сохраняется как обычно, а картинка ещё и копируется — вставляй Ctrl+V в Discord или Telegram."));
	public final BoolSetting offlineBanner = add(new BoolSetting("offline_banner", "Предупреждать, если пропала связь с сервером", true));
	public final BoolSetting clearWeather = add(new BoolSetting("clear_weather", "Всегда ясно (без дождя и снега)", false));

	public ExtrasSettings() {
		super("extras", "Время, погода и удобства", "Своё время суток и погода — только у тебя. Ходьба в инвентаре, автоинструмент и другое.");
	}
}
