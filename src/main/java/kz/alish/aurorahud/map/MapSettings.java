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
	public final BoolSetting players = add(new BoolSetting("players", "Другие игроки рядом", false)
			.hint("Игроки в пределах прорисовки. На некоторых серверах радар игроков запрещён — проверь правила."));
	public final BoolSetting grid = add(new BoolSetting("grid", "Сетка чанков на большой карте", true));

	public MapSettings() {
		super("map", "Карта", "Своя карта мира: миникарта, полная карта всего пройденного, метки, импорт меток из Xaero.");
	}
}
