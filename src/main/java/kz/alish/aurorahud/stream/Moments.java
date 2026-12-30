package kz.alish.aurorahud.stream;

import com.google.gson.JsonObject;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Моменты для нарезок: время (секунды Unix) и что случилось, по строке на момент.
 * Cutfox сопоставляет время со временем начала записи и находит эти места сам.
 */
public final class Moments {
	public static MomentSettings settings;
	private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Aurora-Moments");
		t.setDaemon(true);
		return t;
	});
	private static final Map<String, Long> LAST = new HashMap<>();
	private static boolean wasDead;
	private static int count;

	private Moments() {
	}

	/** Папка Cutfox, если программа стоит на этом компьютере. */
	private static Path cutfox() {
		String base = System.getenv("LOCALAPPDATA");
		if (base == null || base.isBlank()) return null;
		Path p = Path.of(base, "Cutfox");
		return Files.isDirectory(p) ? p.resolve("marks") : null;
	}

	public static Path folder() {
		return HudManager.get().dataDir().resolve("moments");
	}

	/** Клавиша: «только что было круто». */
	public static void manual(Minecraft mc) {
		if (mark("manual", "Отмечено вручную", 1000)) mc.gui.hud.setOverlayMessage(Component.literal("⭐ Момент отмечен · " + count), false);
	}

	public static void kill(Player p) {
		if (settings != null && settings.kill.on()) auto("kill", "Убийство: " + p.getName().getString());
	}

	public static void totem(LivingEntity e) {
		Minecraft mc = Minecraft.getInstance();
		if (settings == null || !(e instanceof Player p)) return;
		if (p == mc.player) {
			if (settings.totem.on()) auto("totem", "Спас тотем");
		} else if (settings.enemyTotem.on() && kz.alish.aurorahud.combat.CombatFx.recentTarget(p)) {
			auto("enemy_totem", "Сбил тотем: " + p.getName().getString());
		}
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null) {
			wasDead = false;
			return;
		}
		boolean dead = mc.player.isDeadOrDying();
		if (dead && !wasDead && settings != null && settings.death.on()) auto("death", "Смерть");
		wasDead = dead;
	}

	private static void auto(String kind, String text) {
		Minecraft mc = Minecraft.getInstance();
		if (mark(kind, text, 3000) && settings.notice.on() && mc.gui != null) {
			mc.execute(() -> mc.gui.hud.setOverlayMessage(Component.literal("⭐ " + text), false));
		}
	}

	private static synchronized boolean mark(String kind, String text, long pause) {
		long now = System.currentTimeMillis();
		Long last = LAST.get(kind);
		if (last != null && now - last < pause) return false;
		LAST.put(kind, now);
		count++;
		JsonObject o = new JsonObject();
		o.addProperty("t", now / 1000.0);
		o.addProperty("kind", kind);
		o.addProperty("text", text);
		String line = o + "\n", file = LocalDate.now() + ".jsonl";
		IO.execute(() -> {
			Path cf = cutfox();
			write(folder().resolve(file), line);
			if (cf != null) write(cf.resolve(file), line);
		});
		return true;
	}

	private static void write(Path f, String line) {
		try {
			Files.createDirectories(f.getParent());
			Files.writeString(f, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Не удалось записать момент", e);
		}
	}
}
