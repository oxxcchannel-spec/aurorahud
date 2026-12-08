package kz.alish.aurorahud.schem;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class BuildSettings extends SettingsGroup {
	public enum Layers implements Labeled {
		ALL("Все слои"), BELOW("До выбранного слоя"), ONLY("Только выбранный слой");
		private final String label;

		Layers(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public final BoolSetting hologram = add(new BoolSetting("hologram", "Показывать голограмму постройки", true));
	public final EnumSetting<Layers> layers = add(new EnumSetting<>("layers", "Слои", Layers.ALL));
	public final IntSetting range = add(new IntSetting("range", "Дальность голограммы", 48, 8, 128).suffix(" бл")
			.hint("Меньше — легче для слабого ПК."));
	public final FloatSetting alpha = add(new FloatSetting("alpha", "Прозрачность призрачных блоков", 0.35f, 0.1f, 0.8f, 0.05f).percent());
	public final BoolSetting wrong = add(new BoolSetting("wrong", "Подсвечивать неправильные блоки", true)
			.hint("Красный — не тот блок, оранжевый — тот блок, но другим боком."));
	public final BoolSetting autoPick = add(new BoolSetting("auto_pick", "Подставлять нужный блок в руку", true)
			.hint("Смотришь на место из голограммы — в руку берётся нужный блок из инвентаря."));
	public final BoolSetting selection = add(new BoolSetting("selection", "Показывать рамку выделения", true));

	public BuildSettings() {
		super("build", "Стройка по схемам", "Сохрани постройку в одиночке, поставь голограмму на сервере, смотри, сколько ресурсов нужно, и строй по подсказкам.");
	}
}
