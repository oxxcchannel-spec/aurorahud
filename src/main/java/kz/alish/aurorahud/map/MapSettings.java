package kz.alish.aurorahud.map;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class MapSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Записывать карту мира", true)
			.hint("Всё, где ты побывал, сохраняется по каждому серверу и измерению. Большая карта — клавиша Y."));
	public final IntSetting chunksPerTick = add(new IntSetting("chunks_per_tick", "Скорость записи", 4, 1, 16).suffix(" чанков/тик")
			.hint("Больше — карта заполняется быстрее, но чуть больше нагрузка на процессор."));
	public final BoolSetting deathMarker = add(new BoolSetting("death_marker", "Метка последней смерти", true));
	public final BoolSetting players = add(new BoolSetting("players_radar", "Радар: игроки (головы)", true)
			.hint("Игроки в пределах прорисовки, как в Xaero. На некоторых серверах радар запрещён — проверь правила."));
	public final BoolSetting playerNames = add(new BoolSetting("player_names", "Радар: ники игроков", true));
	public final BoolSetting mobs = add(new BoolSetting("mobs", "Радар: враждебные мобы (красные)", true));
	public final BoolSetting animals = add(new BoolSetting("animals", "Радар: животные и жители (зелёные/синие)", true));
	public final IntSetting radarRange = add(new IntSetting("radar_range", "Радар: дальность", 64, 16, 256).suffix(" бл"));
	public final BoolSetting grid = add(new BoolSetting("grid_lines", "Сетка чанков на большой карте", false));
	public final BoolSetting biomeColors = add(new BoolSetting("biome_colors", "Цвета биомов (трава, листва, вода)", true)
			.hint("Как в Xaero: трава и листва окрашены по биому. Старые участки перекрасятся, когда снова там пройдёшь."));
	public final kz.alish.aurorahud.config.FloatSetting relief = add(new kz.alish.aurorahud.config.FloatSetting("relief", "Рельеф (тени склонов)", 1f, 0f, 2f, 0.1f).suffix("×"));
	public final BoolSetting zones = add(new BoolSetting("zones", "Показывать зоны", true));
	public final BoolSetting zoneNames = add(new BoolSetting("zone_names", "Названия зон на миникарте", true));
	public final BoolSetting editOnPlace = add(new BoolSetting("edit_on_place", "Клавиша метки (B) открывает редактор", true)
			.hint("Сразу дать название и иконку. Выключи, если ставишь метки в бою."));

	public MapSettings() {
		super("map", "Карта", "Своя карта мира: миникарта, полная карта всего пройденного, метки, импорт меток из Xaero.");
	}
}
