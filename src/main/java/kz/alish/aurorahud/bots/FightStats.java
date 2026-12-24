package kz.alish.aurorahud.bots;

import java.util.Map;
import java.util.TreeMap;

/** Счётчики боя: итоги раунда для игрока и проверка, что бот действительно пользуется набором. */
public final class FightStats {
	public int hits, crits, combo, bestCombo, pops, blocked;
	public float dealt, taken, bestHit;
	public final Map<String, Integer> acts = new TreeMap<>();

	public void act(String name) {
		acts.merge(name, 1, Integer::sum);
	}

	void dealt(float dmg) {
		hits++;
		combo++;
		bestCombo = Math.max(bestCombo, combo);
		dealt += dmg;
		bestHit = Math.max(bestHit, dmg);
	}

	void taken(float dmg) {
		combo = 0;
		taken += dmg;
	}
}
