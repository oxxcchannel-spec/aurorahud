package kz.alish.aurorahud.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.cosmetics.Voxel;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** След: где игрок ходил за последнее время. Хранится до выхода из игры, отдельно для каждого мира и измерения. */
public final class Trail {
	private record P(float x, float y, float z, long at, boolean jump) {
	}

	private static final int MAX = 6000;
	private static final Map<String, List<P>> ALL = new HashMap<>();

	private Trail() {
	}

	private static List<P> points() {
		return ALL.computeIfAbsent(MapWorlds.currentId() + "|" + MapStorage.live().dimension(), k -> new ArrayList<>());
	}

	public static int size() {
		return points().size();
	}

	static void tick(Minecraft mc) {
		if (mc.player == null || MapStorage.live().dimension() == null || !MapScanner.settings.trail.on()) return;
		List<P> l = points();
		long now = System.currentTimeMillis();
		P last = l.isEmpty() ? null : l.getLast();
		double d = last == null ? 1e9 : Math.sqrt(mc.player.distanceToSqr(last.x, last.y, last.z));
		if (d >= 3) l.add(new P((float) mc.player.getX(), (float) mc.player.getY(), (float) mc.player.getZ(), now, d > 48));
		long old = now - MapScanner.settings.trailMinutes.i() * 60_000L;
		int n = 0;
		while (n < l.size() && (l.get(n).at < old || l.size() - n > MAX)) n++;
		if (n > 0) l.subList(0, n).clear();
	}

	/** Экранная точка (sx, sy) — мировая (wx, wz). */
	public static void draw(GuiGraphicsExtractor g, float sx, float sy, double wx, double wz, float scale, int layer, int x1, int y1, int x2, int y2) {
		if (MapScanner.settings == null || !MapScanner.settings.trail.on() || MapStorage.shown != null) return;
		List<P> l = points();
		int acc = Theme.get(Theme.Slot.ACCENT);
		float px = Float.NaN, py = 0;
		int n = l.size();
		for (int i = 0; i < n; i++) {
			P p = l.get(i);
			float x = sx + (float) ((p.x - wx) * scale), y = sy + (float) ((p.z - wz) * scale);
			if (Float.isNaN(px) || p.jump) {
				px = x;
				py = y;
				continue;
			}
			float dx = x - px, dy = y - py, len = (float) Math.hypot(dx, dy);
			// при отдалении соседние точки сливаются — пропускаем
			if (len < 3 && i < n - 1) continue;
			boolean in = Math.max(x, px) >= x1 && Math.min(x, px) <= x2 && Math.max(y, py) >= y1 && Math.min(y, py) <= y2;
			if (in) {
				boolean same = layer == MapDepth.SURFACE || Math.abs(MapDepth.of((int) Math.floor(p.y)) - layer) <= 0;
				int a = Math.round((110 + 145 * (i / (float) n)) * (same ? 1f : 0.35f));
				g.pose().pushMatrix();
				g.pose().translate(px, py);
				g.pose().rotate((float) Math.atan2(dy, dx));
				int ln = Math.max(1, Math.round(len));
				Draw.rect(g, 0, -2, ln, 2, Colors.withAlpha(0xFF140A24, a / 2));
				Draw.rect(g, 0, -1, ln, 1, Colors.withAlpha(acc, a));
				g.pose().popMatrix();
			}
			px = x;
			py = y;
		}
	}

	/** Огоньки в мире, по которым можно вернуться назад. Чем новее, тем ярче. */
	static void world(VertexConsumer v, Vec3 cam) {
		List<P> l = points();
		int acc = Theme.get(Theme.Slot.ACCENT);
		double t = System.currentTimeMillis() / 250.0;
		for (int i = Math.max(0, l.size() - 1500); i < l.size(); i++) {
			P p = l.get(i);
			double dx = p.x - cam.x, dy = p.y + 0.15 - cam.y, dz = p.z - cam.z, d = dx * dx + dy * dy + dz * dz;
			if (d > 40 * 40 || d < 2.5) continue;
			PoseStack ps = new PoseStack();
			ps.translate(dx, dy, dz);
			float r = 0.1f;
			// бегущая волна показывает направление назад
			float w = 0.45f + 0.55f * (float) Math.max(0, Math.sin(t + i * 0.7));
			Voxel.cube(v, ps.last().pose(), -r, -r, -r, r, r, r, Colors.withAlpha(acc, Math.round(220 * w)));
		}
	}
}
