package kz.alish.aurorahud.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Номера блоков и биомов для карты (у каждого мира свои). В каждом пикселе хранится int:
 * биты 0–11 — блок, 12–21 — биом, 22–31 — высота+65. 0 — ничего не известно.
 */
public final class MapPalette {
	private static final MapPalette INSTANCE = new MapPalette();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static final class Data {
		List<String> blocks = new ArrayList<>(List.of(""));
		List<String> biomes = new ArrayList<>(List.of(""));
	}

	private Data data = new Data();
	private final Map<String, Integer> blockIdx = new HashMap<>(), biomeIdx = new HashMap<>();
	private final Map<Integer, String> nameCache = new HashMap<>();
	private String world;
	private boolean dirty;

	/** Палитра чужой карты, пока её рассматривают. */
	static MapPalette shown;

	public static MapPalette get() {
		return shown != null ? shown : INSTANCE;
	}

	static MapPalette live() {
		return INSTANCE;
	}

	private Path file(String w) {
		return HudManager.get().dataDir().resolve("maps").resolve(w).resolve("palette.json");
	}

	public synchronized void load(String w) {
		if (w.equals(world)) return;
		save();
		world = w;
		data = new Data();
		Path f = file(w);
		if (Files.exists(f)) {
			try {
				Data d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
				if (d != null && d.blocks != null && d.biomes != null) data = d;
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не удалось прочитать палитру карты", e);
			}
		}
		blockIdx.clear();
		biomeIdx.clear();
		nameCache.clear();
		for (int i = 0; i < data.blocks.size(); i++) blockIdx.put(data.blocks.get(i), i);
		for (int i = 0; i < data.biomes.size(); i++) biomeIdx.put(data.biomes.get(i), i);
	}

	/** Не сохранять изменения. */
	synchronized void drop() {
		dirty = false;
	}

	public synchronized void save() {
		if (!dirty || world == null) return;
		try {
			Path f = file(world);
			Files.createDirectories(f.getParent());
			Files.writeString(f, GSON.toJson(data), StandardCharsets.UTF_8);
			dirty = false;
		} catch (Exception e) {
			AuroraHud.LOGGER.error("Не удалось сохранить палитру карты", e);
		}
	}

	public synchronized int block(String id) {
		Integer i = blockIdx.get(id);
		if (i != null) return i;
		if (data.blocks.size() >= 4095) return 0;
		data.blocks.add(id);
		blockIdx.put(id, data.blocks.size() - 1);
		dirty = true;
		return data.blocks.size() - 1;
	}

	public synchronized int biome(String id) {
		Integer i = biomeIdx.get(id);
		if (i != null) return i;
		if (data.biomes.size() >= 1023) return 0;
		data.biomes.add(id);
		biomeIdx.put(id, data.biomes.size() - 1);
		dirty = true;
		return data.biomes.size() - 1;
	}

	public synchronized String blockId(int i) {
		return i > 0 && i < data.blocks.size() ? data.blocks.get(i) : "";
	}

	public synchronized String biomeId(int i) {
		return i > 0 && i < data.biomes.size() ? data.biomes.get(i) : "";
	}

	/** Таблица: номер блока в другой палитре → номер в этой. */
	synchronized int[] translateBlocks(MapPalette from) {
		int[] t = new int[4096];
		for (int i = 1; i < from.data.blocks.size() && i < t.length; i++) t[i] = block(from.data.blocks.get(i));
		return t;
	}

	synchronized int[] translateBiomes(MapPalette from) {
		int[] t = new int[1024];
		for (int i = 1; i < from.data.biomes.size() && i < t.length; i++) t[i] = biome(from.data.biomes.get(i));
		return t;
	}

	public static int pack(int block, int biome, int y) {
		int h = Math.max(1, Math.min(1023, y + 65));
		return (block & 0xFFF) | (biome & 0x3FF) << 12 | h << 22;
	}

	/** Стена вдоль прохода: высоты у неё нет. */
	static int packWall(int block, int biome) {
		return (block & 0xFFF) | (biome & 0x3FF) << 12;
	}

	public static int blockOf(int info) {
		return info & 0xFFF;
	}

	public static int biomeOf(int info) {
		return (info >>> 12) & 0x3FF;
	}

	/** Высота или Integer.MIN_VALUE, если неизвестна. */
	public static int heightOf(int info) {
		int h = info >>> 22;
		return h == 0 ? Integer.MIN_VALUE : h - 65;
	}

	public String biomeName(int idx) {
		return nameCache.computeIfAbsent(idx << 1, k -> {
			String id = biomeId(idx);
			if (id.isEmpty()) return "?";
			Identifier rl = Identifier.tryParse(id);
			if (rl == null) return id;
			return Component.translatable("biome." + rl.getNamespace() + "." + rl.getPath()).getString();
		});
	}

	public String blockName(int idx) {
		return nameCache.computeIfAbsent(idx << 1 | 1, k -> {
			String id = blockId(idx);
			if (id.isEmpty()) return "?";
			Identifier rl = Identifier.tryParse(id);
			if (rl == null) return id;
			try {
				return BuiltInRegistries.BLOCK.getValue(rl).getName().getString();
			} catch (Throwable t) {
				return id;
			}
		});
	}
}
