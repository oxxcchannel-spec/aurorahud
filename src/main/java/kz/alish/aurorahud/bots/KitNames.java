package kz.alish.aurorahud.bots;

final class KitNames {
	private KitNames() {
	}

	static String of(String kit) {
		return switch (kit) {
			case "sword" -> "Меч";
			case "axe" -> "Топор";
			case "smp" -> "SMP";
			case "nethpot" -> "NethPot";
			case "diapot" -> "DiaPot";
			case "uhc" -> "UHC";
			case "mace" -> "Булава";
			case "crystal" -> "Кристаллы";
			case "cart" -> "Вагонетки";
			case "bow" -> "Лук";
			case "spear" -> "Копьё";
			case "spearmace" -> "Копьё+булава";
			case "boxing" -> "Бокс";
			default -> kit;
		};
	}
}
