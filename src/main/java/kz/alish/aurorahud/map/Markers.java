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
import net.minecraft.client.gui.GuiGraphics;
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

	private record M(String name, double x, double y, double z, int color, boolean death) {
	}

	private static List<M> collect(Minecraft mc) {
		List<M> l = new ArrayList<>();
		String dim = MapStorage.get().dimension();
		if (dim != null) {
			for (Waypoint w : Waypoints.get().inDimension(dim)) l.add(new M(w.name, w.x + 0.5, w.y + 1, w.z + 0.5, w.color, false));
		}
		if (settings.death.on() && mc.player != null) {
			Optional<GlobalPos> d = mc.player.getLastDeathLocation();
			if (d.isPresent() && d.get().dimension().equals(mc.player.level().dimension())) {
				BlockPos p = d.get().pos();
				l.add(new M("Смерть", p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, Theme.get(Theme.Slot.WARN), true));
			}
		}
		return l;
	}

	private static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	// ---------------- столбы в мире ----------------

	public static void renderWorld(WorldRenderContext ctx) {
		if (!on() || !settings.beams.on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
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

	public static void renderHud(GuiGraphics g) {
		if (!on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) return;
		Camera camera = mc.gameRenderer.getMainCamera();
		Vec3 cam = camera.position();
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		net.minecraft.world.entity.Entity ce = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
		float yawDeg = ce.getViewYRot(pt), pitchDeg = ce.getViewXRot(pt);
		if (kz.alish.aurorahud.fx.FreelookFx.active()) {
			yawDeg = kz.alish.aurorahud.fx.FreelookFx.yaw();
			pitchDeg = kz.alish.aurorahud.fx.FreelookFx.pitch();
		}
		if (mc.options.getCameraType().isMirrored()) {
			yawDeg += 180;
			pitchDeg = -pitchDeg;
		}
		double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
		// базис камеры: вперёд, вправо, вверх
		double fx = -Math.sin(yaw) * Math.cos(pitch), fy = -Math.sin(pitch), fz = Math.cos(yaw) * Math.cos(pitch);
		double rx = -Math.cos(yaw), ry = 0, rz = -Math.sin(yaw);
		double ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		int w = g.guiWidth(), h = g.guiHeight();
		double fov = Math.toRadians(mc.options.fov().get() / Math.max(1f, ZoomFx.currentDivisor()));
		double f = 1 / Math.tan(fov / 2);
		double aspect = w / (double) h;
		int max = settings.maxDistance.i();
		float sc = settings.scale.f();
		Draw.alpha = 1f;

		for (M m : collect(mc)) {
			double dx = m.x - cam.x, dy = m.y - cam.y, dz = m.z - cam.z;
			double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (dist > max) continue;
			if (settings.hideNear.on() && dist < 3) continue;
			double cx = dx * rx + dy * ry + dz * rz, cy = dx * ux + dy * uy + dz * uz, cz = dx * fx + dy * fy + dz * fz;
			boolean behind = cz < 0.1;
			double sx, sy;
			if (!behind) {
				sx = w / 2.0 + (cx / cz) * f / aspect * (w / 2.0);
				sy = h / 2.0 - (cy / cz) * f * (h / 2.0);
			} else {
				sx = w / 2.0 + (cx >= 0 ? 1 : -1) * w;
				sy = h / 2.0 + (cy >= 0 ? -1 : 1) * h * 0.2;
			}
			boolean off = behind || sx < 8 || sx > w - 8 || sy < 8 || sy > h - 8;
			if (off && !settings.edge.on()) continue;
			int col = m.color;
			if (off) {
				// прижать к краю и нарисовать стрелку-указатель
				double ax = sx - w / 2.0, ay = sy - h / 2.0;
				double len = Math.max(1, Math.max(Math.abs(ax) / (w / 2.0 - 14), Math.abs(ay) / (h / 2.0 - 14)));
				float px = (float) (w / 2.0 + ax / len), py = (float) (h / 2.0 + ay / len);
				float ang = (float) Math.toDegrees(Math.atan2(ax, -ay));
				MapDraw.arrow(g, px, py, ang, 4, col, 0xC0000000);
				if (settings.distance.on()) Draw.textScaled(g, fmt(dist), px, py + 6, 0.6f, col, true);
				continue;
			}
			float near = (float) Math.max(0.6, Math.min(1.3, 30 / Math.max(1, dist) + 0.6)) * sc;
			g.pose().pushMatrix();
			g.pose().translate((float) sx, (float) sy);
			g.pose().scale(near, near);
			// ромб
			for (int i = 0; i < 5; i++) Draw.rect(g, -i, -9 + i, i + 1, -8 + i, col);
			for (int i = 0; i < 4; i++) Draw.rect(g, -3 + i, -4 + i, 4 - i, -3 + i, col);
			Draw.rect(g, 0, -9, 1, 1, Colors.shade(col, 0.5f));
			int ty = 3;
			if (settings.names.on()) {
				String n = m.death ? "☠ " + m.name : m.name;
				int tw = Draw.width(n);
				Draw.rect(g, -tw / 2 - 2, ty - 1, tw / 2 + 3, ty + 9, 0x88000000);
				Draw.textCentered(g, n, 0, ty, col);
				ty += 10;
			}
			if (settings.distance.on()) Draw.textScaled(g, fmt(dist), 0, ty, 0.7f, Theme.get(Theme.Slot.TEXT), true);
			g.pose().popMatrix();
		}
	}

	private static String fmt(double d) {
		return d >= 1000 ? Draw.num((float) (d / 1000)) + " км" : Math.round(d) + " м";
	}
}
