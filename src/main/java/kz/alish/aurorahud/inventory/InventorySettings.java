package kz.alish.aurorahud.inventory;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.render.Theme;

/** Всё, что касается инвентаря, сундуков, печей и подсказок к предметам. */
public final class InventorySettings extends SettingsGroup {
	public enum Durability implements Labeled {
		NONE("Нет"), PERCENT("Проценты"), LEFT("Остаток");
		private final String l;
		Durability(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Улучшения инвентаря", true));
	public final BoolSetting openAnim = add(new BoolSetting("open_anim", "Анимация открытия окна", true));
	public final FloatSetting openTime = add(new FloatSetting("open_time", "Длительность анимации", 0.18f, 0.05f, 0.6f, 0.01f).suffix(" сек"));
	public final BoolSetting hoverGlow = add(new BoolSetting("hover_glow", "Рамка вокруг слота под курсором", true));
	public final BoolSetting sameItems = add(new BoolSetting("same_items", "Подсвечивать такие же предметы", true)
			.hint("Наводишь на предмет — все такие же предметы в окне получают рамку."));
	public final ColorSetting highlight = add(new ColorSetting("highlight", "Цвет подсветки", Theme.Slot.ACCENT));
	public final BoolSetting rarityMarks = add(new BoolSetting("rarity_marks", "Уголок цвета редкости", true));
	public final BoolSetting enchantDot = add(new BoolSetting("enchant_dot", "Точка у зачарованных", true));
	public final EnumSetting<Durability> durability = add(new EnumSetting<>("durability", "Прочность числом на иконке", Durability.PERCENT));
	public final BoolSetting summary = add(new BoolSetting("summary", "Сводка содержимого сундука", true)
			.hint("Панель рядом с сундуком/бочкой/шалкером: сколько чего лежит и сколько свободно."));
	public final BoolSetting furnace = add(new BoolSetting("furnace", "Прогресс печи и варочной стойки", true));
	public final BoolSetting tipFood = add(new BoolSetting("tip_food", "Подсказка: сытость еды", true));
	public final BoolSetting tipDurability = add(new BoolSetting("tip_durability", "Подсказка: прочность", true));
	public final BoolSetting tipMod = add(new BoolSetting("tip_mod", "Подсказка: из какого мода", false));

	public InventorySettings() {
		super("inventory", "Инвентарь", "Окна инвентаря, сундуков, печей: анимация, подсветка, сводка, прогресс, подсказки к предметам.");
		openTime.showIf(openAnim::on);
		highlight.showIf(() -> sameItems.on() || hoverGlow.on());
	}
}
