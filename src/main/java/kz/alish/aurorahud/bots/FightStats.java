package kz.alish.aurorahud.bots;

import java.util.Map;
import java.util.TreeMap;

/** Счётчики боя: итоги раунда для игрока и проверка, что бот действительно пользуется набором. */
public final class FightStats {
	public int hits, crits, combo, bestCombo, pops, blocked;
	public float taken, worst;
	public final Map<String, Integer> acts = new TreeMap<>();

	public void act(String name) {
		acts.merge(name, 1, Integer::sum);
	}

	private float last = -1;

	void hit() {
		hits++;
		combo++;
		bestCombo = Math.max(bestCombo, combo);
	}

	void gotHit() {
		combo = 0;
	}

	/** Настоящая потеря здоровья за тик — уже после брони и зелий. worst — самый тяжёлый пропущенный удар. */
	void track(float hp) {
		if (last >= 0 && hp < last) {
			taken += last - hp;
			worst = Math.max(worst, last - hp);
		}
		last = hp;
	}
}
