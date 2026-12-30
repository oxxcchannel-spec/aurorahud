package kz.alish.craftofon.voice;

import java.util.TreeMap;

/**
 * Очередь голоса: выравнивает неровную доставку. Запас сам растёт, когда связь рвётся,
 * и медленно уменьшается, когда всё ровно, чтобы не было лишней задержки.
 */
public final class Jitter {
	/** Кадр для воспроизведения: data — голос, next — следующий кадр (по нему восстанавливается потерянный), silent — тишина. */
	public record Out(byte[] data, byte[] next, boolean silent) {
	}

	private static final Out SILENCE = new Out(null, null, true);
	private final TreeMap<Integer, byte[]> q = new TreeMap<>();
	private int target, floor, next, wait, calm;
	private boolean run;

	public Jitter(boolean slow) {
		slow(slow);
	}

	/** Запасной путь доставляет голос пачками, ему нужен больший запас. */
	public synchronized void slow(boolean s) {
		floor = s ? 11 : 4;
		target = Math.max(target, floor);
		if (!s) target = Math.min(target, 12);
	}

	public synchronized void put(int seq, byte[] d) {
		if (q.size() < 150 && !(run && seq - next < 0)) q.put(seq, d);
		// счётчик начался заново или далеко убежал
		if (run && seq - next > 200) run = false;
	}

	synchronized int target() {
		return target;
	}

	/** Раз в 20 мс. */
	public synchronized Out take() {
		if (!run) {
			if (q.isEmpty()) {
				wait = 0;
				return SILENCE;
			}
			// ждём, пока накопится запас; короткая фраза доигрывается и без него
			if (q.size() < target && ++wait < target + 4) return SILENCE;
			run = true;
			next = q.firstKey();
			wait = 0;
		}
		// отстали слишком сильно — подтянуться к настоящему времени
		while (q.size() > target + 14) {
			q.pollFirstEntry();
			next = q.firstKey();
		}
		byte[] d = q.remove(next);
		if (d != null && d.length == 1) {
			// собеседник договорил: это не обрыв
			run = !q.isEmpty() && q.size() >= floor;
			next++;
			return SILENCE;
		}
		if (d != null) {
			next++;
			if (++calm > 900 && target > floor) {
				target--;
				calm = 0;
			}
			return new Out(d, null, false);
		}
		calm = 0;
		if (!q.isEmpty()) {
			// дальше кадры есть, этот потерян
			byte[] n = q.get(next + 1);
			int gap = q.firstKey() - next;
			if (gap > 10) {
				next = q.firstKey();
				return SILENCE;
			}
			next++;
			return new Out(null, n, false);
		}
		run = false;
		wait = 0;
		return new Out(null, null, false);
	}

	/** Голос прервался посреди речи: запаса не хватило. */
	public synchronized void hungry() {
		target = Math.min(30, target + 3);
	}
}
