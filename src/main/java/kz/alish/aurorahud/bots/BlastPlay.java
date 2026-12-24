package kz.alish.aurorahud.bots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Взрывы: кристаллы, якоря возрождения, вагонетки с динамитом. Бот считает урон себе и противнику и выбирает место. */
final class BlastPlay {
	private final BotBrain br;
	private final BotBody b;
	private final AuroraBot bot;
	private final Skill d;
	private int cd = 10, anchorCd = 60, cartCd = 30;

	BlastPlay(BotBrain br) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.d = br.d;
	}

	void timers() {
		if (cd > 0) cd--;
		if (anchorCd > 0) anchorCd--;
		if (cartCd > 0) cartCd--;
	}

	/** Урон взрыва до брони, как считает игра. */
	static double damage(Vec3 at, Entity e, double power) {
		double q = Math.sqrt(e.distanceToSqr(at)) / (power * 2);
		if (q > 1) return 0;
		double k = (1 - q) * ServerExplosion.getSeenPercent(at, e);
		return (k * k + k) / 2 * 7 * power * 2 + 1;
	}

	/** Переживёт ли бот такой урон: незеритовая броня гасит примерно три четверти. */
	private boolean survivable(double dmg) {
		return dmg * 0.3 < br.hp(bot) - 1.5 || Gear.TOTEM.test(b.off());
	}

	@Nullable Act pick() {
		if (br.dist > 7.5 || !br.sees()) return null;
		if (b.has(Gear.TNT_CART) && b.has(Gear.RAIL) && b.has(Gear.BOW) && cartCd == 0 && br.dist > 2.6 && br.chance(0.5f)) {
			BlockPos c = cell(2.9, 5.0);
			if (c != null) return new Cart(c);
		}
		if (b.has(Gear.ANCHOR) && b.has(Gear.GLOWSTONE) && anchorCd == 0 && d.level >= 0.8 && br.dist > 2.2 && br.chance(0.3f)) {
			BlockPos c = cell(2.4, 4.6);
			if (c != null && survivable(damage(Vec3.atCenterOf(c), bot, 5))) return new Anchor(c);
		}
		if (b.has(Gear.CRYSTAL) && cd == 0 && br.dist < 6 && br.chance(0.8f)) return new Crystals();
		return null;
	}

	/** Свободная клетка на полу рядом с противником. */
	private @Nullable BlockPos cell(double min, double max) {
		BlockPos base = br.target.blockPosition();
		BlockPos best = null;
		double bs = 1e9;
		for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, 1, 2))) {
			if (!bot.level().getBlockState(p).isAir() || !b.solid(p.below())) continue;
			Vec3 c = Vec3.atCenterOf(p);
			double me = Math.sqrt(bot.distanceToSqr(c));
			if (me < min || Math.sqrt(bot.getEyePosition().distanceToSqr(c)) > max) continue;
			if (!bot.level().getEntities((Entity) null, new AABB(p), Entity::isAlive).isEmpty()) continue;
			double s = br.target.distanceToSqr(c) * 1.4 - me * 0.3;
			if (s < bs) {
				bs = s;
				best = p.immutable();
			}
		}
		return best;
	}

	private void orbit(double near, double far) {
		if (br.strafeTimer <= 0) {
			br.strafeTimer = 8 + br.rnd.nextInt(18);
			br.strafeDir = -br.strafeDir;
		}
		Vec3 to = br.toTarget().normalize();
		b.go(b.safe(to.yRot(1.5f * br.strafeDir).scale(0.9).add(to.scale(br.dist < near ? -1.2 : br.dist > far ? 1.4 : 0))));
		b.sprint(br.dist > far);
		if (bot.horizontalCollision && bot.onGround()) b.jump();
	}

	// ------------------------------------------------------------------ кристаллы

	private boolean baseFor(BlockPos p) {
		BlockState s = bot.level().getBlockState(p);
		return s.is(Blocks.OBSIDIAN) || s.is(Blocks.BEDROCK);
	}

	/** Лучший блок под кристалл; {@code obsidian} — клетка, куда сперва нужно поставить обсидиан. */
	private @Nullable BlockPos spot(boolean obsidian) {
		Player e = br.target;
		BlockPos base = e.blockPosition();
		BlockPos best = null;
		double bs = 3;
		for (BlockPos p : BlockPos.betweenClosed(base.offset(-3, -2, -3), base.offset(3, 1, 3))) {
			BlockState s = bot.level().getBlockState(p);
			if (obsidian ? !(s.isAir() && b.solid(p.below())) : !baseFor(p)) continue;
			BlockPos up = p.above();
			if (!bot.level().getBlockState(up).isAir()) continue;
			Vec3 c = Vec3.atBottomCenterOf(up);
			if (bot.getEyePosition().distanceTo(c) > 4.4) continue;
			AABB box = new AABB(up.getX(), up.getY(), up.getZ(), up.getX() + 1, up.getY() + 2, up.getZ() + 1);
			if (obsidian) box = box.minmax(new AABB(p));
			if (!bot.level().getEntities((Entity) null, box, Entity::isAlive).isEmpty()) continue;
			double his = damage(c, e, 6), mine = damage(c, bot, 6);
			if (!survivable(mine)) continue;
			double score = his - mine * (0.25 + 0.15 * d.level) + br.rnd.nextDouble() * 3 * (3 - d.level);
			if (his < 8) continue;
			if (score > bs) {
				bs = score;
				best = p.immutable();
			}
		}
		return best;
	}

	private @Nullable EndCrystal near(BlockPos basePos) {
		var l = bot.level().getEntitiesOfClass(EndCrystal.class, new AABB(basePos.above()).inflate(0.6), Entity::isAlive);
		return l.isEmpty() ? null : l.getFirst();
	}

	/** Подбить мечом вверх, поставить кристалл под ноги и сразу взорвать — и так сериями. */
	private final class Crystals extends Act {
		private @Nullable BlockPos at;
		private boolean obby;
		private int wait, done, idle;
		private boolean poked;

		Crystals() {
			super(BlastPlay.this.br, "кристаллы");
		}

		@Override
		boolean tick() {
			if (t > 120 || done >= 6 || idle > 14 || br.dist > 8) {
				cd = 6 + (int) ((3 - d.level) * 10);
				return true;
			}
			if (br.survival.critical() && !Gear.TOTEM.test(b.off())) return true;
			orbit(2.6, 4.2);
			if (wait > 0) {
				wait--;
				b.look(br.aimPoint());
				return false;
			}
			// удар с отрывом от земли, чтобы взрыв достал ноги
			if (!poked && br.dist < d.reach && d.level >= 1.4) {
				b.look(br.aimPoint());
				if (b.hold(Gear.SWORD) && b.aimed(br.target, d.reach) && bot.getAttackStrengthScale(0.5f) > 0.9f) {
					b.sprint(true);
					bot.setSprinting(true);
					b.attack(br.target);
					poked = true;
					bot.stats.act("удар под кристалл");
				}
				if (t > 12) poked = true;
				return false;
			}
			if (at == null) {
				at = spot(false);
				obby = false;
				if (at == null && b.has(Gear.OBSIDIAN)) {
					at = spot(true);
					obby = at != null;
				}
				if (at == null) {
					idle++;
					b.look(br.aimPoint());
					return false;
				}
			}
			EndCrystal c = obby ? null : near(at);
			if (c != null) {
				b.flick(c.position().add(0, 0.8, 0));
				if (b.aimError > 14) return false;
				b.attack(c);
				bot.stats.act("взорвал кристалл");
				done++;
				idle = 0;
				at = null;
				wait = d.crystalGap;
				return false;
			}
			if (obby) {
				if (!b.hold(Gear.OBSIDIAN)) return false;
				b.flick(Vec3.atCenterOf(at));
				if (b.aimError > 16) return false;
				if (b.placeAt(at)) {
					bot.stats.act("поставил обсидиан");
					obby = false;
				} else {
					at = null;
					idle += 2;
				}
				return false;
			}
			if (!b.hold(Gear.CRYSTAL)) return false;
			b.flick(Vec3.atCenterOf(at).add(0, 0.5, 0));
			if (b.aimError > 16) return false;
			if (b.useOn(at, Direction.UP)) wait = Math.max(0, d.crystalGap - 1);
			else {
				at = null;
				idle += 2;
			}
			return false;
		}
	}

	// ------------------------------------------------------------------ якорь

	/** Якорь, светокамень, взрыв. Опытный бот прикрывается вторым светокамнем. */
	private final class Anchor extends Act {
		private final BlockPos at;
		private int phase, wait;

		Anchor(BlockPos at) {
			super(BlastPlay.this.br, "якорь");
			this.at = at;
		}

		@Override
		boolean tick() {
			if (t > 60) return end();
			orbit(3.2, 4.4);
			if (wait > 0) {
				wait--;
				return false;
			}
			BlockState s = bot.level().getBlockState(at);
			b.flick(Vec3.atCenterOf(at));
			switch (phase) {
				case 0 -> {
					if (!b.hold(Gear.ANCHOR) || b.aimError > 16) return false;
					if (!b.placeAt(at)) return end();
					phase = 1;
					wait = d.crystalGap / 2;
				}
				case 1 -> {
					if (!s.is(Blocks.RESPAWN_ANCHOR)) return end();
					if (!b.hold(Gear.GLOWSTONE) || b.aimError > 16) return false;
					if (!b.useOn(at, side())) return end();
					phase = d.level >= 2.3 ? 2 : 3;
					wait = d.crystalGap / 2;
				}
				case 2 -> {
					// блок между собой и якорем
					Vec3 mid = Vec3.atCenterOf(at).lerp(bot.position().add(0, 0.5, 0), 0.45);
					BlockPos m = BlockPos.containing(mid);
					if (!m.equals(at) && b.hold(Gear.GLOWSTONE) && bot.level().getEntities((Entity) null, new AABB(m), Entity::isAlive).isEmpty() && b.placeAt(m))
						bot.stats.act("прикрылся светокамнем");
					phase = 3;
				}
				default -> {
					if (!s.is(Blocks.RESPAWN_ANCHOR)) return end();
					if (s.getValue(RespawnAnchorBlock.CHARGE) < 1) return end();
					if (!survivable(damage(Vec3.atCenterOf(at), bot, 5))) {
						br.flee();
						return t > 45;
					}
					if (!b.hold(Gear.SWORD)) return false;
					b.useOn(at, side());
					bot.stats.act("взорвал якорь");
					return end();
				}
			}
			return false;
		}

		private Direction side() {
			Vec3 v = bot.position().subtract(Vec3.atCenterOf(at));
			return Direction.getApproximateNearest(v.x, 0, v.z);
		}

		private boolean end() {
			anchorCd = 50 + (int) ((3 - d.level) * 40) + br.rnd.nextInt(40);
			return true;
		}
	}

	// ------------------------------------------------------------------ вагонетка с динамитом

	/** Рельс у ног противника, вагонетки на рельс, отскочить и поджечь горящей стрелой. */
	private final class Cart extends Act {
		private final BlockPos at;
		private int phase, wait, carts, draw;

		Cart(BlockPos at) {
			super(BlastPlay.this.br, "вагонетка с динамитом");
			this.at = at;
		}

		private @Nullable MinecartTNT cart() {
			var l = bot.level().getEntitiesOfClass(MinecartTNT.class, new AABB(at).inflate(1.5), Entity::isAlive);
			return l.isEmpty() ? null : l.getFirst();
		}

		@Override
		boolean tick() {
			if (t > 110) return end();
			if (wait > 0) {
				wait--;
				orbit(3.5, 5);
				return false;
			}
			Vec3 floor = Vec3.atBottomCenterOf(at);
			switch (phase) {
				case 0 -> {
					orbit(3, 4.4);
					b.flick(floor);
					if (!b.hold(Gear.RAIL) || b.aimError > 14) return t > 25 && end();
					if (!b.useOn(at.below(), Direction.UP)) return end();
					phase = 1;
					wait = d.crystalGap / 3;
				}
				case 1 -> {
					orbit(3, 4.4);
					b.flick(floor);
					if (!b.hold(Gear.TNT_CART) || b.aimError > 14) return t > 50 && end();
					if (!b.useOn(at, Direction.UP)) return carts == 0 ? end() : next();
					carts++;
					if (carts >= 1 + (int) (d.level * 0.7)) return next();
				}
				default -> {
					MinecartTNT c = cart();
					if (c == null) return end();
					double me = bot.distanceTo(c);
					Vec3 away = bot.position().subtract(c.position());
					if (me < 5.5) b.go(b.safe(new Vec3(away.x, 0, away.z)));
					b.flick(c.position().add(0, 0.5, 0));
					if (!b.hold(Gear.BOW)) return false;
					if (!bot.isUsingItem()) {
						if (draw > 0) return end();
						b.use();
						draw = 1;
						return false;
					}
					draw++;
					boolean worth = br.target.distanceTo(c) < 5 || draw > 40;
					if (draw >= 7 && b.aimError < 4 && worth && (me > 3.4 || draw > 30)) {
						bot.releaseUsingItem();
						bot.stats.act("поджёг вагонетку");
						return end();
					}
				}
			}
			return false;
		}

		private boolean next() {
			phase = 2;
			return false;
		}

		private boolean end() {
			cartCd = 30 + br.rnd.nextInt(40);
			return true;
		}

		@Override
		void stop() {
			if (bot.isUsingItem()) bot.stopUsingItem();
		}
	}
}
