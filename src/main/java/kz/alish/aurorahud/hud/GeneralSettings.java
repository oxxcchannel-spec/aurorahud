package kz.alish.aurorahud.hud;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;

public final class GeneralSettings extends SettingsGroup {
	public final BoolSetting master = add(new BoolSetting("master", "HUD включён", true)
			.hint("Главный выключатель. Когда выключен, возвращается обычный ванильный интерфейс."));
	public final FloatSetting animSpeed = add(new FloatSetting("anim_speed", "Скорость анимаций", 1f, 0.25f, 3f, 0.05f).suffix("×"));
	public final EnumSetting<Draw.PanelStyle> panelStyle = add(new EnumSetting<>("panel_style", "Стиль панелей", Draw.PanelStyle.GLASS));
	public final IntSetting radius = add(new IntSetting("radius", "Скругление углов", 2, 0, 4).suffix("px"));
	public final BoolSetting textShadow = add(new BoolSetting("text_shadow", "Тень у текста", true));

	public final IntSetting idleDelay = add(new IntSetting("idle_delay", "Покой наступает через", 6, 1, 60).suffix(" сек")
			.hint("Для модулей с видимостью «Затухать в покое»."));
	public final FloatSetting idleOpacity = add(new FloatSetting("idle_opacity", "Прозрачность в покое", 0.2f, 0f, 1f, 0.05f).percent());
	public final IntSetting combatTime = add(new IntSetting("combat_time", "Бой длится после удара", 8, 2, 30).suffix(" сек")
			.hint("Сколько секунд после урона (полученного или нанесённого) считается боем."));
	public final IntSetting changesTime = add(new IntSetting("changes_time", "Показ при изменениях", 4, 1, 20).suffix(" сек"));

	public final BoolSetting snap = add(new BoolSetting("snap", "Редактор: прилипание", true)
			.hint("Модули прилипают к краям экрана, центру и друг к другу. В редакторе переключается клавишей S."));
	public final IntSetting grid = add(new IntSetting("grid", "Редактор: шаг сетки", 0, 0, 32).suffix("px")
			.hint("0 — без сетки. В редакторе сетка включается клавишей G."));
	public final ColorSetting editorColor = add(new ColorSetting("editor_color", "Редактор: цвет рамок", Theme.Slot.ACCENT));

	public GeneralSettings() {
		super("general", "Общие", "Глобальные параметры: стиль панелей, анимации, правила затухания и боя.");
	}

	/** Перенести глобальный стиль в отрисовщик. */
	public void applyToDraw() {
		Draw.panelStyle = panelStyle.e();
		Draw.radius = radius.i();
		Draw.textShadow = textShadow.on();
	}
}
