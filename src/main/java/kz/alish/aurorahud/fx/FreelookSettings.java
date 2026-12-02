package kz.alish.aurorahud.fx;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class FreelookSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Freelook включён", true)
			.hint("Держи левый Alt и крути мышью — смотришь по сторонам, а персонаж идёт прямо. На некоторых серверах freelook запрещён."));
	public final BoolSetting thirdPerson = add(new BoolSetting("third_person", "Переключать на вид от 3-го лица", true));
	public final BoolSetting toggle = add(new BoolSetting("toggle", "Нажатие переключает, а не удерживается", false));
	public final BoolSetting invertY = add(new BoolSetting("invert_y", "Инвертировать вертикаль", false));
	public final FloatSetting sensitivity = add(new FloatSetting("sensitivity", "Чувствительность", 1f, 0.2f, 3f, 0.1f).suffix("×"));

	public FreelookSettings() {
		super("freelook", "Freelook", "Свободный обзор на клавишу (левый Alt): камера вращается, направление движения не меняется.");
	}
}
