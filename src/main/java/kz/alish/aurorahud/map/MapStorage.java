package kz.alish.aurorahud.map;

import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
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
	private String worldId, dimension;
	private Path folder;
	private long lastSave = System.currentTimeMillis();

	public static MapStorage get() {
		return INSTANCE;
	}

	private static long key(int rx, int rz) {
		return ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
	}

	public static String worldId(Minecraft mc) {
		String raw;
		if (mc.getSingleplayerServer() != null) raw = "sp_" + mc.getSingleplayerServer().getWorldData().getLevelName();
		else if (mc.getCurrentServer() != null) raw = "mp_" + mc.getCurrentServer().ip;
		else raw = "unknown";
		return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
	}

	public String worldId() {
		return worldId;
	}

	public String dimension() {
		return dimension;
	}

	/** Вызывать каждый тик: следит за сменой мира/измерения и периодически сохраняет. */
	public void tick(Minecraft mc) {
		if (mc.level == null) {
			if (worldId != null) close();
			return;
		}
		String w = worldId(mc);
		String d = mc.level.dimension().identifier().toString();
		if (!w.equals(worldId) || !d.equals(dimension)) {
			close();
			worldId = w;
			dimension = d;
			folder = HudManager.get().dataDir().resolve("maps").resolve(w).resolve(d.replace(':', '_'));
			Waypoints.get().load(w);
			MapPalette.get().load(w);
		}
		if (System.currentTimeMillis() - lastSave > 30_000) {
			saveDirty();
			lastSave = System.currentTimeMillis();
		}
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
		return folder != null && Files.exists(file(rx, rz));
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
			boolean repaired = false;
			int[] inf = new int[MapRegion.SIZE * MapRegion.SIZE];
			if (Files.exists(f)) {
				try (InputStream in = Files.newInputStream(f);
					 DataInputStream din = new DataInputStream(new java.io.BufferedInputStream(new GZIPInputStream(in), 65536))) {
					int first = din.readInt();
					if (first == MAGIC3) {
						for (int i = 0; i < c.length; i++) c[i] = din.readInt();
						for (int i = 0; i < inf.length; i++) inf[i] = din.readInt();
						repaired = true;
					} else if (first == MAGIC) {
						for (int i = 0; i < c.length; i++) c[i] = din.readInt();
						for (int i = 0; i < inf.length; i++) inf[i] = din.readInt();
					} else {
						// старый формат: только цвета
						c[0] = first;
						for (int i = 1; i < c.length; i++) c[i] = din.readInt();
					}
				} catch (Exception e) {
					AuroraHud.LOGGER.warn("Регион карты {} повреждён, начинаю заново", f.getFileName());
				}
			}
			boolean fixedNow = false;
			if (!repaired && Files.exists(f)) {
				try {
					fixedNow = MapRepair.fix(c, inf);
				} catch (Exception ignored) {
				}
			}
			r.info = inf;
			r.colors = c;
			if (fixedNow) r.dirty = true;
			r.texDirty = true;
		});
	}

	public void saveDirty() {
		if (folder == null) return;
		Path dir = folder;
		for (MapRegion r : regions.values()) {
			if (!r.dirty || r.colors == null) continue;
			r.dirty = false;
			int[] snapshot = r.colors.clone();
			int[] info = r.info == null ? new int[snapshot.length] : r.info.clone();
			Path f = dir.resolve("r." + r.rx + "." + r.rz + ".bin");
			IO.execute(() -> write(f, snapshot, info));
		}
		MapPalette.get().save();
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

	/** Сохранить всё и выгрузить (выход из мира, смена измерения). */
	public void close() {
		saveDirty();
		Waypoints.get().save();
		for (MapRegion r : regions.values()) r.release();
		regions.clear();
		worldId = null;
		dimension = null;
		folder = null;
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
