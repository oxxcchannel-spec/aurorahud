package kz.alish.aurorahud.bots;

/** Приём на несколько тиков: съесть яблоко, прыгнуть на заряде ветра, поставить и взорвать кристалл. */
abstract class Act {
	final String name;
	final BotBrain br;
	final BotBody b;
	final AuroraBot bot;
	int t;

	Act(BotBrain br, String name) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.name = name;
	}

	/** Один тик; true — приём закончен. */
	abstract boolean tick();

	void stop() {
	}

	/** Можно ли бросить приём ради срочного лечения. */
	boolean urgent() {
		return false;
	}
}
