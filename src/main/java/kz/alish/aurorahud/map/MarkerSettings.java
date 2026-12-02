package kz.alish.aurorahud.map;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

/** Маркеры меток прямо в игре: столб света в мире и подпись на экране. */
public final class MarkerSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Маркеры меток в игре", true)
			.hint("Метки с карты видны прямо в мире: ромбик с названием и расстоянием. Метка за спиной прижимается к краю экрана."));
	public final BoolSetting beams = add(new BoolSetting("beams", "Световой столб в мире", true));
	public final FloatSetting beamAlpha = add(new FloatSetting("beam_alpha", "Яркость столба", 0.35f, 0.05f, 1f, 0.05f).percent());
	public final BoolSetting names = add(new BoolSetting("names", "Названия", true));
	public final BoolSetting distance = add(new BoolSetting("distance", "Расстояние", true));
	public final BoolSetting edge = add(new BoolSetting("edge", "Показывать за краем экрана", true));
	public final IntSetting maxDistance = add(new IntSetting("max_distance", "Не показывать дальше", 2000, 50, 20000).suffix(" бл"));
	public final FloatSetting scale = add(new FloatSetting("scale", "Размер маркера", 1f, 0.5f, 2f, 0.05f).suffix("×"));
	public final BoolSetting death = add(new BoolSetting("death", "Маркер последней смерти", true));
	public final BoolSetting focusNames = add(new BoolSetting("focus_names", "Название — только когда смотришь на метку", false)
			.hint("Меньше текста на экране: у остальных меток виден только значок и расстояние."));
	public final BoolSetting zoneTitle = add(new BoolSetting("zone_title", "Надпись при входе в зону", true));
	public final BoolSetting hideNear = add(new BoolSetting("hide_near", "Прятать, когда стоишь рядом", true));

	public MarkerSettings() {
		super("markers", "Маркеры", "Метки карты в игре: столб света, ромбик с названием и расстоянием, указатель у края экрана.");
		beamAlpha.showIf(beams::on);
	}
}
