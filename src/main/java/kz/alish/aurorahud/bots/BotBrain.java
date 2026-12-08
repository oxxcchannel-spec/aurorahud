package kz.alish.aurorahud.bots;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/**
 * Мозг бота. Каждый тик: выбрать цель, повернуться (с ограниченной скоростью и разбросом), двигаться со стрейфом,
 * бить по готовности кулдауна, w-tap, криты в прыжке, щит, топор против щита, яблоки/зелья, тотем, жемчуг, лук, булава.
 */
public final class BotBrain {
	private final AuroraBot bot;
	private final Difficulty d;
	private final String kit;
	private final boolean ffa, botsOnly;
	private final RandomSource rnd;

	private @Nullable Player target;
	private int retarget, strafeTimer, reactionTimer, wtapTimer, shieldTimer, healCooldown, pearlCooldown, totemTimer = -1;
	private int windCooldown, bowTimer, jumpCooldown, idle;
	private float strafeDir = 1f, aimNoiseYaw, aimNoisePitch;
	private boolean eating, drawing, wantCrit;
	private int retreatTicks, buffCooldown, foodCooldown;
	private int mainSlot = 0;

	BotBrain(AuroraBot bot, Difficulty d, String kit, String mode) {
		this.bot = bot;
		this.d = d;
		this.kit = kit;
		this.ffa = mode.equals("ffa") || mode.equals("bots");
		this.botsOnly = mode.equals("bots");
		this.rnd = bot.getRandom();
	}

	public Difficulty difficulty() {
		return d;
	}

	// ------------------------------------------------------------------ цель

	private boolean validTarget(Player p) {
		if (p == bot || !p.isAlive() || p.isSpectator()) return false;
		if (p instanceof ServerPlayer sp && sp.gameMode.getGameModeForPlayer() == GameType.CREATIVE) return false;
		if (!ffa && p instanceof AuroraBot) return false;
		if (botsOnly && !(p instanceof AuroraBot)) return false;
		return p.distanceToSqr(bot) < 64 * 64;
	}

	private void pickTarget() {
		if (target != null && validTarget(target) && --retarget > 0) return;
		retarget = 20;
		Player best = null;
		double bd = Double.MAX_VALUE;
		for (Player p : bot.level().players()) {
			if (!validTarget(p)) continue;
			double dd = p.distanceToSqr(bot);
			if (dd < bd) {
				bd = dd;
				best = p;
			}
		}
		if (best != target) reactionTimer = d.reaction + rnd.nextInt(d.reaction + 1);
		target = best;
	}

	// ------------------------------------------------------------------ инвентарь

	private Inventory inv() {
		return bot.getInventory();
	}

	private int find(Predicate<ItemStack> p) {
		Inventory inv = inv();
		int sel = inv.getSelectedSlot();
		if (p.test(inv.getItem(sel))) return sel;
		for (int i = 0; i < 36; i++) if (p.test(inv.getItem(i))) return i;
		return -1;
	}

	/** Взять предмет в руку (из инвентаря — поменять местами со слотом хотбара). */
	private boolean hold(Predicate<ItemStack> p) {
		int s = find(p);
		if (s < 0) return false;
		Inventory inv = inv();
		if (s >= 9) {
			int hb = inv.getSelectedSlot();
			ItemStack a = inv.getItem(hb), b = inv.getItem(s);
			inv.setItem(hb, b);
			inv.setItem(s, a);
			return true;
		}
		if (inv.getSelectedSlot() != s) inv.setSelectedSlot(s);
		return true;
	}

	private static boolean isSword(ItemStack s) {
		return s.is(ItemTags.SWORDS);
	}

	private static boolean isAxe(ItemStack s) {
		return s.is(ItemTags.AXES);
	}

	private static boolean isSpear(ItemStack s) {
		return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("_spear");
	}

	private static boolean isHealPotion(ItemStack s) {
		if (!s.is(Items.SPLASH_POTION)) return false;
		var pc = s.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
		return pc != null && (pc.is(net.minecraft.world.item.alchemy.Potions.STRONG_HEALING) || pc.is(net.minecraft.world.item.alchemy.Potions.HEALING));
	}

	private Predicate<ItemStack> weapon() {
		if (kit.equals("mace") && find(s -> s.is(Items.MACE)) >= 0) return s -> s.is(Items.MACE);
		return s -> isSword(s) || (find(BotBrain::isSword) < 0 && (isAxe(s) || isSpear(s) || s.is(Items.MACE)));
	}


	// ------------------------------------------------------------------ взгляд

	private void lookAt(Vec3 p, float extraPitch) {
		Vec3 eye = bot.getEyePosition();
		double dx = p.x - eye.x, dy = p.y - eye.y, dz = p.z - eye.z;
		double h = Math.sqrt(dx * dx + dz * dz);
		float yaw = (float) (Mth.atan2(dz, dx) * (180 / Math.PI)) - 90f + aimNoiseYaw;
		float pitch = (float) -(Mth.atan2(dy, h) * (180 / Math.PI)) + aimNoisePitch + extraPitch;
		turnTo(yaw, pitch);
	}

	private void turnTo(float yaw, float pitch) {
		float cy = bot.getYRot(), cp = bot.getXRot();
		float dy = Mth.wrapDegrees(yaw - cy), dp = pitch - cp;
		float t = d.turn;
		cy += Mth.clamp(dy, -t, t);
		cp += Mth.clamp(dp, -t, t);
		bot.setYRot(cy);
		bot.setXRot(Mth.clamp(cp, -90f, 90f));
		bot.setYHeadRot(cy);
		bot.yBodyRot = Mth.rotLerp(0.5f, bot.yBodyRot, cy);
	}

	private boolean aimedAt(Player t, float tolerance) {
		Vec3 eye = bot.getEyePosition();
		Vec3 to = t.getBoundingBox().getCenter().subtract(eye).normalize();
		Vec3 look = bot.getLookAngle();
		return look.dot(to) > Math.cos(Math.toRadians(tolerance));
	}

	// ------------------------------------------------------------------ тик

	public void tick() {
		bot.xxa = 0;
		bot.zza = 0;
		bot.setJumping(false);
		if (healCooldown > 0) healCooldown--;
		if (pearlCooldown > 0) pearlCooldown--;
		if (buffCooldown > 0) buffCooldown--;
		if (foodCooldown > 0) foodCooldown--;
		if (windCooldown > 0) windCooldown--;
		if (jumpCooldown > 0) jumpCooldown--;
		if (rnd.nextInt(10) == 0) {
			aimNoiseYaw = (rnd.nextFloat() - 0.5f) * 2 * d.jitter;
			aimNoisePitch = (rnd.nextFloat() - 0.5f) * d.jitter;
		}
		retotem();
		pickTarget();
		if (eating) {
			tickEating();
			return;
		}
		if (target == null) {
			if (bot.isUsingItem()) bot.stopUsingItem();
			bot.setSprinting(false);
			return;
		}
		if (reactionTimer > 0) {
			reactionTimer--;
			lookAt(target.getEyePosition(), 0);
			return;
		}
		double dist = bot.distanceTo(target);
		if (tryHeal(dist)) return;
		retreatTicks = 0;
		if (tryBuff(dist)) return;
		if (tryEatFood(dist)) return;
		if (kit.equals("bow") || (dist > 9 && hasBow() && rnd.nextInt(3) > 0 && !kit.equals("mace"))) {
			if (tickBow(dist)) return;
		}
		if (d.pearls && dist > 16 && pearlCooldown == 0 && tryPearl(dist)) return;
		if (kit.equals("mace") && tryWindJump(dist)) return;
		melee(dist);
	}

	// ------------------------------------------------------------------ ближний бой

	private void melee(double dist) {
		Player t = target;
		boolean canHit = t.getBoundingBox().distanceToSqr(bot.getEyePosition()) <= d.reach * d.reach && bot.hasLineOfSight(t);
		float strength = bot.getAttackStrengthScale(0.5f);

		// оружие: топор против поднятого щита, иначе меч
		if (t.isBlocking() && find(BotBrain::isAxe) >= 0 && d != Difficulty.EASY) hold(BotBrain::isAxe);
		else hold(weapon());

		lookAt(t.getEyePosition().add(0, -0.25, 0), 0);

		// щит: прикрыться, пока свой удар не готов, а противник замахнулся
		boolean hasShield = bot.getOffhandItem().is(Items.SHIELD);
		if (hasShield && shieldTimer <= 0 && strength < 0.6f && dist < 4 && t.getAttackStrengthScale(0.5f) > 0.85f
				&& rnd.nextFloat() < d.shield * 0.25f) {
			shieldTimer = 8 + rnd.nextInt(10);
		}
		if (shieldTimer > 0) {
			shieldTimer--;
			if (!bot.isUsingItem()) bot.startUsingItem(InteractionHand.OFF_HAND);
			bot.zza = dist > 2.2 ? 0.6f : 0;
			bot.setSprinting(false);
			if (shieldTimer == 0 || canHit && strength >= d.minStrength) {
				shieldTimer = 0;
				bot.stopUsingItem();
			} else return;
		} else if (bot.isUsingItem() && bot.getUsedItemHand() == InteractionHand.OFF_HAND) {
			bot.stopUsingItem();
		}

		// движение: сближение, отход когда кулдаун не готов (spacing), стрейф по кругу
		if (--strafeTimer <= 0) {
			strafeTimer = 12 + rnd.nextInt(30);
			strafeDir = rnd.nextBoolean() ? 1f : -1f;
		}
		boolean ready = strength >= d.minStrength;
		if (dist > d.reach - 0.3) bot.zza = 1f;
		else if (!ready && d.ordinal() >= Difficulty.HARD.ordinal() && dist < 2.2) bot.zza = -0.6f;
		else bot.zza = ready ? 0.5f : 0.2f;
		bot.xxa = strafeDir * d.strafe * (dist < 6 ? 1f : 0.3f);

		// спринт и w-tap
		if (wtapTimer > 0) {
			wtapTimer--;
			bot.setSprinting(false);
		} else {
			bot.setSprinting(bot.zza > 0.6f && bot.getFoodData().getFoodLevel() > 6);
		}

		// прыжки: препятствие или крит
		if (bot.horizontalCollision && bot.onGround()) bot.setJumping(true);
		if (!wantCrit && ready && dist < d.reach + 1.2 && bot.onGround() && jumpCooldown == 0 && rnd.nextFloat() < d.crit) {
			wantCrit = true;
			jumpCooldown = 14;
			bot.setJumping(true);
		}
		if (wantCrit && bot.onGround() && jumpCooldown < 10) wantCrit = false;

		if (!canHit || !ready || !aimedAt(t, 25f + d.jitter * 3)) return;
		// крит: бить на спуске; без крита — по готовности
		if (wantCrit && !(bot.fallDistance > 0 && !bot.onGround() && bot.getDeltaMovement().y < 0)) return;
		if (wantCrit) bot.setSprinting(false);
		bot.attack(t);
		bot.swing(InteractionHand.MAIN_HAND);
		wantCrit = false;
		if (rnd.nextFloat() < d.wtap) wtapTimer = 2 + rnd.nextInt(3);
		mainSlot = inv().getSelectedSlot();
	}

	// ------------------------------------------------------------------ лечение

	private boolean tryHeal(double dist) {
		if (healCooldown > 0) return false;
		boolean low = bot.getHealth() <= d.healAt;
		// вдали от противника — подлечиться заранее
		boolean topUp = dist > 10 && bot.getHealth() <= bot.getMaxHealth() - 6 && d.ordinal() >= 1;
		if (!low && !topUp) return false;
		if (d == Difficulty.EASY && rnd.nextInt(4) == 0) return false;
		boolean pots = find(BotBrain::isHealPotion) >= 0;
		boolean apples = find(BotBrain::isApple) >= 0;
		if (!pots && !apples) return false;
		if (pots) {
			// взрывное зелье бьёт всех в радиусе ~4 блоков — сначала отбежать, чтобы не лечить противника
			if (dist < 5.2 && retreatTicks < 30) {
				retreat();
				return true;
			}
			hold(BotBrain::isHealPotion);
			bot.setXRot(90f);
			use(InteractionHand.MAIN_HAND);
			healCooldown = 5 + (3 - d.ordinal()) * 4;
			retreatTicks = 0;
			return true;
		}
		// яблоко: отойти и есть на ходу
		if (dist < 3.5 && retreatTicks < 16) {
			retreat();
			return true;
		}
		hold(BotBrain::isApple);
		use(InteractionHand.MAIN_HAND);
		eating = bot.isUsingItem();
		retreatTicks = 0;
		if (!eating) healCooldown = 10;
		return true;
	}

	private static boolean isApple(ItemStack s) {
		return s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE);
	}

	/** Отбежать от противника со спринтом и стрейфом. */
	private void retreat() {
		retreatTicks++;
		if (bot.isUsingItem()) bot.stopUsingItem();
		Vec3 away = bot.position().subtract(target.position());
		float yaw = (float) (Mth.atan2(away.z, away.x) * (180 / Math.PI)) - 90f;
		turnTo(yaw, 0f);
		bot.zza = 1f;
		bot.xxa = strafeDir * 0.4f;
		bot.setSprinting(bot.getFoodData().getFoodLevel() > 6);
		if ((bot.horizontalCollision || rnd.nextInt(12) == 0) && bot.onGround()) bot.setJumping(true);
		// упёрся в стену — в сторону
		if (bot.horizontalCollision) strafeDir = -strafeDir;
	}

	/** Сила/скорость/огнестойкость — бросить под себя, отойдя от противника. */
	private boolean tryBuff(double dist) {
		if (buffCooldown > 0 || dist < 5.5 || d == Difficulty.EASY) return false;
		Predicate<ItemStack> need = null;
		if (!bot.hasEffect(net.minecraft.world.effect.MobEffects.STRENGTH)) need = potion(net.minecraft.world.item.alchemy.Potions.STRONG_STRENGTH);
		else if (!bot.hasEffect(net.minecraft.world.effect.MobEffects.SPEED)) need = potion(net.minecraft.world.item.alchemy.Potions.STRONG_SWIFTNESS);
		else if (bot.isOnFire() && !bot.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE))
			need = potion(net.minecraft.world.item.alchemy.Potions.FIRE_RESISTANCE);
		if (need == null || find(need) < 0) {
			if (bot.isOnFire() && !bot.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)
					&& find(potion(net.minecraft.world.item.alchemy.Potions.LONG_FIRE_RESISTANCE)) >= 0)
				need = potion(net.minecraft.world.item.alchemy.Potions.LONG_FIRE_RESISTANCE);
			else return false;
		}
		hold(need);
		bot.setXRot(90f);
		use(InteractionHand.MAIN_HAND);
		buffCooldown = 20;
		return true;
	}

	private static Predicate<ItemStack> potion(net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> p) {
		return s -> {
			if (!s.is(Items.SPLASH_POTION) && !s.is(Items.POTION)) return false;
			var pc = s.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
			return pc != null && pc.is(p);
		};
	}

	/** Голод — поесть обычную еду, когда противник далеко. */
	private boolean tryEatFood(double dist) {
		if (foodCooldown > 0 || bot.getFoodData().getFoodLevel() > 13 || dist < 7) return false;
		Predicate<ItemStack> food = s -> !isApple(s) && s.get(net.minecraft.core.component.DataComponents.FOOD) != null;
		if (find(food) < 0) return false;
		hold(food);
		use(InteractionHand.MAIN_HAND);
		eating = bot.isUsingItem();
		foodCooldown = 40;
		return eating;
	}

	private void tickEating() {
		if (!bot.isUsingItem()) {
			eating = false;
			healCooldown = 30;
			return;
		}
		if (target != null) {
			// отходим и стрейфим, глядя на противника
			lookAt(target.getEyePosition(), 0);
			bot.zza = -0.8f;
			bot.xxa = strafeDir * 0.7f;
			if (bot.horizontalCollision && bot.onGround()) bot.setJumping(true);
		}
	}

	private void use(InteractionHand hand) {
		ItemStack st = bot.getItemInHand(hand);
		if (st.isEmpty() || bot.getCooldowns().isOnCooldown(st)) return;
		bot.gameMode.useItem(bot, bot.level(), st, hand);
	}

	// ------------------------------------------------------------------ тотем

	private void retotem() {
		if (bot.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
			totemTimer = -1;
			return;
		}
		if (!bot.getOffhandItem().isEmpty() && !bot.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
			// щит в левой руке — тотем держим только в наборах с тотемами, когда щита нет
			if (!kit.equals("crystal") && !kit.equals("nethpot") && !kit.equals("cart")) return;
			if (!bot.getOffhandItem().is(Items.SHIELD)) return;
		}
		int s = find(st -> st.is(Items.TOTEM_OF_UNDYING));
		if (s < 0) return;
		if (totemTimer < 0) totemTimer = d.retotem + rnd.nextInt(d.retotem + 1);
		if (totemTimer-- > 0) return;
		ItemStack totem = inv().getItem(s);
		ItemStack off = bot.getOffhandItem();
		inv().setItem(s, off);
		bot.setItemSlot(EquipmentSlot.OFFHAND, totem);
		totemTimer = -1;
	}

	// ------------------------------------------------------------------ жемчуг

	private boolean tryPearl(double dist) {
		if (find(s -> s.is(Items.ENDER_PEARL)) < 0) return false;
		if (rnd.nextInt(20) != 0) return false;
		hold(s -> s.is(Items.ENDER_PEARL));
		lookAt(target.position(), (float) -Math.min(35, dist * 0.9));
		use(InteractionHand.MAIN_HAND);
		pearlCooldown = 80;
		return true;
	}

	// ------------------------------------------------------------------ лук

	private boolean hasBow() {
		return find(s -> s.is(Items.BOW)) >= 0;
	}

	private boolean tickBow(double dist) {
		if (!hasBow()) return false;
		if (dist < 5 && find(weapon()) >= 0) {
			if (drawing) {
				bot.stopUsingItem();
				drawing = false;
			}
			return false;
		}
		hold(s -> s.is(Items.BOW));
		float drop = (float) (dist * 0.22 + dist * dist * 0.004);
		lookAt(target.getEyePosition().add(target.getDeltaMovement().scale(dist / 3.0)), -drop);
		// держим дистанцию, стрейф
		bot.zza = dist > 16 ? 0.6f : dist < 9 ? -0.6f : 0;
		bot.xxa = strafeDir * d.strafe;
		if (--strafeTimer <= 0) {
			strafeTimer = 15 + rnd.nextInt(25);
			strafeDir = -strafeDir;
		}
		if (!drawing) {
			use(InteractionHand.MAIN_HAND);
			drawing = bot.isUsingItem();
			bowTimer = 0;
		} else {
			bowTimer++;
			if (bowTimer >= 20 + (3 - d.ordinal()) * 4 && aimedAt(target, 8f + d.jitter)) {
				bot.releaseUsingItem();
				drawing = false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------ булава: прыжок на заряде ветра

	private boolean tryWindJump(double dist) {
		// прыжок только когда булава заряжена, противник рядом и на земле — иначе бьём булавой с земли
		if (windCooldown > 0 || !bot.onGround() || dist > 3.8 || dist < 1.2 || !target.onGround()) return false;
		if (bot.getAttackStrengthScale(0.5f) < 0.9f) return false;
		if (find(s -> s.is(Items.WIND_CHARGE)) < 0 || rnd.nextFloat() > 0.08f + d.ordinal() * 0.05f) return false;
		int prev = inv().getSelectedSlot();
		hold(s -> s.is(Items.WIND_CHARGE));
		bot.setXRot(90f);
		use(InteractionHand.MAIN_HAND);
		bot.setJumping(true);
		inv().setSelectedSlot(prev);
		windCooldown = 80 - d.ordinal() * 12;
		wantCrit = true;
		jumpCooldown = 20;
		return true;
	}

}
