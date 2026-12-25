package kz.alish.aurorahud.bots;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Булава: взлёт на заряде ветра, доводка в воздухе, удар с падения; по щиту — топор и сразу булава;
 * «Порыв ветра» подбрасывает снова, и бот бьёт ещё раз. Промахнулся — гасит падение вторым зарядом. Умеет элитры.
 */
final class MacePlay {
	private final BotBrain br;
	private final BotBody b;
	private final AuroraBot bot;
	private final Skill d;
	private int cd = 20, flyCd = 160;

	MacePlay(BotBrain br) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.d = br.d;
	}

	void timers() {
		if (cd > 0) cd--;
		if (flyCd > 0) flyCd--;
	}

	private boolean roof(double h) {
		return !b.clear(bot.getEyePosition(), bot.getEyePosition().add(0, h, 0));
	}

	@Nullable Act pick() {
		if (!b.has(Gear.MACE)) return null;
		// уже падаем с высоты (сорвались, подбросило) — почему бы не ударить
		if (!bot.onGround() && bot.fallDistance > 2 && br.flat < 5) return new Smash(true);
		if (!b.has(Gear.WIND) || !bot.onGround() || roof(7)) return null;
		if (flyCd == 0 && d.level >= 1.6 && b.has(Gear.ELYTRA) && b.has(Gear.ROCKET) && br.dist > 4 && !roof(24) && br.chance(0.25f)) return new Fly();
		if (cd == 0 && br.dist > 1.5 && br.dist < 7.5 && br.chance(0.2f + 0.3f * d.tricks)) return new Smash(false);
		if (cd == 0 && combo() && br.dist >= 6 && br.dist < 15 && br.chance(0.6f)) return new Rush();
		return null;
	}

	/** Копьё с «Выпадом» в наборе: рывок даёт скорость, на ней и взлетаем. */
	private boolean combo() {
		return b.has(Gear.LUNGE) && d.level >= 0.8 && bot.getFoodData().getFoodLevel() >= 7;
	}

	/** Оттолкнуть противника зарядом ветра, чтобы спокойно поесть. */
	void pushAway() {
		int s = br.slotOf(Gear.WIND);
		if (s < 0) return;
		int back = b.inv().getSelectedSlot();
		b.inv().setSelectedSlot(s);
		Vec3 eye = bot.getEyePosition(), to = br.target.position().add(0, 0.5, 0).subtract(eye);
		bot.setYRot((float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90));
		bot.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z))));
		if (b.use()) bot.stats.act("оттолкнул ветром");
		b.inv().setSelectedSlot(back);
	}

	/** До земли под ботом. */
	private double height() {
		for (int y = 0; y < 40; y++) {
			BlockPos p = BlockPos.containing(bot.getX(), bot.getY() - y - 0.05, bot.getZ());
			if (b.solid(p)) return bot.getY() - p.getY() - 1;
		}
		return 40;
	}

	private final class Smash extends Act {
		private int phase, air;
		private boolean stunned, clutch;

		Smash(boolean falling) {
			super(MacePlay.this.br, "удар булавой с воздуха");
			phase = falling ? 2 : 0;
		}

		@Override
		boolean tick() {
			if (t > 160) return true;
			switch (phase) {
				case 0 -> {
					// заряд под ноги на бегу
					b.go(br.toTarget());
					b.sprint(br.dist > 2.5);
					b.turn(bot.getYRot(), 89f, 2.2f, false);
					if (t > 25 || br.dist > 9) return true;
					if (!b.hold(Gear.WIND) || bot.getXRot() < 74 || b.cooldown(b.main())) return false;
					if (!bot.onGround()) return false;
					b.jump();
					phase = 1;
				}
				case 1 -> {
					b.go(br.toTarget());
					b.turn(bot.getYRot(), 89f, 2f, false);
					if (b.hold(Gear.WIND) && b.use()) {
						phase = 2;
						cd = (int) (34 + (3 - d.level) * 25) + br.rnd.nextInt(30);
					} else if (t > 30) return true;
				}
				default -> {
					return fly();
				}
			}
			return false;
		}

		private boolean fly() {
			air++;
			boolean down = bot.getDeltaMovement().y < 0;
			if (bot.onGround() && air > 4) return true;
			b.look(br.aimPoint());
			// ведём себя туда, где противник окажется к моменту удара
			double eta = Math.min(14, height() / 0.8);
			Vec3 at = br.seenPos.add(br.seenVel.scale(down ? eta : eta + 6));
			Vec3 to = new Vec3(at.x - bot.getX(), 0, at.z - bot.getZ());
			Vec3 v = bot.getDeltaMovement();
			Vec3 want = to.scale(down ? 0.35 : 0.12).subtract(v.x, 0, v.z);
			if (want.lengthSqr() > 0.002) b.go(want);
			b.sprint(br.flat > 3);
			if (!down) {
				if (air > 3) b.hold(Gear.SMASH);
				return false;
			}
			boolean shield = br.target.isBlocking() && b.has(Gear.AXE) && !stunned && br.slotOf(Gear.AXE) >= 0 && d.level >= 1.4;
			boolean inReach = b.aimed(br.target, d.reach) && bot.hasLineOfSight(br.target);
			if (inReach && bot.fallDistance > 1.55) {
				if (shield) {
					// топор снимает щит, следующим тиком — булава
					b.inv().setSelectedSlot(br.slotOf(Gear.AXE));
					b.attack(br.target);
					stunned = true;
					bot.stats.act("топор и булава");
					int s = br.slotOf(Gear.SMASH);
					if (s >= 0) b.inv().setSelectedSlot(s);
					return false;
				}
				int s = br.slotOf(Gear.SMASH) >= 0 ? br.slotOf(Gear.SMASH) : br.slotOf(Gear.MACE);
				if (s < 0) return true;
				b.inv().setSelectedSlot(s);
				double fall = bot.fallDistance;
				bot.setSprinting(false);
				b.attack(br.target);
				bot.stats.act(fall > 5 ? "удар с большой высоты" : "удар с высоты");
				stunned = false;
				air = 0;
				return false;
			}
			b.hold(Gear.SMASH);
			// мимо: заряд ветра у земли гасит падение
			if (!clutch && bot.fallDistance > 5 && height() < 3.4 && br.flat > 3.4 && d.level >= 1) {
				int w = br.slotOf(Gear.WIND);
				if (w >= 0) {
					bot.setXRot(89f);
					b.inv().setSelectedSlot(w);
					if (b.use()) {
						clutch = true;
						air = 0;
						bot.stats.act("погасил падение ветром");
					}
				}
			}
			return false;
		}
	}

	/**
	 * Копьё-булава: рывок «Выпадом», на полной скорости заряд ветра под ноги, взлёт вперёд и вверх, булава сверху.
	 * Замах копья копится дольше, чем длится полёт, поэтому рывок делают до взлёта.
	 */
	private final class Rush extends Act {
		private int phase, k;

		Rush() {
			super(MacePlay.this.br, "рывок и взлёт");
		}

		@Override
		boolean tick() {
			Vec3 at = br.seenPos.add(br.seenVel.scale(6));
			switch (phase) {
				case 0 -> {
					if (t > 40 || br.dist < 4.5) return true;
					// взгляд ровно вперёд: рывок идёт по взгляду
					b.look(new Vec3(at.x, bot.getEyeY(), at.z));
					b.forward(1, 0);
					b.sprint(true);
					if (!b.hold(Gear.LUNGE) || bot.cannotAttackWithItem(b.main(), 0) || b.aimError > 6 + d.jitter || !bot.onGround()) return false;
					b.jump();
					phase = 1;
				}
				case 1 -> {
					b.look(new Vec3(at.x, bot.getEyeY(), at.z));
					b.forward(1, 0);
					b.sprint(true);
					if (++k > 6) return true;
					if (bot.onGround() || bot.getDeltaMovement().y > 0.28) return false;
					if (!br.spear.jab()) return true;
					phase = 2;
					k = 0;
				}
				default -> {
					// доворот вниз и заряд у самой земли
					b.forward(1, 0);
					b.turn(bot.getYRot(), 89f, 2.6f, false);
					if (++k > 16) return true;
					if (!b.hold(Gear.WIND) || bot.getXRot() < 70 || height() > 1.1 || b.cooldown(b.main())) return false;
					if (bot.onGround()) b.jump();
					if (b.use()) {
						cd = (int) (40 + (3 - d.level) * 25) + br.rnd.nextInt(30);
						bot.stats.act("взлетел с рывка");
						br.dropAndSmash();
						return true;
					}
				}
			}
			return false;
		}
	}

	/** Элитры: ветер, ракета вверх, над противником снять крылья и упасть с булавой. */
	private final class Fly extends Act {
		private int phase, k, chest = -1;
		private double startY;

		Fly() {
			super(MacePlay.this.br, "элитры");
		}

		private void wear(boolean wings) {
			int s = wings ? b.find(Gear.ELYTRA) : chest;
			if (s < 0) return;
			ItemStack now = bot.getItemBySlot(EquipmentSlot.CHEST), next = b.inv().getItem(s);
			b.inv().setItem(s, now);
			bot.setItemSlot(EquipmentSlot.CHEST, next);
			chest = wings ? s : -1;
		}

		@Override
		boolean tick() {
			if (t > 150) return true;
			switch (phase) {
				case 0 -> {
					startY = bot.getY();
					b.turn(bot.getYRot(), 89f, 2.2f, false);
					if (t > 30) return true;
					if (!b.hold(Gear.WIND) || bot.getXRot() < 74 || !bot.onGround()) return false;
					b.jump();
					phase = 1;
				}
				case 1 -> {
					if (b.hold(Gear.WIND) && b.use()) phase = 2;
					else if (t > 34) return true;
				}
				case 2 -> {
					// на взлёте надеваем элитры и достаём ракету
					b.turn(yawTo(), -55f, 2f, false);
					if (++k == 3) wear(true);
					if (k > 3 && b.hold(Gear.ROCKET) && bot.getDeltaMovement().y < 0.45) {
						if (!bot.isFallFlying()) bot.tryToStartFallFlying();
						if (bot.isFallFlying() && b.use()) {
							phase = 3;
							k = 0;
							flyCd = 420 + br.rnd.nextInt(300);
						}
					}
					if (k > 30) return true;
				}
				case 3 -> {
					k++;
					boolean high = bot.getY() > startY + 17 || k > 26;
					b.turn(yawTo(), high ? (br.flat > 5 ? 28f : 62f) : -58f, 1.4f, false);
					if (!high && k == 14) b.use();
					if (high && (br.flat < 4.5 || k > 70) || bot.onGround()) {
						wear(false);
						bot.stopFallFlying();
						phase = 4;
						k = 0;
					}
				}
				default -> {
					br.dropAndSmash();
					return true;
				}
			}
			return false;
		}

		private float yawTo() {
			Vec3 to = br.toTarget();
			return (float) (Math.toDegrees(Math.atan2(to.z, to.x)) - 90);
		}

		@Override
		void stop() {
			if (chest >= 0) wear(false);
			if (bot.isFallFlying()) bot.stopFallFlying();
		}
	}

	Act smashNow() {
		return new Smash(true);
	}
}
