package kz.alish.aurorahud.motion;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Руки от первого лица. */
public final class MotionSettings extends SettingsGroup {
	public enum Swing implements Labeled {
		VANILLA("Обычный"), SLASH("Рубящий"), STAB("Колющий"), SMOOTH("Мягкий"), SPIN("С вращением");
		private final String l;
		Swing(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public final BoolSetting enabled = add(new BoolSetting("enabled", "Включено", true));
	public final EnumSetting<Swing> swing = add(new EnumSetting<>("swing", "Удар", Swing.SLASH)
			.hint("Меняется только картинка. Скорость и урон остаются обычными."));
	public final FloatSetting sway = add(new FloatSetting("sway", "Инерция при повороте", 1f, 0f, 2.5f, 0.05f).percent());
	public final FloatSetting move = add(new FloatSetting("move", "Покачивание при ходьбе и прыжке", 1f, 0f, 2.5f, 0.05f).percent());
	public final FloatSetting idle = add(new FloatSetting("idle", "Дыхание в покое", 0.6f, 0f, 2f, 0.05f).percent());
	public final FloatSetting size = add(new FloatSetting("size", "Размер предмета", 1f, 0.4f, 1.6f, 0.02f).suffix("×"));
	public final FloatSetting x = add(new FloatSetting("x", "Дальше от центра", 0f, -0.6f, 0.6f, 0.01f));
	public final FloatSetting y = add(new FloatSetting("y", "Выше или ниже", 0f, -0.6f, 0.6f, 0.01f));
	public final FloatSetting z = add(new FloatSetting("z", "Ближе или дальше", 0f, -0.8f, 0.6f, 0.01f));
	public final IntSetting tilt = add(new IntSetting("tilt", "Наклон предмета", 0, -60, 60).suffix("°"));

	public MotionSettings() {
		super("hands", "Руки и удары", "Предмет в руке живёт: отстаёт от взгляда, дышит, красиво бьёт.");
		for (var s : settings) if (s != enabled) s.visibleIf = enabled::on;
	}
}
