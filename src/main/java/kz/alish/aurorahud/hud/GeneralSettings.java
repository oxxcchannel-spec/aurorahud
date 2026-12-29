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
	public final IntSetting radius = add(new IntSetting("radius", "Скругление углов", 5, 0, 12).suffix("px"));
	public final EnumSetting<FontStyle> fontStyle = add(new EnumSetting<>("font_style", "Шрифт", FontStyle.SMOOTH)
			.hint("Гладкий читается легче. Minecraft — обычные пиксельные буквы."));
	public final BoolSetting smoothShapes = add(new BoolSetting("smooth_shapes", "Гладкие углы и тени", true)
			.hint("Выключи, если хочешь пиксельный вид."));
	public final BoolSetting blur = add(new BoolSetting("menu_blur", "Размытие за меню", true)
			.hint("Эффект матового стекла. Если на слабой видеокарте меню тормозит — выключи."));
	public final BoolSetting textShadow = add(new BoolSetting("text_shadow", "Тень у текста", true));
	public final FloatSetting globalScale = add(new FloatSetting("global_scale", "Общий масштаб HUD", 1f, 0.5f, 2f, 0.05f).suffix("×")
			.hint("Умножается на масштаб каждого модуля. Удобно, чтобы разом сделать всё крупнее или мельче."));
	public final EnumSetting<Appear> appear = add(new EnumSetting<>("appear", "Анимация появления модулей", Appear.SLIDE));
	public final BoolSetting panelShadow = add(new BoolSetting("panel_shadow", "Тень под панелями", true));
	public final BoolSetting rainbowAccent = add(new BoolSetting("rainbow_accent", "Радужный акцент", false)
			.hint("Цвет акцента плавно переливается по кругу — всё, что «из темы» с акцентом, становится радужным."));
	public final FloatSetting rainbowSpeed = add(new FloatSetting("rainbow_speed", "Скорость перелива", 0.1f, 0.02f, 1f, 0.01f));
	public final BoolSetting hideInScreens = add(new BoolSetting("hide_in_screens", "Прятать HUD при открытом инвентаре", false));
	public final BoolSetting hideInF3 = add(new BoolSetting("hide_f3", "Прятать HUD, когда открыт F3", true));

	public final IntSetting idleDelay = add(new IntSetting("idle_delay", "Покой наступает через", 6, 1, 60).suffix(" сек")
			.hint("Для модулей с видимостью «Затухать в покое»."));
	public final FloatSetting idleOpacity = add(new FloatSetting("idle_opacity", "Прозрачность в покое", 0.2f, 0f, 1f, 0.05f).percent());
	public final IntSetting combatTime = add(new IntSetting("combat_time", "Бой длится после удара", 8, 2, 30).suffix(" сек")
			.hint("Сколько секунд после урона (полученного или нанесённого) считается боем."));
	{
		rainbowSpeed.showIf(rainbowAccent::on);
	}

	public final IntSetting changesTime = add(new IntSetting("changes_time", "Показ при изменениях", 4, 1, 20).suffix(" сек"));

	public final BoolSetting snap = add(new BoolSetting("snap", "Редактор: прилипание", true)
			.hint("Модули прилипают к краям экрана, центру и друг к другу. В редакторе переключается клавишей S."));
	public final IntSetting grid = add(new IntSetting("grid", "Редактор: шаг сетки", 0, 0, 32).suffix("px")
			.hint("0 — без сетки. В редакторе сетка включается клавишей G."));
	public final ColorSetting editorColor = add(new ColorSetting("editor_color", "Редактор: цвет рамок", Theme.Slot.ACCENT));

	public enum FontStyle implements kz.alish.aurorahud.config.Labeled {
		SMOOTH("Гладкий"), MINECRAFT("Minecraft");
		private final String l;
		FontStyle(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Appear implements kz.alish.aurorahud.config.Labeled {
		FADE("Растворение"), SLIDE("Выезд"), SCALE("Увеличение"), NONE("Мгновенно");
		private final String l;
		Appear(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public GeneralSettings() {
		super("general", "Вид панелей и шрифт", "Размер, шрифт, скругление, анимации и когда прятать панели.");
	}

	/** Перенести глобальный стиль в отрисовщик. */
	public void applyToDraw() {
		Draw.panelStyle = panelStyle.e();
		Draw.radius = radius.i();
		Draw.textShadow = textShadow.on();
		Draw.panelShadow = panelShadow.on();
		Draw.smoothFont = fontStyle.is(FontStyle.SMOOTH);
		Draw.smoothShapes = smoothShapes.on();
		Theme.rainbow = rainbowAccent.on();
		Theme.rainbowSpeed = rainbowSpeed.f();
	}
}
