package kz.alish.aurorahud.bots;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Копьё: укол (дальше меча, но не вплотную), рывок «Выпадом» и разгон с зажатой кнопкой — урон от скорости сближения.
 * После разгона бот пробегает мимо, разворачивается и заходит снова, а вплотную достаёт меч.
 */
final class SpearPlay {
	private final BotBrain br;
	private final BotBody b;
	private final AuroraBot bot;
	private final Skill d;
	private int lungeCd, chargeCd, close;

	SpearPlay(BotBrain br) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.d = br.d;
	}

	void timers() {
		if (lungeCd > 0) lungeCd--;
		if (chargeCd > 0) chargeCd--;
		if (close > 0) close--;
	}

	@Nullable Act pick() {
		if (!b.has(Gear.SPEAR) || !br.sees()) return null;
		double q = br.dist;
		if (q > 15) return null;
		boolean fed = bot.getFoodData().getFoodLevel() >= 7;
		if (q > 4.8 && fed && lungeCd == 0 && q < 11 && bot.onGround() && br.chance(0.25f + 0.25f * d.tricks)) return new Lunge();
		if (q > 5 && chargeCd == 0 && br.chance(0.35f)) return new Charge(false);
		if (q > 1.9 && q < 5.2 && close == 0) return new Poke();
		return null;
	}

	/** Укол по правилам копья: только с полного замаха. */
	private boolean jab() {
		var w = b.main().get(DataComponents.PIERCING_WEAPON);
		if (w == null || bot.cannotAttackWithItem(b.main(), 0)) return false;
		w.attack(bot, EquipmentSlot.MAINHAND);
		bot.stats.act("укол копьём");
		return true;
	}

	/** Держим противника на конце копья: 2,2–4,3 блока. */
	private final class Poke extends Act {
		private int hits;

		Poke() {
			super(SpearPlay.this.br, "копьё: дистанция");
		}

		@Override
		boolean tick() {
			b.look(br.aimPoint());
			if (br.dist > 6 || t > 70 || hits >= 3 || br.survival.critical()) return true;
			if (br.dist < 1.9) {
				// зажали — меч, потом снова копьё
				close = 25 + br.rnd.nextInt(30);
				return true;
			}
			boolean armed = b.hold(Gear.SPEAR);
			float s = bot.getAttackStrengthScale(0.5f);
			Vec3 to = br.toTarget().normalize();
			Vec3 along = to.scale(br.dist < 3 || s < 0.7f && br.dist < 4 ? -1 : br.dist > 4.1 ? 1 : 0);
			if (br.strafeTimer <= 0) {
				br.strafeTimer = 10 + br.rnd.nextInt(20);
				br.strafeDir = -br.strafeDir;
			}
			b.go(b.safe(along.add(to.yRot(1.57f * br.strafeDir).scale(0.8))));
			b.sprint(br.dist > 4.1);
			if (bot.horizontalCollision && bot.onGround()) b.jump();
			if (armed && b.aimed(br.target, 4.4) && br.dist > 2.1 && jab()) hits++;
			return false;
		}
	}

	/** Рывок: прыжок, укол в воздухе — и сразу разгон копьём или меч на подлёте. */
	private final class Lunge extends Act {
		private int phase, wait;

		Lunge() {
			super(SpearPlay.this.br, "рывок копьём");
		}

		@Override
		boolean tick() {
			if (t > 40) return true;
			Vec3 aim = br.aimPoint();
			b.look(phase == 0 ? new Vec3(aim.x, bot.getEyeY(), aim.z) : aim);
			b.forward(1, 0);
			b.sprint(true);
			if (phase == 0) {
				if (!b.hold(Gear.SPEAR) || bot.cannotAttackWithItem(b.main(), 0) || b.aimError > 6 + d.jitter) return t > 28;
				if (bot.onGround()) {
					b.jump();
					return false;
				}
				if (bot.getDeltaMovement().y > 0.28) return false;
				jab();
				lungeCd = 50 + br.rnd.nextInt(50);
				phase = 1;
				return false;
			}
			wait++;
			if (br.chance(0.5f) && wait == 1 || phase == 2) {
				phase = 2;
				if (!bot.isUsingItem()) b.use();
				return passed() || wait > 20;
			}
			phase = 3;
			// долетели — добиваем мечом
			if (b.hold(Gear.SWORD) && b.aimed(br.target, d.reach) && bot.getAttackStrengthScale(0.5f) > 0.75f) {
				b.attack(br.target);
				bot.stats.act("рывок и меч");
				return true;
			}
			return wait > 16;
		}

		@Override
		void stop() {
			if (bot.isUsingItem()) bot.stopUsingItem();
		}
	}

	private boolean passed() {
		Vec3 v = bot.getKnownMovement(), to = br.target.position().subtract(bot.position());
		return br.dist < 4 && v.x * to.x + v.z * to.z < 0;
	}

	/** Разгон: разбег прыжками с выставленным копьём, пробег мимо и разворот. */
	private final class Charge extends Act {
		private int out;
		private boolean again;

		Charge(boolean again) {
			super(SpearPlay.this.br, "разгон с копьём");
			this.again = again;
		}

		@Override
		boolean tick() {
			if (t > 130) return true;
			if (out > 0) {
				// проскочили — отбегаем для нового захода
				if (bot.isUsingItem()) bot.stopUsingItem();
				br.flee();
				if (--out > 0 && br.dist < 11) return false;
				if (!again && br.chance(0.6f)) {
					again = true;
					out = 0;
					t = 1;
					return false;
				}
				return true;
			}
			b.look(br.aimPoint());
			b.forward(1, 0);
			b.sprint(true);
			if (!b.hold(Gear.SPEAR)) return false;
			var k = b.main().get(DataComponents.KINETIC_WEAPON);
			if (k == null) return true;
			if (!bot.isUsingItem() && br.dist < 13) b.use();
			if (bot.onGround() && b.free(br.toTarget(), 3) > 2) b.jump();
			if (bot.horizontalCollision && bot.onGround()) b.jump();
			boolean tired = bot.isUsingItem() && bot.getTicksUsingItem() > k.computeDamageUseDuration();
			if (passed() || br.dist < 1.3 || tired) {
				chargeCd = 40 + br.rnd.nextInt(60);
				if (br.survival.critical()) return true;
				out = 12 + br.rnd.nextInt(10);
			}
			return false;
		}

		@Override
		void stop() {
			if (bot.isUsingItem() && bot.getUsedItemHand() == InteractionHand.MAIN_HAND) bot.stopUsingItem();
		}
	}
}
