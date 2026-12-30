package kz.alish.aurorahud.stream;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Команды зрителей из чата Twitch: красивые эффекты у тебя в игре.
 * Всё только на твоём экране (и значит на стриме): на сервер ничего не отправляется.
 */
public final class ChatEffects {
	private static final Map<String, String> ALIASES = Map.ofEntries(
			Map.entry("!снег", "snow"), Map.entry("!snow", "snow"),
			Map.entry("!салют", "fireworks"), Map.entry("!фейерверк", "fireworks"), Map.entry("!firework", "fireworks"), Map.entry("!fireworks", "fireworks"),
			Map.entry("!сердечки", "hearts"), Map.entry("!сердце", "hearts"), Map.entry("!love", "hearts"), Map.entry("!hearts", "hearts"),
			Map.entry("!тотем", "totem"), Map.entry("!totem", "totem"));
	private static final Map<String, Long> LAST = new HashMap<>();
	private static long lastAny;
	private static int snowTicks, heartTicks;
	private static final List<int[]> ROCKETS = new ArrayList<>();   // {задержка в тиках}
	private static final RandomSource RND = RandomSource.create();

	private ChatEffects() {
	}

	/** @return true, если сообщение — команда (его не показываем карточкой и не озвучиваем). */
	static boolean onMessage(Minecraft mc, TwitchChat.Msg m) {
		var s = TwitchChat.settings;
		String t = m.text().trim().toLowerCase(Locale.ROOT);
		if (!t.startsWith("!")) return false;
		String key = t.split("\\s+")[0];
		String fx = ALIASES.get(key);
		if (fx == null) return false;
		if (s == null || !s.commands.on() || mc.player == null || mc.level == null) return true;
		long now = System.currentTimeMillis();
		if (now - lastAny < 3000 || now - LAST.getOrDefault(fx, 0L) < s.commandCooldown.i() * 1000L) return true;
		lastAny = now;
		LAST.put(fx, now);
		String who = m.nick();
		switch (fx) {
			case "snow" -> {
				snowTicks = 20 * 25;
				banner(mc, "❄ " + who + " включил снегопад!");
			}
			case "fireworks" -> {
				for (int i = 0; i < 6; i++) ROCKETS.add(new int[]{i * 9 + RND.nextInt(6)});
				banner(mc, "🎆 " + who + " запустил салют!");
			}
			case "hearts" -> {
				heartTicks = 20 * 8;
				banner(mc, "💜 " + who + " шлёт сердечки!");
			}
			case "totem" -> {
				mc.player.displayItemActivation(new ItemStack(Items.TOTEM_OF_UNDYING));
				LocalPlayer p = mc.player;
				for (int i = 0; i < 60; i++) {
					mc.level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1.2, p.getZ(),
							(RND.nextDouble() - 0.5) * 1.2, RND.nextDouble() * 0.9, (RND.nextDouble() - 0.5) * 1.2);
				}
				banner(mc, "✨ " + who + " спас тебя тотемом!");
			}
			default -> {
			}
		}
		return true;
	}

	private static void banner(Minecraft mc, String text) {
		mc.gui.hud.setOverlayMessage(Component.literal(text), false);
	}

	static void tick(Minecraft mc) {
		ClientLevel lv = mc.level;
		LocalPlayer p = mc.player;
		if (lv == null || p == null) {
			snowTicks = heartTicks = 0;
			ROCKETS.clear();
			return;
		}
		if (snowTicks > 0) {
			snowTicks--;
			for (int i = 0; i < 14; i++) {
				double x = p.getX() + (RND.nextDouble() - 0.5) * 16, z = p.getZ() + (RND.nextDouble() - 0.5) * 16;
				lv.addParticle(ParticleTypes.SNOWFLAKE, x, p.getY() + 4 + RND.nextDouble() * 4, z,
						(RND.nextDouble() - 0.5) * 0.05, -0.08 - RND.nextDouble() * 0.05, (RND.nextDouble() - 0.5) * 0.05);
			}
		}
		if (heartTicks > 0) {
			heartTicks--;
			if (heartTicks % 3 == 0) {
				double a = RND.nextDouble() * Math.PI * 2, r = 0.8 + RND.nextDouble() * 1.4;
				lv.addParticle(ParticleTypes.HEART, p.getX() + Math.cos(a) * r, p.getY() + 0.4 + RND.nextDouble() * 1.8, p.getZ() + Math.sin(a) * r, 0, 0.05, 0);
			}
		}
		for (int i = ROCKETS.size() - 1; i >= 0; i--) {
			int[] r = ROCKETS.get(i);
			if (--r[0] > 0) continue;
			ROCKETS.remove(i);
			double a = RND.nextDouble() * Math.PI * 2, d = 4 + RND.nextDouble() * 6;
			int[][] palettes = {{0x8A2BE2, 0xD2A6FF}, {0xFF4FD8, 0xFFFFFF}, {0x4FC3F7, 0xB388FF}, {0xFFD166, 0xFF9F43}};
			int[] pal = palettes[RND.nextInt(palettes.length)];
			FireworkExplosion.Shape shape = FireworkExplosion.Shape.values()[RND.nextInt(FireworkExplosion.Shape.values().length)];
			FireworkExplosion ex = new FireworkExplosion(shape, IntList.of(pal[0], pal[1]), IntList.of(0xFFFFFF), RND.nextBoolean(), true);
			lv.createFireworks(p.getX() + Math.cos(a) * d, p.getY() + 9 + RND.nextDouble() * 5, p.getZ() + Math.sin(a) * d, 0, 0, 0, List.of(ex), true);
		}
	}
}
