package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Режим съёмки: не показывать то, что выдаёт место базы. Работает и при выключенном HUD. */
public final class Filming {
	public static FilmingSettings settings;

	private Filming() {
	}

	public static boolean on() {
		return settings != null && settings.active.on();
	}

	public static boolean coords() {
		return on() && settings.coords.on();
	}

	public static boolean map() {
		return on() && settings.map.on();
	}

	public static boolean names() {
		return on() && settings.names.on();
	}

	/** Спрятать модуль HUD целиком. */
	public static boolean hides(String module) {
		if (!on()) return false;
		return switch (module) {
			case "minimap", "route" -> settings.map.on();
			case "server" -> settings.server.on();
			default -> false;
		};
	}

	public static void toggle(Minecraft mc) {
		settings.active.toggle();
		HudManager.get().save();
		mc.gui.hud.setOverlayMessage(Component.literal(settings.active.on() ? "🎬 Режим съёмки: координаты и карта спрятаны" : "Режим съёмки выключен"), false);
	}
}
