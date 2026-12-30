package kz.alish.aurorahud.bots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** UHC и всё, что связано с блоками: лава, вода, паутина, стенка для укрытия, столб вверх, копание. */
final class UhcPlay {
	private final BotBrain br;
	private final BotBody b;
	private final AuroraBot bot;
	private final Skill d;
	private int lavaCd = 40, webCd = 60, waterCd, wallCd;

	UhcPlay(BotBrain br) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.d = br.d;
	}

	void timers() {
		if (lavaCd > 0) lavaCd--;
		if (webCd > 0) webCd--;
		if (waterCd > 0) waterCd--;
		if (wallCd > 0) wallCd--;
	}

	/** Срочное: горим или застряли в паутине. */
	@Nullable Act escape() {
		BlockState in = bot.level().getBlockState(bot.blockPosition());
		if (in.is(Blocks.COBWEB)) return new Dig(bot.blockPosition(), "выбрался из паутины");
		if ((bot.isOnFire() || bot.isInLava()) && waterCd == 0 && b.has(Gear.WATER) && !bot.isInWater() && br.chance(0.3f + 0.7f * d.tricks)) return new Water();
		return null;
	}

	@Nullable Act pick() {
		if (!b.has(Gear.LAVA) && !b.has(Gear.WEB)) return pillar();
		if (br.target.onGround() && br.dist > 2 && br.dist < 4.3 && br.sees()) {
			if (lavaCd == 0 && b.has(Gear.LAVA) && !br.target.isInWater() && br.chance(0.35f)) {
				BlockPos c = lavaCell();
				if (c != null) return new Lava(c);
			}
			if (webCd == 0 && b.has(Gear.WEB) && br.chance(0.3f)) return new Web();
		}
		return pillar();
	}

	private @Nullable Act pillar() {
		if (b.has(Gear.BLOCKS) && br.target.getY() > bot.getY() + 2.4 && br.flat < 3.2 && br.target.onGround() && bot.onGround()) return new Pillar();
		return null;
	}

	private @Nullable BlockPos lavaCell() {
		BlockPos p = br.target.blockPosition();
		for (BlockPos c : new BlockPos[]{p, p.relative(Direction.getApproximateNearest(br.toTarget().x, 0, br.toTarget().z).getOpposite())}) {
			if (bot.level().getBlockState(c).isAir() && b.solid(c.below()) && bot.distanceToSqr(Vec3.atCenterOf(c)) > 3) return c;
		}
		return null;
	}

	/** Лава под ноги, отскочить, забрать обратно в ведро. */
	private final class Lava extends Act {
		private final BlockPos at;
		private int phase, wait;

		Lava(BlockPos at) {
			super(UhcPlay.this.br, "лава под ноги");
			this.at = at;
		}

		@Override
		boolean tick() {
			if (t > 80) return end();
			Vec3 floor = Vec3.atBottomCenterOf(at);
			if (phase == 0) {
				b.flick(floor);
				if (!b.hold(Gear.LAVA)) return t > 25 && end();
				if (b.aimError > 6) return t > 25 && end();
				if (!b.use()) return end();
				phase = 1;
				wait = 14 + br.rnd.nextInt(14);
				return false;
			}
			if (wait-- > 0) {
				br.backOff();
				return false;
			}
			// забрать источник, пока не разлилась
			if (!bot.level().getFluidState(at).isSource()) return end();
			b.flick(floor.add(0, 0.4, 0));
			if (bot.distanceToSqr(floor) > 16) b.go(floor.subtract(bot.position()));
			if (b.hold(Gear.BUCKET) && b.aimError < 6) {
				if (b.use()) bot.stats.act("забрал лаву");
				return wait < -12 && end();
			}
			return wait < -30 && end();
		}

		private boolean end() {
			lavaCd = 120 + br.rnd.nextInt(120);
			return true;
		}
	}

	/** Вода под себя: потушить огонь и сразу собрать. */
	private final class Water extends Act {
		private int phase, wait;

		Water() {
			super(UhcPlay.this.br, "потушил себя водой");
		}

		@Override
		boolean tick() {
			if (t > 45) return end();
			b.turn(bot.getYRot(), 89f, 2.4f, false);
			if (phase == 0) {
				if (!b.hold(Gear.WATER) || bot.getXRot() < 70) return false;
				if (!b.use()) return t > 15 && end();
				phase = 1;
				wait = 5;
				return false;
			}
			if (wait-- > 0) return false;
			if (b.hold(Gear.BUCKET) && b.use()) return end();
			return wait < -14 && end();
		}

		private boolean end() {
			waterCd = 40;
			return true;
		}
	}

	/** Паутина в ноги противнику, а дальше — криты по стоящему. */
	private final class Web extends Act {
		Web() {
			super(UhcPlay.this.br, "паутина в ноги");
		}

		@Override
		boolean tick() {
			BlockPos p = br.target.blockPosition();
			b.flick(Vec3.atBottomCenterOf(p));
			b.forward(0, br.strafeDir);
			if (t > 20 || br.dist > 4.6) return end();
			if (!b.hold(Gear.WEB) || b.aimError > 10) return false;
			if (bot.level().getBlockState(p).isAir()) b.useOn(p.below(), Direction.UP);
			return end();
		}

		private boolean end() {
			webCd = 90 + br.rnd.nextInt(120);
			return true;
		}
	}

	/** Стенка в два блока между собой и противником (для еды). Возвращает приём на один тик. */
	@Nullable Act cover() {
		if (!b.has(Gear.BLOCKS) || wallCd > 0 || br.dist < 2.6) return null;
		return new Act(br, "закрылся блоками") {
			@Override
			boolean tick() {
				int s = br.slotOf(Gear.BLOCKS);
				if (s < 0) return true;
				int back = b.inv().getSelectedSlot();
				b.inv().setSelectedSlot(s);
				BlockPos c = BlockPos.containing(bot.position().add(br.toTarget().normalize().scale(1.5)));
				boolean ok = free(c) && b.placeAt(c);
				if (ok && free(c.above())) b.placeAt(c.above());
				b.inv().setSelectedSlot(back);
				if (ok) bot.stats.act(name);
				wallCd = 160;
				return true;
			}
		};
	}

	private boolean free(BlockPos p) {
		return bot.level().getBlockState(p).canBeReplaced() && bot.level().getEntities((Entity) null, new AABB(p), Entity::isAlive).isEmpty();
	}

	/** Противник на возвышении — подняться на блоках. */
	private final class Pillar extends Act {
		private int placed;

		Pillar() {
			super(UhcPlay.this.br, "столб из блоков");
		}

		@Override
		boolean tick() {
			if (t > 80 || placed > 7 || br.target.getY() < bot.getY() + 1.2 || br.flat > 5) return true;
			b.turn(bot.getYRot(), 88f, 2f, false);
			if (!b.hold(Gear.BLOCKS)) return false;
			if (bot.onGround()) {
				b.jump();
				return false;
			}
			BlockPos under = BlockPos.containing(bot.getX(), bot.getY() - 0.6, bot.getZ());
			if (bot.getDeltaMovement().y < 0.1 && free(under) && b.placeAt(under)) placed++;
			return false;
		}
	}

	/** Блок перед носом, который поставил кто-то из бойцов: полы и стены арен бот не трогает. */
	@Nullable Act dig() {
		Vec3 dir = br.toTarget().normalize();
		for (double h : new double[]{1.2, 0.3}) {
			BlockPos p = BlockPos.containing(bot.position().add(dir.x * 0.9, h, dir.z * 0.9));
			BlockState s = bot.level().getBlockState(p);
			if (s.is(Blocks.COBBLESTONE) || s.is(net.minecraft.tags.BlockTags.PLANKS) || s.is(Blocks.COBWEB) || s.is(Blocks.GLOWSTONE)
					|| s.is(Blocks.RESPAWN_ANCHOR) || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)) return new Dig(p, "сломал блок");
		}
		return null;
	}

	/** Блок прямо между глазами бота и противником. */
	@Nullable Act digThrough() {
		for (double h : new double[]{1.5, 0.4}) {
			var hit = bot.level().clip(new net.minecraft.world.level.ClipContext(bot.getEyePosition(), br.target.position().add(0, h, 0),
					net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, bot));
			if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return null;
			BlockPos p = hit.getBlockPos();
			BlockState s = bot.level().getBlockState(p);
			boolean placed = s.is(Blocks.OBSIDIAN) && p.getY() >= 101 || s.is(Blocks.COBBLESTONE) || s.is(net.minecraft.tags.BlockTags.PLANKS)
					|| s.is(Blocks.GLOWSTONE) || s.is(Blocks.RESPAWN_ANCHOR);
			if (placed && (!s.is(Blocks.OBSIDIAN) || b.has(Gear.PICKAXE))) return new Dig(p, "прокопал проход");
		}
		return null;
	}

	private final class Dig extends Act {
		private final BlockPos at;
		private float done;

		Dig(BlockPos at, String name) {
			super(UhcPlay.this.br, name);
			this.at = at;
		}

		private Predicate<ItemStack> tool(BlockState s) {
			if (s.is(Blocks.COBWEB)) return Gear.SWORD;
			if (s.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE)) return Gear.AXE;
			return b.has(Gear.PICKAXE) ? Gear.PICKAXE : Gear.SWORD;
		}

		@Override
		boolean tick() {
			BlockState s = bot.level().getBlockState(at);
			if (s.isAir() || t > 120 || bot.distanceToSqr(Vec3.atCenterOf(at)) > 25) return true;
			b.flick(Vec3.atCenterOf(at));
			Predicate<ItemStack> tool = tool(s);
			if (b.has(tool) && !b.hold(tool)) return false;
			if (b.aimError > 12 && !s.is(Blocks.COBWEB)) return false;
			if (t % 4 == 0) bot.swing(InteractionHand.MAIN_HAND, bot.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
			done += s.getDestroyProgress(bot, bot.level(), at);
			ServerLevel lv = bot.level();
			lv.destroyBlockProgress(bot.getId(), at, (int) (done * 10));
			if (done < 1) return false;
			bot.gameMode.destroyBlock(at);
			return true;
		}

		@Override
		void stop() {
			bot.level().destroyBlockProgress(bot.getId(), at, -1);
		}
	}
}
