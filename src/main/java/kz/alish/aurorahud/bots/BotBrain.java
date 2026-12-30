package kz.alish.aurorahud.bots;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Голова бота: видит цель с задержкой, следит за здоровьем и тотемом, выбирает приём ({@link Act}) или дерётся вблизи.
 * Приёмы лежат в Survival, Ranged, SpearPlay, MacePlay, BlastPlay и UhcPlay.
 */
public final class BotBrain {
	/** Как бот ведёт себя: обычный бой или упражнение для игрока. */
	enum Style {FIGHT, SHIELD, DODGE}

	final AuroraBot bot;
	final Skill d;
	final BotBody body;
	final String kit;
	final RandomSource rnd;
	private final boolean ffa, botsOnly;
	final Style style;
	/** Характер: напористость, любовь к критам и щиту — у каждого бота свои. */
	final float aggression, critLove, shieldLove;

	public boolean frozen;
	@Nullable Player target;
	double dist, flat;
	private int retarget, reactionTimer;
	private final Vec3[] seen = new Vec3[16];
	private int seenN;
	Vec3 seenPos = Vec3.ZERO, seenVel = Vec3.ZERO;

	private @Nullable Act act, next;
	private int think;
	final Survival survival;
	final Ranged ranged;
	final SpearPlay spear;
	final MacePlay mace;
	final BlastPlay blast;
	final UhcPlay uhc;

	// ближний бой
	float strafeDir = 1f;
	int strafeTimer, tapTimer, shieldTimer, shieldRest, pearlCooldown, stuck, detour;
	private boolean wasBlock, axeIdea, backTap, critPlan, swordNext;
	private boolean evading;
	private int noHit, regroup;
	private int dodge, shieldAge, critJump, lastHurt, axeOpen, whiff;
	private Vec3 lastPos = Vec3.ZERO;

	BotBrain(AuroraBot bot, Skill d, String kit, String mode) {
		this.bot = bot;
		this.d = d;
		this.kit = kit;
		this.ffa = mode.equals("ffa") || mode.equals("bots");
		this.botsOnly = mode.equals("bots");
		this.style = mode.equals("shield") ? Style.SHIELD : mode.equals("dodge") ? Style.DODGE : Style.FIGHT;
		this.rnd = bot.getRandom();
		this.body = new BotBody(bot, d);
		aggression = 0.55f + rnd.nextFloat() * 0.45f;
		critLove = 0.6f + rnd.nextFloat() * 0.8f;
		shieldLove = 0.6f + rnd.nextFloat() * 0.7f;
		survival = new Survival(this);
		ranged = new Ranged(this);
		spear = new SpearPlay(this);
		mace = new MacePlay(this);
		blast = new BlastPlay(this);
		uhc = new UhcPlay(this);
	}

	public Skill skill() {
		return d;
	}

	public String doing() {
		return act == null ? "бой" : act.name;
	}

	// ------------------------------------------------------------------ цель и зрение

	private boolean valid(Player p) {
		if (p == bot || !p.isAlive() || p.isSpectator()) return false;
		if (p instanceof ServerPlayer sp && sp.gameMode.getGameModeForPlayer() == GameType.CREATIVE) return false;
		if (!ffa && p instanceof AuroraBot) return false;
		if (botsOnly && !(p instanceof AuroraBot)) return false;
		return p.distanceToSqr(bot) < 72 * 72;
	}

	private void sense() {
		if (target == null || !valid(target) || --retarget <= 0) {
			retarget = 20;
			Player best = null;
			double bd = Double.MAX_VALUE;
			for (Player p : bot.level().players()) {
				if (!valid(p)) continue;
				double q = p.distanceToSqr(bot);
				if (q < bd) {
					bd = q;
					best = p;
				}
			}
			if (best != target) {
				reactionTimer = d.reaction + rnd.nextInt(d.reaction + 1);
				seenN = 0;
			}
			target = best;
		}
		if (target == null) return;
		System.arraycopy(seen, 0, seen, 1, seen.length - 1);
		seen[0] = target.position();
		seenN = Math.min(seenN + 1, seen.length);
		int lag = Math.min(d.ping, seenN - 1);
		Vec3 p = seen[lag];
		int back = Math.min(lag + 3, seenN - 1);
		seenVel = back > lag ? p.subtract(seen[back]).scale(1.0 / (back - lag)) : Vec3.ZERO;
		if (seenVel.lengthSqr() > 9) seenVel = Vec3.ZERO;
		// опытный игрок ведёт прицел на опережение, новичок целится туда, где противник был
		double lead = lag * (0.35 + 0.2 * d.level);
		seenPos = p.add(seenVel.x * lead, seenVel.y * lead * 0.5, seenVel.z * lead);
		dist = bot.distanceTo(target);
		flat = Math.sqrt(Mth.square(target.getX() - bot.getX()) + Mth.square(target.getZ() - bot.getZ()));
	}

	/** Точка прицела на теле: глаза чуть ниже, а в прыжке — центр. */
	Vec3 aimPoint() {
		double h = target.getBbHeight();
		double y = Mth.clamp(bot.getEyeY() - seenPos.y, h * 0.35, h * 0.85);
		return seenPos.add(0, y, 0);
	}

	Vec3 toTarget() {
		return new Vec3(seenPos.x - bot.getX(), 0, seenPos.z - bot.getZ());
	}

	float hp(Player p) {
		return p.getHealth() + p.getAbsorptionAmount();
	}

	boolean sees() {
		return body.clear(bot.getEyePosition(), target.getEyePosition()) || body.clear(bot.getEyePosition(), target.position().add(0, 0.4, 0));
	}

	private int maceSeen;

	/** Противник недавно держал булаву. */
	boolean macer() {
		return maceSeen > 0 && d.level >= 1.4;
	}

	static boolean eating(Player p) {
		if (!p.isUsingItem()) return false;
		ItemUseAnimation a = p.getUseItem().getUseAnimation();
		return a == ItemUseAnimation.EAT || a == ItemUseAnimation.DRINK;
	}

	static boolean holds(Player p, Predicate<ItemStack> w) {
		return w.test(p.getMainHandItem());
	}

	boolean chance(float p) {
		return rnd.nextFloat() < p;
	}

	// ------------------------------------------------------------------ тик

	public void tick() {
		body.begin();
		timers();
		if (frozen) {
			sense();
			if (target != null) body.look(aimPoint());
			body.end();
			return;
		}
		sense();
		survival.totem();
		if (body.inInventory()) {
			body.end();
			return;
		}
		if (target == null) {
			dropAct();
			if (bot.isUsingItem()) bot.stopUsingItem();
			survival.idle();
			body.end();
			return;
		}
		if (reactionTimer > 0) {
			reactionTimer--;
			body.look(aimPoint());
			body.end();
			return;
		}
		if (style != Style.FIGHT) {
			drill();
			body.end();
			return;
		}
		if (act != null && act.urgent() && survival.critical()) dropAct();
		evading = false;
		if (act == null) choose();
		if (act != null) {
			act.t++;
			if (act.tick() || act.t > 400) dropAct();
		} else if (!evading) {
			melee();
		}
		body.end();
	}

	void dropAct() {
		if (act != null) act.stop();
		act = null;
	}

	private void timers() {
		if (target != null && holds(target, Gear.MACE)) maceSeen = 400;
		else if (maceSeen > 0) maceSeen--;
		if (strafeTimer > 0) strafeTimer--;
		if (dodge > 0) dodge--;
		if (shieldRest > 0) shieldRest--;
		if (pearlCooldown > 0) pearlCooldown--;
		if (axeOpen > 0) axeOpen--;
		if (detour > 0) detour--;
		if (whiff > 0) whiff--;
		survival.timers();
		ranged.timers();
		spear.timers();
		mace.timers();
		blast.timers();
		uhc.timers();
		stuck = bot.position().distanceToSqr(lastPos) < 0.0025 ? stuck + 1 : 0;
		lastPos = bot.position();
	}

	private void start(@Nullable Act a) {
		if (a == null) return;
		act = a;
		shieldTimer = 0;
		if (bot.isUsingItem() && !body.main().equals(bot.getUseItem())) bot.stopUsingItem();
		bot.stats.act(a.name);
	}

	/** Что важнее прямо сейчас: спастись, усилиться, применить особый приём набора, стрелять, сблизиться. */
	private void choose() {
		if (next != null) {
			start(next);
			next = null;
			return;
		}
		start(uhc.escape());
		if (act == null) start(survival.pick());
		if (act != null) return;
		evading = dodgeSmash();
		if (evading) return;
		if (think > 0) {
			think--;
			return;
		}
		think = Math.max(0, 3 - (int) d.level) + rnd.nextInt(2);
		start(mace.pick());
		if (act == null) start(blast.pick());
		if (act == null) start(spear.pick());
		if (act == null) start(uhc.pick());
		if (act == null) start(ranged.pick());
		if (act == null && pearlCooldown == 0 && dist > (body.has(Gear.LUNGE) && body.has(Gear.MACE) ? 20 : 15) && d.level >= 0.8 && body.has(Gear.PEARL) && sees() && chance(0.12f + 0.1f * d.tricks))
			start(ranged.pearlTo(seenPos, "жемчуг: догнать"));
	}

	/** Элитры сняты, падаем — сразу переходим к удару. */
	void dropAndSmash() {
		next = mace.smashNow();
	}

	/** Противник летит сверху с булавой — отбежать или подставить щит. */
	private boolean dodgeSmash() {
		if (!holds(target, Gear.MACE) && !holds(target, Gear.AXE)) return false;
		if (target.onGround() || target.getY() < bot.getY() + 2.2 || flat > 5 || seenVel.y > 0.1) return false;
		if (!chance(0.35f + 0.65f * d.tricks)) return false;
		if (shieldReady() && bot.getId() % 2 == 0) {
			shieldTimer = Math.max(shieldTimer, 8);
			return false;
		}
		Vec3 away = body.safe(toTarget().scale(-1));
		body.look(aimPoint());
		body.go(away);
		body.sprint(true);
		if (bot.isUsingItem()) bot.stopUsingItem();
		if (dodge == 0) bot.stats.act("ушёл от булавы");
		dodge = 12;
		return true;
	}

	// ------------------------------------------------------------------ щит

	boolean shieldReady() {
		return Gear.SHIELD.test(body.off()) && !body.cooldown(body.off());
	}

	void raise() {
		if (!bot.isUsingItem()) body.use(InteractionHand.OFF_HAND);
	}

	void lower() {
		if (bot.isUsingItem() && bot.getUsedItemHand() == InteractionHand.OFF_HAND) bot.stopUsingItem();
	}

	private boolean arrowComing() {
		for (AbstractArrow a : bot.level().getEntitiesOfClass(AbstractArrow.class, bot.getBoundingBox().inflate(14), a -> a.getOwner() != bot)) {
			Vec3 v = a.getDeltaMovement();
			if (v.lengthSqr() < 0.25) continue;
			Vec3 to = bot.getBoundingBox().getCenter().subtract(a.position());
			if (v.normalize().dot(to.normalize()) > 0.93) return true;
		}
		return false;
	}

	/** Решить, поднимать ли щит. */
	private void shieldLogic(boolean canHit, float strength) {
		if (!shieldReady()) {
			shieldTimer = 0;
			lower();
			return;
		}
		if (shieldTimer <= 0 && shieldRest <= 0) {
			boolean swing = dist < 3.9 && strength < 0.55f && target.getAttackStrengthScale(0.5f) > 0.8f && facingMe(35);
			boolean axe = holds(target, Gear.AXE);
			boolean shot = (target.isUsingItem() && dist > 5 && target.getUseItem().getUseAnimation() == ItemUseAnimation.BOW && facingMe(12)) || arrowComing();
			boolean spearRun = dist < 9 && target.isUsingItem() && Gear.SPEAR.test(target.getUseItem());
			float p = d.shield * shieldLove * (axe ? 0.45f : 1f);
			if ((swing && chance(p * 0.5f)) || (shot && chance(p)) || (spearRun && chance(p))) {
				shieldTimer = shot ? 16 + rnd.nextInt(10) : 10 + rnd.nextInt(8);
				shieldAge = 0;
				bot.stats.act("щит");
			} else if (swing || shot) shieldRest = 6;
		}
		if (shieldTimer > 0) {
			shieldTimer--;
			shieldAge++;
			// опускаем, когда противник уже отмахнулся, а мы готовы ответить
			boolean spent = target.getAttackStrengthScale(0.5f) < 0.6f && !target.isUsingItem();
			if (canHit && strength >= d.minStrength && shieldAge > 4 && spent && !arrowComing()) shieldTimer = 0;
			if (shieldTimer > 0) {
				raise();
				return;
			}
			shieldRest = 8 + rnd.nextInt(14);
		}
		lower();
	}

	boolean facingMe(double deg) {
		Vec3 to = bot.getEyePosition().subtract(target.getEyePosition()).normalize();
		return target.getLookAngle().dot(to) > Math.cos(Math.toRadians(deg));
	}

	// ------------------------------------------------------------------ ближний бой

	/** Чем бить вблизи прямо сейчас. */
	private Predicate<ItemStack> weapon() {
		boolean block = target.isBlocking();
		if (block && !wasBlock) axeIdea = body.has(Gear.AXE) && chance(0.35f + 0.65f * d.tricks);
		wasBlock = block;
		if (block && axeIdea) return Gear.AXE;
		if (Gear.AXE.test(body.main()) && block) return Gear.AXE;
		if (kit.equals("axe") && !swordNext) return Gear.AXE;
		if (body.has(Gear.KB_SWORD) && survival.wantsSpace()) return Gear.KB_SWORD;
		if (body.has(Gear.PLAIN_SWORD)) return Gear.PLAIN_SWORD;
		if (body.has(Gear.SWORD)) return Gear.SWORD;
		if (body.has(Gear.AXE)) return Gear.AXE;
		if (body.has(Gear.MACE)) return Gear.MACE;
		return s -> !s.isEmpty() && s.get(net.minecraft.core.component.DataComponents.WEAPON) != null;
	}

	/** Стоим рядом, а ударить не выходит: между нами блок или нас зажало в углу. */
	private boolean unstick() {
		if (regroup > 0) {
			regroup--;
			flee();
			return true;
		}
		if (dist > 5) noHit = 0;
		else if (++noHit > 55) {
			noHit = 0;
			bot.stats.act("выбрался из угла");
			Act dig = uhc.digThrough();
			if (dig != null) {
				start(dig);
				return true;
			}
			regroup = 16 + rnd.nextInt(12);
		}
		return false;
	}

	void melee() {
		if (unstick()) return;
		float strength = bot.getAttackStrengthScale(0.5f);
		body.look(aimPoint());
		boolean armed = body.hold(weapon());
		boolean canHit = body.aimed(target, d.reach) && bot.hasLineOfSight(target);
		shieldLogic(canHit, strength);
		boolean ready = strength >= d.minStrength;
		walk(ready, strength);
		if (bot.isUsingItem() || !armed) return;

		// новичок иногда машет мимо
		if (!canHit) {
			if (ready && dist < d.reach + 0.9 && whiff == 0 && chance(0.05f * (1 - d.tricks))) {
				bot.swing(InteractionHand.MAIN_HAND, bot.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
				bot.resetAttackStrengthTicker();
				whiff = 20;
			}
			return;
		}
		// топор снимает щит при любом замахе — не ждём
		if (Gear.AXE.test(body.main()) && target.isBlocking()) {
			body.attack(target);
			axeOpen = 80;
			swordNext = true;
			bot.stats.act("топор по щиту");
			return;
		}
		if (!ready) return;
		if (target.isBlocking() && !Gear.AXE.test(body.main()) && facingTargetFront() && chance(0.5f + 0.4f * d.tricks)) return;
		if (critPlan) {
			boolean falling = !bot.onGround() && bot.fallDistance > 0 && bot.getDeltaMovement().y < 0;
			if (!falling) {
				if (critJump <= 0 || bot.isInWater()) critPlan = false;
				else return;
			}
			bot.setSprinting(false);
			body.sprint(false);
		}
		hit();
	}

	/** Мы спереди от противника — его щит нас закрывает. */
	private boolean facingTargetFront() {
		Vec3 look = target.getLookAngle();
		Vec3 to = bot.position().subtract(target.position());
		return look.x * to.x + look.z * to.z > 0;
	}

	private void hit() {
		noHit = 0;
		boolean sprintHit = bot.isSprinting();
		if (Gear.SWORD.test(body.main()) && !target.isBlocking() && slotOf(Gear.BREACH) >= 0 && chance(0.75f * d.tricks)) {
			body.attackSwap(target, Gear.BREACH);
			bot.stats.act("подмена на пробитие");
		} else {
			if (Gear.KB_SWORD.test(body.main())) bot.stats.act("отбросил мечом");
			body.attack(target);
		}
		if (kit.equals("axe")) swordNext = !swordNext && chance(0.7f);
		critPlan = !bot.isInWater() && chance(d.crit * critLove);
		critJump = critPlan ? 30 : 0;
		if (sprintHit && chance(d.wtap)) {
			tapTimer = 2 + rnd.nextInt(3);
			backTap = dist < 2.3 || chance(0.35f);
		}
	}

	int slotOf(Predicate<ItemStack> p) {
		for (int i = 0; i < 9; i++) if (p.test(body.inv().getItem(i))) return i;
		return -1;
	}

	/** Ноги: сближение, w-tap и s-tap, дистанция, обстрел по кругу, прыжки на крит. */
	void walk(boolean ready, float strength) {
		if (critJump > 0) critJump--;
		if (strafeTimer <= 0) {
			strafeTimer = 9 + rnd.nextInt((int) (34 - 6 * d.level));
			strafeDir = rnd.nextBoolean() ? 1f : -1f;
		}
		boolean justHit = bot.hurtTime > lastHurt;
		lastHurt = bot.hurtTime;
		if (justHit) {
			if (chance(0.4f)) strafeDir = -strafeDir;
			// прыжок в момент удара гасит отдачу
			if (bot.onGround() && chance(d.jumpReset)) body.jump();
		}
		float x = chance(d.strafe) || strafeTimer % 2 == 0 ? strafeDir : 0;
		float z;
		boolean run = true;
		if (tapTimer > 0) {
			tapTimer--;
			z = backTap ? -1 : 0;
			run = false;
		} else if (dist > d.reach + 0.1) {
			z = 1;
			if (dist > 6) x *= dist > 11 ? 0 : (strafeTimer & 8) == 0 ? 1 : 0;
		} else if (!ready && dist < 2.4 && d.level > 1.2) {
			z = -1;
			run = false;
		} else z = ready || strength > 0.7f ? 1 : 0;
		if (detour > 0) {
			body.go(toTarget().yRot(1.2f * strafeDir));
			body.sprint(true);
		} else {
			body.forward(z, x);
			body.sprint(run && z > 0);
		}
		if (body.free(strafeSide(), 1.2) < 0.7) strafeDir = -strafeDir;
		obstacle(z);

		// на длинной дистанции бегут прыжками
		if (dist > 9 && bot.onGround() && bot.isSprinting() && body.free(toTarget(), 3) >= 2.5) body.jump();
		if (critPlan && bot.onGround() && strength > 0.45f && dist < d.reach + 1.4 && dist > 1.2) body.jump();
	}

	private Vec3 strafeSide() {
		return toTarget().yRot(-90 * Mth.DEG_TO_RAD * -strafeDir);
	}

	/** Упёрся: перепрыгнуть, сломать чужой блок или обойти. */
	void obstacle(float z) {
		if (z <= 0) return;
		if (bot.horizontalCollision && bot.onGround()) body.jump();
		if (stuck > 14 && dist > 2.5) {
			stuck = 0;
			Act dig = uhc.dig();
			if (dig != null) start(dig);
			else {
				detour = 18 + rnd.nextInt(14);
				strafeDir = -strafeDir;
			}
		}
	}

	/** Отбежать со спринтом туда, где есть место. */
	void flee() {
		lower();
		Vec3 away = body.safe(toTarget().scale(-1));
		float yaw = (float) (Mth.atan2(away.z, away.x) * (180 / Math.PI)) - 90f;
		body.turn(yaw, 4f, 1.4f, true);
		body.go(away);
		body.sprint(true);
		if (bot.onGround() && (bot.horizontalCollision || bot.isSprinting() && body.free(away, 4) > 3)) body.jump();
	}

	/** Держаться лицом к противнику и пятиться со стрейфом. */
	void backOff() {
		body.look(aimPoint());
		Vec3 away = body.safe(toTarget().scale(-1).yRot(0.6f * strafeDir));
		body.go(away);
		if (strafeTimer <= 0) {
			strafeTimer = 8 + rnd.nextInt(16);
			strafeDir = -strafeDir;
		}
		if (bot.horizontalCollision && bot.onGround()) body.jump();
	}

	// ------------------------------------------------------------------ упражнения

	private void drill() {
		body.look(aimPoint());
		if (style == Style.SHIELD) {
			// стоит за щитом: тренировка «топор, потом булава»
			body.hold(weapon());
			if (shieldReady()) raise();
			if (dist > 4) body.forward(1, 0);
			else if (strafeTimer <= 0) {
				strafeTimer = 20 + rnd.nextInt(30);
				strafeDir = -strafeDir;
			} else body.forward(0, strafeDir);
			return;
		}
		// только уворачивается: тренировка прицела и дистанции
		if (strafeTimer <= 0) {
			strafeTimer = 6 + rnd.nextInt(18);
			strafeDir = rnd.nextBoolean() ? 1 : -1;
		}
		Vec3 side = toTarget().normalize().yRot(1.57f * strafeDir);
		Vec3 out = toTarget().normalize().scale(dist < 3 ? -1.2 : dist > 5 ? 1.2 : 0);
		body.go(body.safe(side.add(out)));
		body.sprint(true);
		if (bot.onGround() && rnd.nextInt(14) == 0) body.jump();
	}
}
