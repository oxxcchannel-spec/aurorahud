package kz.alish.aurorahud.map;

import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Все исследованные регионы текущего мира и измерения; загрузка и сохранение на диск в фоне. */
public final class MapStorage {
	private static final MapStorage INSTANCE = new MapStorage();
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Aurora-Map-IO");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});

	/** «ARM2»: новый формат региона — цвета + данные о блоке/биоме/высоте. */
	private static final int MAGIC = 0x41524D32;
	/** «ARM3»: то же, но уже прошедшее починку {@link MapRepair}. */
	private static final int MAGIC3 = 0x41524D33;
	private final Map<Long, MapRegion> regions = new HashMap<>();
	/** Какие регионы лежат на диске; null — ещё не смотрели. */
	private volatile java.util.Set<Long> disk;
	private String worldId, dimension;
	private Path folder;
	private long lastSave = System.currentTimeMillis();

	/** Чужая карта, пока её рассматривают. */
	static MapStorage shown;
	private final MapPalette palette;
	private final boolean readOnly;

	private MapStorage() {
		palette = MapPalette.live();
		readOnly = false;
	}

	private MapStorage(String id, String dim) {
		palette = new MapPalette();
		palette.load(id);
		readOnly = true;
		worldId = id;
		dimension = dim;
		folder = MapWorlds.root().resolve(id).resolve(dim.replace(':', '_'));
	}

	public static MapStorage get() {
		return shown != null ? shown : INSTANCE;
	}

	static MapStorage live() {
		return INSTANCE;
	}

	/** Другая карта только для чтения. */
	static MapStorage reader(String id, String dim) {
		return new MapStorage(id, dim);
	}

	MapPalette palette() {
		return palette;
	}

	private static long key(int rx, int rz) {
		return ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
	}

	/** Папка текущего мира. Метки, склад и стройка лежат там же. */
	public static String worldId(Minecraft mc) {
		return MapWorlds.currentId();
	}

	/** В папку мира сейчас что-то запишут — внести его в список карт. */
	public static void register() {
		MapWorlds.registerLive();
	}

	public String worldId() {
		return worldId;
	}

	public String dimension() {
		return dimension;
	}

	/** Вызывать каждый тик: следит за сменой мира и периодически сохраняет. */
	public void tick(Minecraft mc) {
		MapWorlds.tick(mc);
		if (worldId == null) return;
		if (System.currentTimeMillis() - lastSave > 30_000) {
			saveDirty();
			MapWorlds.autosave(mc);
			lastSave = System.currentTimeMillis();
		}
	}

	void open(String id, String dim) {
		closeFiles();
		worldId = id;
		dimension = dim;
		folder = MapWorlds.root().resolve(id).resolve(dim.replace(':', '_'));
		disk = null;
		lastSave = System.currentTimeMillis();
		Waypoints.live().load(id);
		palette.load(id);
	}

	/** Регион по координатам блока (создаётся и грузится при первом обращении). */
	public MapRegion region(int rx, int rz, boolean create) {
		if (folder == null) return null;
		long k = key(rx, rz);
		MapRegion r = regions.get(k);
		if (r == null && create) {
			r = new MapRegion(rx, rz);
			regions.put(k, r);
			load(r);
		}
		if (r != null) r.lastUsed = System.currentTimeMillis();
		return r;
	}

	/** Есть ли файл региона на диске (чтобы большая карта знала, что грузить). */
	public boolean existsOnDisk(int rx, int rz) {
		if (folder == null) return false;
		java.util.Set<Long> d = disk;
		if (d == null) {
			d = java.util.concurrent.ConcurrentHashMap.newKeySet();
			for (int[] r : regionsOnDisk()) d.add(key(r[0], r[1]));
			disk = d;
		}
		return d.contains(key(rx, rz));
	}

	public List<int[]> regionsOnDisk() {
		List<int[]> l = new ArrayList<>();
		if (folder == null || !Files.isDirectory(folder)) return l;
		try (var s = Files.list(folder)) {
			s.forEach(p -> {
				String n = p.getFileName().toString();
				if (n.startsWith("r.") && n.endsWith(".bin")) {
					String[] parts = n.substring(2, n.length() - 4).split("\\.");
					try {
						l.add(new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])});
					} catch (Exception ignored) {
					}
				}
			});
		} catch (IOException ignored) {
		}
		return l;
	}

	private Path file(int rx, int rz) {
		return folder.resolve("r." + rx + "." + rz + ".bin");
	}

	private void load(MapRegion r) {
		Path f = file(r.rx, r.rz);
		IO.execute(() -> {
			int[] c = new int[MapRegion.SIZE * MapRegion.SIZE];
			int[] inf = new int[MapRegion.SIZE * MapRegion.SIZE];
			boolean fixedNow = read(f, c, inf, palette);
			r.info = inf;
			r.colors = c;
			if (fixedNow) r.dirty = true;
			r.texDirty = true;
		});
	}

	/** true — файл старого формата, цвета поправлены и его стоит пересохранить. */
	private static boolean read(Path f, int[] c, int[] inf, MapPalette pal) {
		if (!Files.exists(f)) return false;
		boolean repaired = false;
		try (InputStream in = Files.newInputStream(f);
			 DataInputStream din = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(in), 65536))) {
			int first = din.readInt();
			if (first == MAGIC3 || first == MAGIC) {
				for (int i = 0; i < c.length; i++) c[i] = din.readInt();
				for (int i = 0; i < inf.length; i++) inf[i] = din.readInt();
				repaired = first == MAGIC3;
			} else {
				// старый формат: только цвета
				c[0] = first;
				for (int i = 1; i < c.length; i++) c[i] = din.readInt();
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Регион карты {} повреждён, начинаю заново", f.getFileName());
		}
		if (repaired) return false;
		try {
			return MapRepair.fix(c, inf, pal);
		} catch (Exception e) {
			return false;
		}
	}

	public void saveDirty() {
		if (folder == null || readOnly) return;
		Path dir = folder;
		for (MapRegion r : regions.values()) {
			if (!r.dirty || r.colors == null) continue;
			MapWorlds.registerLive();
			r.dirty = false;
			int[] snapshot = r.colors.clone();
			int[] info = r.info == null ? new int[snapshot.length] : r.info.clone();
			Path f = dir.resolve("r." + r.rx + "." + r.rz + ".bin");
			IO.execute(() -> write(f, snapshot, info));
			if (disk != null) disk.add(key(r.rx, r.rz));
		}
		palette.save();
	}

	/** Перерисовать всё (сменились настройки цвета). */
	/** Стереть участки, записанные старой версией (без данных о блоке/биоме): их цвета неверные. Возвращает число пикселей. */
	public int eraseOld() {
		int n = 0;
		for (MapRegion r : regions.values()) {
			if (!r.loaded()) continue;
			int[] c = r.colors, inf = r.info;
			if (c == null) continue;
			boolean changed = false;
			for (int i = 0; i < c.length; i++) {
				if (c[i] != 0 && (inf == null || inf[i] == 0)) {
					c[i] = 0;
					n++;
					changed = true;
				}
			}
			if (changed) {
				r.dirty = true;
				r.texDirty = true;
			}
		}
		return n;
	}

	public void markAllForRescan() {
		for (MapRegion r : regions.values()) r.texDirty = true;
	}

	private static void write(Path f, int[] c, int[] info) {
		try {
			Files.createDirectories(f.getParent());
			Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
			try (OutputStream out = Files.newOutputStream(tmp);
				 DataOutputStream dout = new DataOutputStream(new java.io.BufferedOutputStream(new GZIPOutputStream(out), 65536))) {
				dout.writeInt(MAGIC3);
				for (int v : c) dout.writeInt(v);
				for (int v : info) dout.writeInt(v);
			}
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			AuroraHud.LOGGER.error("Не удалось сохранить карту", e);
		}
	}

	/** Выход из мира. */
	public void close() {
		MapWorlds.leave();
	}

	/** Сохранить всё и выгрузить (выход из мира, смена измерения). */
	void closeFiles() {
		saveDirty();
		if (!readOnly) Waypoints.live().save();
		release();
		worldId = null;
		dimension = null;
		folder = null;
	}

	/** Выгрузить, не сохраняя. */
	void drop() {
		for (MapRegion r : regions.values()) r.dirty = false;
		palette.drop();
	}

	void erase(java.util.Set<Long> chunks) {
		for (long k : chunks) {
			int cx = (int) (k >> 32), cz = (int) k;
			MapRegion r = region(cx >> 5, cz >> 5, false);
			if (r == null || !r.loaded()) continue;
			for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
				r.set(((cx & 31) << 4) + x, ((cz & 31) << 4) + z, 0);
				r.setInfo(((cx & 31) << 4) + x, ((cz & 31) << 4) + z, 0);
			}
		}
	}

	void release() {
		for (MapRegion r : regions.values()) r.release();
		regions.clear();
	}

	/** Дождаться записи на диск: игра закрывается. */
	public static void shutdown() {
		INSTANCE.close();
		IO.shutdown();
		try {
			if (!IO.awaitTermination(15, java.util.concurrent.TimeUnit.SECONDS)) AuroraHud.LOGGER.warn("Карта не успела сохраниться полностью");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	static void deleteFolder(Path dir) {
		IO.execute(() -> {
			if (!dir.normalize().startsWith(MapWorlds.root().normalize()) || dir.normalize().equals(MapWorlds.root().normalize())) return;
			try (var s = Files.walk(dir)) {
				for (Path p : s.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
			} catch (IOException e) {
				AuroraHud.LOGGER.warn("Не удалось удалить карту {}", dir.getFileName(), e);
			}
		});
	}

	/** Дописать участки другой карты туда, где у нас пусто. Номера блоков и биомов у карт свои, поэтому переводим. */
	void importFrom(String id) {
		if (worldId == null) return;
		saveDirty();
		MapPalette from = new MapPalette();
		from.load(id);
		int[] blocks = palette.translateBlocks(from), biomes = palette.translateBiomes(from);
		palette.save();
		Path src = MapWorlds.root().resolve(id), dst = MapWorlds.root().resolve(worldId);
		String here = folder.getFileName().toString();
		Map<Long, MapRegion> open = new HashMap<>(regions);
		IO.execute(() -> {
			if (!Files.isDirectory(src)) return;
			try (var dims = Files.list(src)) {
				for (Path d : dims.filter(Files::isDirectory).toList()) {
					String name = d.getFileName().toString();
					try (var files = Files.list(d)) {
						for (Path f : files.filter(p -> p.getFileName().toString().endsWith(".bin")).toList())
							importRegion(f, dst.resolve(name), name.equals(here) ? open : Map.of(), from, blocks, biomes);
					}
				}
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не всё удалось перенести из старой карты", e);
			}
			disk = null;
		});
	}

	private void importRegion(Path f, Path dir, Map<Long, MapRegion> open, MapPalette from, int[] blocks, int[] biomes) {
		String[] p = f.getFileName().toString().split("\\.");
		int rx = Integer.parseInt(p[1]), rz = Integer.parseInt(p[2]);
		int[] c = new int[MapRegion.SIZE * MapRegion.SIZE], inf = new int[c.length];
		read(f, c, inf, from);
		for (int i = 0; i < inf.length; i++) {
			int v = inf[i];
			if (v != 0) inf[i] = blocks[MapPalette.blockOf(v)] | biomes[MapPalette.biomeOf(v)] << 12 | (v >>> 22) << 22;
		}
		MapRegion r = open.get(key(rx, rz));
		if (r != null && r.loaded() && r.info != null) {
			fill(r.colors, r.info, c, inf);
			r.dirty = true;
			r.texDirty = true;
			return;
		}
		int[] c2 = new int[c.length], inf2 = new int[c.length];
		Path to = dir.resolve(f.getFileName().toString());
		read(to, c2, inf2, palette);
		fill(c2, inf2, c, inf);
		write(to, c2, inf2);
	}

	private static void fill(int[] c, int[] inf, int[] c2, int[] inf2) {
		for (int i = 0; i < c.length; i++) {
			if (c[i] != 0 || c2[i] == 0) continue;
			c[i] = c2[i];
			inf[i] = inf2[i];
		}
	}

	/** Выгрузить давно не используемые далёкие регионы, чтобы не копить память. */
	public void trim(int keepAroundRx, int keepAroundRz, int maxLoaded) {
		if (regions.size() <= maxLoaded) return;
		long now = System.currentTimeMillis();
		List<Long> drop = new ArrayList<>();
		for (Map.Entry<Long, MapRegion> e : regions.entrySet()) {
			MapRegion r = e.getValue();
			if (Math.abs(r.rx - keepAroundRx) <= 1 && Math.abs(r.rz - keepAroundRz) <= 1) continue;
			if (now - r.lastUsed > 20_000 && !r.dirty) drop.add(e.getKey());
		}
		for (Long k : drop) {
			MapRegion r = regions.remove(k);
			if (r != null) r.release();
		}
	}
}
