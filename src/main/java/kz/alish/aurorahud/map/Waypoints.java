package kz.alish.aurorahud.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Метки текущего мира (все измерения в одном файле). */
public final class Waypoints {
	private static final Waypoints INSTANCE = new Waypoints();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	public static final int[] PALETTE = {0xFFB388FF, 0xFFFF5C8A, 0xFF8BE9C7, 0xFFFFD36E, 0xFF8EC5FF, 0xFFFF9F43, 0xFFFFFFFF, 0xFF7CFC00};

	private final List<Waypoint> list = new ArrayList<>();
	private String world;
	private boolean dirty;

	/** Чужая карта, пока её рассматривают. */
	static Waypoints shown;

	public static Waypoints get() {
		return shown != null ? shown : INSTANCE;
	}

	static Waypoints live() {
		return INSTANCE;
	}

	/** Прочитать из другой карты, ничего не меняя. */
	List<Waypoint> read(String w) {
		load(w);
		return list;
	}

	public List<Waypoint> all() {
		return list;
	}

	public List<Waypoint> inDimension(String dim) {
		List<Waypoint> l = new ArrayList<>();
		for (Waypoint w : list) if (w.visible && dim != null && dim.equals(w.dimension)) l.add(w);
		return l;
	}

	public String world() {
		return world;
	}

	private Path file(String w) {
		return HudManager.get().dataDir().resolve("maps").resolve(w).resolve("waypoints.json");
	}

	public void load(String w) {
		if (w.equals(world)) return;
		save();
		world = w;
		list.clear();
		if (this == INSTANCE) Zones.live().load(w);
		Path f = file(w);
		if (Files.exists(f)) {
			try {
				List<Waypoint> l = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<List<Waypoint>>() {
				}.getType());
				if (l != null) list.addAll(l);
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не удалось прочитать метки", e);
			}
		}
	}

	public void add(Waypoint wp) {
		list.add(wp);
		dirty = true;
		save();
	}

	public void remove(Waypoint wp) {
		list.remove(wp);
		dirty = true;
		save();
	}

	public void changed() {
		dirty = true;
		save();
	}

	public void save() {
		if (this == INSTANCE) Zones.live().save();
		if (!dirty || world == null) return;
		if (this == INSTANCE && world.equals(MapWorlds.currentId())) MapWorlds.registerLive();
		try {
			Path f = file(world);
			Files.createDirectories(f.getParent());
			Files.writeString(f, GSON.toJson(list), StandardCharsets.UTF_8);
			dirty = false;
		} catch (Exception e) {
			AuroraHud.LOGGER.error("Не удалось сохранить метки", e);
		}
	}

	public int nextColor() {
		return PALETTE[list.size() % PALETTE.length];
	}
}
