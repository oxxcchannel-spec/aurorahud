package kz.alish.aurorahud.dig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.cosmetics.Voxel;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.schem.BuildFx;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Копатель: персонаж сам выкапывает выделенную область, сверху вниз.
 * Двигается как игрок: плавно доворачивает камеру, ходит шагом (без бега), между блоками — короткие паузы.
 * Ломает только то, что внутри области и что реально видно в прицеле.
 */
public final class Digger {
	public static DigSettings settings;

	public enum State { IDLE, RUNNING, PAUSED }

	public static State state = State.IDLE;
	private static BlockPos min, max;
	private static int total, mined;
	private static String status = "";
	private static final List<BlockPos> remaining = new ArrayList<>();
	private static int remainingCount;
	private static final Map<Long, Long> skip = new HashMap<>();
	private static long tick;
	private static BlockPos target, walkGoal;
	private static int targetTicks, delay, walkTicks, stuckTicks;
	private static Vec3 lastPos = Vec3.ZERO;
	private static boolean holdingKeys, toolPicked;
	// плавная камера (покадрово)
	private static float wantYaw, wantPitch;
	private static boolean aiming;
	private static long lastFrame;
	private static float jitterSeed = ThreadLocalRandom.current().nextFloat() * 100f;

	private Digger() {
	}

	// ------------------------------------------------------------------ управление

	public static void toggle() {
		Minecraft mc = Minecraft.getInstance();
		if (state == State.RUNNING) {
			pause("Пауза · K — продолжить, J — стоп");
		} else if (state == State.PAUSED) {
			state = State.RUNNING;
			status = "Продолжаю";
			msg("⛏ Копатель: продолжаю");
		} else start(mc);
	}

	public static void start(Minecraft mc) {
		if (mc.player == null || mc.level == null) return;
		if (BuildFx.pos1 == null || BuildFx.pos2 == null) {
			msg("⛏ Сначала выдели область: точка 1 и точка 2 (клавиши в Управлении → Aurora)");
			return;
		}
		BlockPos a = BuildFx.pos1, b = BuildFx.pos2;
		min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
		max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
		long vol = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
		if (vol > settings.maxBlocks.i()) {
			msg("⛏ Область слишком большая: " + vol + " блоков (можно до " + settings.maxBlocks.i() + ")");
			return;
		}
		if (mc.player.isCreative() || mc.player.isSpectator()) {
			msg("⛏ Копатель работает в режиме выживания");
			return;
		}
		skip.clear();
		rescan(mc.level);
		total = remainingCount;
		mined = 0;
		target = null;
		walkGoal = null;
		delay = 0;
		state = State.RUNNING;
		status = "Начинаю";
		msg("⛏ Копатель: начал · " + total + " блоков · K — пауза, J — стоп");
	}

	public static void stop(String why) {
		releaseKeys();
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameMode != null && state != State.IDLE) mc.gameMode.stopDestroyBlock();
		boolean was = state != State.IDLE;
		state = State.IDLE;
		target = null;
		walkGoal = null;
		aiming = false;
		if (was && why != null) msg("⛏ " + why);
	}

	private static void pause(String why) {
		releaseKeys();
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
		state = State.PAUSED;
		aiming = false;
		status = why;
		msg("⛏ " + why);
	}

	private static void msg(String s) {
		Minecraft.getInstance().gui.setOverlayMessage(Component.literal(s), false);
	}

	// ------------------------------------------------------------------ область

	private static boolean inBox(BlockPos p) {
		return min != null && p.getX() >= min.getX() && p.getX() <= max.getX() && p.getY() >= min.getY() && p.getY() <= max.getY()
				&& p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
	}

	/** Блок, который надо выкопать: не воздух, не жидкость, ломается. */
	private static boolean diggable(Level lv, BlockPos p) {
		BlockState s = lv.getBlockState(p);
		if (s.isAir() || !s.getFluidState().isEmpty() && s.getCollisionShape(lv, p).isEmpty()) return false;
		return s.getDestroySpeed(lv, p) >= 0;
	}

	private static void rescan(Level lv) {
		remaining.clear();
		for (int y = max.getY(); y >= min.getY(); y--)
			for (int x = min.getX(); x <= max.getX(); x++)
				for (int z = min.getZ(); z <= max.getZ(); z++) {
					BlockPos p = new BlockPos(x, y, z);
					if (diggable(lv, p)) remaining.add(p);
				}
		remainingCount = remaining.size();
	}

	private static boolean skipped(BlockPos p) {
		Long until = skip.get(p.asLong());
		return until != null && until > tick;
	}

	private static boolean nearLava(Level lv, BlockPos p) {
		for (Direction d : Direction.values()) {
			var f = lv.getFluidState(p.relative(d));
			if (f.is(Fluids.LAVA) || f.is(Fluids.FLOWING_LAVA)) return true;
		}
		return false;
	}

	private static boolean underFeet(LocalPlayer pl, BlockPos p) {
		AABB bb = pl.getBoundingBox();
		int fy = Mth.floor(bb.minY - 0.01);
		return p.getY() == fy && p.getX() >= Mth.floor(bb.minX) && p.getX() <= Mth.floor(bb.maxX - 1e-4)
				&& p.getZ() >= Mth.floor(bb.minZ) && p.getZ() <= Mth.floor(bb.maxZ - 1e-4);
	}

	/** Виден ли блок из глаз (луч упирается именно в него). */
	private static boolean visible(Minecraft mc, Vec3 eye, BlockPos p) {
		BlockHitResult r = mc.level.clip(new ClipContext(eye, Vec3.atCenterOf(p), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
		return r.getType() == HitResult.Type.MISS || r.getBlockPos().equals(p);
	}

	// ------------------------------------------------------------------ тик

	public static void tick(Minecraft mc) {
		if (state != State.RUNNING) return;
		LocalPlayer pl = mc.player;
		if (pl == null || mc.level == null || mc.gameMode == null) {
			stop(null);
			return;
		}
		tick++;
		if (mc.screen != null) { // открыт инвентарь/меню — просто ждём
			releaseKeys();
			aiming = false;
			return;
		}
		long win = mc.getWindow().handle();
		for (int k : new int[]{GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_D, GLFW.GLFW_KEY_SPACE}) {
			if (GLFW.glfwGetKey(win, k) == GLFW.GLFW_PRESS) {
				pause("Пауза: ты взял управление · K — продолжить");
				return;
			}
		}
		if (pl.getHealth() < settings.minHealth.i()) {
			stop("Стоп: мало здоровья");
			return;
		}
		if (pl.isInLava()) {
			stop("Стоп: лава!");
			return;
		}
		if (settings.stopFull.on() && pl.getInventory().getFreeSlot() < 0) {
			stop("Стоп: инвентарь полон · выкопано " + mined);
			return;
		}
		if (tick % 20 == 0) rescan(mc.level);

		Level lv = mc.level;
		// текущий блок
		if (target != null && !diggable(lv, target)) {
			mined++;
			target = null;
			mc.gameMode.stopDestroyBlock();
			var p = settings.pace.e();
			delay = ThreadLocalRandom.current().nextInt(p.minDelay, p.maxDelay + 1);
		}
		if (delay > 0) {
			delay--;
			releaseKeys();
			return;
		}
		Vec3 eye = pl.getEyePosition();
		double reach = pl.blockInteractionRange() - 0.4;
		if (target == null) {
			target = pick(mc, pl, eye, reach);
			targetTicks = 0;
			toolPicked = false;
			if (target != null) walkGoal = null;
		}
		if (target != null) {
			releaseKeys();
			dig(mc, pl, eye, reach);
			return;
		}
		// рядом копать нечего — идём к ближайшему оставшемуся
		walk(mc, pl, eye);
	}

	private static BlockPos pick(Minecraft mc, LocalPlayer pl, Vec3 eye, double reach) {
		Level lv = mc.level;
		BlockPos best = null, feet = null;
		double bestScore = Double.MAX_VALUE;
		for (BlockPos p : remaining) {
			if (skipped(p)) continue;
			double d = eye.distanceTo(Vec3.atCenterOf(p));
			if (d > reach) continue;
			if (!diggable(lv, p)) continue;
			if (nearLava(lv, p)) {
				skip.put(p.asLong(), tick + 20 * 60);
				continue;
			}
			if (underFeet(pl, p)) {
				// под себя — только если ниже твёрдо (падать не больше блока)
				if (feet == null && !lv.getBlockState(p.below()).isAir()) feet = p;
				continue;
			}
			if (!visible(mc, eye, p)) continue;
			double score = -p.getY() * 10.0 + d;   // сначала верх, потом ближние
			if (score < bestScore) {
				bestScore = score;
				best = p;
			}
		}
		if (best == null && feet != null) {
			// если рядом больше ничего — копаем под ногами (спуск на слой)
			boolean otherInReach = false;
			for (BlockPos p : remaining) {
				if (p.equals(feet) || skipped(p) || underFeet(pl, p)) continue;
				if (eye.distanceTo(Vec3.atCenterOf(p)) <= reach && p.getY() >= feet.getY()) {
					otherInReach = true;
					break;
				}
			}
			if (!otherInReach) best = feet;
		}
		return best;
	}

	private static void dig(Minecraft mc, LocalPlayer pl, Vec3 eye, double reach) {
		Level lv = mc.level;
		BlockPos t = target;
		if (eye.distanceTo(Vec3.atCenterOf(t)) > reach + 0.6 || ++targetTicks > 20 * 20) {
			skip.put(t.asLong(), tick + 20 * 15);
			target = null;
			mc.gameMode.stopDestroyBlock();
			return;
		}
		// куда смотреть: в центр блока, чуть «по-человечески» не идеально в центр
		Vec3 c = Vec3.atCenterOf(t);
		float off = (float) Math.sin(t.asLong() * 0.37) * 0.18f;
		Vec3 aim = c.add(off, off * 0.6, -off);
		Vec3 d = aim.subtract(eye);
		wantYaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
		wantPitch = (float) (-(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
		aiming = true;
		float dy = Math.abs(Mth.wrapDegrees(wantYaw - pl.getYRot())), dp = Math.abs(wantPitch - pl.getXRot());
		if (dy > 9f || dp > 9f) return; // ещё доворачиваем
		if (!(mc.hitResult instanceof BlockHitResult hr) || hr.getType() != HitResult.Type.BLOCK) return;
		BlockPos hit = hr.getBlockPos();
		if (!hit.equals(t)) {
			if (inBox(hit) && diggable(lv, hit) && !underFeet(pl, hit)) {
				target = hit;   // мешает другой блок из области — сначала его
				toolPicked = false;
			} else if (targetTicks > 10) {
				skip.put(t.asLong(), tick + 20 * 10);
				target = null;
			}
			return;
		}
		if (!toolPicked) {
			kz.alish.aurorahud.extras.AutoTool.equipBest(mc, lv.getBlockState(t), settings.invTools.on());
			toolPicked = true;
		}
		mc.gameMode.continueDestroyBlock(t, hr.getDirection());
		pl.swing(InteractionHand.MAIN_HAND);
		status = "Копаю";
	}

	private static void walk(Minecraft mc, LocalPlayer pl, Vec3 eye) {
		Level lv = mc.level;
		if (remainingCount == 0) {
			stop("✔ Готово! Выкопано " + mined + " блоков");
			return;
		}
		if (walkGoal == null || !diggable(lv, walkGoal) || skipped(walkGoal)) {
			walkGoal = null;
			double bd = Double.MAX_VALUE;
			for (BlockPos p : remaining) {
				if (skipped(p) || p.getY() > eye.y + 3.5) continue;   // слишком высоко — не достать
				double d = Vec3.atCenterOf(p).distanceToSqr(pl.position()) + Math.max(0, p.getY() - pl.getY()) * 4;
				if (d < bd) {
					bd = d;
					walkGoal = p;
				}
			}
			walkTicks = 0;
			stuckTicks = 0;
			lastPos = pl.position();
		}
		if (walkGoal == null) {
			int left = 0;
			for (BlockPos p : remaining) if (diggable(lv, p)) left++;
			stop(left == 0 ? "✔ Готово! Выкопано " + mined + " блоков" : "Стоп: не могу достать ещё " + left + " блок(ов) — подойди ближе и нажми K");
			return;
		}
		status = "Иду к блоку";
		Vec3 g = Vec3.atCenterOf(walkGoal);
		double dx = g.x - pl.getX(), dz = g.z - pl.getZ();
		wantYaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f;
		wantPitch = 15f;
		aiming = true;
		// не шагать в пропасть глубже 3 блоков
		float yr = pl.getYRot() * Mth.DEG_TO_RAD;
		BlockPos ahead = BlockPos.containing(pl.getX() - Mth.sin(yr) * 0.9, pl.getY(), pl.getZ() + Mth.cos(yr) * 0.9);
		int drop = 0;
		while (drop < 5 && lv.getBlockState(ahead.below(drop + 1)).getCollisionShape(lv, ahead.below(drop + 1)).isEmpty()) drop++;
		if (drop > 3 && !inBox(ahead.below())) {
			skip.put(walkGoal.asLong(), tick + 20 * 20);
			walkGoal = null;
			releaseKeys();
			return;
		}
		boolean facing = Math.abs(Mth.wrapDegrees(wantYaw - pl.getYRot())) < 35f;
		press(mc, facing, facing && pl.horizontalCollision && pl.onGround());
		if (++walkTicks % 20 == 0) {
			if (pl.position().distanceTo(lastPos) < 0.35) stuckTicks++;
			else stuckTicks = 0;
			lastPos = pl.position();
			if (stuckTicks >= 3) {
				// застрял: если мешает блок из области — выкопаем его, иначе ищем другую цель
				BlockPos front = BlockPos.containing(pl.getX() - Mth.sin(yr) * 0.8, pl.getY() + 0.5, pl.getZ() + Mth.cos(yr) * 0.8);
				for (BlockPos p : new BlockPos[]{front, front.above()}) {
					if (inBox(p) && diggable(lv, p)) {
						target = p;
						releaseKeys();
						return;
					}
				}
				skip.put(walkGoal.asLong(), tick + 20 * 20);
				walkGoal = null;
				releaseKeys();
			}
		}
	}

	private static void press(Minecraft mc, boolean fwd, boolean jump) {
		mc.options.keyUp.setDown(fwd);
		mc.options.keyJump.setDown(jump);
		mc.options.keySprint.setDown(false);
		holdingKeys = true;
	}

	private static void releaseKeys() {
		if (!holdingKeys) return;
		Minecraft mc = Minecraft.getInstance();
		mc.options.keyUp.setDown(false);
		mc.options.keyJump.setDown(false);
		holdingKeys = false;
	}

	// ------------------------------------------------------------------ плавная камера (каждый кадр)

	public static void frame() {
		long now = System.nanoTime();
		float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		if (state != State.RUNNING || !aiming) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer pl = mc.player;
		if (pl == null || mc.screen != null) return;
		var pace = settings.pace.e();
		float t = (now % 100_000_000_000L) / 1e9f;
		// лёгкая «дрожь руки», как у человека
		float jy = (float) (Math.sin(t * 1.7 + jitterSeed) * 0.35 + Math.sin(t * 4.3) * 0.15);
		float jp = (float) (Math.cos(t * 1.3 + jitterSeed) * 0.25);
		float dy = Mth.wrapDegrees(wantYaw + jy - pl.getYRot());
		float dp = Mth.clamp(wantPitch + jp, -89f, 89f) - pl.getXRot();
		float k = 1f - (float) Math.exp(-pace.aimSharp * dt);
		float maxStep = pace.aimMax * dt;
		float sy = Mth.clamp(dy * k, -maxStep, maxStep), sp = Mth.clamp(dp * k, -maxStep, maxStep);
		if (Math.abs(sy) < 1e-3 && Math.abs(sp) < 1e-3) return;
		pl.turn(sy / 0.15, sp / 0.15);
	}

	// ------------------------------------------------------------------ рисование

	public static void renderWorld(WorldRenderContext ctx) {
		if (state == State.IDLE || settings == null || !settings.box.on() || min == null) return;
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		var m = new PoseStack().last().pose();
		float e = 0.02f;
		Voxel.boxEdges(v, m, (float) (min.getX() - cam.x) - e, (float) (min.getY() - cam.y) - e, (float) (min.getZ() - cam.z) - e,
				(float) (max.getX() + 1 - cam.x) + e, (float) (max.getY() + 1 - cam.y) + e, (float) (max.getZ() + 1 - cam.z) + e, 0.03f,
				state == State.RUNNING ? 0xE0FF9F43 : 0xC0A0A0A0);
		BlockPos t = target;
		if (t != null) {
			float x = (float) (t.getX() - cam.x), y = (float) (t.getY() - cam.y), z = (float) (t.getZ() - cam.z);
			Voxel.boxEdges(v, m, x - e, y - e, z - e, x + 1 + e, y + 1 + e, z + 1 + e, 0.03f, 0xF0FFD166);
		}
	}

	public static void renderHud(GuiGraphics g) {
		if (state == State.IDLE) return;
		Minecraft mc = Minecraft.getInstance();
		int w = 190, x = mc.getWindow().getGuiScaledWidth() / 2 - w / 2, y = 22;
		Draw.panel(g, x, y, x + w, y + 30);
		int done = Math.max(0, total - remainingCount);
		float pr = total == 0 ? 1f : Math.min(1f, done / (float) total);
		String head = (state == State.PAUSED ? "⏸ " : "⛏ ") + "Копатель · " + done + " / " + total + " · " + Math.round(pr * 100) + "%";
		Draw.text(g, head, x + 7, y + 5, 0xFFFFFFFF);
		Draw.round(g, x + 7, y + 17, x + w - 7, y + 21, 2, 0x50FFFFFF);
		Draw.round(g, x + 7, y + 17, x + 7 + Math.round((w - 14) * pr), y + 21, 2, state == State.PAUSED ? 0xFFA0A0A0 : 0xFFFF9F43);
		Draw.textScaled(g, status, x + 7, y + 23, 0.6f, 0xB0FFFFFF, false);
	}

	public static String statusLine() {
		if (state == State.IDLE) {
			if (BuildFx.pos1 == null || BuildFx.pos2 == null) return "Выдели область: точки 1 и 2";
			BlockPos a = BuildFx.pos1, b = BuildFx.pos2;
			long vol = (long) (Math.abs(a.getX() - b.getX()) + 1) * (Math.abs(a.getY() - b.getY()) + 1) * (Math.abs(a.getZ() - b.getZ()) + 1);
			return "Область выделена: " + vol + " блоков · K — начать";
		}
		return (state == State.PAUSED ? "Пауза" : "Работаю") + " · выкопано " + Math.max(0, total - remainingCount) + " из " + total;
	}
}
