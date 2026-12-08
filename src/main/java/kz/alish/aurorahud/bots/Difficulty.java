package kz.alish.aurorahud.bots;

/** Сложность меняет мастерство бота, а не его снаряжение. */
public enum Difficulty {
	//      поворот°/т  разброс°  реакция  дистанция  мин.сила  стрейф  w-tap  криты  щит   лечить при  ретотем  жемчуг
	EASY("Лёгкий", 9f, 7f, 9, 2.45, 0.55f, 0.25f, 0.0f, 0.0f, 0.0f, 5f, 40, false),
	NORMAL("Средний", 18f, 3.5f, 5, 2.75, 0.84f, 0.6f, 0.35f, 0.15f, 0.2f, 8f, 16, true),
	HARD("Сложный", 38f, 1.6f, 3, 2.95, 0.92f, 0.9f, 0.75f, 0.45f, 0.45f, 9f, 7, true),
	MASTER("Мастер", 75f, 0.6f, 1, 3.0, 0.95f, 1.0f, 1.0f, 0.65f, 0.65f, 10f, 3, true);

	public final String label;
	public final float turn, jitter;
	public final int reaction;
	public final double reach;
	public final float minStrength, strafe, wtap, crit, shield, healAt;
	public final int retotem;
	public final boolean pearls;

	Difficulty(String label, float turn, float jitter, int reaction, double reach, float minStrength, float strafe, float wtap, float crit,
			float shield, float healAt, int retotem, boolean pearls) {
		this.label = label;
		this.turn = turn;
		this.jitter = jitter;
		this.reaction = reaction;
		this.reach = reach;
		this.minStrength = minStrength;
		this.strafe = strafe;
		this.wtap = wtap;
		this.crit = crit;
		this.shield = shield;
		this.healAt = healAt;
		this.retotem = retotem;
		this.pearls = pearls;
	}

	public static Difficulty parse(String s) {
		return switch (s.toLowerCase()) {
			case "easy", "e", "1" -> EASY;
			case "hard", "h", "3" -> HARD;
			case "master", "m", "4" -> MASTER;
			default -> NORMAL;
		};
	}
}
