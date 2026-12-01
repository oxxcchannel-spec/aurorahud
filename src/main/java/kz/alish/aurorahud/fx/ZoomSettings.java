package kz.alish.aurorahud.fx;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Зум как в OptiFine: держи клавишу (по умолчанию C), колёсико меняет приближение. */
public final class ZoomSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Зум включён", true)
			.hint("Клавиша по умолчанию — C. Меняется в настройках управления."));
	public final FloatSetting factor = add(new FloatSetting("factor", "Приближение", 4f, 1.5f, 20f, 0.5f).suffix("×"));
	public final BoolSetting scroll = add(new BoolSetting("scroll", "Колёсико меняет приближение", true));
	public final BoolSetting smooth = add(new BoolSetting("smooth", "Плавный вход и выход", true));
	public final BoolSetting cinematic = add(new BoolSetting("cinematic", "Кинематографичная камера при зуме", true)
			.hint("Сглаживает движение мыши, чтобы на большом приближении картинка не дёргалась."));
	public final BoolSetting hideHud = add(new BoolSetting("hide_hud", "Прятать HUD при зуме", false));
	public final BoolSetting vignette = add(new BoolSetting("vignette", "Затемнение краёв (как в прицеле)", true));
	public final BoolSetting toggle = add(new BoolSetting("toggle", "Нажатие переключает, а не удерживается", false));

	public ZoomSettings() {
		super("zoom", "Зум", "Приближение камеры на клавишу: плавность, колёсико, кинокамера, затемнение краёв.");
	}
}
