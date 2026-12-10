package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.joml.Matrix4f;

/**
 * Объёмная косметика из кубиков, привязанная к телу и голове игрока.
 * Локальные оси после поворота по телу: +X — влево, +Y — вверх, +Z — вперёд.
 */
public final class CosmeticsRender {
	private static boolean failed;

	/** Состояние анимации ушек и хвоста для каждого игрока (сглаженная скорость, поворот и т. п.). */
	static final class Anim {
		float speed, vspeed, turn, lastYaw = Float.NaN, wagBoost;
		Tails.Sim tail;
		long lastNs;
		// питомец у чужих игроков
		Vec3 petPos;
		float petYaw;
	}

	private static final Map<UUID, Anim> ANIM = new HashMap<>();

	private CosmeticsRender() {
	}

	private static Anim anim(Player p) {
		return ANIM.computeIfAbsent(p.getUUID(), k -> new Anim());
	}

	public static void render(WorldRenderContext ctx) {
		CosmeticsSettings s = CosmeticsFx.settings;
		if (failed || s == null || !HudManager.get().masterOn()) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer self = mc.player;
		if (self == null || mc.level == null) return;
		try {
			if (s.enabled.on()) {
				Look mine = Look.of(s);
				if (CosmeticsFx.voxelPetActive()) drawPet(ctx, mc, mine);
				boolean hidden = self.isInvisible() || self.isSpectator() || mc.options.getCameraType().isFirstPerson() && !s.firstPerson.on();
				if (!hidden) draw(ctx, mc, self, mine);
			}
			// другие игроки с Aurora HUD
			if (s.showOthers.on()) {
				for (AbstractClientPlayer o : mc.level.players()) {
					if (o == self || o.isInvisible() || o.isSpectator() || o.distanceToSqr(self) > (double) kz.alish.aurorahud.perf.PerfFx.cosmeticsRange() * kz.alish.aurorahud.perf.PerfFx.cosmeticsRange()) continue;
					Look l = CosmeticSync.lookFor(o);
					if (l == null) continue;
					draw(ctx, mc, o, l);
					if (l.pet != null && l.pet.voxel()) drawRemotePet(ctx, mc, o, l);
				}
			}
			if (ANIM.size() > 128) ANIM.clear();
		} catch (Throwable t) {
			failed = true;
			AuroraHud.LOGGER.error("Объёмная косметика отключена из-за ошибки", t);
		}
	}

	private static void drawPet(WorldRenderContext ctx, Minecraft mc, Look l) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		Vec3 pos = CosmeticsFx.voxelPos(pt);
		if (pos == null) return;
		float size = l.petSize * 1.6f * (mc.player != null ? Math.max(0.05f, mc.player.getScale()) : 1f);
		float time = (System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000f;
		VertexConsumer v = EntityVC.of(ctx.consumers(), pos.add(0, 0.3, 0));
		PoseStack ps = new PoseStack();
		ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		ps.mulPose(Axis.YP.rotationDegrees(-CosmeticsFx.voxelYaw(pt)));
		ps.scale(size, size, size);
		VoxelPets.draw(v, ps, CosmeticsFx.voxelType(), l.petBody, l.petAccent, time);
	}

	/** Питомец из кубиков у другого игрока: плавно следует за ним сбоку. */
	private static void drawRemotePet(WorldRenderContext ctx, Minecraft mc, AbstractClientPlayer p, Look l) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Anim a = anim(p);
		Vec3 pp = p.getPosition(pt);
		double yaw = Math.toRadians(Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot));
		float time = (System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000f;
		Vec3 target = new Vec3(pp.x - Math.cos(yaw) * 1.3 + Math.sin(yaw) * 0.45, pp.y + p.getBbHeight() * 0.62 + Math.sin(time * 2.4) * 0.05,
				pp.z - Math.sin(yaw) * 1.3 - Math.cos(yaw) * 0.45);
		if (a.petPos == null || a.petPos.distanceToSqr(target) > 64) a.petPos = target;
		a.petPos = a.petPos.lerp(target, 0.08);
		a.petYaw = Mth.rotLerp(0.1f, a.petYaw, (float) Math.toDegrees(yaw));
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		VertexConsumer v = EntityVC.of(ctx.consumers(), a.petPos.add(0, 0.3, 0));
		PoseStack ps = new PoseStack();
		ps.translate(a.petPos.x - cam.x, a.petPos.y - cam.y, a.petPos.z - cam.z);
		ps.mulPose(Axis.YP.rotationDegrees(-a.petYaw));
		float size = l.petSize * 1.6f * Math.max(0.05f, p.getScale());
		ps.scale(size, size, size);
		VoxelPets.draw(v, ps, l.pet, l.petBody, l.petAccent, time);
	}

	private static void draw(WorldRenderContext ctx, Minecraft mc, Player p, Look l) {
		if (l.wings == CosmeticsSettings.Wings.NONE && l.head == CosmeticsSettings.Head.NONE
				&& l.back == CosmeticsSettings.Back.NONE && l.orbit == CosmeticsSettings.Orbit.NONE) return;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		Vec3 pos = p.getPosition(pt);
		float bodyYaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
		float headYaw = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot);
		float pitch = p.getViewXRot(pt);
		float time = (System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000f;
		boolean crouch = p.isCrouching();
		float crouchDrop = crouch ? 0.2f : 0f;
		Anim a = anim(p);
		updateAnim(a, p, bodyYaw);

		if (p.isSleeping()) return;
		VertexConsumer v = EntityVC.of(ctx.consumers(), pos.add(0, Math.min(1.0, p.getBbHeight() * 0.6), 0));
		PoseStack ps = new PoseStack();
		ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		// размер игрока (атрибут scale, зелья/команды уменьшения и увеличения) — косметика масштабируется вместе с ним
		float scale = Math.max(0.05f, p.getScale());
		ps.scale(scale, scale, scale);

		// поза тела как у ванильной модели: плавание/ползание и полёт на элитрах кладут тело вперёд
		float swim = p.getSwimAmount(pt);
		float poseAngle = 0f;
		boolean poseShift = false;
		if (p.isFallFlying()) {
			float ticks = p.getFallFlyingTicks() + pt;
			float k = Mth.clamp(ticks * ticks / 100f, 0f, 1f);
			poseAngle = k * (90f + pitch);
		} else if (swim > 0) {
			float target = p.isInWater() ? 90f + pitch : 90f;
			poseAngle = Mth.lerp(swim, 0f, target);
			poseShift = p.isVisuallySwimming();
		}
		Tails.poseAngle = poseAngle;
		Tails.poseShift = poseShift;

		// ---- всё, что крепится к телу ----
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
		applyPose(ps, poseAngle, poseShift);
		if (crouch) {
			ps.translate(0, 0, -0.1);
		}
		boolean chestplate = !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
		float backZ = chestplate ? -0.2f : -0.16f;

		if (!(l.wings == CosmeticsSettings.Wings.NONE) && !p.isFallFlying()) {
			drawWings(v, ps, l, time, 1.38f - crouchDrop, backZ, p.isSprinting() || !p.onGround());
		}
		boolean tail = l.back == CosmeticsSettings.Back.CAT_TAIL || l.back == CosmeticsSettings.Back.FOX_TAIL;
		if (!(l.back == CosmeticsSettings.Back.NONE) && !tail) drawBack(v, ps, l, time, crouchDrop, backZ, p, a);
		ps.popPose();
		// хвост с физикой — в мировых осях (ps стоит в позиции игрока без поворота)
		if (tail) Tails.draw(v, ps.last().pose(), pos, bodyYaw, l, time, crouchDrop, backZ - (crouch ? 0.1f : 0f), p, a,
				l.back == CosmeticsSettings.Back.FOX_TAIL);

		// ---- орбиты: вокруг игрока, без привязки к повороту ----
		if (!(l.orbit == CosmeticsSettings.Orbit.NONE)) drawOrbit(v, ps, l, time, p.getBbHeight() / scale);

		// ---- голова ----
		if (!(l.head == CosmeticsSettings.Head.NONE)) {
			ps.pushPose();
			ps.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
			applyPose(ps, poseAngle, poseShift);
			// шея: 24 px модели × 0.9375 (масштаб игрока) = 1.406 блока
			float neck = 1.406f - crouchDrop - (crouch ? 0.07f : 0f);
			ps.translate(0, neck, 0);
			ps.mulPose(Axis.YP.rotationDegrees(-Mth.wrapDegrees(headYaw - bodyYaw)));
			// в позе лёжа голова смотрит вперёд: суммарный наклон = наклон тела + наклон головы
			ps.mulPose(Axis.XP.rotationDegrees(pitch - poseAngle));
			drawHead(v, ps, l, time, !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), p, a);
			ps.popPose();
		}
	}

	/** Поворот тела из стоячей позы: вокруг ног вперёд на angle°, как ванильная модель при плавании и полёте. */
	static void applyPose(PoseStack ps, float angle, boolean shift) {
		if (angle == 0f) return;
		ps.mulPose(Axis.XP.rotationDegrees(angle));
		if (shift) ps.translate(0, -1.0, -0.3);
	}

	/** Сглаженная скорость движения и поворота — от них зависят хвост и уши. */
	private static void updateAnim(Anim a, Player p, float bodyYaw) {
		long now = System.nanoTime();
		float dt = a.lastNs == 0 ? 0.016f : Math.min(0.1f, (now - a.lastNs) / 1e9f);
		a.lastNs = now;
		Vec3 d = p.getDeltaMovement();
		double yr = Math.toRadians(bodyYaw);
		// скорость вперёд в локальных осях тела
		float fwd = (float) (-d.x * Math.sin(yr) + d.z * Math.cos(yr));
		float k = 1 - (float) Math.exp(-dt * 6);
		a.speed += (fwd * 20 - a.speed) * k;
		a.vspeed += ((float) d.y * 20 - a.vspeed) * k;
		if (Float.isNaN(a.lastYaw)) a.lastYaw = bodyYaw;
		float turnRate = Mth.wrapDegrees(bodyYaw - a.lastYaw) / Math.max(dt, 0.001f);
		a.lastYaw = bodyYaw;
		a.turn += (Mth.clamp(turnRate, -400, 400) - a.turn) * (1 - (float) Math.exp(-dt * 4));
		a.wagBoost += ((p.hurtTime > 0 ? 1f : 0f) - a.wagBoost) * (1 - (float) Math.exp(-dt * 3));
	}

	// ---------------- крылья ----------------

	private static void drawWings(VertexConsumer v, PoseStack ps, Look l, float t, float y, float z, boolean active) {
		String[] shape = switch (l.wings) {
			case ANGEL -> Models.ANGEL;
			case DEMON -> Models.DEMON;
			case DRAGON -> Models.DRAGON;
			case BUTTERFLY -> Models.BUTTERFLY;
			case FAIRY -> Models.FAIRY;
			case BAT -> Models.BAT;
			default -> null;
		};
		if (shape == null) return;
		int c1 = l.wingsColor, c2 = l.wingsColor2;
		int c3 = Colors.shade(c2, -0.35f);
		if ((l.wings == CosmeticsSettings.Wings.FAIRY)) {
			c1 = Colors.withAlpha(c1, 230);
			c2 = Colors.withAlpha(c2, 140);
		}
		int[] pal = {c1, c2, c3};
		float px = 0.055f * l.wingsSize;
		float speed = (active ? 2.2f : 1f) * l.wingsFlap;
		float flap = l.wingsFlap <= 0.001f ? 0 : (float) Math.sin(t * 3.2f * speed) * (active ? 22 : 12);
		float open = 18 + flap;
		float h = shape.length * px;
		// side = +1 — левое крыло (растёт по +X), -1 — правое (по -X).
		// Поворот вокруг вертикали у позвоночника отводит кончики крыльев назад (-Z).
		for (int side = -1; side <= 1; side += 2) {
			ps.pushPose();
			ps.translate(side * 0.04f, y, z);
			ps.mulPose(Axis.YP.rotationDegrees(side * open));
			ps.translate(0, -h * 0.55f, 0);
			Voxel.sprite(v, ps.last().pose(), shape, pal, px, px * 0.7f, side < 0);
			ps.popPose();
		}
	}

	// ---------------- голова ----------------

	private static void drawHead(VertexConsumer v, PoseStack ps, Look l, float t, boolean helmet, Player pl, Anim an) {
		Matrix4f m = ps.last().pose();
		int c1 = l.headColor, c2 = l.headColor2;
		// макушка: 8 px × 0.9375 = 0.469 над шеей
		float top = helmet ? 0.53f : 0.469f;
		float p = 1 / 16f;
		switch (l.head) {
			case HALO -> {
				ps.pushPose();
				ps.translate(0, top + 0.18f + (float) Math.sin(t * 2) * 0.02f, 0);
				ps.mulPose(Axis.YP.rotationDegrees(t * 40));
				Matrix4f hm = ps.last().pose();
				int n = 20;
				for (int i = 0; i < n; i++) {
					double a = i * Math.PI * 2 / n;
					float x = (float) Math.cos(a) * 0.27f, z = (float) Math.sin(a) * 0.27f;
					Voxel.cubeC(v, hm, x, 0, z, 0.06f, 0.035f, 0.06f, i % 5 == 0 ? Colors.shade(c1, 0.3f) : c1);
				}
				ps.popPose();
			}
			case CROWN -> {
				float r = 0.27f;
				// обод
				Voxel.cube(v, m, -r, top, -r, r, top + 0.08f, -r + p, c1);
				Voxel.cube(v, m, -r, top, r - p, r, top + 0.08f, r, c1);
				Voxel.cube(v, m, -r, top, -r, -r + p, top + 0.08f, r, c1);
				Voxel.cube(v, m, r - p, top, -r, r, top + 0.08f, r, c1);
				// зубцы и камни
				float[] xs = {-r, -0.06f, r - 0.1f};
				for (float x : xs) {
					Voxel.cube(v, m, x, top + 0.08f, -r, x + 0.1f, top + 0.18f, -r + p, c1);
					Voxel.cube(v, m, x, top + 0.08f, r - p, x + 0.1f, top + 0.18f, r, c1);
					Voxel.cube(v, m, -r, top + 0.08f, x, -r + p, top + 0.18f, x + 0.1f, c1);
					Voxel.cube(v, m, r - p, top + 0.08f, x, r, top + 0.18f, x + 0.1f, c1);
				}
				Voxel.cubeC(v, m, 0, top + 0.04f, -r - 0.005f, 0.07f, 0.05f, 0.02f, c2);
				Voxel.cubeC(v, m, 0, top + 0.04f, r + 0.005f, 0.07f, 0.05f, 0.02f, c2);
			}
			case CAT_EARS -> Ears.draw(v, ps, l, t, top, pl, an, false);
			case FOX_EARS -> Ears.draw(v, ps, l, t, top, pl, an, true);
			case BUNNY_EARS -> {
				float wob = (float) Math.sin(t * 2.5f) * 6;
				for (int side = -1; side <= 1; side += 2) {
					ps.pushPose();
					ps.translate(side * 0.12f, top, 0);
					ps.mulPose(Axis.ZP.rotationDegrees(side * (10 + wob)));
					Matrix4f em = ps.last().pose();
					Voxel.cube(v, em, -0.05f, 0, -0.025f, 0.05f, 0.42f, 0.025f, c1);
					Voxel.cube(v, em, -0.03f, 0.04f, 0.025f, 0.03f, 0.36f, 0.035f, c2);
					ps.popPose();
				}
			}
			case HORNS -> {
				for (int side = -1; side <= 1; side += 2) {
					float x = side * 0.18f;
					Voxel.cubeC(v, m, x, top + 0.03f, 0.05f, 0.09f, 0.08f, 0.09f, c1);
					Voxel.cubeC(v, m, x + side * 0.03f, top + 0.1f, 0.03f, 0.07f, 0.08f, 0.07f, c1);
					Voxel.cubeC(v, m, x + side * 0.07f, top + 0.17f, 0.0f, 0.05f, 0.07f, 0.05f, Colors.lerp(c1, c2, 0.5f));
					Voxel.cubeC(v, m, x + side * 0.1f, top + 0.23f, -0.03f, 0.035f, 0.06f, 0.035f, c2);
				}
			}
			case TOP_HAT -> {
				Voxel.cube(v, m, -0.36f, top, -0.36f, 0.36f, top + 0.04f, 0.36f, c1);
				Voxel.cube(v, m, -0.22f, top + 0.04f, -0.22f, 0.22f, top + 0.42f, 0.22f, c1);
				Voxel.cube(v, m, -0.225f, top + 0.06f, -0.225f, 0.225f, top + 0.13f, 0.225f, c2);
			}
			case WITCH_HAT -> {
				Voxel.cube(v, m, -0.42f, top, -0.42f, 0.42f, top + 0.035f, 0.42f, c1);
				float y = top + 0.035f;
				float[] sizes = {0.27f, 0.22f, 0.17f, 0.12f, 0.08f, 0.05f};
				for (int i = 0; i < sizes.length; i++) {
					float off = i * 0.025f;
					Voxel.cubeC(v, m, 0, y + 0.06f, -off, sizes[i] * 2, 0.12f, sizes[i] * 2, c1);
					y += 0.11f;
				}
				Voxel.cube(v, m, -0.275f, top + 0.035f, -0.275f, 0.275f, top + 0.09f, 0.275f, c2);
			}
			case HEADPHONES -> {
				float r = 0.29f;
				Voxel.cube(v, m, -r, top + 0.02f, -0.04f, r, top + 0.07f, 0.04f, c2);
				Voxel.cube(v, m, -r, top - 0.2f, -0.04f, -r + 0.05f, top + 0.07f, 0.04f, c2);
				Voxel.cube(v, m, r - 0.05f, top - 0.2f, -0.04f, r, top + 0.07f, 0.04f, c2);
				Voxel.cubeC(v, m, -r - 0.01f, top - 0.27f, 0, 0.09f, 0.16f, 0.16f, c1);
				Voxel.cubeC(v, m, r + 0.01f, top - 0.27f, 0, 0.09f, 0.16f, 0.16f, c1);
			}
			case PROPELLER -> {
				Voxel.cube(v, m, -0.27f, top, -0.27f, 0.27f, top + 0.09f, 0.27f, c1);
				Voxel.cube(v, m, -0.2f, top, 0.27f, 0.2f, top + 0.03f, 0.42f, c1);
				Voxel.cubeC(v, m, 0, top + 0.14f, 0, 0.03f, 0.1f, 0.03f, 0xFF888888);
				ps.pushPose();
				ps.translate(0, top + 0.2f, 0);
				ps.mulPose(Axis.YP.rotationDegrees(t * 720));
				Matrix4f pm = ps.last().pose();
				Voxel.cubeC(v, pm, 0, 0, 0, 0.5f, 0.015f, 0.06f, c2);
				Voxel.cubeC(v, pm, 0, 0, 0, 0.06f, 0.015f, 0.5f, Colors.shade(c2, -0.2f));
				ps.popPose();
			}
			default -> {
			}
		}
	}

	// ---------------- спина ----------------

	private static void drawBack(VertexConsumer v, PoseStack ps, Look l, float t, float drop, float z, Player p, Anim an) {
		int c1 = l.backColor, c2 = l.backColor2;
		switch (l.back) {
			case FOX_TAIL, CAT_TAIL -> {
			}
			case BACKPACK -> {
				Matrix4f m = ps.last().pose();
				float y = 0.8f - drop;
				Voxel.cube(v, m, -0.2f, y, z - 0.18f, 0.2f, y + 0.5f, z, c1);
				Voxel.cube(v, m, -0.16f, y + 0.05f, z - 0.24f, 0.16f, y + 0.25f, z - 0.18f, Colors.shade(c1, -0.15f));
				Voxel.cube(v, m, -0.21f, y + 0.38f, z - 0.19f, 0.21f, y + 0.42f, z + 0.005f, c2);
				Voxel.cube(v, m, -0.03f, y + 0.18f, z - 0.25f, 0.03f, y + 0.23f, z - 0.235f, c2);
			}
			case JETPACK -> {
				Matrix4f m = ps.last().pose();
				float y = 0.85f - drop;
				for (int side = -1; side <= 1; side += 2) {
					float x = side * 0.11f;
					Voxel.cubeC(v, m, x, y + 0.22f, z - 0.1f, 0.16f, 0.42f, 0.16f, c1);
					Voxel.cubeC(v, m, x, y + 0.45f, z - 0.1f, 0.12f, 0.05f, 0.12f, c2);
					Voxel.cubeC(v, m, x, y - 0.03f, z - 0.1f, 0.12f, 0.06f, 0.12f, 0xFF333333);
					boolean flying = !p.onGround();
					if (flying) {
						float flick = 0.12f + (float) Math.abs(Math.sin(t * 30 + side)) * 0.12f;
						Voxel.cubeC(v, m, x, y - 0.06f - flick / 2, z - 0.1f, 0.08f, flick, 0.08f, 0xFFFF9F43);
						Voxel.cubeC(v, m, x, y - 0.06f - flick / 4, z - 0.1f, 0.05f, flick / 2, 0.05f, 0xFFFFF2B0);
					}
				}
			}
			default -> {
			}
		}
	}

	// ---------------- орбиты ----------------

	private static void drawOrbit(VertexConsumer v, PoseStack ps, Look l, float t, float height) {
		int c = l.orbitColor;
		float sp = l.orbitSpeed;
		Matrix4f m = ps.last().pose();
		switch (l.orbit) {
			case CRYSTALS -> {
				for (int i = 0; i < 3; i++) {
					double a = t * 1.2 * sp + i * Math.PI * 2 / 3;
					float x = (float) Math.cos(a) * 0.85f, z = (float) Math.sin(a) * 0.85f;
					float y = height * 0.6f + (float) Math.sin(t * 2 + i) * 0.15f;
					ps.pushPose();
					ps.translate(x, y, z);
					ps.mulPose(Axis.YP.rotationDegrees(t * 90));
					ps.mulPose(Axis.ZP.rotationDegrees(45));
					Matrix4f cm = ps.last().pose();
					Voxel.cubeC(v, cm, 0, 0, 0, 0.12f, 0.12f, 0.12f, c);
					Voxel.cubeC(v, cm, 0, 0, 0, 0.07f, 0.07f, 0.16f, Colors.shade(c, 0.4f));
					ps.popPose();
				}
			}
			case CUBES -> {
				int[] cols = {c, Colors.hsv(0.55f, 0.6f, 1f) | 0xFF000000, Colors.hsv(0.12f, 0.6f, 1f) | 0xFF000000, Colors.hsv(0.9f, 0.5f, 1f) | 0xFF000000};
				for (int i = 0; i < 4; i++) {
					double a = -t * 1.6 * sp + i * Math.PI / 2;
					float x = (float) Math.cos(a) * 0.7f, z = (float) Math.sin(a) * 0.7f;
					ps.pushPose();
					ps.translate(x, height * 0.45f + (float) Math.sin(t * 3 + i * 1.5) * 0.1f, z);
					ps.mulPose(Axis.YP.rotationDegrees(t * 120 + i * 30));
					ps.mulPose(Axis.XP.rotationDegrees(t * 80));
					Voxel.cubeC(v, ps.last().pose(), 0, 0, 0, 0.1f, 0.1f, 0.1f, cols[i]);
					ps.popPose();
				}
			}
			case RING -> {
				int n = 28;
				for (int i = 0; i < n; i++) {
					double a = t * 0.8 * sp + i * Math.PI * 2 / n;
					float x = (float) Math.cos(a) * 0.65f, z = (float) Math.sin(a) * 0.65f;
					float bob = (float) Math.sin(t * 3 + i * 0.6) * 0.02f;
					int cc = i % 2 == 0 ? c : Colors.shade(c, 0.35f);
					Voxel.cubeC(v, m, x, 0.06f + bob, z, 0.05f, 0.03f, 0.05f, cc);
				}
			}
			case PLANETS -> {
				float[] radii = {0.55f, 0.8f, 1.05f};
				float[] sizes = {0.08f, 0.12f, 0.1f};
				int[] cols = {0xFFFFB86B, c, 0xFF8EC5FF};
				for (int i = 0; i < 3; i++) {
					double a = t * sp * (1.6 - i * 0.4) + i * 2;
					float x = (float) Math.cos(a) * radii[i], z = (float) Math.sin(a) * radii[i];
					Voxel.cubeC(v, m, x, height * 0.55f, z, sizes[i], sizes[i], sizes[i], cols[i]);
					if (i == 1) Voxel.cubeC(v, m, x, height * 0.55f, z, sizes[i] * 2.2f, 0.01f, sizes[i] * 2.2f, Colors.withAlpha(Colors.shade(c, 0.4f), 170));
				}
			}
			default -> {
			}
		}
	}
}
