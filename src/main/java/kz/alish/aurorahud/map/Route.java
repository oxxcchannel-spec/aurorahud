package kz.alish.aurorahud.map;

import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Путь до точки: линия на карте и стрелка на экране. Между обычным миром и Незером координаты пересчитываются 1:8. */
public final class Route {
	private static final String OVER = "minecraft:overworld", NETHER = "minecraft:the_nether";
	private static Waypoint target;
	private static String world;

	/** Куда идти в текущем измерении. portal — цель в другом измерении, это место портала. */
	public record Goal(double x, double y, double z, String name, int color, boolean portal) {
	}

	private Route() {
	}

	public static void set(Waypoint w) {
		target = w;
		world = MapWorlds.currentId();
	}

	public static void clear() {
		target = null;
	}

	public static boolean isTarget(Waypoint w) {
		return target == w;
	}

	public static boolean active() {
		return target != null;
	}

	public static Goal goal() {
		Waypoint t = target;
		if (t == null || t.dimension == null) return null;
		String dim = MapStorage.live().dimension();
		if (t.dimension.equals(dim)) return new Goal(t.x + 0.5, t.y, t.z + 0.5, t.name, t.color, false);
		if (OVER.equals(t.dimension) && NETHER.equals(dim)) return new Goal(t.x / 8.0, Double.NaN, t.z / 8.0, t.name, t.color, true);
		if (NETHER.equals(t.dimension) && OVER.equals(dim)) return new Goal(t.x * 8.0, Double.NaN, t.z * 8.0, t.name, t.color, true);
		return null;
	}

	static void tick(Minecraft mc) {
		if (target == null || mc.player == null) return;
		if (!MapWorlds.currentId().equals(world)) {
			// черновик карты могли слить с уже знакомой: метка та же, имя папки другое
			if (mc.level == null || !Waypoints.live().all().contains(target)) {
				clear();
				return;
			}
			world = MapWorlds.currentId();
		}
		Goal g = goal();
		if (g == null || g.portal) return;
		if (Math.hypot(g.x - mc.player.getX(), g.z - mc.player.getZ()) < 5 && Math.abs(g.y - mc.player.getY()) < 12) {
			mc.gui.hud.setOverlayMessage(Component.literal("✔ Ты на месте: " + g.name), false);
			clear();
		}
	}

	/** Пунктир от игрока до цели. */
	public static void line(GuiGraphicsExtractor g, float px, float py, float tx, float ty, int color, float maxLen) {
		float dx = tx - px, dy = ty - py, len = (float) Math.hypot(dx, dy);
		if (len < 2) return;
		float n = Math.min(len, maxLen);
		g.pose().pushMatrix();
		g.pose().translate(px, py);
		g.pose().rotate((float) Math.atan2(dy, dx));
		int off = (int) (System.currentTimeMillis() / 60 % 9);
		for (int x = off - 9; x < n; x += 9) {
			int a = Math.max(6, x), b = Math.min((int) n, x + 5);
			if (b <= a) continue;
			Draw.rect(g, a, -2, b, 2, 0x90000000);
			Draw.rect(g, a, -1, b, 1, Colors.withAlpha(color, 255));
		}
		g.pose().popMatrix();
	}
}
