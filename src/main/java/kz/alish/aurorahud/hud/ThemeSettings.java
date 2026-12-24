package kz.alish.aurorahud.hud;

import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.render.Theme;

import java.util.EnumMap;
import java.util.Map;

/** Палитра темы: пресет + каждый цвет отдельно. */
public final class ThemeSettings extends SettingsGroup {
	public final EnumSetting<Theme.Preset> preset;
	private final Map<Theme.Slot, ColorSetting> colors = new EnumMap<>(Theme.Slot.class);
	private boolean applying;

	public ThemeSettings() {
		super("theme", "Тема", "Палитра всего HUD. Выбери пресет и подкрути любой цвет. Цвета модулей с пометкой «из темы» меняются вместе с ней.");
		preset = add(new EnumSetting<>("preset", "Пресет", Theme.Preset.GLASS)
				.hint("Смена пресета перезаписывает палитру ниже."));
		preset.onChange = this::applyPreset;
		for (Theme.Slot s : Theme.Slot.values()) {
			ColorSetting c = add(new ColorSetting("c_" + s.name().toLowerCase(), s.label, s.fallback));
			c.onChange = () -> Theme.set(s, c.get());
			colors.put(s, c);
		}
	}

	public void applyPreset() {
		if (applying) return;
		applying = true;
		int[] p = preset.e().colors;
		for (Theme.Slot s : Theme.Slot.values()) {
			ColorSetting c = colors.get(s);
			c.setCustom(p[s.ordinal()]);
			Theme.set(s, c.get());
		}
		applying = false;
	}

	/** Палитра ровно как в пресете (пользователь ничего не менял руками). */
	public boolean untouched(Theme.Preset p) {
		if (!preset.is(p)) return false;
		for (Theme.Slot s : Theme.Slot.values()) if (colors.get(s).get() != p.colors[s.ordinal()]) return false;
		return true;
	}

	@Override
	public void afterLoad() {
		for (Theme.Slot s : Theme.Slot.values()) Theme.set(s, colors.get(s).get());
	}

	@Override
	public void resetAll() {
		super.resetAll();
		applyPreset();
	}
}
