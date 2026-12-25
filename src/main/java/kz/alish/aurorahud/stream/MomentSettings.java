package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class MomentSettings extends SettingsGroup {
	public final BoolSetting death = add(new BoolSetting("death", "Отмечать мои смерти", true)
			.hint("Метки попадают в Cutfox: при нарезке стрима или записи OBS он найдёт эти места сам. Вручную момент отмечает клавиша Ё (`)."));
	public final BoolSetting totem = add(new BoolSetting("totem", "Отмечать, когда у меня сработал тотем", true));
	public final BoolSetting kill = add(new BoolSetting("kill", "Отмечать убийства игроков", true));
	public final BoolSetting enemyTotem = add(new BoolSetting("enemy_totem", "Отмечать, когда я сбил тотем сопернику", true));
	public final BoolSetting notice = add(new BoolSetting("notice", "Показывать надпись «Момент отмечен»", true));

	public MomentSettings() {
		super("moments", "Моменты для нарезок", "Мод запоминает время ярких моментов, а Cutfox потом сам режет по ним стрим.");
	}
}
