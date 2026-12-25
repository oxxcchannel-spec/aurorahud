package kz.alish.aurorahud.map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.mixin.BiomeManagerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * История карт: каждый мир каждого сервера хранится отдельно.
 * Адреса мало: за одним адресом бывает сеть из лобби, выживания и анархии, и все они «minecraft:overworld».
 * Поэтому мир узнаём по отпечатку зерна, а потом сверяем рельеф с записанным ({@link MapProbe}).
 */
public final class MapWorlds {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public static final class Entry {
		/** Имя папки в maps/. */
		public String id;
		/** «mp:адрес», «sp:папка мира», «lan:имя», «realm:имя». */
		public String server;
		public String title;
		public List<Long> seeds = new ArrayList<>();
		/** Карта, записанная до версии 2.2: в ней могли смешаться разные миры, поэтому в неё больше не пишем. */
		public boolean legacy;
		/** Откуда уже перенесены карта и метки. */
		public List<String> imported = new ArrayList<>();
		public long created, last;
		/** Где игрок был в последний раз: измерение → x, z, слой глубины. */
		public Map<String, int[]> pos = new HashMap<>();
		/** Ещё не попала в список: вдруг окажется, что мир уже знаком. */
		transient boolean fresh;

		public String kind() {
			String s = server == null ? id : server;
			return s.startsWith("sp") ? "Одиночный мир" : s.startsWith("lan") ? "Мир друга" : s.startsWith("realm") ? "Realms" : "Сервер";
		}
	}

	private static List<Entry> entries;
	private static Entry live;
	private static ClientLevel level;
	private static MapProbe probe;
	/** Только для проверки в тестовой игре: подменить сервер и отпечаток зерна. */
	public static String debugServer;
	public static long debugSeed;

	private MapWorlds() {
	}

	static Path root() {
		return HudManager.get().dataDir().resolve("maps");
	}

	private static Path file() {
		return root().resolve("worlds.json");
	}

	private static String old(String raw) {
		return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
	}

	/** Все карты, свежие сверху. */
	public static List<Entry> all() {
		load();
		List<Entry> l = new ArrayList<>(entries);
		l.sort(Comparator.comparingLong((Entry e) -> e.last).reversed());
		return l;
	}

	public static Entry live() {
		return live;
	}

	static MapProbe probe() {
		return probe;
	}

	/** Папка данных текущего мира (метки, склад, стройка). */
	public static String currentId() {
		return live == null ? "unknown" : live.id;
	}

	private static void load() {
		if (entries != null) return;
		entries = new ArrayList<>();
		Path f = file();
		boolean broken = false;
		if (Files.exists(f)) {
			try {
				List<Entry> l = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), new TypeToken<List<Entry>>() {
				}.getType());
				if (l != null) for (Entry e : l) if (e != null && e.id != null) entries.add(e);
			} catch (Exception e) {
				broken = true;
				AuroraHud.LOGGER.warn("Список карт повреждён, собираю заново по папкам", e);
			}
		}
		if (broken) {
			try {
				Files.copy(f, f.resolveSibling("worlds.broken.json"), StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception ignored) {
				// копия не обязательна
			}
		}
		// папки, которых нет в списке, — карты прошлых версий
		if (!Files.isDirectory(root())) return;
		try (var s = Files.list(root())) {
			for (Path p : s.filter(Files::isDirectory).toList()) {
				String n = p.getFileName().toString();
				if (n.equals("unknown") || emptyFolder(p) || entries.stream().anyMatch(e -> e.id.equals(n))) continue;
				Entry e = new Entry();
				e.id = n;
				e.legacy = true;
				e.title = (n.length() > 3 ? n.substring(3) : n).replaceAll("_+", " ").trim() + " (старая карта)";
				e.created = e.last = Files.getLastModifiedTime(p).toMillis();
				entries.add(e);
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Не удалось прочитать папку карт", e);
		}
	}

	/** Одна палитра без карты и меток — след черновика, показывать нечего. */
	private static boolean emptyFolder(Path p) {
		try (var s = Files.list(p)) {
			return s.allMatch(f -> f.getFileName().toString().equals("palette.json"));
		} catch (Exception e) {
			return false;
		}
	}

	public static void save() {
		if (entries == null) return;
		try {
			Files.createDirectories(root());
			Path tmp = root().resolve("worlds.json.tmp");
			Files.writeString(tmp, GSON.toJson(entries), StandardCharsets.UTF_8);
			Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			AuroraHud.LOGGER.error("Не удалось сохранить список карт", e);
		}
	}

	// ------------------------------------------------------------------ какой это мир

	private record Place(String server, String title, String oldId) {
	}

	private static Place place(Minecraft mc) {
		if (debugServer != null) return new Place("mp:" + debugServer, debugServer, "mp_" + old(debugServer));
		var sp = mc.getSingleplayerServer();
		if (sp != null) {
			String name = sp.getWorldData().getLevelName();
			Path dir = sp.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
			return new Place("sp:" + dir.getFileName(), name, old("sp_" + name));
		}
		ServerData d = mc.getCurrentServer();
		if (d == null) return new Place("mp:unknown", "Неизвестный сервер", null);
		if (d.isRealm()) return new Place("realm:" + d.name, d.name, old("mp_" + d.ip));
		// у открытого по сети мира порт каждый раз новый
		if (d.isLan()) return new Place("lan:" + d.name, d.name, old("mp_" + d.ip));
		String ip = d.ip.trim().toLowerCase(java.util.Locale.ROOT);
		if (ip.endsWith(":25565")) ip = ip.substring(0, ip.length() - 6);
		if (ip.endsWith(".")) ip = ip.substring(0, ip.length() - 1);
		String title = d.name == null || d.name.isBlank() || d.name.equals("Minecraft Server") || d.name.equals("Сервер Minecraft") ? ip : d.name;
		return new Place("mp:" + ip, title, old("mp_" + d.ip));
	}

	/** Каждый тик: новый уровень — новое решение, чей он. */
	static void tick(Minecraft mc) {
		if (mc.level == null) {
			leave();
			return;
		}
		if (mc.level != level) enter(mc);
		if (mc.player != null && mc.player.tickCount % 20 == 0) rememberPos(mc);
		if (probe != null) probe.tick(mc);
	}

	/** Перечитать список с диска. */
	public static void forget() {
		entries = null;
	}

	public static void reenter() {
		leave();
	}

	private static void enter(Minecraft mc) {
		load();
		rememberPos(mc);
		level = mc.level;
		long seed = debugServer != null ? debugSeed : ((BiomeManagerAccessor) mc.level.getBiomeManager()).aurora$seedHash();
		Place p = place(mc);
		String dim = mc.level.dimension().identifier().toString();
		Entry known = null;
		// тот же мир, другое измерение: только что начатая карта ещё не в списке
		if (live != null && p.server.equals(live.server) && live.seeds.contains(seed)) known = live;
		if (known == null) for (Entry e : all()) {
			if (!e.legacy && p.server.equals(e.server) && e.seeds.contains(seed)) {
				known = e;
				break;
			}
		}
		if (known == null) known = fresh(p.server, p.title, seed);
		open(mc, known, dim, seed, p.oldId, List.of());
	}

	private static boolean taken(String server, String title) {
		for (Entry o : entries) if (!o.legacy && server.equals(o.server) && title.equals(o.title)) return true;
		return false;
	}

	private static Entry fresh(String server, String title, long seed) {
		Entry e = new Entry();
		e.server = server;
		int n = 0;
		String t;
		do {
			n++;
			t = n == 1 ? title : title + " · мир " + n;
		} while (taken(server, t));
		e.title = t;
		String slug = old(server.replace(':', '_'));
		e.id = (slug.length() > 40 ? slug.substring(0, 40) : slug) + "_" + UUID.randomUUID().toString().substring(0, 8);
		e.seeds.add(seed);
		e.created = e.last = System.currentTimeMillis();
		e.fresh = true;
		return e;
	}

	private static void open(Minecraft mc, Entry e, String dim, long seed, String oldId, List<String> rejected) {
		// сначала дописать прежнюю карту, потом переключиться
		MapStorage.live().closeFiles();
		live = e;
		e.last = System.currentTimeMillis();
		MapStorage.live().open(e.id, dim, mc.level.dimensionType().hasCeiling());
		List<Entry> others = new ArrayList<>();
		for (Entry o : all()) {
			if (o == e || rejected.contains(o.id) || e.imported.contains(o.id)) continue;
			if (o.legacy ? o.id.equals(oldId) : e.server.equals(o.server)) others.add(o);
		}
		probe = new MapProbe(e, others, dim, seed, oldId, rejected);
		if (!e.fresh) save();
	}

	/** Карта действительно пишется на диск — пора в список. */
	static void registerLive() {
		if (live == null || !live.fresh) return;
		live.fresh = false;
		entries.add(live);
		save();
	}

	/** Имя папки этого места в прошлых версиях. */
	public static String oldId() {
		return probe == null ? null : probe.oldId;
	}

	private static void rememberPos(Minecraft mc) {
		String dim = MapStorage.live().dimension();
		if (live == null || dim == null || mc.player == null || mc.level != level) return;
		live.pos.put(dim, new int[]{mc.player.getBlockX(), mc.player.getBlockZ(), MapDepth.current()});
		live.last = System.currentTimeMillis();
	}

	static void autosave(Minecraft mc) {
		rememberPos(mc);
		if (live != null && !live.fresh) save();
	}

	static void leave() {
		if (level == null && live == null) return;
		MapStorage.live().closeFiles();
		if (live != null) {
			live.last = System.currentTimeMillis();
			if (!live.fresh) save();
		}
		live = null;
		level = null;
		probe = null;
	}

	// ------------------------------------------------------------------ решения после сверки рельефа

	/** Отпечаток новый, а рельеф знакомый: сервер меняет отпечаток, это прежний мир. */
	static void adopt(Minecraft mc, Entry known, MapProbe from) {
		Entry was = live;
		if (!known.seeds.contains(from.seed)) known.seeds.add(from.seed);
		while (known.seeds.size() > 40) known.seeds.remove(0);
		// сливать и удалять можно только черновик этого захода, но никак не другую карту
		boolean draft = was != null && from.fresh;
		if (was != null && !draft) MapStorage.live().erase(from.written);
		boolean marks = draft && (!Waypoints.get().all().isEmpty() || !Zones.get().all().isEmpty());
		if (draft && was.fresh) MapStorage.live().drop();
		boolean written = draft && !was.fresh;
		open(mc, known, from.dim, from.seed, from.oldId, from.rejected);
		probe.settle();
		MapScanner.rescan();
		if (written || marks) {
			merge(was);
			live.imported.remove(was.id);
			delete(was);
		}
		AuroraHud.LOGGER.info("Карта: узнал мир «{}» по рельефу", known.title);
	}

	/** Отпечаток прежний, а рельеф чужой: другой мир за тем же адресом или сервер сделал вайп. */
	static void split(Minecraft mc, MapProbe from) {
		Entry was = live;
		List<String> no = new ArrayList<>(from.rejected);
		no.add(was.id);
		// участки, которые успели дописать в чужую карту, убираем
		MapStorage.live().erase(from.written);
		AuroraHud.LOGGER.info("Карта: рельеф не совпал с «{}», веду отдельную карту", was.title);
		String base = was.title.replaceAll(" · мир \\d+$", "");
		open(mc, fresh(was.server, base, from.seed), from.dim, from.seed, from.oldId, no);
		MapScanner.rescan();
	}

	// ------------------------------------------------------------------ действия из списка

	/** Перенести карту, метки и зоны из src в текущий мир. Уже записанное здесь не затирается. */
	public static void merge(Entry src) {
		if (live == null || src == null || src.id.equals(live.id)) return;
		registerLive();
		if (!live.imported.contains(src.id)) live.imported.add(src.id);
		MapStorage.live().importFrom(src.id);
		for (Waypoint w : new Waypoints().read(src.id)) {
			boolean has = Waypoints.get().all().stream().anyMatch(o -> o.x == w.x && o.z == w.z && o.name.equals(w.name) && o.dimension.equals(w.dimension));
			if (!has) Waypoints.get().add(w);
		}
		for (Zone z : new Zones().read(src.id)) {
			boolean has = Zones.get().all().stream().anyMatch(o -> o.x1 == z.x1 && o.z1 == z.z1 && o.x2 == z.x2 && o.z2 == z.z2 && o.dimension.equals(z.dimension));
			if (!has) Zones.get().add(z);
		}
		for (String f : new String[]{"storage.json", "build.json"}) {
			try {
				Path a = root().resolve(src.id).resolve(f), b = root().resolve(live.id).resolve(f);
				if (Files.exists(a) && !Files.exists(b)) {
					Files.createDirectories(b.getParent());
					Files.copy(a, b);
				}
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не удалось перенести {}", f, e);
			}
		}
		kz.alish.aurorahud.sort.StorageData.reload();
		kz.alish.aurorahud.schem.BuildFx.reloadPlacement();
		save();
	}

	public static void rename(Entry e, String title) {
		if (title.isBlank()) return;
		e.title = title.trim();
		if (!e.fresh) save();
	}

	/** Удалить карту вместе с папкой. Текущую — нельзя. */
	public static void delete(Entry e) {
		if (e == live) return;
		entries.remove(e);
		save();
		MapStorage.deleteFolder(root().resolve(e.id));
	}

	/** Старая карта этого места, которую ещё не переносили. */
	public static Entry pendingLegacy() {
		if (probe == null || live == null || probe.oldId == null) return null;
		for (Entry e : entries) if (e.legacy && e.id.equals(probe.oldId) && !live.imported.contains(e.id)) return e;
		return null;
	}

	/** Измерения, для которых есть записанные участки. */
	public static List<String> dimensions(Entry e) {
		List<String> l = new ArrayList<>();
		Path dir = root().resolve(e.id);
		if (!Files.isDirectory(dir)) return l;
		try (var s = Files.list(dir)) {
			for (Path p : s.filter(Files::isDirectory).toList()) l.add(p.getFileName().toString().replaceFirst("_", ":"));
		} catch (Exception ignored) {
			// папку могли удалить руками
		}
		l.sort(Comparator.comparingInt(d -> d.equals("minecraft:overworld") ? 0 : d.equals("minecraft:the_nether") ? 1 : d.equals("minecraft:the_end") ? 2 : 3));
		return l;
	}

	public static String dimensionName(String d) {
		return switch (d == null ? "" : d) {
			case "minecraft:overworld" -> "Верхний мир";
			case "minecraft:the_nether" -> "Незер";
			case "minecraft:the_end" -> "Энд";
			default -> d == null ? "" : d.replaceFirst("^minecraft:", "");
		};
	}
}
