package kz.alish.aurorahud.bots;

import net.minecraft.util.Mth;

/**
 * Мастерство бота: число от 0 (новичок) до 3 (мастер), промежуточные значения тоже годятся — так работает «умный» бот,
 * который подстраивается под игрока. Меняются руки и голова, а не снаряжение.
 */
public final class Skill {
	public final double level;

	/** Скорость поворота (°/тик), резкость доводки (0..1), дрожание прицела (°). */
	public final float turn, snap, jitter;
	/** Задержка восприятия (тики), реакция на новое событие (тики). */
	public final int ping, reaction;
	public final double reach;
	public final float minStrength, strafe, wtap, crit, shield, jumpReset, combo, healAt;
	/** Переключить слот, достать вещь из инвентаря, взять новый тотем (тики). */
	public final int slotDelay, invDelay, retotem;
	/** Пауза между кристаллами (тики) и доля «продвинутых» приёмов. */
	public final int crystalGap;
	public final float tricks;

	private static float at(double l, float a, float b, float c, float d) {
		if (l <= 1) return Mth.lerp((float) l, a, b);
		if (l <= 2) return Mth.lerp((float) l - 1, b, c);
		return Mth.lerp((float) Math.min(l, 3) - 2, c, d);
	}

	private static int in(double l, float a, float b, float c, float d) {
		return Math.round(at(l, a, b, c, d));
	}

	public Skill(double l) {
		level = Mth.clamp(l, 0, 3);
		l = level;
		turn = at(l, 11, 22, 42, 80);
		snap = at(l, 0.32f, 0.48f, 0.68f, 0.88f);
		jitter = at(l, 6f, 3.2f, 1.5f, 0.6f);
		ping = in(l, 6, 4, 2, 1);
		reaction = in(l, 10, 6, 3, 1);
		reach = at(l, 2.5f, 2.8f, 2.95f, 3.0f);
		minStrength = at(l, 0.6f, 0.86f, 0.93f, 0.96f);
		strafe = at(l, 0.35f, 0.7f, 0.95f, 1f);
		wtap = at(l, 0f, 0.4f, 0.8f, 1f);
		crit = at(l, 0.08f, 0.3f, 0.5f, 0.6f);
		shield = at(l, 0.05f, 0.35f, 0.65f, 0.85f);
		jumpReset = at(l, 0f, 0.1f, 0.45f, 0.75f);
		combo = at(l, 0.1f, 0.4f, 0.75f, 0.95f);
		healAt = at(l, 6f, 9f, 11f, 12f);
		slotDelay = in(l, 5, 2, 1, 0);
		invDelay = in(l, 16, 10, 6, 4);
		retotem = in(l, 34, 16, 7, 3);
		crystalGap = in(l, 9, 5, 3, 1);
		tricks = at(l, 0f, 0.25f, 0.7f, 1f);
	}

	public String label() {
		return level < 0.5 ? "Лёгкий" : level < 1.5 ? "Средний" : level < 2.5 ? "Сложный" : "Мастер";
	}

	/** easy / normal / hard / master или число 0..3. */
	public static Skill parse(String s) {
		return switch (s.toLowerCase()) {
			case "easy", "e" -> new Skill(0);
			case "normal", "n" -> new Skill(1);
			case "hard", "h" -> new Skill(2);
			case "master", "m" -> new Skill(3);
			default -> {
				try {
					yield new Skill(Double.parseDouble(s));
				} catch (NumberFormatException e) {
					yield new Skill(1);
				}
			}
		};
	}
}
