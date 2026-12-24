package kz.alish.aurorahud.bots;

import net.minecraft.util.Mth;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Лук, арбалет и жемчуг: прицел считается по настоящей баллистике с упреждением. */
final class Ranged {
	private final BotBrain br;
	private final BotBody b;
	private final AuroraBot bot;
	private final Skill d;
	private int cd, row;

	Ranged(BotBrain br) {
		this.br = br;
		this.b = br.body;
		this.bot = br.bot;
		this.d = br.d;
	}

	void timers() {
		if (cd > 0) cd--;
	}

	/** Угол вверх, под которым снаряд прилетит в точку; NaN — не долетит. Второе число — время полёта. */
	static double[] solve(Vec3 from, Vec3 to, double speed, double gravity, double drag) {
		double h = Math.sqrt(Mth.square(to.x - from.x) + Mth.square(to.z - from.z)), dy = to.y - from.y;
		double best = Double.NaN, err = 1.2, time = 0;
		for (double a = -60; a <= 60; a += a > -20 && a < 30 ? 0.5 : 2) {
			double vx = Math.cos(Math.toRadians(a)) * speed, vy = Math.sin(Math.toRadians(a)) * speed, x = 0, y = 0;
			for (int t = 1; t < 90; t++) {
				double nx = x + vx, ny = y + vy;
				if (nx >= h) {
					double yy = y + (ny - y) * (h - x) / (nx - x);
					if (Math.abs(yy - dy) < err) {
						err = Math.abs(yy - dy);
						best = a;
						time = t;
					}
					break;
				}
				x = nx;
				y = ny;
				vx *= drag;
				vy = vy * drag - gravity;
				if (y < dy - 30) break;
			}
		}
		return new double[]{best, time};
	}

	/** Навести с упреждением; возвращает ошибку в градусах или 999. */
	private double aim(double speed, double gravity) {
		Vec3 eye = bot.getEyePosition();
		Vec3 aim = br.seenPos.add(0, br.target.getBbHeight() * 0.6, 0);
		double[] s = solve(eye, aim, speed, gravity, 0.99);
		if (Double.isNaN(s[0])) {
			b.look(aim);
			return 999;
		}
		double lead = s[1] * Math.min(1, 0.4 + 0.25 * d.level);
		aim = aim.add(br.seenVel.x * lead, 0, br.seenVel.z * lead);
		s = solve(eye, aim, speed, gravity, 0.99);
		if (Double.isNaN(s[0])) return 999;
		b.turn((float) (Mth.atan2(aim.z - eye.z, aim.x - eye.x) * (180 / Math.PI)) - 90f, (float) -s[0], 1f, true);
		return b.aimError;
	}

	private boolean loaded() {
		int s = b.find(Gear.CROSSBOW);
		return s >= 0 && CrossbowItem.isCharged(b.inv().getItem(s));
	}

	@Nullable Act pick() {
		if (cd > 0 || !br.sees()) return null;
		boolean archer = br.kit.equals("bow");
		double min = archer ? 5 : 7;
		boolean ammo = b.has(Gear.ARROW);
		if (loaded() && br.dist > 2.5 && br.dist < 20 && br.chance(0.6f)) return new Crossbow();
		if (!ammo || br.dist < min || br.kit.equals("cart")) return null;
		if (!archer && row >= 2) {
			row = 0;
			cd = 100 + br.rnd.nextInt(80);
			return null;
		}
		boolean bow = b.has(Gear.BOW), cross = b.has(Gear.CROSSBOW);
		float p = archer ? 0.9f : br.kit.equals("diapot") ? 0.25f : 0.35f;
		if (!br.chance(p)) return null;
		if (cross && (!bow || br.chance(archer ? 0.35f : 0.5f))) return new Crossbow();
		return bow ? new Bow() : null;
	}

	private void step() {
		if (br.strafeTimer <= 0) {
			br.strafeTimer = 10 + br.rnd.nextInt(22);
			br.strafeDir = -br.strafeDir;
		}
		double want = br.kit.equals("bow") ? 13 : 9;
		Vec3 side = br.toTarget().normalize().yRot(1.57f * br.strafeDir);
		Vec3 along = br.toTarget().normalize().scale(br.dist < want - 3 ? -1 : br.dist > want + 5 ? 1 : 0);
		b.go(b.safe(side.add(along)));
	}

	private final class Bow extends Act {
		private int draw;

		Bow() {
			super(Ranged.this.br, "лук");
		}

		@Override
		boolean tick() {
			if (br.dist < 3.6 || t > 90) return true;
			step();
			double err = aim(3.0 * Math.min(1, Math.max(0.35, draw / 20.0)), 0.05);
			if (!bot.isUsingItem()) {
				if (draw > 0) return true;
				if (b.hold(Gear.BOW)) b.use();
				if (bot.isUsingItem()) draw = 1;
				return false;
			}
			draw++;
			int need = br.dist < 7 ? 12 : 21;
			if (draw >= need && err < 1.5 + d.jitter * 0.5 && br.sees()) {
				bot.releaseUsingItem();
				row++;
				cd = (int) (4 + (3 - d.level) * 6);
				return true;
			}
			return false;
		}

		@Override
		void stop() {
			if (bot.isUsingItem()) bot.stopUsingItem();
		}
	}

	private final class Crossbow extends Act {
		private int wait;

		Crossbow() {
			super(Ranged.this.br, "арбалет");
		}

		@Override
		boolean tick() {
			if (t > 80 || !loaded() && br.dist < 3.5) return true;
			step();
			double err = aim(3.15, 0.05);
			if (!b.hold(Gear.CROSSBOW)) return false;
			if (!CrossbowItem.isCharged(b.main())) {
				if (!bot.isUsingItem()) {
					if (wait++ > 6) return true;
					b.use();
				} else if (bot.getTicksUsingItem() >= CrossbowItem.getChargeDuration(b.main(), bot) + 1) {
					bot.releaseUsingItem();
					wait = 0;
				}
				return false;
			}
			if (wait++ < 3) return false;
			if (err < 1.5 + d.jitter * 0.6 && br.sees()) {
				b.use();
				row++;
				cd = (int) (6 + (3 - d.level) * 6);
				return true;
			}
			return false;
		}

		@Override
		void stop() {
			if (bot.isUsingItem()) bot.stopUsingItem();
		}
	}

	Act pearlTo(Vec3 to, String name) {
		return new Pearl(to, name);
	}

	private final class Pearl extends Act {
		private final Vec3 to;

		Pearl(Vec3 to, String name) {
			super(Ranged.this.br, name);
			this.to = to;
		}

		@Override
		boolean tick() {
			if (t > 25) return true;
			Vec3 eye = bot.getEyePosition();
			double[] s = solve(eye, to, 1.5, 0.03, 0.99);
			if (Double.isNaN(s[0])) return true;
			b.turn((float) (Mth.atan2(to.z - eye.z, to.x - eye.x) * (180 / Math.PI)) - 90f, (float) -s[0], 1.5f, true);
			b.forward(1, 0);
			b.sprint(true);
			if (!b.hold(Gear.PEARL) || b.aimError > 4 + d.jitter) return false;
			b.use();
			br.pearlCooldown = 90 + br.rnd.nextInt(60);
			return true;
		}
	}
}
