package kz.alish.aurorahud.bots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * Руки, ноги и глаза бота. Здесь то, что ограничивает и живого игрока: поворот не мгновенный и с дрожанием, клавиши
 * движения — восемь направлений, с едой в руках шагаешь медленно, вещь из инвентаря достаётся не сразу.
 */
final class BotBody {
	final AuroraBot bot;
	final Skill d;
	final RandomSource rnd;

	private float noiseYaw, noisePitch;
	private float mx, mz;
	private boolean sprint, jump, looked;
	private int slotTimer, invTimer, invSlot = -1;
	private Predicate<ItemStack> invWant;
	/** Ошибка наведения после последнего поворота, градусы. */
	float aimError = 180;

	BotBody(AuroraBot bot, Skill d) {
		this.bot = bot;
		this.d = d;
		this.rnd = bot.getRandom();
	}

	void begin() {
		mx = mz = 0;
		sprint = jump = looked = false;
		if (slotTimer > 0) slotTimer--;
		// плавное «дыхание» прицела вместо скачков
		noiseYaw += (rnd.nextFloat() - 0.5f) * d.jitter * 0.9f - noiseYaw * 0.12f;
		noisePitch += (rnd.nextFloat() - 0.5f) * d.jitter * 0.6f - noisePitch * 0.14f;
	}

	/** Рука в инвентаре: пару тиков бот не может ни бить, ни целиться. */
	boolean inInventory() {
		if (invTimer <= 0) return false;
		if (--invTimer > 0) return true;
		int from = invWant == null ? -1 : find(invWant);
		if (from >= 9 && invSlot >= 0) {
			swap(from, invSlot);
			inv().setSelectedSlot(invSlot);
		}
		invWant = null;
		return false;
	}

	void end() {
		if (bot.isUsingItem()) {
			UseEffects u = bot.getUseItem().getOrDefault(DataComponents.USE_EFFECTS, UseEffects.DEFAULT);
			mx *= u.speedMultiplier();
			mz *= u.speedMultiplier();
			if (!u.canSprint()) sprint = false;
		}
		bot.xxa = mx * 0.98f;
		bot.zza = mz * 0.98f;
		// в воде пробел держат зажатым, иначе тонешь и не выбраться на берег
		bot.setJumping(jump || bot.isInWater() && bot.getFluidHeight(net.minecraft.tags.FluidTags.WATER) > 0.4);
		bot.setSprinting(sprint && mz > 0.5f && bot.getFoodData().getFoodLevel() > 6 && !bot.horizontalCollision);
	}

	// ------------------------------------------------------------------ инвентарь

	Inventory inv() {
		return bot.getInventory();
	}

	ItemStack main() {
		return bot.getMainHandItem();
	}

	ItemStack off() {
		return bot.getOffhandItem();
	}

	int find(Predicate<ItemStack> p) {
		Inventory inv = inv();
		int sel = inv.getSelectedSlot();
		if (p.test(inv.getItem(sel))) return sel;
		for (int i = 0; i < 36; i++) if (p.test(inv.getItem(i))) return i;
		return -1;
	}

	boolean has(Predicate<ItemStack> p) {
		return find(p) >= 0;
	}

	int count(Predicate<ItemStack> p) {
		int n = 0;
		for (int i = 0; i < 36; i++) if (p.test(inv().getItem(i))) n += inv().getItem(i).getCount();
		return n;
	}

	void swap(int a, int c) {
		ItemStack x = inv().getItem(a), y = inv().getItem(c);
		inv().setItem(a, y);
		inv().setItem(c, x);
	}

	/** Слот хотбара, который не жалко занять. */
	int freeHotbar() {
		Inventory inv = inv();
		for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) return i;
		for (int i = 8; i >= 0; i--) if (!Gear.keep(inv.getItem(i))) return i;
		return 8;
	}

	/** Взять вещь в руку. true — она уже в руке и ею можно пользоваться в этот тик. */
	boolean hold(Predicate<ItemStack> p) {
		if (p.test(main())) return slotTimer <= 0;
		if (invTimer > 0) return false;
		int s = find(p);
		if (s < 0) return false;
		if (bot.isUsingItem() && bot.getUsedItemHand() == InteractionHand.MAIN_HAND) bot.stopUsingItem();
		if (s < 9) {
			inv().setSelectedSlot(s);
			slotTimer = d.slotDelay;
			return slotTimer <= 0;
		}
		invWant = p;
		invSlot = freeHotbar();
		invTimer = d.invDelay + rnd.nextInt(3);
		bot.stats.act("достал из инвентаря");
		return false;
	}

	/** Переложить в хотбар заранее, пока противник далеко. */
	boolean needsRefill(Predicate<ItemStack> p) {
		boolean inBar = false, inBag = false;
		for (int i = 0; i < 9; i++) inBar |= p.test(inv().getItem(i));
		for (int i = 9; i < 36; i++) inBag |= p.test(inv().getItem(i));
		return !inBar && inBag;
	}

	void refill(Predicate<ItemStack> p) {
		int from = -1;
		for (int i = 9; i < 36 && from < 0; i++) if (p.test(inv().getItem(i))) from = i;
		if (from >= 0) swap(from, freeHotbar());
	}

	void toOffhand(int slot) {
		ItemStack a = inv().getItem(slot), o = off();
		inv().setItem(slot, o);
		bot.setItemSlot(EquipmentSlot.OFFHAND, a);
	}

	boolean cooldown(ItemStack s) {
		return bot.getCooldowns().isOnCooldown(s);
	}

	boolean use(InteractionHand hand) {
		ItemStack st = bot.getItemInHand(hand);
		if (st.isEmpty() || cooldown(st)) return false;
		var r = bot.gameMode.useItem(bot, bot.level(), st, hand);
		if (r.consumesAction() && !bot.isUsingItem()) bot.swing(hand, bot.getItemInHand(hand).getAttackAnimation(), true);
		return r.consumesAction();
	}

	boolean use() {
		return use(InteractionHand.MAIN_HAND);
	}

	/** Щёлкнуть вещью по блоку. */
	boolean useOn(BlockPos pos, Direction face) {
		ItemStack st = main();
		Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
		if (bot.getEyePosition().distanceToSqr(hit) > 5.0 * 5.0) return false;
		var r = bot.gameMode.useItemOn(bot, bot.level(), st, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
		if (r.consumesAction()) bot.swing(InteractionHand.MAIN_HAND, bot.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
		return r.consumesAction();
	}

	/** Поставить блок в клетку, опираясь на соседний. */
	boolean placeAt(BlockPos cell) {
		if (!bot.level().getBlockState(cell).canBeReplaced()) return false;
		for (Direction f : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP}) {
			BlockPos n = cell.relative(f);
			if (solid(n)) return useOn(n, f.getOpposite());
		}
		return false;
	}

	// ------------------------------------------------------------------ взгляд

	void look(Vec3 p) {
		Vec3 eye = bot.getEyePosition();
		double dx = p.x - eye.x, dy = p.y - eye.y, dz = p.z - eye.z;
		double h = Math.sqrt(dx * dx + dz * dz);
		turn((float) (Mth.atan2(dz, dx) * (180 / Math.PI)) - 90f, (float) -(Mth.atan2(dy, h) * (180 / Math.PI)), 1f, true);
	}

	/** Быстрый доворот на блок или кристалл. */
	void flick(Vec3 p) {
		Vec3 eye = bot.getEyePosition();
		double dx = p.x - eye.x, dy = p.y - eye.y, dz = p.z - eye.z;
		double h = Math.sqrt(dx * dx + dz * dz);
		float yaw = h < 0.05 ? bot.getYRot() : (float) (Mth.atan2(dz, dx) * (180 / Math.PI)) - 90f;
		turn(yaw, (float) -(Mth.atan2(dy, h) * (180 / Math.PI)), 1.8f, false);
	}

	void turn(float yaw, float pitch, float speed, boolean noise) {
		if (looked) return;
		looked = true;
		if (noise) {
			yaw += noiseYaw;
			pitch += noisePitch;
		}
		float cy = bot.getYRot(), cp = bot.getXRot();
		float dy = Mth.wrapDegrees(yaw - cy), dp = Mth.clamp(pitch, -90, 90) - cp;
		float lim = d.turn * speed, k = Math.min(1f, d.snap * (speed > 1 ? 1.3f : 1f));
		float sy = Math.abs(dy) < 1.5f ? dy : Mth.clamp(dy * k, -lim, lim);
		float sp = Math.abs(dp) < 1.5f ? dp : Mth.clamp(dp * k, -lim, lim);
		cy += sy;
		cp = Mth.clamp(cp + sp, -90f, 90f);
		bot.setYRot(cy);
		bot.setXRot(cp);
		bot.setYHeadRot(cy);
		bot.yBodyRot = Mth.rotLerp(0.4f, bot.yBodyRot, cy);
		aimError = Math.abs(dy - sy) + Math.abs(dp - sp);
	}

	/** Луч взгляда попадает в хитбокс — так же, как прицел живого игрока. */
	boolean aimed(Entity e, double reach) {
		Vec3 eye = bot.getEyePosition();
		AABB box = e.getBoundingBox();
		if (box.contains(eye)) return true;
		Vec3 to = eye.add(bot.getLookAngle().scale(reach));
		var hit = box.clip(eye, to);
		return hit.isPresent() && clear(eye, hit.get());
	}

	boolean clear(Vec3 a, Vec3 c) {
		return bot.level().clip(new ClipContext(a, c, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bot)).getType() == HitResult.Type.MISS;
	}

	void attack(Entity e) {
		boolean crit = bot.fallDistance > 0 && !bot.onGround() && !bot.isSprinting() && bot.getAttackStrengthScale(0.5f) > 0.9f;
		if (e instanceof LivingEntity && crit) bot.stats.crits++;
		bot.attack(e);
		bot.swing(InteractionHand.MAIN_HAND, bot.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
	}

	/** Удар с подменой: замах одним оружием, урон и чары — другого (пробитие булавы на силе меча). */
	void attackSwap(Entity e, Predicate<ItemStack> with) {
		int back = inv().getSelectedSlot(), s = find(with);
		if (s < 0 || s >= 9) {
			attack(e);
			return;
		}
		inv().setSelectedSlot(s);
		attack(e);
		inv().setSelectedSlot(back);
	}

	// ------------------------------------------------------------------ движение

	void forward(float z, float x) {
		mz = z;
		mx = x;
	}

	void sprint(boolean s) {
		sprint = s;
	}

	void jump() {
		jump = true;
	}

	/** Идти в сторону dir, не меняя взгляда: зажимаем ближайшие клавиши из восьми направлений. */
	void go(Vec3 dir) {
		double l = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
		if (l < 1e-4) return;
		double dx = dir.x / l, dz = dir.z / l;
		float yaw = bot.getYRot() * Mth.DEG_TO_RAD;
		double f = -Math.sin(yaw) * dx + Math.cos(yaw) * dz, s = Math.cos(yaw) * dx + Math.sin(yaw) * dz;
		mz = Math.abs(f) > 0.38 ? (float) Math.signum(f) : 0;
		mx = Math.abs(s) > 0.38 ? (float) Math.signum(s) : 0;
		if (mz != 0 && mx != 0) {
			mz *= 0.98f;
			mx *= 0.98f;
		}
	}

	boolean solid(BlockPos p) {
		BlockState s = bot.level().getBlockState(p);
		return !s.isAir() && !s.getCollisionShape(bot.level(), p).isEmpty();
	}

	/** Сколько блоков впереди свободно (стены, лава, обрыв). */
	double free(Vec3 dir, double max) {
		Vec3 n = new Vec3(dir.x, 0, dir.z).normalize();
		Vec3 from = bot.position().add(0, 0.9, 0);
		var hit = bot.level().clip(new ClipContext(from, from.add(n.scale(max)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bot));
		double free = hit.getType() == HitResult.Type.MISS ? max : Math.sqrt(hit.getLocation().distanceToSqr(from)) - 0.4;
		for (double k = 1; k <= Math.min(free, 4); k++) {
			BlockPos p = BlockPos.containing(bot.position().add(n.scale(k)));
			BlockState here = bot.level().getBlockState(p);
			if (here.is(Blocks.LAVA) || here.is(Blocks.FIRE) || here.is(Blocks.COBWEB)) return k - 1;
			boolean floor = false;
			for (int y = 0; y <= 4 && !floor; y++) floor = solid(p.below(y));
			if (!floor && bot.onGround()) return k - 1;
		}
		return Math.max(0, free);
	}

	/** Ближайшее к желаемому направление, где есть куда бежать. */
	Vec3 safe(Vec3 wish) {
		Vec3 best = wish;
		double bs = -1e9;
		for (int a = -150; a <= 180; a += 30) {
			Vec3 dir = wish.yRot(a * Mth.DEG_TO_RAD);
			double s = Math.cos(a * Mth.DEG_TO_RAD) * 1.6 + Math.min(free(dir, 7), 7) / 7 * 2.2;
			if (s > bs) {
				bs = s;
				best = dir;
			}
		}
		return best;
	}
}
