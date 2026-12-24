package kz.alish.aurorahud.ambient;

import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.music.Beat;
import kz.alish.aurorahud.music.Music;
import kz.alish.aurorahud.render.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Оживляет мир вокруг и заставляет его двигаться в такт музыке. */
public final class AmbientFx {
	public static AmbientSettings settings;

	private enum Kind {FIREFLY, DUST, SPARK}

	private static final class Mote {
		Kind kind;
		double x, y, z, xo, yo, zo, vx, vy, vz;
		int age, life, color;
		float size, phase;
	}

	private record Print(Vec3 at, float yaw, boolean left, int color, long born) {
	}

	private record Ripple(double x, double y, double z, long born, float size) {
	}

	/** Волна по земле: высоты по кругу заранее измерены. */
	private record Ring(Vec3 at, float[][] h, long born, int color) {
	}

	private static final int RA = 28, RR = 6;
	private static final float RING_R = 7f;
	private static final Random RND = new Random();
	private static final List<Mote> MOTES = new ArrayList<>();
	private static final List<Print> PRINTS = new ArrayList<>();
	private static final List<Ripple> RIPPLES = new ArrayList<>();
	private static final List<Ring> RINGS = new ArrayList<>();
	private static int beats, ticks;
	private static double walked;
	private static boolean leftFoot, wasGround = true;
	private static double fallTop;
	private static Vec3 lastPos;
	private static long starAt;
	private static float starYaw, starPitch, starDir;
	private static boolean failed;
	private static ClientLevel lastLevel;

	private AmbientFx() {
	}

	public static boolean failed() {
		return failed;
	}

	private static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	/** 0 — день, 1 — глубокая ночь. */
	private static float night(ClientLevel l) {
		long t = Math.floorMod(l.getDayTime(), 24000L);
		if (t < 12800 || t > 23200) return 0;
		return Math.min(1, Math.min((t - 12800) / 1400f, (23200 - t) / 1400f));
	}

	// ------------------------------------------------------------------ небо

	public static int sky(int c) {
		if (!on() || !settings.sky.on()) return c;
		return (c & 0xFF000000) | tint(c, settings.skyColor.c(), settings.skyPower.f());
	}

	/** Перекрасить, сохранив яркость времени суток. */
	private static int tint(int c, int to, float k) {
		float v = Colors.toHsv(c)[2];
		int t = Colors.argb(255, Math.round(Colors.r(to) * v), Math.round(Colors.g(to) * v), Math.round(Colors.b(to) * v));
		return Colors.lerp(c | 0xFF000000, t, k) & 0xFFFFFF;
	}

	public static void fog(Vector4f f) {
		if (!on() || !settings.fog.on()) return;
		int c = Colors.argb(255, Math.round(f.x * 255), Math.round(f.y * 255), Math.round(f.z * 255));
		int t = tint(c, settings.fogColor.c(), settings.fogPower.f());
		f.set(Colors.r(t) / 255f, Colors.g(t) / 255f, Colors.b(t) / 255f, f.w);
	}

	public static float stars(float b) {
		return on() ? Math.min(1f, b * settings.starLight.f()) : b;
	}

	// ------------------------------------------------------------------ тик

	public static void tick(Minecraft mc) {
		if (failed) return;
		if (mc.level == null || mc.player == null || mc.isPaused()) return;
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			MOTES.clear();
			PRINTS.clear();
			RIPPLES.clear();
			RINGS.clear();
			lastPos = null;
		}
		ticks++;
		try {
			for (Iterator<Mote> it = MOTES.iterator(); it.hasNext(); ) {
				Mote m = it.next();
				if (++m.age > m.life) {
					it.remove();
					continue;
				}
				m.xo = m.x;
				m.yo = m.y;
				m.zo = m.z;
				if (m.kind == Kind.FIREFLY) {
					m.vx += (RND.nextFloat() - 0.5f) * 0.012;
					m.vy += (RND.nextFloat() - 0.5f) * 0.008;
					m.vz += (RND.nextFloat() - 0.5f) * 0.012;
				}
				double drag = m.kind == Kind.SPARK ? 0.92 : 0.95;
				m.vx *= drag;
				m.vy *= drag;
				m.vz *= drag;
				m.x += m.vx;
				m.y += m.vy;
				m.z += m.vz;
			}
			if (on()) ambient(mc.level, mc.player);
			beat(mc);
		} catch (Throwable t) {
			failed = true;
			AuroraHud.LOGGER.error("Живой мир отключён из-за ошибки", t);
		}
	}

	private static Mote mote(Kind k, double x, double y, double z, int life, int color, float size) {
		Mote m = new Mote();
		m.kind = k;
		m.x = m.xo = x;
		m.y = m.yo = y;
		m.z = m.zo = z;
		m.life = life;
		m.color = color;
		m.size = size;
		m.phase = RND.nextFloat() * 6.28f;
		if (MOTES.size() < 400) MOTES.add(m);
		return m;
	}

	private static int count(Kind k) {
		int n = 0;
		for (Mote m : MOTES) if (m.kind == k) n++;
		return n;
	}

	private static void ambient(ClientLevel level, LocalPlayer p) {
		AmbientSettings s = settings;
		float amt = s.amount.f();
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		boolean raining = level.isRaining();
		// светлячки
		if (s.fireflies.on() && !raining && night(level) > 0.3f && count(Kind.FIREFLY) < 34 * amt) {
			for (int i = 0; i < 3; i++) {
				int x = p.getBlockX() + RND.nextInt(29) - 14, z = p.getBlockZ() + RND.nextInt(29) - 14;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				if (Math.abs(y - p.getY()) > 9) continue;
				if (!level.getBlockState(bp.set(x, y - 1, z)).is(Blocks.GRASS_BLOCK) || level.getBiome(bp).value().getBaseTemperature() < 0.3f) continue;
				mote(Kind.FIREFLY, x + RND.nextDouble(), y + 0.4 + RND.nextDouble() * 1.8, z + RND.nextDouble(), 160 + RND.nextInt(160), 0xFFD8FF6A, 0.045f);
			}
		}
		// пещерная пыль
		if (s.motes.on() && count(Kind.DUST) < 40 * amt && level.getBrightness(LightLayer.SKY, p.blockPosition()) < 4) {
			for (int i = 0; i < 2; i++) {
				double x = p.getX() + (RND.nextDouble() - 0.5) * 16, y = p.getEyeY() + (RND.nextDouble() - 0.5) * 7, z = p.getZ() + (RND.nextDouble() - 0.5) * 16;
				bp.set(x, y, z);
				if (!level.getBlockState(bp).isAir()) continue;
				int light = level.getBrightness(LightLayer.BLOCK, bp);
				if (light < 3) continue; // пылинки видны только на свету и не подсказывают, что в темноте
				Mote m = mote(Kind.DUST, x, y, z, 140 + RND.nextInt(120), Colors.lerp(0xFF8F80B8, 0xFFFFD9A0, light / 15f), 0.018f);
				m.vy = -0.004;
				m.vx = (RND.nextFloat() - 0.5f) * 0.02;
			}
		}
		// листья
		if (s.leaves.on() && ticks % 3 == 0) {
			for (int i = 0; i < Math.round(5 * amt); i++) {
				bp.set(p.getBlockX() + RND.nextInt(25) - 12, p.getBlockY() + 2 + RND.nextInt(10), p.getBlockZ() + RND.nextInt(25) - 12);
				BlockState st = level.getBlockState(bp);
				if (!(st.getBlock() instanceof LeavesBlock) || st.is(Blocks.CHERRY_LEAVES) || st.is(Blocks.PALE_OAK_LEAVES)) continue;
				BlockPos below = bp.below();
				if (!level.getBlockState(below).isAir()) continue;
				level.addParticle(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, level.getClientLeafTintColor(bp)),
						below.getX() + RND.nextDouble(), below.getY() + 0.95, below.getZ() + RND.nextDouble(), 0, 0, 0);
			}
		}
		long now = System.currentTimeMillis();
		// дождь по воде
		if (s.ripples.on() && raining) {
			for (int i = 0; i < Math.round(7 * amt); i++) {
				int x = p.getBlockX() + RND.nextInt(25) - 12, z = p.getBlockZ() + RND.nextInt(25) - 12;
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
				bp.set(x, y, z);
				if (Math.abs(y - p.getY()) < 12 && level.getFluidState(bp).is(FluidTags.WATER) && level.isRainingAt(bp.above()))
					RIPPLES.add(new Ripple(x + RND.nextDouble(), y + 0.9, z + RND.nextDouble(), now, 0.35f));
			}
		}
		Vec3 pos = p.position();
		if (lastPos != null && !p.isSpectator() && !p.isPassenger()) {
			double d = Math.hypot(pos.x - lastPos.x, pos.z - lastPos.z);
			if (d < 3) walked += d;
			if (s.ripples.on() && p.isInWater() && !p.isUnderWater() && d > 0.03 && ticks % 5 == 0) {
				double fh = p.getFluidHeight(FluidTags.WATER);
				RIPPLES.add(new Ripple(pos.x, pos.y + fh + 0.01, pos.z, now, 0.9f));
			}
			if (p.onGround() && !p.isInWater()) {
				double step = p.isSprinting() ? 1.05 : 0.8;
				if (walked > step) {
					walked = 0;
					BlockPos under = BlockPos.containing(pos.x, pos.y - 0.12, pos.z);
					BlockState st = level.getBlockState(under);
					leftFoot = !leftFoot;
					if (s.footprints.on()) print(level, p, pos, st, now);
					if (s.dust.on() && p.isSprinting() && !st.isAir()) puff(level, pos, st, 2, 0.04);
				}
			}
			if (s.dust.on()) {
				if (!p.onGround()) fallTop = Math.max(fallTop, pos.y);
				else {
					if (!wasGround && fallTop - pos.y > 1.05 && !p.isInWater() && !p.getAbilities().flying) {
						BlockState st = level.getBlockState(BlockPos.containing(pos.x, pos.y - 0.12, pos.z));
						if (!st.isAir()) puff(level, pos, st, (int) Math.min(22, 6 + (fallTop - pos.y) * 3), 0.16);
					}
					fallTop = pos.y;
				}
				wasGround = p.onGround();
			}
		} else fallTop = pos.y;
		lastPos = pos;
		// пар на холоде
		if (s.breath.on() && ticks % 62 < 5 && !p.isUnderWater() && level.getBiome(p.blockPosition()).value().getBaseTemperature() < 0.16f) {
			Vec3 look = p.getLookAngle();
			level.addParticle(ParticleTypes.POOF, p.getX() + look.x * 0.45, p.getEyeY() - 0.14 + look.y * 0.3, p.getZ() + look.z * 0.45,
					look.x * 0.035, 0.012, look.z * 0.035);
		}
		// падающая звезда
		if (s.stars.on() && night(level) > 0.6f && !raining && now - starAt > 9000 && RND.nextInt(260) == 0) {
			starAt = now;
			starYaw = p.getYRot() + RND.nextInt(120) - 60;
			starPitch = 28 + RND.nextInt(28);
			starDir = RND.nextBoolean() ? 1 : -1;
		}
	}

	private static void puff(ClientLevel level, Vec3 pos, BlockState st, int n, double sp) {
		if (st.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE) return;
		var o = new BlockParticleOption(ParticleTypes.BLOCK, st);
		for (int i = 0; i < n; i++) {
			double a = RND.nextDouble() * Math.PI * 2;
			level.addParticle(o, pos.x + Math.cos(a) * 0.25, pos.y + 0.08, pos.z + Math.sin(a) * 0.25, Math.cos(a) * sp, 0.05 + RND.nextDouble() * 0.06, Math.sin(a) * sp);
		}
	}

	private static void print(ClientLevel level, LocalPlayer p, Vec3 pos, BlockState st, long now) {
		int c;
		if (st.is(Blocks.SNOW) || st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.POWDER_SNOW)) c = 0x5C5F7BA8;
		else if (st.is(BlockTags.SAND)) c = 0x5C6B4F2A;
		else if (st.is(Blocks.MUD) || st.is(Blocks.SOUL_SAND) || st.is(Blocks.SOUL_SOIL)) c = 0x66140E0A;
		else if (st.is(Blocks.DIRT_PATH) || st.is(Blocks.COARSE_DIRT) || st.is(Blocks.GRAVEL)) c = 0x3C1C130B;
		else return;
		double yr = Math.toRadians(p.yBodyRot);
		double side = leftFoot ? 0.13 : -0.13;
		PRINTS.add(new Print(new Vec3(pos.x + Math.cos(yr) * side, pos.y + 0.012 + (PRINTS.size() % 8) * 0.0006, pos.z + Math.sin(yr) * side), p.yBodyRot, leftFoot, c, now));
		if (PRINTS.size() > 90) PRINTS.remove(0);
	}

	private static void beat(Minecraft mc) {
		int b = Beat.count();
		if (b == beats) return;
		beats = b;
		if (!Beat.on()) return;
		var bs = Beat.settings;
		LocalPlayer p = mc.player;
		int col = Music.color();
		if (bs.particles.on()) {
			int n = Math.round(9 * bs.power.f());
			for (int i = 0; i < n; i++) {
				double a = RND.nextDouble() * Math.PI * 2, r = 1.8 + RND.nextDouble() * 3.5;
				Mote m = mote(Kind.SPARK, p.getX() + Math.cos(a) * r, p.getY() + 0.1 + RND.nextDouble() * 0.6, p.getZ() + Math.sin(a) * r,
						16 + RND.nextInt(16), Colors.lerp(col, 0xFFFFFFFF, RND.nextFloat() * 0.4f), 0.04f + RND.nextFloat() * 0.03f);
				m.vy = 0.07 + RND.nextDouble() * 0.09;
			}
		}
		if (bs.rings.on() && RINGS.size() < 4) {
			float[][] h = new float[RR][RA];
			Vec3 c = p.position();
			for (int r = 0; r < RR; r++)
				for (int a = 0; a < RA; a++) {
					double ang = Math.PI * 2 * a / RA, rad = RING_R * (r + 0.4) / RR;
					Vec3 from = new Vec3(c.x + Math.cos(ang) * rad, c.y + 2.2, c.z + Math.sin(ang) * rad);
					BlockHitResult hit = mc.level.clip(new ClipContext(from, from.add(0, -5.2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
					h[r][a] = hit.getType() == HitResult.Type.MISS || hit.isInside() ? Float.NaN : (float) (hit.getLocation().y - c.y + 0.03);
				}
			RINGS.add(new Ring(c, h, System.currentTimeMillis(), col));
		}
	}

	// ------------------------------------------------------------------ рисование

	public static void render(WorldRenderContext ctx) {
		if (failed || !HudManager.get().masterOn()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		try {
			Vec3 cam = ctx.worldState().cameraRenderState.pos;
			Matrix4f id = new Matrix4f();
			long now = System.currentTimeMillis();
			PRINTS.removeIf(p -> now - p.born > 14000);
			RIPPLES.removeIf(r -> now - r.born > 1100);
			RINGS.removeIf(r -> now - r.born > 850);
			tri = false;
			if (!PRINTS.isEmpty() || !RIPPLES.isEmpty()) {
				VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugQuads());
				for (Print p : PRINTS) drawPrint(v, id, cam, p, now);
				for (Ripple r : RIPPLES) {
					float t = (now - r.born) / 1100f;
					circle(v, id, r.x - cam.x, r.y - cam.y, r.z - cam.z, r.size * (0.15f + t), 0.035f, Colors.withAlpha(0xFFFFFF, Math.round(95 * (1 - t))), 18);
				}
			}
			boolean au = on() && settings.aurora.on() && night(mc.level) > 0.02f && !mc.level.isRaining() && mc.level.dimensionType().hasSkyLight();
			boolean star = on() && now - starAt < 900;
			if (!MOTES.isEmpty() || !RINGS.isEmpty() || au || star) {
				VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.dragonRays());
				tri = true;
				qn = 0;
				if (au) aurora(v, id, mc);
				if (star) star(v, id, mc, now);
				for (Ring r : RINGS) ring(v, id, cam, r, now);
				var q = ctx.worldState().cameraRenderState.orientation;
				Vector3f rx = new Vector3f(1, 0, 0).rotate(q), uy = new Vector3f(0, 1, 0).rotate(q);
				float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
				for (Mote m : MOTES) drawMote(v, id, cam, m, rx, uy, pt);
			}
		} catch (Throwable t) {
			failed = true;
			AuroraHud.LOGGER.error("Живой мир отключён из-за ошибки", t);
		}
	}

	/** Свет рисуется треугольниками без записи глубины: ореолы не вырезают воду и текст за собой. */
	private static boolean tri;
	private static final float[] Q = new float[12];
	private static final int[] QC = new int[4];
	private static int qn;

	private static void vtx(VertexConsumer v, Matrix4f m, double x, double y, double z, int c) {
		if (!tri) {
			v.addVertex(m, (float) x, (float) y, (float) z).setColor(c);
			return;
		}
		Q[qn * 3] = (float) x;
		Q[qn * 3 + 1] = (float) y;
		Q[qn * 3 + 2] = (float) z;
		QC[qn] = c;
		if (++qn < 4) return;
		qn = 0;
		for (int i : new int[]{0, 1, 2, 0, 2, 3}) v.addVertex(m, Q[i * 3], Q[i * 3 + 1], Q[i * 3 + 2]).setColor(QC[i]);
	}

	/** Четырёхугольник, видимый с обеих сторон. */
	private static void quad(VertexConsumer v, Matrix4f m, double[] a, int ca, double[] b, int cb, double[] c, int cc, double[] d, int cd) {
		vtx(v, m, a[0], a[1], a[2], ca);
		vtx(v, m, b[0], b[1], b[2], cb);
		vtx(v, m, c[0], c[1], c[2], cc);
		vtx(v, m, d[0], d[1], d[2], cd);
		vtx(v, m, d[0], d[1], d[2], cd);
		vtx(v, m, c[0], c[1], c[2], cc);
		vtx(v, m, b[0], b[1], b[2], cb);
		vtx(v, m, a[0], a[1], a[2], ca);
	}

	private static void drawMote(VertexConsumer v, Matrix4f id, Vec3 cam, Mote m, Vector3f r, Vector3f u, float pt) {
		double x = Mth.lerp(pt, m.xo, m.x) - cam.x, y = Mth.lerp(pt, m.yo, m.y) - cam.y, z = Mth.lerp(pt, m.zo, m.z) - cam.z;
		float t = (m.age + pt) / m.life;
		float a = Math.min(1, Math.min(t * 6, (1 - t) * 4));
		if (m.kind == Kind.FIREFLY) a *= 0.35f + 0.65f * Math.max(0, Mth.sin(m.age * 0.11f + m.phase));
		else if (m.kind == Kind.DUST) a *= 0.4f;
		if (a < 0.03f) return;
		// яркое ядро и мягкий ореол
		glow(v, id, x, y, z, r, u, m.size * (m.kind == Kind.DUST ? 1.6f : 3.4f), Colors.withAlpha(m.color, Math.round(62 * a)));
		if (m.kind != Kind.DUST) glow(v, id, x, y, z, r, u, m.size * 1.1f, Colors.withAlpha(Colors.lerp(m.color, 0xFFFFFFFF, 0.5f), Math.round(230 * a)));
	}

	/** Пятно света: восьмиугольник, гаснущий к краям. */
	private static void glow(VertexConsumer v, Matrix4f id, double x, double y, double z, Vector3f r, Vector3f u, float s, int c) {
		int edge = c & 0xFFFFFF;
		for (int i = 0; i < 4; i++) {
			double a0 = Math.PI / 2 * i, a1 = a0 + Math.PI / 4, a2 = a0 + Math.PI / 2;
			vtx(v, id, x, y, z, c);
			pt(v, id, x, y, z, r, u, s, a0, edge);
			pt(v, id, x, y, z, r, u, s, a1, edge);
			pt(v, id, x, y, z, r, u, s, a2, edge);
		}
	}

	private static void pt(VertexConsumer v, Matrix4f id, double x, double y, double z, Vector3f r, Vector3f u, float s, double a, int c) {
		double cx = Math.cos(a) * s, sy = Math.sin(a) * s;
		vtx(v, id, x + r.x * cx + u.x * sy, y + r.y * cx + u.y * sy, z + r.z * cx + u.z * sy, c);
	}

	private static void circle(VertexConsumer v, Matrix4f id, double x, double y, double z, float r, float w, int c, int n) {
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n;
			double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
			quad(v, id, new double[]{x + ca * (r - w), y, z + sa * (r - w)}, c, new double[]{x + cb * (r - w), y, z + sb * (r - w)}, c,
					new double[]{x + cb * r, y, z + sb * r}, c, new double[]{x + ca * r, y, z + sa * r}, c);
		}
	}

	private static void drawPrint(VertexConsumer v, Matrix4f id, Vec3 cam, Print p, long now) {
		float t = (now - p.born) / 14000f;
		int c = Colors.mulAlpha(p.color, Math.min(1, (1 - t) * 2));
		double yr = Math.toRadians(p.yaw), fx = -Math.sin(yr), fz = Math.cos(yr), rx = Math.cos(yr), rz = Math.sin(yr);
		// носок и пятка
		box(v, id, p.at.subtract(cam), fx, fz, rx, rz, 0.0, 0.15, 0.055, c);
		box(v, id, p.at.subtract(cam), fx, fz, rx, rz, -0.13, -0.03, 0.047, c);
	}

	private static void box(VertexConsumer v, Matrix4f id, Vec3 o, double fx, double fz, double rx, double rz, double f0, double f1, double w, int c) {
		quad(v, id, new double[]{o.x + fx * f0 - rx * w, o.y, o.z + fz * f0 - rz * w}, c, new double[]{o.x + fx * f0 + rx * w, o.y, o.z + fz * f0 + rz * w}, c,
				new double[]{o.x + fx * f1 + rx * w, o.y, o.z + fz * f1 + rz * w}, c, new double[]{o.x + fx * f1 - rx * w, o.y, o.z + fz * f1 - rz * w}, c);
	}

	private static float ringH(Ring r, float rad, int a) {
		float k = Mth.clamp(rad / RING_R * RR - 0.4f, 0, RR - 1);
		int i = (int) k, j = Math.min(RR - 1, i + 1);
		float h0 = r.h[i][a % RA], h1 = r.h[j][a % RA];
		if (Float.isNaN(h0)) return h1;
		if (Float.isNaN(h1)) return h0;
		return Math.max(h0, h1) - Math.min(h0, h1) > 0.6f ? (k - i < 0.5f ? h0 : h1) : Mth.lerp(k - i, h0, h1);
	}

	private static void ring(VertexConsumer v, Matrix4f id, Vec3 cam, Ring r, long now) {
		float t = (now - r.born) / 850f;
		float rad = 0.6f + (RING_R - 0.6f) * (1 - (1 - t) * (1 - t)), w = 0.5f * (1 - t) + 0.12f;
		int c = Colors.withAlpha(r.color, Math.round(150 * (1 - t) * Math.min(1.2f, Beat.settings.power.f()))), z = c & 0xFFFFFF;
		double ox = r.at.x - cam.x, oy = r.at.y - cam.y, oz = r.at.z - cam.z;
		for (int i = 0; i < RA; i++) {
			float ha = ringH(r, rad, i), hb = ringH(r, rad, i + 1);
			if (Float.isNaN(ha) || Float.isNaN(hb) || Math.abs(ha - hb) > 1.2f) continue;
			double a = Math.PI * 2 * i / RA, b = Math.PI * 2 * (i + 1) / RA;
			double ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b);
			quad(v, id, new double[]{ox + ca * (rad - w), oy + ha, oz + sa * (rad - w)}, z, new double[]{ox + cb * (rad - w), oy + hb, oz + sb * (rad - w)}, z,
					new double[]{ox + cb * rad, oy + hb, oz + sb * rad}, c, new double[]{ox + ca * rad, oy + ha, oz + sa * rad}, c);
		}
	}

	private static int[] auroraColors() {
		return switch (settings.auroraColor.e()) {
			case CLASSIC -> new int[]{0x4DFFB0, 0x36D6C3, 0x9B5CFF};
			case VIOLET -> new int[]{0xC57BFF, 0x8F5CFF, 0xFF6BD6};
			case ICE -> new int[]{0x9BF2FF, 0x5AB8FF, 0x7A7BFF};
			case SUNSET -> new int[]{0xFFC36B, 0xFF7A8A, 0xB65CFF};
			case MUSIC -> {
				int c = Music.playing() ? Music.color() : 0x9B5CFF;
				float[] h = Colors.toHsv(c);
				yield new int[]{c & 0xFFFFFF, Colors.hsv(h[0] + 0.08f, h[1], 1), Colors.hsv(h[0] - 0.12f, h[1], 1)};
			}
		};
	}

	/** Ленты сияния: занавес из вертикальных лучей, низ яркий, верх тает. */
	private static void aurora(VertexConsumer v, Matrix4f id, Minecraft mc) {
		float k = night(mc.level) * settings.auroraPower.f();
		float beat = Beat.on() && Beat.settings.aurora.on() ? Beat.level() * 0.55f * Math.min(1, Beat.settings.power.f()) : 0;
		float t = (System.nanoTime() / 1_000_000L % 100_000_000L) / 1000f;
		float d = Math.max(50, Math.min(150, mc.options.getEffectiveRenderDistance() * 16 * 0.62f));
		int[] c = auroraColors();
		int seg = 44;
		for (int b = 0; b < 3; b++) {
			double[] px = null;
			int pMid = 0, pTop = 0;
			double pLow = 0, pMidY = 0, pTopY = 0;
			for (int i = 0; i <= seg; i++) {
				float u = i / (float) seg;
				double w1 = Math.sin(u * 7.0 + t * 0.11 + b * 2.1), w2 = Math.sin(u * 17.0 - t * 0.19 + b * 4.7), w3 = Math.sin(u * 3.1 + t * 0.05 + b);
				double x = (u * 2 - 1) * d * 0.95;
				double z = -d * (0.42 + b * 0.16) + w1 * d * 0.10 + w2 * d * 0.03 + w3 * d * 0.08;
				double low = d * (0.40 + b * 0.05) + w3 * d * 0.03 + w1 * d * 0.02;
				double ray = 0.5 + 0.5 * Math.sin(u * 61 + t * 0.9 + b * 3 + w1 * 3) * Math.sin(u * 23 - t * 0.35 + b);
				double tall = d * (0.22 + 0.16 * ray + beat * 0.16);
				float edge = (float) Math.sin(Math.PI * u);
				float a = k * edge * (float) (0.35 + 0.65 * ray) * (0.75f + beat) * (1 - b * 0.2f);
				int bottom = Colors.lerp(0xFF000000 | c[0], 0xFF000000 | c[1], (float) (0.5 + 0.5 * w2));
				int mid = Colors.withAlpha(bottom, Math.min(235, Math.round(210 * a)));
				int top = Colors.withAlpha(Colors.lerp(bottom, 0xFF000000 | c[2], 0.75f), Math.min(170, Math.round(88 * a)));
				double midY = low + tall * 0.12, topY = low + tall * 0.55, end = low + tall * 1.25;
				if (px != null) {
					int z0 = mid & 0xFFFFFF, zp = pMid & 0xFFFFFF;
					quad(v, id, new double[]{px[0], pLow, px[1]}, zp, new double[]{x, low, z}, z0, new double[]{x, midY, z}, mid, new double[]{px[0], pMidY, px[1]}, pMid);
					quad(v, id, new double[]{px[0], pMidY, px[1]}, pMid, new double[]{x, midY, z}, mid, new double[]{x, topY, z}, top, new double[]{px[0], pTopY, px[1]}, pTop);
					quad(v, id, new double[]{px[0], pTopY, px[1]}, pTop, new double[]{x, topY, z}, top, new double[]{x, end, z}, top & 0xFFFFFF, new double[]{px[0], px[2], px[1]}, pTop & 0xFFFFFF);
				}
				px = new double[]{x, z, end};
				pLow = low;
				pMidY = midY;
				pTopY = topY;
				pMid = mid;
				pTop = top;
			}
		}
	}

	private static void star(VertexConsumer v, Matrix4f id, Minecraft mc, long now) {
		float t = (now - starAt) / 900f;
		float d = Math.max(50, Math.min(140, mc.options.getEffectiveRenderDistance() * 16 * 0.6f));
		Vec3 head = dir(starYaw + starDir * t * 26, starPitch - t * 11).scale(d), tail = dir(starYaw + starDir * Math.max(0, t - 0.28f) * 26, starPitch - Math.max(0, t - 0.28f) * 11).scale(d);
		int c = Colors.withAlpha(0xEAF2FF, Math.round(255 * Math.min(1, (1 - t) * 3)));
		double w = d * 0.0035;
		quad(v, id, new double[]{tail.x, tail.y, tail.z}, 0x9FC4FF, new double[]{tail.x, tail.y, tail.z}, 0x9FC4FF,
				new double[]{head.x, head.y + w, head.z}, c, new double[]{head.x, head.y - w, head.z}, c);
	}

	private static Vec3 dir(double yaw, double up) {
		double y = Math.toRadians(yaw), p = Math.toRadians(up);
		return new Vec3(-Math.sin(y) * Math.cos(p), Math.sin(p), Math.cos(y) * Math.cos(p));
	}
}
