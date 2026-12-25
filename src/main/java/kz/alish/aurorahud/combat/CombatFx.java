package kz.alish.aurorahud.combat;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.cosmetics.Voxel;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Логика раздела «Комбат»: хитбоксы, дистанция удара, CPS, тотемы, цвет вспышки, звуки и эффекты. */
public final class CombatFx {
	public static CombatSettings settings;
	public static volatile boolean hitboxesToggled = true;

	// дистанция удара
	public static float lastReach = -1;
	public static boolean lastCrit;
	public static long lastHitAt;
	private static int lastTargetId = -1;
	private static long lastTargetAt;
	private static boolean killShown;

	// CPS
	private static final Deque<Long> lClicks = new ArrayDeque<>(), rClicks = new ArrayDeque<>();
	private static boolean lDown, rDown;

	// тотемы
	public record Pop(String name, int total, long at) {
	}

	public static final List<Pop> pops = new ArrayList<>();
	private static final Map<String, Integer> popCount = new HashMap<>();
	private static String popWorld;

	// цвет вспышки урона
	public static DynamicTexture overlay;
	private static int appliedHitColor = 0;

	private CombatFx() {
	}

	public static boolean on() {
		return settings != null && HudManager.get().masterOn();
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (world.isClientSide()) onAttack(player, entity);
			return InteractionResult.PASS;
		});
	}

	private static void onAttack(Player p, Entity target) {
		if (!on()) return;
		Vec3 eye = p.getEyePosition();
		AABB box = target.getBoundingBox();
		double cx = Mth.clamp(eye.x, box.minX, box.maxX), cy = Mth.clamp(eye.y, box.minY, box.maxY), cz = Mth.clamp(eye.z, box.minZ, box.maxZ);
		lastReach = (float) eye.distanceTo(new Vec3(cx, cy, cz));
		lastCrit = p.fallDistance > 0 && !p.onGround() && !p.onClimbable() && !p.isInWater() && !p.hasEffect(MobEffects.BLINDNESS)
				&& !p.isPassenger() && p.getAttackStrengthScale(0.5f) > 0.9f;
		lastHitAt = System.currentTimeMillis();
		lastTargetId = target.getId();
		lastTargetAt = lastHitAt;
		killShown = false;
		playHitSound();
	}

	private static void playHitSound() {
		CombatSettings.HitSound hs = settings.hitSound.e();
		if (hs == CombatSettings.HitSound.OFF) return;
		SoundEvent ev = switch (hs) {
			case ORB -> SoundEvents.EXPERIENCE_ORB_PICKUP;
			case PLING -> SoundEvents.NOTE_BLOCK_PLING.value();
			case CHIME -> SoundEvents.AMETHYST_BLOCK_CHIME;
			case CRIT -> SoundEvents.PLAYER_ATTACK_CRIT;
			case BELL -> SoundEvents.NOTE_BLOCK_BELL.value();
			default -> null;
		};
		if (ev == null) return;
		float pitch = lastCrit ? 1.5f : 1.1f;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, settings.hitSoundVolume.f()));
	}

	// ------------------------------------------------------------------ тик

	public static void tick(Minecraft mc) {
		if (!on() || mc.level == null || mc.player == null) return;
		String w = kz.alish.aurorahud.map.MapStorage.worldId(mc);
		if (!w.equals(popWorld)) {
			popWorld = w;
			popCount.clear();
			pops.clear();
		}
		pops.removeIf(p -> System.currentTimeMillis() - p.at > 7000);
		// эффект убийства: цель, которую били последние 4 секунды, погибла
		if (lastTargetId >= 0 && !killShown && System.currentTimeMillis() - lastTargetAt < 4000) {
			Entity e = mc.level.getEntity(lastTargetId);
			if (e instanceof LivingEntity le && (le.isDeadOrDying() || le.getHealth() <= 0)) {
				killShown = true;
				killEffect(mc, e);
				if (e instanceof Player kp) kz.alish.aurorahud.stream.Moments.kill(kp);
			}
		}
		applyHitColor();
	}

	/** Этого игрока я бил последние несколько секунд. */
	public static boolean recentTarget(Player p) {
		return p.getId() == lastTargetId && System.currentTimeMillis() - lastTargetAt < 4000;
	}

	private static void killEffect(Minecraft mc, Entity e) {
		CombatSettings.KillFx fx = settings.killFx.e();
		if (fx == CombatSettings.KillFx.OFF) return;
		ParticleOptions p = switch (fx) {
			case SOULS -> ParticleTypes.SOUL;
			case HEARTS -> ParticleTypes.HEART;
			case FLAMES -> ParticleTypes.SOUL_FIRE_FLAME;
			case STARS -> ParticleTypes.END_ROD;
			case BLOOD -> ParticleTypes.CRIMSON_SPORE;
			default -> null;
		};
		if (p == null) return;
		var r = e.getRandom();
		double h = e.getBbHeight();
		for (int i = 0; i < 26; i++) {
			double a = i / 26.0 * Math.PI * 2;
			double sp = 0.08 + r.nextDouble() * 0.06;
			mc.level.addParticle(p, e.getX() + Math.cos(a) * 0.3, e.getY() + h * (0.3 + r.nextDouble() * 0.7), e.getZ() + Math.sin(a) * 0.3,
					Math.cos(a) * sp, 0.05 + r.nextDouble() * 0.12, Math.sin(a) * sp);
		}
	}

	/** Вызывается из mixin'а, когда у существа срабатывает тотем (событие 35). */
	public static void onTotem(LivingEntity e) {
		if (!on() || !settings.totemAlerts.on() || !(e instanceof Player p)) return;
		Minecraft mc = Minecraft.getInstance();
		String name = p.getName().getString();
		int n = popCount.merge(name, 1, Integer::sum);
		mc.execute(() -> {
			pops.add(new Pop(p == mc.player ? "Ты" : name, n, System.currentTimeMillis()));
			if (pops.size() > 5) pops.remove(0);
		});
	}

	// ------------------------------------------------------------------ CPS

	public static void frame(Minecraft mc) {
		long now = System.currentTimeMillis();
		boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
		if (l && !lDown) lClicks.add(now);
		if (r && !rDown) rClicks.add(now);
		lDown = l;
		rDown = r;
		while (!lClicks.isEmpty() && now - lClicks.peekFirst() > 1000) lClicks.pollFirst();
		while (!rClicks.isEmpty() && now - rClicks.peekFirst() > 1000) rClicks.pollFirst();
	}

	public static int cpsL() {
		return lClicks.size();
	}

	public static int cpsR() {
		return rClicks.size();
	}

	// ------------------------------------------------------------------ цвет вспышки урона

	private static void applyHitColor() {
		if (overlay == null) return;
		int target = settings.hitColorOn.on() ? Colors.withAlpha(settings.hitColor.c(), Math.round(255 * settings.hitAlpha.i() / 100f)) : 0xB2FF0000;
		if (target == appliedHitColor) return;
		NativeImage img = overlay.getPixels();
		if (img == null) return;
		for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setPixel(x, y, target);
		overlay.upload();
		appliedHitColor = target;
	}

	// ------------------------------------------------------------------ хитбоксы

	public static void toggleHitboxes() {
		if (settings == null) return;
		settings.hitboxes.toggle();
		HudManager.get().save();
		Minecraft.getInstance().gui.setOverlayMessage(net.minecraft.network.chat.Component.literal(
				"Хитбоксы: " + (settings.hitboxes.on() ? "вкл" : "выкл")), false);
	}

	private static int colorOf(Entity e) {
		if (e instanceof Player) return settings.hbPlayers.on() ? settings.hbPlayerColor.c() : 0;
		if (e instanceof Enemy) return settings.hbHostile.on() ? settings.hbHostileColor.c() : 0;
		if (e instanceof Animal || e instanceof Npc || e instanceof LivingEntity) return settings.hbPassive.on() ? settings.hbPassiveColor.c() : 0;
		if (e instanceof ItemEntity || e instanceof Projectile) return settings.hbItems.on() ? settings.hbItemColor.c() : 0;
		return 0;
	}

	public static void renderWorld(WorldRenderContext ctx) {
		if (!on() || !settings.hitboxes.on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		PoseStack ps = new PoseStack();
		double range = settings.hbRange.i();
		float t = 0.012f * settings.hbThickness.f();
		Entity target = mc.crosshairPickEntity;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player) continue; // свой хитбокс не рисуем — мешает в F5
			if (e.isInvisible() && !(e instanceof Player)) continue;
			if (e.distanceToSqr(mc.player) > range * range) continue;
			int col = colorOf(e);
			if (col == 0) continue;
			if (settings.hbHealth.on() && e instanceof LivingEntity hl && hl.getMaxHealth() > 0) {
				float hp = Mth.clamp(hl.getHealth() / hl.getMaxHealth(), 0f, 1f);
				col = Colors.lerp(0xFFFF4040, 0xFF5CFF7A, hp);
			}
			if (settings.hbHurt.on() && e instanceof LivingEntity hurt && hurt.hurtTime > 0) {
				col = Colors.lerp(col, 0xFFFF2A2A, Math.min(1f, (hurt.hurtTime - pt) / 8f));
			}
			boolean isTarget = settings.hbTarget.on() && e == target;
			if (isTarget) {
				float pulse = 0.55f + 0.45f * Mth.sin((mc.level.getGameTime() + pt) * 0.35f);
				col = Colors.lerp(col, 0xFFFFFFFF, 0.35f + 0.4f * pulse);
			}
			double ox = Mth.lerp(pt, e.xo, e.getX()) - e.getX(), oy = Mth.lerp(pt, e.yo, e.getY()) - e.getY(), oz = Mth.lerp(pt, e.zo, e.getZ()) - e.getZ();
			AABB b = e.getBoundingBox().move(ox - cam.x, oy - cam.y, oz - cam.z);
			// чем дальше — тем прозрачнее, но не исчезает
			float fade = (float) Mth.clamp(1.0 - Math.sqrt(e.distanceToSqr(mc.player)) / range * 0.55, 0.45, 1.0);
			var m = ps.last().pose();
			if (settings.hbFill.on()) {
				Voxel.cube(v, m, (float) b.minX, (float) b.minY, (float) b.minZ, (float) b.maxX, (float) b.maxY, (float) b.maxZ,
						Colors.withAlpha(col, Math.round((isTarget ? 52 : 30) * fade)));
			}
			if (settings.hbGlow.on()) box(v, ps, b, t * 2.8f, Colors.withAlpha(col, Math.round(55 * fade)));
			box(v, ps, b, isTarget ? t * 1.4f : t, Colors.withAlpha(col, Math.round(240 * fade)));
			// уголки ярче — бокс читается даже в толпе
			float cs = t * 2.2f;
			for (int ci = 0; ci < 8; ci++) {
				float cx = (float) ((ci & 1) == 0 ? b.minX : b.maxX), cy = (float) ((ci & 2) == 0 ? b.minY : b.maxY), cz = (float) ((ci & 4) == 0 ? b.minZ : b.maxZ);
				Voxel.cube(v, m, cx - cs, cy - cs, cz - cs, cx + cs, cy + cs, cz + cs, Colors.withAlpha(Colors.lerp(col, 0xFFFFFFFF, 0.35f), Math.round(250 * fade)));
			}
			if (e instanceof LivingEntity le) {
				if (settings.hbEyes.on()) {
					float ey = (float) (b.minY + le.getEyeHeight());
					edgeX(v, ps, b.minX, b.maxX, ey, b.minZ, t, 0xE0FF3B3B);
					edgeX(v, ps, b.minX, b.maxX, ey, b.maxZ, t, 0xE0FF3B3B);
					edgeZ(v, ps, b.minX, ey, b.minZ, b.maxZ, t, 0xE0FF3B3B);
					edgeZ(v, ps, b.maxX, ey, b.minZ, b.maxZ, t, 0xE0FF3B3B);
				}
				if (settings.hbLook.on()) {
					Vec3 look = le.getViewVector(pt);
					double sx = (b.minX + b.maxX) / 2, sy = b.minY + le.getEyeHeight(), sz = (b.minZ + b.maxZ) / 2;
					for (int i = 0; i < 16; i++) {
						double k = i / 16.0 * 1.8;
						float px = (float) (sx + look.x * k), py = (float) (sy + look.y * k), pz = (float) (sz + look.z * k);
						Voxel.cube(v, ps.last().pose(), px - t, py - t, pz - t, px + t, py + t, pz + t, 0xE04A9BFF);
					}
				}
			}
		}
	}

	private static void box(VertexConsumer v, PoseStack ps, AABB b, float t, int c) {
		float x0 = (float) b.minX, y0 = (float) b.minY, z0 = (float) b.minZ, x1 = (float) b.maxX, y1 = (float) b.maxY, z1 = (float) b.maxZ;
		var m = ps.last().pose();
		// 12 рёбер тонкими брусками
		Voxel.cube(v, m, x0 - t, y0 - t, z0 - t, x1 + t, y0 + t, z0 + t, c);
		Voxel.cube(v, m, x0 - t, y0 - t, z1 - t, x1 + t, y0 + t, z1 + t, c);
		Voxel.cube(v, m, x0 - t, y1 - t, z0 - t, x1 + t, y1 + t, z0 + t, c);
		Voxel.cube(v, m, x0 - t, y1 - t, z1 - t, x1 + t, y1 + t, z1 + t, c);
		Voxel.cube(v, m, x0 - t, y0 - t, z0 - t, x0 + t, y0 + t, z1 + t, c);
		Voxel.cube(v, m, x1 - t, y0 - t, z0 - t, x1 + t, y0 + t, z1 + t, c);
		Voxel.cube(v, m, x0 - t, y1 - t, z0 - t, x0 + t, y1 + t, z1 + t, c);
		Voxel.cube(v, m, x1 - t, y1 - t, z0 - t, x1 + t, y1 + t, z1 + t, c);
		Voxel.cube(v, m, x0 - t, y0 - t, z0 - t, x0 + t, y1 + t, z0 + t, c);
		Voxel.cube(v, m, x1 - t, y0 - t, z0 - t, x1 + t, y1 + t, z0 + t, c);
		Voxel.cube(v, m, x0 - t, y0 - t, z1 - t, x0 + t, y1 + t, z1 + t, c);
		Voxel.cube(v, m, x1 - t, y0 - t, z1 - t, x1 + t, y1 + t, z1 + t, c);
	}

	private static void edgeX(VertexConsumer v, PoseStack ps, double x0, double x1, float y, double z, float t, int c) {
		Voxel.cube(v, ps.last().pose(), (float) x0, y - t * 0.7f, (float) z - t * 0.7f, (float) x1, y + t * 0.7f, (float) z + t * 0.7f, c);
	}

	private static void edgeZ(VertexConsumer v, PoseStack ps, double x, float y, double z0, double z1, float t, int c) {
		Voxel.cube(v, ps.last().pose(), (float) x - t * 0.7f, y - t * 0.7f, (float) z0, (float) x + t * 0.7f, y + t * 0.7f, (float) z1, c);
	}
}
