package kz.alish.aurorahud.world;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.render.Theme;

/** Визуализация в самом мире: обводка блока, подсветка лута. */
public final class WorldSettings extends SettingsGroup {
	public enum Outline implements Labeled {
		CUSTOM("Своя"), VANILLA("Ванильная"), HIDDEN("Скрыть");
		private final String l;
		Outline(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum MinRarity implements Labeled {
		ALL("Все предметы"), UNCOMMON("Необычные и выше"), RARE("Редкие и выше"), EPIC("Только эпические");
		private final String l;
		MinRarity(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final EnumSetting<Outline> outline = add(new EnumSetting<>("outline", "Обводка блока", Outline.CUSTOM));
	public final ColorSetting outlineColor = add(new ColorSetting("outline_color", "Цвет рёбер", Theme.Slot.ACCENT));
	public final FloatSetting outlineWidth = add(new FloatSetting("outline_width", "Толщина рёбер", 0.012f, 0.003f, 0.05f, 0.001f)
			.hint("В долях блока. 0.01 ≈ тонкая линия, 0.03 ≈ жирная."));
	public final BoolSetting fill = add(new BoolSetting("fill", "Заливка граней", true));
	public final ColorSetting fillColor = add(new ColorSetting("fill_color", "Цвет заливки", 0x26B388FF));
	public final BoolSetting pulse = add(new BoolSetting("pulse", "Пульсация", true));
	public final BoolSetting rainbow = add(new BoolSetting("rainbow", "Радужный перелив", false));
	public final BoolSetting breakFill = add(new BoolSetting("break_fill", "Заливка растёт при ломании", true)
			.hint("Пока ломаешь блок, заливка поднимается снизу вверх и краснеет к концу."));

	public final BoolSetting itemGlow = add(new BoolSetting("item_glow", "Подсветка выпавших предметов", false)
			.hint("Контур по цвету редкости, виден сквозь стены. На PvP-серверах это могут посчитать нечестным — включай на свой риск."));
	public final EnumSetting<MinRarity> glowRarity = add(new EnumSetting<>("glow_rarity", "Какие предметы подсвечивать", MinRarity.UNCOMMON));
	public final IntSetting glowRadius = add(new IntSetting("glow_radius", "Радиус подсветки", 24, 4, 64).suffix(" бл"));
	public final ColorSetting glowCommon = add(new ColorSetting("glow_common", "Цвет обычных предметов", 0xFFFFFFFF));

	public final BoolSetting hurtShake = add(new BoolSetting("hurt_shake", "Тряска камеры при уроне", true)
			.hint("Выключи, чтобы прицел не сбивался, когда по тебе бьют."));
	public final EnumSetting<Fire> fire = add(new EnumSetting<>("fire", "Огонь на экране при горении", Fire.LOW));

	public enum Fire implements Labeled {
		NORMAL("Обычный"), LOW("Низкий"), VERY_LOW("Очень низкий"), HIDDEN("Скрыть");
		private final String l;
		Fire(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public WorldSettings() {
		super("world", "Мир", "Как выглядит мир вокруг: обводка блока под прицелом, подсветка выпавшего лута.");
		outlineColor.showIf(() -> outline.is(Outline.CUSTOM));
		outlineWidth.showIf(() -> outline.is(Outline.CUSTOM));
		fill.showIf(() -> outline.is(Outline.CUSTOM));
		fillColor.showIf(() -> outline.is(Outline.CUSTOM) && fill.on());
		pulse.showIf(() -> outline.is(Outline.CUSTOM));
		rainbow.showIf(() -> outline.is(Outline.CUSTOM));
		breakFill.showIf(() -> outline.is(Outline.CUSTOM));
		glowRarity.showIf(itemGlow::on);
		glowRadius.showIf(itemGlow::on);
		glowCommon.showIf(() -> itemGlow.on() && glowRarity.is(MinRarity.ALL));
	}
}
