package kz.alish.aurorahud.sort;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.map.MapStorage;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Данные склада для текущего мира: исключённые сундуки, закреплённые категории, память содержимого. */
public final class StorageData {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public static final class Snapshot {
		public long time;
		public Map<String, Integer> items = new LinkedHashMap<>();
	}

	private static final class Data {
		Set<String> excluded = new HashSet<>();
		Map<String, String> pinned = new HashMap<>();
		Map<String, Snapshot> index = new HashMap<>();
	}

	private static Data data = new Data();
	private static String world;
	private static boolean dirty;

	private StorageData() {
	}

	public static String key(BlockPos p) {
		return p.getX() + "," + p.getY() + "," + p.getZ();
	}

	public static BlockPos pos(String k) {
		String[] a = k.split(",");
		return new BlockPos(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
	}

	private static Path file() {
		return HudManager.get().dataDir().resolve("maps").resolve(world).resolve("storage.json");
	}

	/** Перечитать с диска: сюда перенесли данные другой карты. */
	public static void reload() {
		save();
		world = null;
	}

	private static void ensure() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		String w = MapStorage.worldId(mc);
		if (w.equals(world)) return;
		save();
		world = w;
		data = new Data();
		try {
			Path f = file();
			if (Files.exists(f)) {
				Data d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
				if (d != null) {
					if (d.excluded != null) data.excluded = d.excluded;
					if (d.pinned != null) data.pinned = d.pinned;
					if (d.index != null) data.index = d.index;
				}
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Склад: не удалось прочитать storage.json", e);
		}
	}

	public static void save() {
		if (!dirty || world == null) return;
		if (world.equals(MapStorage.worldId(Minecraft.getInstance()))) MapStorage.register();
		try {
			Path f = file();
			Files.createDirectories(f.getParent());
			Files.writeString(f, GSON.toJson(data), StandardCharsets.UTF_8);
			dirty = false;
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Склад: не удалось сохранить", e);
		}
	}

	public static boolean excluded(BlockPos p) {
		ensure();
		return data.excluded.contains(key(p));
	}

	public static void setExcluded(BlockPos p, boolean ex) {
		ensure();
		if (ex) data.excluded.add(key(p));
		else data.excluded.remove(key(p));
		dirty = true;
	}

	public static Category pinned(BlockPos p) {
		ensure();
		return Category.parse(data.pinned.get(key(p)));
	}

	public static void setPinned(BlockPos p, Category c) {
		ensure();
		if (c == null) data.pinned.remove(key(p));
		else data.pinned.put(key(p), c.name());
		dirty = true;
	}

	/** Запомнить содержимое сундука (для поиска). */
	public static void record(BlockPos p, ItemStack[] items) {
		ensure();
		Snapshot s = new Snapshot();
		s.time = System.currentTimeMillis();
		for (ItemStack it : items) {
			if (it == null || it.isEmpty()) continue;
			s.items.merge(BuiltInRegistries.ITEM.getKey(it.getItem()).toString(), it.getCount(), Integer::sum);
		}
		data.index.put(key(p), s);
		dirty = true;
	}

	public static Map<String, Snapshot> index() {
		ensure();
		return data.index;
	}
}
