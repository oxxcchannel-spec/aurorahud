package kz.alish.aurorahud.map;

import java.util.List;

/** Карта другого мира, открытая для просмотра. Запись в текущую карту при этом не прерывается. */
public final class MapView {
	public final MapWorlds.Entry entry;
	public final String dim;
	private final MapStorage storage;
	private final Waypoints waypoints = new Waypoints();
	private final Zones zones = new Zones();

	public MapView(MapWorlds.Entry entry, String dim) {
		this.entry = entry;
		this.dim = dim;
		// своя карта в другом измерении: последние шаги могли ещё не попасть на диск
		if (entry == MapWorlds.live()) MapStorage.live().saveDirty();
		storage = MapStorage.reader(entry.id, dim);
		waypoints.read(entry.id);
		zones.read(entry.id);
	}

	/** Пока идёт отрисовка, карта, палитра, метки и зоны берутся отсюда. */
	public void push() {
		MapStorage.shown = storage;
		MapPalette.shown = storage.palette();
		Waypoints.shown = waypoints;
		Zones.shown = zones;
	}

	public static void pop() {
		MapStorage.shown = null;
		MapPalette.shown = null;
		Waypoints.shown = null;
		Zones.shown = null;
	}

	public void close() {
		storage.release();
	}

	/** Середина записанного в ближайшем к центру регионе; null — ещё не загружен. */
	public double[] filled(int layer) {
		double[] c = center();
		MapRegion r = storage.region(layer, (int) Math.floor(c[0] / 512), (int) Math.floor(c[1] / 512), true);
		int[] px = r == null ? null : r.colors;
		if (px == null) return null;
		long n = 0, sx = 0, sz = 0;
		for (int i = 0; i < px.length; i++) if (px[i] != 0) {
			n++;
			sx += i & 511;
			sz += i >> 9;
		}
		return n == 0 ? c : new double[]{r.rx * 512 + sx / (double) n, r.rz * 512 + sz / (double) n};
	}

	/** С какого слоя начать: где был игрок, иначе самый заполненный. */
	public int layer() {
		int[] p = entry.pos.get(dim);
		List<Integer> l = storage.layers();
		if (p != null && p.length > 2 && l.contains(p[2])) return p[2];
		int best = MapDepth.SURFACE, n = 0;
		for (int k : l) {
			int c = storage.regionsOnDisk(k).size();
			if (k == MapDepth.SURFACE && !MapDepth.nether(dim)) return k;
			if (c > n) {
				n = c;
				best = k;
			}
		}
		return best;
	}

	/** Куда навести камеру: где был игрок, иначе середина записанного. */
	public double[] center() {
		int[] p = entry.pos.get(dim);
		if (p != null) return new double[]{p[0], p[1]};
		List<int[]> l = storage.regionsOnDisk(layer());
		if (l.isEmpty()) return new double[]{0, 0};
		double x = 0, z = 0;
		for (int[] r : l) {
			x += r[0] * 512 + 256;
			z += r[1] * 512 + 256;
		}
		x /= l.size();
		z /= l.size();
		int[] best = l.getFirst();
		for (int[] r : l) if (Math.hypot(r[0] * 512 + 256 - x, r[1] * 512 + 256 - z) < Math.hypot(best[0] * 512 + 256 - x, best[1] * 512 + 256 - z)) best = r;
		return new double[]{best[0] * 512 + 256, best[1] * 512 + 256};
	}
}
