package kz.alish.aurorahud.bots;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** Выживание: тотемы, зелья, яблоки, еда, починка опытом, порядок в хотбаре. */
final class Survival {
	private final BotBrain br;
	private final BotBody b;
	private final AuroraBot bot;
	private final Skill d;
	private int healCd, buffCd, foodCd, xpCd, tidyCd, totemTimer = -1;
	private boolean hadTotem;

	Survival(BotBrain br) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.d = br.d;
	}

	void timers() {
		if (healCd > 0) healCd--;
		if (buffCd > 0) buffCd--;
		if (foodCd > 0) foodCd--;
		if (xpCd > 0) xpCd--;
		if (tidyCd > 0) tidyCd--;
	}

	boolean critical() {
		return br.hp(bot) <= Math.min(6, d.healAt) && (b.has(Gear.HEAL) || b.has(Gear.GAPPLE));
	}

	/** Хочется разорвать дистанцию, чтобы подлечиться. */
	boolean wantsSpace() {
		return br.hp(bot) <= d.healAt && b.has(Gear.GAPPLE);
	}

	// ------------------------------------------------------------------ тотем

	/** Идёт параллельно всему: новый тотем в левую руку, а с набором «щит + тотемы» — по здоровью. */
	void totem() {
		boolean holding = Gear.TOTEM.test(b.off());
		if (hadTotem && !holding && b.off().isEmpty()) bot.stats.pops++;
		hadTotem = holding;
		boolean shieldKit = b.has(Gear.SHIELD) || Gear.SHIELD.test(b.off());
		float hp = br.hp(bot);
		// булава убивает с полного здоровья: против неё опытные держат тотем всегда, щит — когда тотемы кончились
		boolean oneShot = br.kit.contains("mace") && d.level >= 0.8 || br.macer();
		boolean want = !holding && b.has(Gear.TOTEM) && (!shieldKit || oneShot || hp <= 9 || b.off().isEmpty());
		boolean back = holding && shieldKit && !oneShot && hp >= 17 && d.level >= 1 && b.has(Gear.SHIELD);
		if (!want && !back) {
			totemTimer = -1;
			return;
		}
		Predicate<ItemStack> p = want ? Gear.TOTEM : Gear.SHIELD;
		int s = b.find(p);
		if (totemTimer < 0) totemTimer = (s < 9 ? Math.max(1, d.retotem / 2) : d.retotem) + br.rnd.nextInt(Math.max(1, d.retotem / 2));
		if (totemTimer-- > 0) return;
		if (bot.isUsingItem() && bot.getUsedItemHand() == net.minecraft.world.InteractionHand.OFF_HAND) bot.stopUsingItem();
		b.toOffhand(s);
		if (want) bot.stats.act("тотем в руку");
		totemTimer = -1;
	}

	// ------------------------------------------------------------------ выбор

	private boolean fading(Holder<MobEffect> e, int left) {
		var i = bot.getEffect(e);
		return i == null || (!i.isInfiniteDuration() && i.getDuration() < left);
	}

	private @Nullable Predicate<ItemStack> buff() {
		if (bot.isOnFire() && fading(MobEffects.FIRE_RESISTANCE, 40) && b.has(Gear.FIRE_RES)) return Gear.FIRE_RES;
		if (fading(MobEffects.STRENGTH, 60) && b.has(Gear.STRENGTH)) return Gear.STRENGTH;
		if (fading(MobEffects.SPEED, 60) && b.has(Gear.SPEED)) return Gear.SPEED;
		if (fading(MobEffects.FIRE_RESISTANCE, 40) && b.has(Gear.FIRE_RES) && b.count(Gear.FIRE_RES) > 1) return Gear.FIRE_RES;
		if (fading(MobEffects.REGENERATION, 20) && bot.getHealth() < 15 && b.has(Gear.REGEN)) return Gear.REGEN;
		return null;
	}

	@Nullable Act pick() {
		float hp = br.hp(bot);
		if (healCd == 0) {
			boolean low = hp <= d.healAt, top = br.dist > 9 && bot.getHealth() <= 13 && d.level >= 0.8;
			if (low || top) {
				if (b.has(Gear.HEAL)) return new Pot(Gear.HEAL, "зелье лечения", hp <= 5);
				if (b.has(Gear.GAPPLE)) return new Eat(Gear.GAPPLE, "золотое яблоко");
			}
			// яблоко про запас: дистанция есть, поглощения нет
			if (b.has(Gear.GAPPLE) && br.dist > 7 && bot.getAbsorptionAmount() <= 0 && bot.getHealth() < 17 && d.level >= 1 && br.chance(0.08f))
				return new Eat(Gear.GAPPLE, "золотое яблоко");
		}
		if (buffCd == 0 && d.level >= 0.5) {
			Predicate<ItemStack> p = buff();
			boolean calm = br.dist > 5.5 || BotBrain.eating(br.target);
			if (p != null && (calm || br.chance(0.01f))) return new Pot(p, "зелье усиления", !calm);
		}
		int food = bot.getFoodData().getFoodLevel();
		if (foodCd == 0 && b.has(Gear.FOOD) && (food <= 6 && br.dist > 3 || food <= 15 && br.dist > 6.5)) return new Eat(Gear.FOOD, "еда");
		if (xpCd == 0 && b.has(Gear.XP) && br.dist > 6 && worn() && d.level >= 0.8) return new Mend();
		if (tidyCd == 0 && br.dist > 7) tidy();
		return null;
	}

	/** Без противника: доесть, починиться, навести порядок. */
	void idle() {
		if (tidyCd == 0) tidy();
	}

	private void tidy() {
		tidyCd = 25;
		for (Predicate<ItemStack> p : java.util.List.of(Gear.HEAL, Gear.TOTEM, Gear.CRYSTAL, Gear.TNT_CART, Gear.OBSIDIAN, Gear.WIND, Gear.GAPPLE)) {
			if (p == Gear.TOTEM && !br.kit.equals("crystal")) continue;
			if (b.needsRefill(p)) {
				b.refill(p);
				bot.stats.act("пополнил хотбар");
				return;
			}
		}
		// зельевые наборы держат в хотбаре несколько зелий сразу
		int empty = 0;
		for (int i = 0; i < 9; i++) if (b.inv().getItem(i).isEmpty()) empty++;
		if (empty > 1 && b.count(Gear.HEAL) > 1) {
			b.refill(Gear.HEAL);
			tidyCd = 4;
		}
	}

	private boolean worn() {
		for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack st = bot.getItemBySlot(s);
			if (st.isDamageableItem() && st.getDamageValue() > st.getMaxDamage() * 0.35) return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ приёмы

	/** Взрывное зелье под ноги: отбежать, посмотреть вниз, бросить. Несколько подряд, если нужно. */
	private final class Pot extends Act {
		private final Predicate<ItemStack> p;
		private final boolean now;
		private int thrown, wait;

		Pot(Predicate<ItemStack> p, String name, boolean now) {
			super(Survival.this.br, name);
			this.p = p;
			this.now = now;
		}

		@Override
		boolean tick() {
			if (!b.has(p) || t > 60) return true;
			boolean ready = b.hold(p);
			if (!now && thrown == 0 && br.dist < 4.8 && t < 22) {
				br.flee();
				return false;
			}
			b.turn(bot.getYRot(), 88f, 2f, false);
			b.go(b.safe(br.toTarget().scale(-1)));
			b.sprint(true);
			if (wait > 0) {
				wait--;
				return false;
			}
			if (!ready || bot.getXRot() < 60) return false;
			b.use();
			thrown++;
			wait = 3 + (int) (3 - d.level) * 2;
			boolean heal = p == Gear.HEAL;
			if (heal) healCd = 4;
			else buffCd = 12;
			return !heal || thrown >= 3 || br.hp(bot) > 14;
		}
	}

	/** Поесть: сначала дистанция (отдача, заряд ветра, стенка), потом жевать, пятясь. */
	private final class Eat extends Act {
		private final Predicate<ItemStack> p;
		private boolean chewing, tried;

		Eat(Predicate<ItemStack> p, String name) {
			super(Survival.this.br, name);
			this.p = p;
		}

		@Override
		boolean tick() {
			if (chewing) {
				if (!bot.isUsingItem()) {
					if (p == Gear.GAPPLE) healCd = 25;
					else foodCd = 10;
					return true;
				}
				br.backOff();
				return false;
			}
			if (!b.has(p) || t > 70) {
				healCd = 10;
				foodCd = 40;
				return true;
			}
			if (!tried && br.dist < 6) {
				tried = true;
				Act wall = br.uhc.cover();
				if (wall != null && br.chance(d.tricks)) while (wall.t++ < 1 && !wall.tick()) ;
			}
			if (br.dist < 4.2 && t < 30) {
				br.flee();
				if (t == 6 && b.has(Gear.WIND) && br.dist < 3 && d.level >= 1.5) br.mace.pushAway();
				return false;
			}
			br.backOff();
			if (!b.hold(p)) return false;
			b.use();
			chewing = bot.isUsingItem();
			return false;
		}

		@Override
		void stop() {
			if (bot.isUsingItem()) bot.stopUsingItem();
		}
	}

	/** Починка брони опытом. */
	private final class Mend extends Act {
		private int n;

		Mend() {
			super(Survival.this.br, "починка опытом");
		}

		@Override
		boolean tick() {
			if (!b.has(Gear.XP) || br.dist < 4.5 || n >= 14 || !worn()) {
				xpCd = 60;
				return true;
			}
			b.go(b.safe(br.toTarget().scale(-1)));
			b.turn(bot.getYRot(), 86f, 2f, false);
			if (b.hold(Gear.XP) && bot.getXRot() > 60 && t % 2 == 0) {
				b.use();
				n++;
			}
			return false;
		}
	}
}
