package kz.alish.aurorahud.motion;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Движение камеры. Прицел при этом не смещается: наклон идёт вокруг центра экрана. */
public final class CameraSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Включено", true));
	public final FloatSetting strafe = add(new FloatSetting("strafe", "Наклон при шаге вбок", 0.6f, 0f, 3f, 0.05f).percent());
	public final FloatSetting turn = add(new FloatSetting("turn", "Наклон при повороте", 0.4f, 0f, 3f, 0.05f).percent());
	public final FloatSetting land = add(new FloatSetting("land", "Приседание при приземлении", 0.8f, 0f, 2.5f, 0.05f).percent());
	public final FloatSetting fly = add(new FloatSetting("fly", "Крен на элитрах", 1f, 0f, 2.5f, 0.05f).percent());

	public CameraSettings() {
		super("camera", "Камера", "Лёгкий наклон в движении и мягкое приземление. Если укачивает — уменьши или выключи.");
		for (var s : settings) if (s != enabled) s.visibleIf = enabled::on;
	}
}
