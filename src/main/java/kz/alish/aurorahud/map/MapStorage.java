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
	/** Участок карты: слой глубины и номер региона. */
	record Key(int layer, int rx, int rz) {
	}

	private final Map<Key, MapRegion> regions = new HashMap<>();
	/** Какие регионы лежат на диске; null — ещё не смотрели. */
	private volatile java.util.Set<Key> disk;
	private String worldId, dimension;
	private Path folder;
	private boolean ceiling;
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
		splitOld(dim, false);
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

	void open(String id, String dim, boolean ceiling) {
		closeFiles();
		worldId = id;
		dimension = dim;
		folder = MapWorlds.root().resolve(id).resolve(dim.replace(':', '_'));
		disk = null;
		this.ceiling = ceiling;
		splitOld(dim, ceiling);
		lastSave = System.currentTimeMillis();
		Waypoints.live().load(id);
		palette.load(id);
	}

	public MapRegion region(int rx, int rz, boolean create) {
		return region(MapDepth.SURFACE, rx, rz, create);
	}

	/** Регион слоя (создаётся и грузится при первом обращении). */
	public MapRegion region(int layer, int rx, int rz, boolean create) {
		if (folder == null) return null;
		Key k = new Key(layer, rx, rz);
		MapRegion r = regions.get(k);
		if (r == null && create) {
			r = new MapRegion(layer, rx, rz);
			regions.put(k, r);
			load(r);
		}
		if (r != null) r.lastUsed = System.currentTimeMillis();
		return r;
	}

	private java.util.Set<Key> disk() {
		java.util.Set<Key> d = disk;
		if (d == null) {
			d = java.util.concurrent.ConcurrentHashMap.newKeySet();
			for (Path p : files(folder)) {
				Key k = keyOf(p);
				if (k != null) d.add(k);
			}
			disk = d;
		}
		return d;
	}

	/** Есть ли файл региона на диске (чтобы большая карта знала, что грузить). */
	public boolean existsOnDisk(int layer, int rx, int rz) {
		return folder != null && disk().contains(new Key(layer, rx, rz));
	}

	public List<int[]> regionsOnDisk(int layer) {
		List<int[]> l = new ArrayList<>();
		if (folder != null) for (Key k : disk()) if (k.layer == layer) l.add(new int[]{k.rx, k.rz});
		return l;
	}

	/** Слои, где что-то записано: сверху вниз, поверхность первой. */
	public List<Integer> layers() {
		java.util.TreeSet<Integer> s = new java.util.TreeSet<>();
		if (folder != null) for (Key k : disk()) s.add(k.layer);
		for (MapRegion r : regions.values()) if (r.dirty) s.add(r.layer);
		List<Integer> l = new ArrayList<>(s.descendingSet());
		if (l.remove((Integer) MapDepth.SURFACE)) l.add(0, MapDepth.SURFACE);
		return l;
	}

	/** Файлы регионов измерения: поверхность лежит в самой папке, слои — в «y…». */
	private static List<Path> files(Path dim) {
		List<Path> l = new ArrayList<>();
		if (!Files.isDirectory(dim)) return l;
		try (var s = Files.walk(dim, 2)) {
			s.filter(p -> keyOf(p) != null && (p.getParent().equals(dim) || p.getParent().getFileName().toString().startsWith("y"))).forEach(l::add);
		} catch (IOException | java.io.UncheckedIOException e) {
			AuroraHud.LOGGER.warn("Не удалось прочитать папку карты", e);
		}
		return l;
	}

	private static Key keyOf(Path f) {
		String n = f.getFileName().toString(), dir = f.getParent().getFileName().toString();
		if (!n.startsWith("r.") || !n.endsWith(".bin")) return null;
		String[] p = n.split("\\.");
		try {
			int layer = dir.matches("y-?\\d+") ? Integer.parseInt(dir.substring(1)) / 16 : MapDepth.SURFACE;
			return new Key(layer, Integer.parseInt(p[1]), Integer.parseInt(p[2]));
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static Path file(Path dim, Key k) {
		return (k.layer == MapDepth.SURFACE ? dim : dim.resolve("y" + k.layer * 16)).resolve("r." + k.rx + "." + k.rz + ".bin");
	}

	private static final String MARK = "layers.v1";

	/** До версии 2.3 все высоты Незера писались в одну карту. Раскладываем её по слоям: высота каждого пикселя известна. */
	private void splitOld(String dim, boolean ceiling) {
		if (!ceiling && !MapDepth.nether(dim)) return;
		Path dir = folder;
		IO.execute(() -> {
			if (split(dir)) disk = null;
		});
	}

	private static boolean split(Path dir) {
		if (!Files.isDirectory(dir) || Files.exists(dir.resolve(MARK))) return false;
		boolean any = false;
		int size = MapRegion.SIZE * MapRegion.SIZE;
		try {
			for (Path f : files(dir)) {
				if (!f.getParent().equals(dir)) continue;
				Key k = keyOf(f);
				int[] c = new int[size], inf = new int[size];
				if (!readRaw(f, c, inf)) continue;
				Map<Integer, int[][]> out = new HashMap<>();
				for (int i = 0; i < size; i++) {
					int y = MapPalette.heightOf(inf[i]);
					if (c[i] == 0 || y == Integer.MIN_VALUE) continue;
					int layer = y >= 126 ? MapDepth.SURFACE : MapDepth.of(y + 1);
					int[][] o = out.computeIfAbsent(layer, l -> new int[2][size]);
					o[0][i] = c[i];
					o[1][i] = inf[i];
				}
				// исходник остаётся в папке old
				Path keep = dir.resolve("old").resolve(f.getFileName().toString());
				Files.createDirectories(keep.getParent());
				if (!Files.exists(keep)) Files.copy(f, keep);
				boolean ok = true;
				for (var e : out.entrySet()) {
					if (e.getKey() == MapDepth.SURFACE) continue;
					Path to = file(dir, new Key(e.getKey(), k.rx, k.rz));
					int[] c2 = new int[size], inf2 = new int[size];
					if (Files.exists(to)) readRaw(to, c2, inf2);
					fill(c2, inf2, e.getValue()[0], e.getValue()[1]);
					ok &= write(to, c2, inf2);
				}
				if (!ok) return any;
				int[][] roof = out.get(MapDepth.SURFACE);
				if (roof == null) Files.delete(f);
				else write(f, roof[0], roof[1]);
				any = true;
			}
			Files.writeString(dir.resolve(MARK), "");
		} catch (IOException e) {
			AuroraHud.LOGGER.warn("Не удалось разложить карту по глубине", e);
		}
		return any;
	}

	private void load(MapRegion r) {
		Path f = file(folder, new Key(r.layer, r.rx, r.rz));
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

	/** Прочитать файл новых форматов как есть. false — старый формат без высот или повреждён. */
	private static boolean readRaw(Path f, int[] c, int[] inf) {
		try (DataInputStream din = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(Files.newInputStream(f)), 65536))) {
			int first = din.readInt();
			if (first != MAGIC && first != MAGIC3) return false;
			for (int i = 0; i < c.length; i++) c[i] = din.readInt();
			for (int i = 0; i < inf.length; i++) inf[i] = din.readInt();
			return true;
		} catch (Exception e) {
			return false;
		}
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
			Key k = new Key(r.layer, r.rx, r.rz);
			boolean mark = MapDepth.nether(dimension) || ceiling;
			IO.execute(() -> {
				write(file(dir, k), snapshot, info);
				if (mark) mark(dir);
			});
			java.util.Set<Key> d = disk;
			if (d != null) d.add(k);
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

	/** Эта папка уже разложена по слоям. */
	private static void mark(Path dir) {
		try {
			if (!Files.exists(dir.resolve(MARK))) Files.writeString(dir.resolve(MARK), "");
		} catch (IOException ignored) {
			// в худшем случае проверим папку ещё раз
		}
	}

	private static boolean write(Path f, int[] c, int[] info) {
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
			return true;
		} catch (IOException e) {
			AuroraHud.LOGGER.error("Не удалось сохранить карту", e);
			return false;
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

	/** Ключ — слой и номер чанка. */
	void erase(java.util.Set<Key> chunks) {
		for (Key k : chunks) {
			int cx = k.rx, cz = k.rz;
			MapRegion r = region(k.layer, cx >> 5, cz >> 5, false);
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
		Map<Key, MapRegion> open = new HashMap<>(regions);
		IO.execute(() -> {
			if (!Files.isDirectory(src)) return;
			try (var dims = Files.list(src)) {
				for (Path d : dims.filter(Files::isDirectory).toList()) {
					String name = d.getFileName().toString();
					if (MapDepth.nether(name)) {
						split(d);
						split(dst.resolve(name));
					}
					for (Path f : files(d)) importRegion(f, dst.resolve(name), name.equals(here) ? open : Map.of(), from, blocks, biomes);
					if (MapDepth.nether(name) && Files.isDirectory(dst.resolve(name))) mark(dst.resolve(name));
				}
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Не всё удалось перенести из старой карты", e);
			}
			disk = null;
		});
	}

	private void importRegion(Path f, Path dir, Map<Key, MapRegion> open, MapPalette from, int[] blocks, int[] biomes) {
		Key k = keyOf(f);
		int[] c = new int[MapRegion.SIZE * MapRegion.SIZE], inf = new int[c.length];
		read(f, c, inf, from);
		for (int i = 0; i < inf.length; i++) {
			int v = inf[i];
			if (v != 0) inf[i] = blocks[MapPalette.blockOf(v)] | biomes[MapPalette.biomeOf(v)] << 12 | (v >>> 22) << 22;
		}
		MapRegion r = open.get(k);
		if (r != null && r.loaded() && r.info != null) {
			fill(r.colors, r.info, c, inf);
			r.dirty = true;
			r.texDirty = true;
			return;
		}
		int[] c2 = new int[c.length], inf2 = new int[c.length];
		Path to = file(dir, k);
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
		List<Key> drop = new ArrayList<>();
		for (Map.Entry<Key, MapRegion> e : regions.entrySet()) {
			MapRegion r = e.getValue();
			if (r.layer == MapDepth.current() && Math.abs(r.rx - keepAroundRx) <= 1 && Math.abs(r.rz - keepAroundRz) <= 1) continue;
			if (now - r.lastUsed > 20_000 && !r.dirty) drop.add(e.getKey());
		}
		for (Key k : drop) {
			MapRegion r = regions.remove(k);
			if (r != null) r.release();
		}
	}
}
