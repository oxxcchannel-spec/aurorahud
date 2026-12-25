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

/** Зоны текущего мира (все измерения в одном файле zones.json рядом с метками). */
public final class Zones {
	private static final Zones INSTANCE = new Zones();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final List<Zone> list = new ArrayList<>();
	private String world;
	private boolean dirty;

	/** Чужая карта, пока её рассматривают. */
	static Zones shown;

	public static Zones get() {
		return shown != null ? shown : INSTANCE;
	}

	static Zones live() {
		return INSTANCE;
	}

	/** Прочитать из другой карты, ничего не меняя. */
	List<Zone> read(String w) {
		load(w);
		return list;
	}

	public List<Zone> all() {
		return list;
	}

	public List<Zone> inDimension(String dim) {
		List<Zone> l = new ArrayList<>();
		for (Zone z : list) if (dim != null && dim.equals(z.dimension)) l.add(z);
		return l;
	}

	/** Самая маленькая зона, в которой находится точка (вложенные зоны — приоритет у внутренней). */
	public Zone at(String dim, double x, double z) {
		Zone best = null;
		for (Zone zn : list) {
			if (dim == null || !dim.equals(zn.dimension) || !zn.contains(x, z)) continue;
			if (best == null || (long) zn.sizeX() * zn.sizeZ() < (long) best.sizeX() * best.sizeZ()) best = zn;
		}
		return best;
	}

	private Path file(String w) {
		return HudManager.get().dataDir().resolve("maps").resolve(w).resolve("zones.json");
	}

	public void load(String w) {
		if (w.equals(world)) return;
		save();
		world = w;
		list.clear();
		Path f = file(w);
		if (Files.exists(f)) {
			try {
				List<Zone> l = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<List<Zone>>() {
				}.getType());
				if (l != null) list.addAll(l);
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не удалось прочитать зоны", e);
			}
		}
	}

	public void add(Zone z) {
		list.add(z);
		changed();
	}

	public void remove(Zone z) {
		list.remove(z);
		changed();
	}

	public void changed() {
		dirty = true;
		save();
	}

	public void save() {
		if (!dirty || world == null) return;
		if (this == INSTANCE && world.equals(MapWorlds.currentId())) MapWorlds.registerLive();
		try {
			Path f = file(world);
			Files.createDirectories(f.getParent());
			Files.writeString(f, GSON.toJson(list), StandardCharsets.UTF_8);
			dirty = false;
		} catch (Exception e) {
			AuroraHud.LOGGER.error("Не удалось сохранить зоны", e);
		}
	}

	public int nextColor() {
		return Waypoints.PALETTE[(list.size() + 3) % Waypoints.PALETTE.length];
	}
}
