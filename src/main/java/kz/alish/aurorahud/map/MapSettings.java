package kz.alish.aurorahud.map;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class MapSettings extends SettingsGroup {
	public final BoolSetting enabled = add(new BoolSetting("enabled", "Записывать карту мира", true)
			.hint("Всё, где ты побывал, сохраняется отдельно для каждого сервера, мира и измерения. Большая карта — клавиша Y, список всех карт — кнопка с названием мира на ней."));
	public final IntSetting chunksPerTick = add(new IntSetting("chunks_per_tick", "Скорость записи", 4, 1, 16).suffix(" чанков/тик")
			.hint("Больше — карта заполняется быстрее, но чуть больше нагрузка на процессор."));
	public final BoolSetting caves = add(new BoolSetting("caves", "Карта пещер по глубине", true)
			.hint("Под землёй карта сама переключается на слой твоей высоты (по 16 блоков), каждый слой хранится отдельно. На некоторых серверах карта пещер запрещена — проверь правила. В Незере слои работают всегда."));
	public final IntSetting caveRange = add(new IntSetting("cave_range", "Пещеры: дальность записи", 5, 1, 16).suffix(" чанков"));
	public final BoolSetting caveBackdrop = add(new BoolSetting("cave_backdrop", "Пещеры: поверхность тускло под слоем", true));
	public final BoolSetting trail = add(new BoolSetting("trail", "След: где я ходил", true)
			.hint("Линия на карте и миникарте. Хранится до выхода из игры, на диск не пишется."));
	public final IntSetting trailMinutes = add(new IntSetting("trail_minutes", "След: сколько минут помнить", 60, 5, 240).suffix(" мин").showIf(trail::on));
	public final BoolSetting trailWorld = add(new BoolSetting("trail_world", "След: огоньки в мире", false)
			.hint("Огоньки там, где ты прошёл. По ним легко выйти из пещеры. Видишь только ты.").showIf(trail::on));
	public final BoolSetting deathMarker = add(new BoolSetting("death_marker", "Метка последней смерти", true));
	public final BoolSetting players = add(new BoolSetting("players_radar", "Радар: игроки (головы)", false)
			.hint("Игроки в пределах прорисовки, как в Xaero. На некоторых серверах радар запрещён — проверь правила."));
	public final BoolSetting playerNames = add(new BoolSetting("player_names", "Радар: ники игроков", true));
	public final BoolSetting mobs = add(new BoolSetting("mobs", "Радар: враждебные мобы (красные)", true));
	public final BoolSetting animals = add(new BoolSetting("animals", "Радар: животные и жители (зелёные/синие)", true));
	public final IntSetting radarRange = add(new IntSetting("radar_range", "Радар: дальность", 64, 16, 256).suffix(" бл"));
	public final kz.alish.aurorahud.config.EnumSetting<WebMap.Mode> web = add(new kz.alish.aurorahud.config.EnumSetting<>("web_mode", "Webcraft: чья карта", WebMap.Mode.SITE)
			.hint("Только на сервере Webcraft. «С сайта» — большая карта берётся с mc-webcraft.ru/map. «Моя + сайт» — где ты не был, видна карта сайта."));
	public final BoolSetting webZones = add(new BoolSetting("web_zones", "Webcraft: границы государств", true));
	public final BoolSetting webPlaces = add(new BoolSetting("web_places", "Webcraft: места с сайта", true));
	public final BoolSetting webPlayers = add(new BoolSetting("web_players", "Webcraft: игроки с карты сайта", true)
			.hint("Те же точки, что видят все на карте сайта, обновляются раз в 15 секунд. Только на большой карте."));
	public final BoolSetting webMini = add(new BoolSetting("web_mini", "Webcraft: карта сайта на миникарте", true)
			.hint("Там, где ты ещё не был, миникарта показывает карту сайта."));
	public final BoolSetting grid = add(new BoolSetting("grid_lines", "Сетка чанков на большой карте", false));
	public final kz.alish.aurorahud.config.FloatSetting relief = add(new kz.alish.aurorahud.config.FloatSetting("relief", "Рельеф (тени склонов)", 1f, 0f, 2f, 0.1f).suffix("×"));
	public final kz.alish.aurorahud.config.EnumSetting<Layer> layer = add(new kz.alish.aurorahud.config.EnumSetting<>("layer", "Слой большой карты", Layer.NORMAL));
	public final BoolSetting biomeLabels = add(new BoolSetting("biome_labels", "Подписи биомов на большой карте", true));
	public final BoolSetting hoverInfo = add(new BoolSetting("hover_info", "Подсказка под курсором (биом, блок, высота)", true));
	public final kz.alish.aurorahud.config.FloatSetting brightness = add(new kz.alish.aurorahud.config.FloatSetting("brightness", "Яркость карты", 1.08f, 0.6f, 1.6f, 0.02f).suffix("×"));
	public final kz.alish.aurorahud.config.FloatSetting saturation = add(new kz.alish.aurorahud.config.FloatSetting("saturation", "Насыщенность карты", 1.15f, 0.5f, 2f, 0.05f).suffix("×"));
	public final BoolSetting zones = add(new BoolSetting("zones", "Показывать зоны", true));
	public final BoolSetting zoneNames = add(new BoolSetting("zone_names", "Названия зон на миникарте", true));
	public final BoolSetting editOnPlace = add(new BoolSetting("edit_on_place2", "Клавиша метки (B) сразу открывает редактор", false)
			.hint("Метка ставится сразу при нажатии. Shift+B — поставить и открыть редактор (название, иконка, цвет)."));

	public enum Layer implements kz.alish.aurorahud.config.Labeled {
		NORMAL("Обычная"), BIOMES("Биомы"), HEIGHT("Высоты");
		private final String label;

		Layer(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}

		public MapRegion.Mode mode() {
			return MapRegion.Mode.values()[ordinal()];
		}
	}

	public MapSettings() {
		super("map", "Карта", "Своя карта мира: миникарта, полная карта всего пройденного, метки, импорт меток из Xaero.");
	}
}
