package kz.alish.aurorahud.map;

import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Сверка рельефа после входа в мир. Пока нет уверенности, что мир тот самый, уже записанные участки не перезаписываются.
 * Чанк сравнивается по столбцам: высота и верхний блок.
 */
final class MapProbe {
	private static final int ENOUGH = 6, CONFLICT = 8;

	private static final class Sample {
		final int layer, cx, cz;
		final int[] info;
		final String[] names;

		Sample(int layer, int cx, int cz, int[] info, MapPalette pal) {
			this.layer = layer;
			this.cx = cx;
			this.cz = cz;
			this.info = info;
			names = new String[256];
			for (int i = 0; i < 256; i++) names[i] = pal.blockId(MapPalette.blockOf(info[i]));
		}
	}

	private static final class Candidate {
		final MapWorlds.Entry e;
		final MapStorage st;
		final ArrayDeque<Sample> queue = new ArrayDeque<>();
		int same, other;

		Candidate(MapWorlds.Entry e, String dim) {
			this.e = e;
			st = MapStorage.reader(e.id, dim);
		}

		boolean fits() {
			return same >= ENOUGH && same >= 0.7 * (same + other);
		}

		boolean out() {
			return other >= CONFLICT && same < 0.3 * (same + other);
		}
	}

	final MapWorlds.Entry entry;
	final String dim, oldId;
	final long seed, started = System.currentTimeMillis();
	final List<String> rejected;
	private final List<Candidate> others = new ArrayList<>();
	private final Map<MapStorage.Key, Sample> samples = new HashMap<>();
	/** Карта начата в этот заход: мир показался незнакомым. */
	final boolean fresh;
	/** Что записано до уверенности: если мир окажется чужим, это сотрут. */
	final java.util.Set<MapStorage.Key> written = new java.util.HashSet<>();
	private int same, other;
	private long heldSince;
	private boolean settled;

	MapProbe(MapWorlds.Entry entry, List<MapWorlds.Entry> others, String dim, long seed, String oldId, List<String> rejected) {
		this.entry = entry;
		this.dim = dim;
		this.seed = seed;
		this.oldId = oldId;
		this.rejected = rejected;
		this.fresh = entry.fresh;
		for (MapWorlds.Entry e : others) this.others.add(new Candidate(e, dim));
		settled = fresh && this.others.isEmpty();
	}

	void settle() {
		settled = true;
		samples.clear();
		others.clear();
		written.clear();
	}

	boolean settled() {
		return settled;
	}

	/** Новый снимок чанка. false — этот участок пока не перезаписывать. */
	boolean offer(int layer, int cx, int cz, int[] info, MapRegion region, MapPalette pal) {
		if (settled) return true;
		MapStorage.Key k = new MapStorage.Key(layer, cx, cz);
		Sample s = samples.get(k);
		boolean first = s == null;
		if (first) {
			s = new Sample(layer, cx, cz, info.clone(), pal);
			if (samples.size() < 400) samples.put(k, s);
			for (Candidate c : others) c.queue.add(s);
		}
		if (fresh) return true;
		if (written.contains(k)) return true;
		int[] had = chunk(region, cx, cz);
		if (had == null) {
			written.add(k);
			return true;
		}
		if (first) {
			int v = vote(s, had, pal);
			if (v > 0) same++;
			else if (v < 0) other++;
			if (heldSince == 0) heldSince = System.currentTimeMillis();
		}
		return false;
	}

	private static int[] chunk(MapRegion r, int cx, int cz) {
		int[] inf = r.info;
		if (inf == null) return null;
		int bx = (cx & 31) << 4, bz = (cz & 31) << 4, n = 0;
		int[] out = new int[256];
		for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
			int v = inf[(bz + z) * MapRegion.SIZE + bx + x];
			out[z * 16 + x] = v;
			if (v != 0) n++;
		}
		return n == 0 ? null : out;
	}

	/** 1 — тот же рельеф, −1 — другой, 0 — непонятно (ровное поле, мало данных). */
	private static int vote(Sample s, int[] had, MapPalette pal) {
		int n = 0, ok = 0;
		java.util.HashSet<Integer> heights = new java.util.HashSet<>();
		for (int i = 0; i < 256; i++) {
			// у стен пещер высоты нет
			if (s.info[i] >>> 22 == 0 || had[i] >>> 22 == 0) continue;
			n++;
			int a = MapPalette.heightOf(s.info[i]), b = MapPalette.heightOf(had[i]);
			heights.add(a);
			boolean block = s.names[i].equals(pal.blockId(MapPalette.blockOf(had[i])));
			if (a == b && block || Math.abs(a - b) <= 1 && block || a == b) ok++;
		}
		if (n < 64) return 0;
		float q = ok / (float) n;
		if (q < 0.4f) return -1;
		// одинаковые ровные площадки бывают на любых серверах — это не доказательство
		return q >= 0.7f && heights.size() >= 3 ? 1 : 0;
	}

	void tick(Minecraft mc) {
		if (settled) return;
		boolean conflict = !fresh && same + other >= CONFLICT && same < 0.3 * (same + other);
		if (!fresh && !conflict) {
			boolean sure = same + other >= CONFLICT;
			boolean waited = heldSince != 0 && System.currentTimeMillis() - heldSince > 20_000 && same >= other;
			if (sure || waited) {
				settle();
				MapScanner.rescan();
			}
			return;
		}
		// этот мир нам незнаком (или выдаёт себя за другой) — ищем среди остальных карт сервера
		boolean waiting = false;
		int budget = 6;
		for (Candidate c : others) {
			while (!c.queue.isEmpty() && budget > 0 && !c.fits() && !c.out()) {
				Sample s = c.queue.peek();
				int rx = s.cx >> 5, rz = s.cz >> 5;
				if (!c.st.existsOnDisk(s.layer, rx, rz)) {
					c.queue.poll();
					continue;
				}
				MapRegion r = c.st.region(s.layer, rx, rz, true);
				if (r == null || !r.loaded()) {
					waiting = true;
					break;
				}
				c.queue.poll();
				budget--;
				int[] had = chunk(r, s.cx, s.cz);
				if (had == null) continue;
				int v = vote(s, had, c.st.palette());
				if (v > 0) c.same++;
				else if (v < 0) c.other++;
			}
		}
		Candidate best = null, archive = null;
		for (Candidate c : others) {
			if (!c.fits()) continue;
			if (c.e.legacy) archive = c;
			else if (best == null || c.same > best.same) best = c;
		}
		if (best != null) {
			MapWorlds.adopt(mc, best.e, this);
			return;
		}
		if (waiting || budget <= 0) return;
		if (conflict) {
			MapWorlds.split(mc, this);
			return;
		}
		if (archive != null) {
			AuroraHud.LOGGER.info("Карта: старая карта подошла по рельефу, переношу");
			settle();
			MapWorlds.merge(archive.e);
			return;
		}
		if (others.stream().allMatch(Candidate::out) || System.currentTimeMillis() - started > 300_000) settle();
	}
}
