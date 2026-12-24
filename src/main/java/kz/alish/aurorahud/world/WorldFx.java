package kz.alish.aurorahud.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.compat.Access;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

public final class WorldFx {
	public static WorldSettings settings;

	private WorldFx() {
	}

	private static boolean on() {
		return settings != null && HudManager.get().masterOn();
	}

	public static boolean noHurtShake() {
		return on() && !settings.hurtShake.on();
	}

	/** Сдвиг пламени вниз (в единицах экрана), -1 — скрыть. */
	public static float fireOffset() {
		if (!on()) return 0;
		return switch (settings.fire.e()) {
			case NORMAL -> 0f;
			case LOW -> 0.3f;
			case VERY_LOW -> 0.5f;
			case HIDDEN -> -1f;
		};
	}

	// ---------------- обводка блока ----------------

	/** @return true — рисовать и ванильную обводку. */
	public static boolean beforeOutline(WorldRenderContext ctx, BlockOutlineRenderState st) {
		if (!on()) return true;
		WorldSettings s = settings;
		if (s.outline.is(WorldSettings.Outline.VANILLA)) return true;
		if (s.outline.is(WorldSettings.Outline.HIDDEN)) return false;

		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		BlockPos pos = st.pos();
		VoxelShape shape = st.shape();
		AABB box = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();

		float t = (System.nanoTime() / 1_000_000_000f);
		float pulse = s.pulse.on() ? 0.65f + 0.35f * (float) Math.sin(t * 4) : 1f;
		int edge = s.outlineColor.c();
		int fillC = s.fillColor.c();
		if (s.rainbow.on()) {
			int rgb = Colors.hsv((t * 0.15f) % 1f, 0.6f, 1f);
			edge = (edge & 0xFF000000) | rgb;
			fillC = (fillC & 0xFF000000) | rgb;
		}
		var bs = kz.alish.aurorahud.music.Beat.settings;
		if (bs != null && bs.outline.on()) {
			float b = kz.alish.aurorahud.music.Beat.pulse();
			if (b > 0) {
				edge = Colors.lerp(edge, kz.alish.aurorahud.music.Music.color(), Math.min(1, b));
				fillC = Colors.withAlpha(Colors.lerp(fillC, kz.alish.aurorahud.music.Music.color(), Math.min(1, b)), Math.min(150, Colors.a(fillC) + Math.round(70 * b)));
				pulse = 1f;
			}
		}
		edge = Colors.mulAlpha(edge, pulse);

		PoseStack ps = new PoseStack();
		ps.pushPose();
		ps.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
		VertexConsumer vc = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		Matrix4f m = ps.last().pose();

		// заливка (и прогресс ломания)
		float progress = Access.breakProgress();
		BlockPos bp = Access.breakPos();
		boolean breaking = s.breakFill.on() && progress >= 0 && pos.equals(bp);
		if (breaking) {
			int c = Colors.lerp(Colors.withAlpha(edge, 90), Colors.withAlpha(0xFFFF3355, 140), progress);
			AABB fillBox = new AABB(box.minX, box.minY, box.minZ, box.maxX, box.minY + (box.maxY - box.minY) * Math.max(0.02, progress), box.maxZ);
			box(vc, m, fillBox.inflate(0.003), c);
		} else if (s.fill.on()) {
			box(vc, m, box.inflate(0.002), Colors.mulAlpha(fillC, pulse));
		}

		// рёбра — 12 тонких брусков
		double w = s.outlineWidth.f();
		AABB b = box.inflate(0.002);
		double x0 = b.minX, y0 = b.minY, z0 = b.minZ, x1 = b.maxX, y1 = b.maxY, z1 = b.maxZ;
		double[][] edges = {
				{x0, y0, z0, x1, y0, z0}, {x0, y1, z0, x1, y1, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z1, x1, y1, z1},
				{x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
				{x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}
		};
		for (double[] e : edges) {
			AABB bar = new AABB(Math.min(e[0], e[3]) - w, Math.min(e[1], e[4]) - w, Math.min(e[2], e[5]) - w,
					Math.max(e[0], e[3]) + w, Math.max(e[1], e[4]) + w, Math.max(e[2], e[5]) + w);
			box(vc, m, bar, edge);
		}
		ps.popPose();
		return false;
	}

	private static void box(VertexConsumer v, Matrix4f m, AABB b, int c) {
		float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ;
		float x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
		// перед
		v.addVertex(m, x0, y0, z0).setColor(c);
		v.addVertex(m, x1, y0, z0).setColor(c);
		v.addVertex(m, x1, y1, z0).setColor(c);
		v.addVertex(m, x0, y1, z0).setColor(c);
		// зад
		v.addVertex(m, x1, y0, z1).setColor(c);
		v.addVertex(m, x0, y0, z1).setColor(c);
		v.addVertex(m, x0, y1, z1).setColor(c);
		v.addVertex(m, x1, y1, z1).setColor(c);
		// лево
		v.addVertex(m, x0, y0, z1).setColor(c);
		v.addVertex(m, x0, y0, z0).setColor(c);
		v.addVertex(m, x0, y1, z0).setColor(c);
		v.addVertex(m, x0, y1, z1).setColor(c);
		// право
		v.addVertex(m, x1, y0, z0).setColor(c);
		v.addVertex(m, x1, y0, z1).setColor(c);
		v.addVertex(m, x1, y1, z1).setColor(c);
		v.addVertex(m, x1, y1, z0).setColor(c);
		// верх
		v.addVertex(m, x0, y1, z0).setColor(c);
		v.addVertex(m, x1, y1, z0).setColor(c);
		v.addVertex(m, x1, y1, z1).setColor(c);
		v.addVertex(m, x0, y1, z1).setColor(c);
		// низ
		v.addVertex(m, x0, y0, z1).setColor(c);
		v.addVertex(m, x1, y0, z1).setColor(c);
		v.addVertex(m, x1, y0, z0).setColor(c);
		v.addVertex(m, x0, y0, z0).setColor(c);
	}

	// ---------------- подсветка лута ----------------

	private static int rarityLevel(ItemStack st) {
		return switch (st.getRarity()) {
			case UNCOMMON -> 1;
			case RARE -> 2;
			case EPIC -> 3;
			default -> 0;
		};
	}

	private static boolean glowEligible(Entity e) {
		if (!on() || !settings.itemGlow.on() || !(e instanceof ItemEntity ie)) return false;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return false;
		int r = settings.glowRadius.i();
		if (mc.player.distanceToSqr(e) > (double) r * r) return false;
		return rarityLevel(ie.getItem()) >= settings.glowRarity.e().ordinal();
	}

	public static boolean shouldGlow(Entity e) {
		return glowEligible(e);
	}

	/** Цвет контура или -1 (не трогать). */
	public static int glowColor(Entity e) {
		if (!glowEligible(e)) return -1;
		ItemStack st = ((ItemEntity) e).getItem();
		return switch (st.getRarity()) {
			case UNCOMMON -> 0xFFFF55;
			case RARE -> 0x55FFFF;
			case EPIC -> 0xFF55FF;
			default -> settings.glowCommon.c() & 0xFFFFFF;
		};
	}
}
