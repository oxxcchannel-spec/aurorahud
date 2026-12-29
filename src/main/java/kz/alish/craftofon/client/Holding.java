package kz.alish.craftofon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;

/** Кто держит телефон: 0 — никто, 1 — в руке, 2…4 — снимает селфи в одной из поз. */
public final class Holding {
	private static final Map<String, Integer> OTHERS = new HashMap<>();
	private static int told;
	private static long toldAt;

	private Holding() {
	}

	static void set(String name, int v) {
		if (v == 0) OTHERS.remove(name);
		else OTHERS.put(name, v);
	}

	public static boolean mine(int entity) {
		var p = Minecraft.getInstance().player;
		return p != null && p.getId() == entity;
	}

	public static int of(int entity) {
		if (mine(entity)) return Cam.selfie ? 2 + Cam.pose : me();
		if (OTHERS.isEmpty()) return 0;
		var l = Minecraft.getInstance().level;
		return l != null && l.getEntity(entity) instanceof Player p ? OTHERS.getOrDefault(p.getGameProfile().name(), 0) : 0;
	}

	private static int me() {
		if (Minecraft.getInstance().screen instanceof PhoneScreen s) return s.selfie() ? 2 + Cam.pose : PhoneState.streaming() == 1 ? 2 : 1;
		return PhoneState.call == null || !Cfg.get().overlay ? 0 : PhoneState.streaming() == 1 ? 2 : 1;
	}

	/** Рассказать тем, кто рядом. */
	static void tick() {
		int v = Minecraft.getInstance().player == null ? 0 : me();
		long now = System.currentTimeMillis();
		if (v == told || now - toldAt < 300) return;
		told = v;
		toldAt = now;
		PhoneState.net().hold(v);
	}
}
