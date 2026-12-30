package kz.alish.aurorahud.extras;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.cosmetics.Voxel;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.ThrowablePotionItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class ExtrasFx {
	public static ExtrasSettings settings;

	private record Pop(double x, double y, double z, float amount, long born, boolean heal) {
	}

	private static final Map<Integer, Float> lastHp = new HashMap<>();
	private static final List<Pop> pops = new ArrayList<>();

	private ExtrasFx() {
	}

	private static boolean on() {
		return settings != null && kz.alish.aurorahud.combat.CombatFx.settings != null && HudManager.get().masterOn();
	}

	private static kz.alish.aurorahud.combat.CombatSettings cs() {
		return kz.alish.aurorahud.combat.CombatFx.settings;
	}

	// ------------------------------------------------------------------ время и погода

	/** -1 — не трогать. */
	public static long timeOverride() {
		if (!on()) return -1;
		return switch (settings.time.e()) {
			case OFF -> -1;
			case MORNING -> 1000;
			case DAY -> 6000;
			case SUNSET -> 12500;
			case NIGHT -> 18000;
			case CUSTOM -> settings.customTime.i();
		};
	}

	public static boolean clearWeather() {
		return on() && settings.clearWeather.on();
	}

	// ------------------------------------------------------------------ урон

	public static void tick(Minecraft mc) {
		if (!on() || mc.level == null || mc.player == null) {
			lastHp.clear();
			pops.clear();
			return;
		}
		if (!cs().damageNumbers.on()) {
			lastHp.clear();
			return;
		}
		Map<Integer, Float> seen = new HashMap<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity le) || e instanceof ArmorStand) continue;
			if (e.distanceToSqr(mc.player) > 48 * 48) continue;
			float hp = le.getHealth();
			Float prev = lastHp.get(e.getId());
			seen.put(e.getId(), hp);
			if (prev == null) continue;
			float d = prev - hp;
			if (d > 0.05f && e != mc.player) {
				pops.add(new Pop(e.getX() + (Math.random() - 0.5) * 0.5, e.getY() + e.getBbHeight() * 0.75, e.getZ() + (Math.random() - 0.5) * 0.5,
						d, System.currentTimeMillis(), false));
			} else if (d < -0.05f && cs().heals.on() && e != mc.player) {
				pops.add(new Pop(e.getX(), e.getY() + e.getBbHeight() * 0.75, e.getZ(), -d, System.currentTimeMillis(), true));
			}
		}
		lastHp.clear();
		lastHp.putAll(seen);
		if (pops.size() > 64) pops.subList(0, pops.size() - 64).clear();
	}

	private static String fmt(float v) {
		return v >= 10 || Math.abs(v - Math.round(v)) < 0.05f ? String.valueOf(Math.round(v)) : String.format("%.1f", v);
	}

	/** Цифры урона и полоски здоровья — поверх мира, в экранных координатах. */
	public static void renderHud(GuiGraphicsExtractor g, Projector proj) {
		if (!on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		if (settings.offlineBanner.on() && kz.alish.aurorahud.net.PingTracker.offline()) {
			String t = "⚠ Нет связи с сервером · " + kz.alish.aurorahud.net.PingTracker.waitingMs() / 1000 + " с";
			int w = kz.alish.aurorahud.render.Draw.width(t) + 16, x = (g.guiWidth() - w) / 2, y = 6;
			kz.alish.aurorahud.render.Draw.round(g, x, y, x + w, y + 16, 4, 0xD0200810);
			kz.alish.aurorahud.render.Draw.outline(g, x, y, x + w, y + 16, 4, (System.currentTimeMillis() / 400) % 2 == 0 ? 0xFFFF4D5E : 0x80FF4D5E);
			kz.alish.aurorahud.render.Draw.text(g, t, x + 8, y + 4, 0xFFFF6A78);
		}
		if (cs().healthBars.on()) healthBars(g, proj, mc);
		if (!cs().damageNumbers.on() || pops.isEmpty()) return;
		long now = System.currentTimeMillis();
		Iterator<Pop> it = pops.iterator();
		while (it.hasNext()) {
			Pop p = it.next();
			float t = (now - p.born) / 1100f;
			if (t >= 1) {
				it.remove();
				continue;
			}
			double[] s = proj.project(p.x, p.y + t * 0.9, p.z);
			if (s[2] < 0.1) continue;
			double dist = Math.sqrt(Math.pow(p.x - proj.camX, 2) + Math.pow(p.y - proj.camY, 2) + Math.pow(p.z - proj.camZ, 2));
			boolean big = !p.heal && p.amount >= 6;
			float pop = t < 0.15f ? 0.6f + t / 0.15f * 0.6f : 1.2f - Math.min(0.2f, (t - 0.15f));
			float sc = (float) Math.max(0.6, Math.min(2.2, 10 / Math.max(1, dist) + 0.6)) * cs().damageScale.f() * pop * (big ? 1.35f : 1f);
			int col = p.heal ? Theme.get(Theme.Slot.GOOD) : big ? 0xFFFF5A3C : Theme.get(Theme.Slot.WARN);
			float a = t > 0.6f ? 1 - (t - 0.6f) / 0.4f : 1f;
			String text = (p.heal ? "+" : big ? "✦ " : "-") + fmt(p.amount);
			float old = Draw.alpha;
			Draw.alpha = a;
			Draw.textScaled(g, text, (float) s[0], (float) s[1], sc, col, true);
			Draw.alpha = old;
		}
	}

	private static void healthBars(GuiGraphicsExtractor g, Projector proj, Minecraft mc) {
		double range = cs().hbarRange.i();
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Entity target = mc.crosshairPickEntity;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity le) || e == mc.player || e instanceof ArmorStand || !e.isAlive()) continue;
			if (e instanceof Player && !cs().hbarPlayers.on()) continue;
			if (e.isInvisible()) continue;
			if (e.distanceToSqr(mc.player) > range * range) continue;
			float hp = le.getHealth(), max = Math.max(1f, le.getMaxHealth());
			if (cs().hbarOnlyDamaged.on() && hp >= max - 0.01f && e != target) continue;
			double x = Mth.lerp(pt, e.xo, e.getX()), y = Mth.lerp(pt, e.yo, e.getY()) + e.getBbHeight() + (e instanceof Player ? 0.75 : 0.45),
					z = Mth.lerp(pt, e.zo, e.getZ());
			double[] s = proj.project(x, y, z);
			if (s[2] < 0.1 || s[0] < -40 || s[0] > proj.w + 40 || s[1] < -20 || s[1] > proj.h + 20) continue;
			double dist = Math.sqrt(e.distanceToSqr(mc.player));
			float sc = (float) Math.max(0.55, Math.min(1.4, 8 / Math.max(1, dist) + 0.45));
			float ratio = Math.max(0, Math.min(1, hp / max));
			int col = ratio > 0.6f ? Theme.get(Theme.Slot.GOOD) : ratio > 0.3f ? Theme.get(Theme.Slot.WARN) : 0xFFFF5A5A;
			g.pose().pushMatrix();
			g.pose().translate((float) s[0], (float) s[1]);
			g.pose().scale(sc, sc);
			int w = 34, h = 5;
			Draw.round(g, -w / 2 - 1, -h / 2 - 1, w / 2 + 1, h / 2 + 1, 2, 0xB0000000);
			Draw.gradientH(g, -w / 2, -h / 2, -w / 2 + Math.round(w * ratio), h / 2, Colors.shade(col, -0.25f), col);
			if (le.getAbsorptionAmount() > 0) {
				float ab = Math.min(1, le.getAbsorptionAmount() / max);
				Draw.rect(g, -w / 2, -h / 2, -w / 2 + Math.round(w * ab), -h / 2 + 1, 0xFFFFD166);
			}
			if (e == target) Draw.outline(g, -w / 2 - 1, -h / 2 - 1, w / 2 + 1, h / 2 + 1, 2, Theme.get(Theme.Slot.ACCENT));
			if (cs().hbarNumbers.on()) {
				String t = fmt(hp) + "/" + fmt(max);
				Draw.textScaled(g, t, 0, -h / 2f - 7.5f, 0.65f, 0xFFFFFFFF, true);
			}
			g.pose().popMatrix();
		}
	}

	// ------------------------------------------------------------------ траектории

	private record Shot(double speed, double gravity, double drag, float pitchOffset, boolean ok) {
		static final Shot NONE = new Shot(0, 0, 0, 0, false);
	}

	private static Shot shotFor(Player p) {
		ItemStack use = p.isUsingItem() ? p.getUseItem() : ItemStack.EMPTY;
		if (use.getItem() instanceof BowItem) {
			float power = BowItem.getPowerForTime(p.getTicksUsingItem());
			return power < 0.1f ? Shot.NONE : new Shot(power * 3.0, 0.05, 0.99, 0, true);
		}
		if (use.getItem() instanceof TridentItem) return new Shot(2.5, 0.05, 0.99, 0, true);
		for (ItemStack st : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
			var it = st.getItem();
			if (it instanceof CrossbowItem && CrossbowItem.isCharged(st)) return new Shot(3.15, 0.05, 0.99, 0, true);
			if (it instanceof SnowballItem || it instanceof EggItem || it instanceof EnderpearlItem) return new Shot(1.5, 0.03, 0.99, 0, true);
			if (it instanceof ThrowablePotionItem) return new Shot(0.5, 0.05, 0.99, -20, true);
			if (it instanceof ExperienceBottleItem) return new Shot(0.7, 0.07, 0.99, -20, true);
		}
		return Shot.NONE;
	}

	public static void renderWorld(WorldRenderContext ctx) {
		if (!on() || !cs().trajectories.on()) return;
		Minecraft mc = Minecraft.getInstance();
		Player p = mc.player;
		if (p == null || mc.level == null || !mc.options.getCameraType().isFirstPerson() && false) return;
		Shot shot = shotFor(p);
		if (!shot.ok) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		float yaw = p.getViewYRot(pt), pitch = p.getViewXRot(pt) + shot.pitchOffset;
		double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
		Vec3 dir = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
		Vec3 eye = p.getEyePosition(pt);
		Vec3 pos = eye.add(-Math.cos(yr) * 0.16, -0.1, -Math.sin(yr) * 0.16);
		Vec3 mv = p.getDeltaMovement();
		Vec3 vel = dir.scale(shot.speed).add(mv.x, p.onGround() ? 0 : mv.y, mv.z);

		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		int acc = Theme.get(Theme.Slot.ACCENT);
		Vec3 hit = null;
		Entity hitEntity = null;
		List<Vec3> pts = new ArrayList<>();
		for (int i = 0; i < 300; i++) {
			Vec3 next = pos.add(vel);
			var bh = mc.level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			Vec3 end = bh.getType() != HitResult.Type.MISS ? bh.getLocation() : next;
			if (cs().trajectoryEntities.on() && i > 1) {
				AABB box = new AABB(pos, end).inflate(1.0);
				double best = Double.MAX_VALUE;
				for (Entity e : mc.level.getEntities(p, box, e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
					var o = e.getBoundingBox().inflate(0.3).clip(pos, end);
					if (o.isPresent()) {
						double d = pos.distanceToSqr(o.get());
						if (d < best) {
							best = d;
							hitEntity = e;
							end = o.get();
						}
					}
				}
			}
			pts.add(pos);
			if (hitEntity != null || bh.getType() != HitResult.Type.MISS) {
				hit = end;
				break;
			}
			pos = next;
			vel = vel.scale(shot.drag).subtract(0, shot.gravity, 0);
			if (pos.y < mc.level.getMinY() - 16) break;
		}
		PoseStack ps = new PoseStack();
		for (int i = 2; i < pts.size(); i++) {
			Vec3 a = pts.get(i);
			float f = i / (float) Math.max(1, pts.size());
			int c = Colors.withAlpha(acc, Math.round(220 - 120 * f));
			float s = 0.035f;
			Voxel.cube(v, ps.last().pose(), (float) (a.x - cam.x) - s, (float) (a.y - cam.y) - s, (float) (a.z - cam.z) - s,
					(float) (a.x - cam.x) + s, (float) (a.y - cam.y) + s, (float) (a.z - cam.z) + s, c);
			// промежуточные точки между шагами — линия выглядит сплошной
			if (i + 1 < pts.size()) {
				Vec3 b = pts.get(i + 1);
				for (int k = 1; k < 3; k++) {
					Vec3 m = a.lerp(b, k / 3.0);
					Voxel.cube(v, ps.last().pose(), (float) (m.x - cam.x) - s, (float) (m.y - cam.y) - s, (float) (m.z - cam.z) - s,
							(float) (m.x - cam.x) + s, (float) (m.y - cam.y) + s, (float) (m.z - cam.z) + s, c);
				}
			}
		}
		if (hit != null) {
			int c = hitEntity != null ? 0xE0FF4060 : Colors.withAlpha(acc, 200);
			float r = hitEntity != null ? 0.35f : 0.25f;
			float hx = (float) (hit.x - cam.x), hy = (float) (hit.y - cam.y), hz = (float) (hit.z - cam.z);
			Voxel.cube(v, ps.last().pose(), hx - r, hy - 0.02f, hz - r, hx + r, hy + 0.02f, hz + r, c);
			Voxel.cube(v, ps.last().pose(), hx - 0.04f, hy - r, hz - 0.04f, hx + 0.04f, hy + r, hz + 0.04f, c);
		}
	}
}
