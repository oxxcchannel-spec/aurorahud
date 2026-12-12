package kz.alish.aurorahud.dig;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.SettingsGroup;

public final class DigSettings extends SettingsGroup {
	public enum Pace implements Labeled {
		CALM("Спокойно", 4, 9, 6f, 200f), NORMAL("Обычно", 2, 5, 9f, 300f), FAST("Быстро", 0, 2, 14f, 460f);
		private final String label;
		public final int minDelay, maxDelay;
		/** насколько резко доворачивает камеру и максимальная скорость поворота (°/с) */
		public final float aimSharp, aimMax;

		Pace(String l, int a, int b, float k, float m) {
			label = l;
			minDelay = a;
			maxDelay = b;
			aimSharp = k;
			aimMax = m;
		}

		@Override
		public String label() {
			return label;
		}
	}

	public final EnumSetting<Pace> pace = add(new EnumSetting<>("pace", "Темп", Pace.NORMAL)
			.hint("Как быстро крутит камеру и делает паузы между блоками. Движения плавные в любом темпе."));
	public final BoolSetting invTools = add(new BoolSetting("inv_tools", "Брать инструмент и из инвентаря", true)
			.hint("Подходящая кирка/лопата/топор встаёт в руку сама. Иначе — только из хотбара."));
	public final BoolSetting stopFull = add(new BoolSetting("stop_full", "Остановиться, когда инвентарь полон", true));
	public final IntSetting minHealth = add(new IntSetting("min_health", "Остановиться, если здоровья меньше", 8, 0, 19).suffix(" HP"));
	public final IntSetting maxBlocks = add(new IntSetting("max_blocks", "Самая большая область (блоков)", 30000, 1000, 100000));
	public final BoolSetting box = add(new BoolSetting("box", "Показывать область и текущий блок", true));

	public DigSettings() {
		super("dig", "Копатель", "Выдели область (точки 1 и 2, как в стройке) и нажми K — персонаж сам выкопает всё внутри. "
				+ "J — стоп. Возьмёшь управление (WASD/пробел) — встанет на паузу.");
	}
}
