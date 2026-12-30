package kz.alish.aurorahud.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.cosmetics.Voxel;
import kz.alish.aurorahud.fx.ZoomFx;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class Markers {
	public static MarkerSettings settings;

	private Markers() {
	}

	private record M(String name, String icon, double x, double y, double z, int color, boolean death) {
	}

	private static List<M> collect(Minecraft mc) {
		List<M> l = new ArrayList<>();
		String dim = MapStorage.get().dimension();
		if (dim != null) {
			for (Waypoint w : Waypoints.get().inDimension(dim)) l.add(new M(w.name, w.icon(), w.x + 0.5, w.y + 1, w.z + 0.5, w.color, false));
		}
		Route.Goal r = Route.goal();
		// цель пути, если такой метки в этом измерении нет: портал в Незере или точка с карты
		if (r != null && l.stream().noneMatch(m -> m.x == r.x() && m.z == r.z())) {
			l.add(new M(r.portal() ? "Портал → " + r.name() : r.name(), r.portal() ? "◎" : "➤", r.x(), Double.isNaN(r.y()) ? mc.player.getY() + 1 : r.y() + 1, r.z(), r.color(), false));
		}
		if (settings.death.on() && mc.player != null) {
			Optional<GlobalPos> d = mc.player.getLastDeathLocation();
			if (d.isPresent() && d.get().dimension().equals(mc.player.level().dimension())) {
				BlockPos p = d.get().pos();
				l.add(new M("Смерть", "☠", p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, Theme.get(Theme.Slot.WARN), true));
			}
		}
		return l;
	}

	private static boolean on() {
		return !kz.alish.aurorahud.stream.Filming.map() && settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	// ---------------- столбы в мире ----------------

	public static void renderWorld(WorldRenderContext ctx) {
		if (!on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		if (MapScanner.settings != null && MapScanner.settings.trail.on() && MapScanner.settings.trailWorld.on())
			Trail.world(ctx.consumers().getBuffer(RenderTypes.debugFilledBox()), cam);
		if (!settings.beams.on()) return;
		VertexConsumer v = null;
		int max = settings.maxDistance.i();
		float t = (System.nanoTime() % 100_000_000_000L) / 1e9f;
		for (M m : collect(mc)) {
			double dx = m.x - cam.x, dz = m.z - cam.z;
			double dist = Math.sqrt(dx * dx + dz * dz);
			if (dist > max) continue;
			if (settings.hideNear.on() && dist < 4) continue;
			if (v == null) v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
			// далёкие столбы рисуем ближе к камере (в пределах 96 блоков), чтобы их не обрезала дальность прорисовки
			double k = dist > 96 ? 96 / dist : 1;
			PoseStack ps = new PoseStack();
			ps.translate(dx * k, m.y - cam.y, dz * k);
			float w = (float) (0.12 * Math.max(1, dist / 40) * k);
			int a = Math.round(255 * settings.beamAlpha.f() * (0.8f + 0.2f * (float) Math.sin(t * 2)));
			int col = Colors.withAlpha(m.color, a);
			Voxel.cube(v, ps.last().pose(), -w, -1, -w, w, 220, w, col);
			Voxel.cube(v, ps.last().pose(), -w * 2.2f, -1, -w * 2.2f, w * 2.2f, 220, w * 2.2f, Colors.withAlpha(m.color, a / 4));
		}
	}

	// ---------------- подписи на экране ----------------

	private static final Projector PROJ = new Projector();
	private static Zone currentZone;
	private static long zoneShownAt;
	private static String zoneTitle;
	private static int zoneColor;

	public static void renderHud(GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.hud.isHidden()) return;
		PROJ.setup(mc, g.guiWidth(), g.guiHeight());
		Draw.alpha = 1f;
		kz.alish.aurorahud.hud.modules.NearbyModule.renderLabels(g, PROJ);
		kz.alish.aurorahud.extras.ExtrasFx.renderHud(g, PROJ);
		kz.alish.aurorahud.combat.CombatFx.frame(mc);
		kz.alish.aurorahud.sort.ChestSorter.renderHud(g, PROJ);
		kz.alish.aurorahud.stream.ChatBubbles.renderHud(g, PROJ, mc);
		zoneTitle(g, mc);
		if (!on()) return;
		int w = PROJ.w, h = PROJ.h;
		int max = settings.maxDistance.i();
		float sc = settings.scale.f();

		for (M m : collect(mc)) {
			double dx = m.x - PROJ.camX, dy = m.y - PROJ.camY, dz = m.z - PROJ.camZ;
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (dist > max) continue;
			if (settings.hideNear.on() && dist < 3) continue;
			double[] p = PROJ.project(m.x, m.y, m.z);
			boolean behind = p[2] < 0.1;
			double sx = p[0], sy = p[1];
			boolean off = behind || sx < 8 || sx > w - 8 || sy < 8 || sy > h - 8;
			if (off && !settings.edge.on()) continue;
			int col = m.color;
			if (off) {
				double ax = sx - w / 2.0, ay = sy - h / 2.0;
				double len = Math.max(1, Math.max(Math.abs(ax) / (w / 2.0 - 16), Math.abs(ay) / (h / 2.0 - 16)));
				float px = (float) (w / 2.0 + ax / len), py = (float) (h / 2.0 + ay / len);
				float ang = (float) Math.toDegrees(Math.atan2(ax, -ay));
				MapDraw.arrow(g, px, py, ang, 4, col, 0xC0000000);
				float ix = px - (float) (ax / Math.hypot(ax, ay)) * 12, iy = py - (float) (ay / Math.hypot(ax, ay)) * 12;
				Draw.textScaled(g, m.icon, ix, iy - 3, 0.8f, col, true);
				if (settings.distance.on()) Draw.textScaled(g, fmt(dist), ix, iy + 6, 0.6f, col, true);
				continue;
			}
			float near = (float) Math.max(0.7, Math.min(1.4, 30 / Math.max(1, dist) + 0.7)) * sc;
			// чем ближе к центру экрана, тем подробнее подпись (как в Xaero)
			double cd = Math.hypot(sx - w / 2.0, sy - h / 2.0);
			boolean focus = cd < Math.min(w, h) * 0.18;
			g.pose().pushMatrix();
			g.pose().translate((float) sx, (float) sy);
			g.pose().scale(near, near);
			// значок с иконкой и «ножка» к точке
			Draw.rect(g, 0, -4, 1, 1, Colors.withAlpha(col, 200));
			MapDraw.badge(g, 0.5f, -11, col, m.icon, null, false, 1.25f);
			int ty = 3;
			if (settings.names.on() && (focus || !settings.focusNames.on())) {
				String n = m.name;
				int tw = Draw.width(n);
				Draw.rect(g, -tw / 2 - 3, ty - 1, tw / 2 + 4, ty + 9, 0x99000000);
				Draw.rect(g, -tw / 2 - 3, ty - 1, -tw / 2 - 2, ty + 9, col);
				Draw.textCentered(g, n, 0, ty, 0xFFFFFFFF);
				ty += 10;
			}
			if (settings.distance.on()) Draw.textScaled(g, fmt(dist), 0, ty, 0.7f, col, true);
			g.pose().popMatrix();
		}
	}

	/** Заголовок «Вы вошли в зону» при пересечении границы. */
	private static void zoneTitle(GuiGraphicsExtractor g, Minecraft mc) {
		if (settings == null || !settings.zoneTitle.on() || kz.alish.aurorahud.stream.Filming.map()) return;
		String dim = MapStorage.get().dimension();
		Zone z = dim == null ? null : Zones.get().at(dim, mc.player.getX(), mc.player.getZ());
		long now = System.currentTimeMillis();
		if (z != currentZone) {
			if (z != null) {
				zoneTitle = z.label();
				zoneColor = z.color;
				zoneShownAt = now;
			} else if (currentZone != null) {
				zoneTitle = "Покинул: " + currentZone.label();
				zoneColor = Theme.get(Theme.Slot.TEXT_DIM);
				zoneShownAt = now;
			}
			currentZone = z;
		}
		if (zoneTitle == null) return;
		float t = (now - zoneShownAt) / 1000f;
		if (t > 3.2f) return;
		float a = t < 0.3f ? t / 0.3f : t > 2.6f ? (3.2f - t) / 0.6f : 1f;
		int w = g.guiWidth();
		float y = g.guiHeight() * 0.22f - (1 - a) * 6;
		float s = 1.6f;
		int tw = Math.round(Draw.width(zoneTitle) * s);
		float old = Draw.alpha;
		Draw.alpha = a;
		Draw.gradientH(g, w / 2 - tw / 2 - 40, Math.round(y) - 3, w / 2, Math.round(y + 9 * s + 3), 0, Colors.withAlpha(0, 140));
		Draw.gradientH(g, w / 2, Math.round(y) - 3, w / 2 + tw / 2 + 40, Math.round(y + 9 * s + 3), Colors.withAlpha(0, 140), 0);
		Draw.textScaled(g, zoneTitle, w / 2f, y, s, zoneColor, true);
		Draw.rect(g, w / 2 - tw / 2, Math.round(y + 9 * s + 4), w / 2 + tw / 2, Math.round(y + 9 * s + 5), Colors.withAlpha(zoneColor, 200));
		Draw.alpha = old;
	}

	private static String fmt(double d) {
		return d >= 1000 ? Draw.num((float) (d / 1000)) + " км" : Math.round(d) + " м";
	}
}
