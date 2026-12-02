package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ThreadLocalRandom;

public final class CosmeticsFx {
	public static CosmeticsSettings settings;

	private static Entity pet;
	private static CosmeticsSettings.Pet petType;
	private static ClientLevel petLevel;
	private static int tick;
	private static boolean customLoaded;
	private static long customMtime = -1;
	private static final Identifier CUSTOM_ID = AuroraHud.id("cape/custom_user");

	private CosmeticsFx() {
	}

	private static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	// ---------------- плащ ----------------

	/** Подмена скина своего игрока: свой плащ (и элитры). */
	public static PlayerSkin modifySkin(PlayerSkin skin) {
		if (!on()) return skin;
		CosmeticsSettings.Cape c = settings.cape.e();
		if (c == CosmeticsSettings.Cape.NONE) return skin;
		Identifier id;
		if (c == CosmeticsSettings.Cape.CUSTOM) {
			if (!ensureCustom()) return skin;
			id = CUSTOM_ID;
		} else {
			id = AuroraHud.id("cape/" + c.file);
		}
		ClientAsset.ResourceTexture tex = new ClientAsset.ResourceTexture(id);
		return new PlayerSkin(skin.body(), tex, tex, skin.model(), skin.secure());
	}

	/** Загружает config/aurorahud/capes/cape.png под путь, который ждёт ResourceTexture. */
	private static boolean ensureCustom() {
		Path f = HudManager.get().dataDir().resolve("capes").resolve("cape.png");
		try {
			if (!Files.exists(f)) {
				Files.createDirectories(f.getParent());
				return false;
			}
			long m = Files.getLastModifiedTime(f).toMillis();
			if (customLoaded && m == customMtime) return true;
			try (InputStream in = Files.newInputStream(f)) {
				NativeImage img = NativeImage.read(in);
				DynamicTexture t = new DynamicTexture(() -> "aurora_custom_cape", img);
				Identifier texPath = CUSTOM_ID.withPath(p -> "textures/" + p + ".png");
				Minecraft.getInstance().getTextureManager().register(texPath, t);
			}
			customLoaded = true;
			customMtime = m;
			return true;
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Не удалось загрузить свой плащ: {}", e.toString());
			customLoaded = false;
			return false;
		}
	}

	// ---------------- каждый тик ----------------

	public static void tick(Minecraft mc) {
		tick++;
		LocalPlayer p = mc.player;
		ClientLevel level = mc.level;
		if (p == null || level == null || !on()) {
			removePet();
			return;
		}
		particles(mc, p, level);
		updatePet(mc, p, level);
	}

	private static void particles(Minecraft mc, LocalPlayer p, ClientLevel level) {
		if (p.isSpectator() || p.isInvisible()) return;
		Vec3 v = p.getDeltaMovement();
		boolean moving = v.x * v.x + v.z * v.z > 0.0004;
		ThreadLocalRandom rnd = ThreadLocalRandom.current();

		CosmeticsSettings.Trail trail = settings.trail.e();
		if (trail != CosmeticsSettings.Trail.NONE && (!settings.trailMoving.on() || moving)) {
			float d = settings.trailDensity.f();
			int count = (int) d + (rnd.nextFloat() < d - (int) d ? 1 : 0);
			for (int i = 0; i < count; i++) {
				double x = p.getX() + (rnd.nextDouble() - 0.5) * 0.5;
				double y = p.getY() + 0.1 + rnd.nextDouble() * 0.4;
				double z = p.getZ() + (rnd.nextDouble() - 0.5) * 0.5;
				ParticleOptions opt = trailParticle(trail, rnd);
				if (opt != null) level.addParticle(opt, x, y, z, 0, 0.01, 0);
			}
		}

		boolean third = !mc.options.getCameraType().isFirstPerson();
		if (settings.thirdPersonOnly.on() && !third) return;
		double bodyYaw = Math.toRadians(p.yBodyRot);

		if (settings.halo.on() && tick % 2 == 0) {
			double y = p.getY() + p.getBbHeight() + 0.35;
			for (int i = 0; i < 3; i++) {
				double a = (tick * 0.15 + i * (Math.PI * 2 / 3));
				level.addParticle(dust(settings.haloColor.c(), 0.6f), p.getX() + Math.cos(a) * 0.3, y, p.getZ() + Math.sin(a) * 0.3, 0, 0, 0);
			}
		}
		if (settings.aura.on() && tick % 2 == 0) {
			for (int i = 0; i < 4; i++) {
				double a = (tick * 0.1 + i * (Math.PI / 2));
				level.addParticle(dust(settings.auraColor.c(), 0.7f), p.getX() + Math.cos(a) * 0.7, p.getY() + 0.05, p.getZ() + Math.sin(a) * 0.7, 0, 0.02, 0);
			}
		}
		if (settings.wings.on() && tick % 3 == 0) {
			// контур крыла: несколько точек по дуге, взмах — синусом
			double flap = 0.35 + 0.25 * Math.sin(tick * 0.25);
			double backX = Math.sin(bodyYaw) * 0.3, backZ = -Math.cos(bodyYaw) * 0.3;
			double cy = p.getY() + p.getBbHeight() * 0.72;
			for (int side = -1; side <= 1; side += 2) {
				for (int k = 0; k < 6; k++) {
					double t = k / 5.0;
					double span = t * 1.1;
					double up = Math.sin(t * Math.PI) * 0.45 - t * 0.15;
					double ang = bodyYaw + side * (Math.PI / 2 - flap * t);
					double ox = Math.cos(ang) * span * side * -1, oz = Math.sin(ang) * span * side * -1;
					level.addParticle(dust(settings.wingsColor.c(), 0.55f), p.getX() + backX + ox, cy + up, p.getZ() + backZ + oz, 0, 0, 0);
				}
			}
		}
	}

	private static ParticleOptions trailParticle(CosmeticsSettings.Trail t, ThreadLocalRandom rnd) {
		return switch (t) {
			case HEARTS -> rnd.nextInt(4) == 0 ? ParticleTypes.HEART : null;
			case NOTES -> rnd.nextInt(3) == 0 ? ParticleTypes.NOTE : null;
			case FLAME -> ParticleTypes.FLAME;
			case SOUL -> ParticleTypes.SOUL_FIRE_FLAME;
			case END_ROD -> ParticleTypes.END_ROD;
			case CHERRY -> ParticleTypes.CHERRY_LEAVES;
			case DUST -> dust(settings.trailColor.c(), 0.9f);
			case RAINBOW -> dust(0xFF000000 | Colors.hsv((tick * 0.02f) % 1f, 0.7f, 1f), 0.9f);
			case ENCHANT -> ParticleTypes.ENCHANT;
			case SNOW -> ParticleTypes.SNOWFLAKE;
			case GLOW -> ParticleTypes.GLOW;
			default -> null;
		};
	}

	private static ParticleOptions dust(int argb, float scale) {
		return new DustParticleOptions(argb & 0xFFFFFF, scale);
	}

	// ---------------- питомец ----------------

	public static boolean isPet(Entity e) {
		return e != null && e == pet;
	}

	private static EntityType<? extends Entity> typeOf(CosmeticsSettings.Pet p) {
		return switch (p) {
			case ALLAY -> EntityType.ALLAY;
			case BEE -> EntityType.BEE;
			case VEX -> EntityType.VEX;
			case BAT -> EntityType.BAT;
			case PARROT -> EntityType.PARROT;
			case PHANTOM_MINI -> EntityType.PHANTOM;
			default -> null;
		};
	}

	private static void updatePet(Minecraft mc, LocalPlayer p, ClientLevel level) {
		CosmeticsSettings.Pet want = settings.pet.e();
		if (want == CosmeticsSettings.Pet.NONE || p.isSpectator()) {
			removePet();
			return;
		}
		if (pet == null || petType != want || petLevel != level || pet.isRemoved()) {
			removePet();
			EntityType<? extends Entity> type = typeOf(want);
			if (type == null) return;
			Entity e = type.create(level, EntitySpawnReason.LOAD);
			if (e == null) return;
			e.setId(-424242);
			e.setNoGravity(true);
			e.noPhysics = true;
			e.setSilent(true);
			e.setInvulnerable(true);
			if (e instanceof Mob m) m.setNoAi(true);
			Vec3 t = petTarget(p);
			e.setPos(t.x, t.y, t.z);
			level.addEntity(e);
			pet = e;
			petType = want;
			petLevel = level;
		}
		// плавно летим к точке у плеча
		Vec3 t = petTarget(p);
		Vec3 cur = pet.position();
		double k = cur.distanceToSqr(t) > 64 ? 1.0 : 0.25;
		Vec3 next = cur.add(t.subtract(cur).scale(k));
		next = next.add(0, Math.sin(tick * 0.12) * 0.03, 0);
		pet.xo = cur.x;
		pet.yo = cur.y;
		pet.zo = cur.z;
		pet.setPos(next.x, next.y, next.z);
		float yaw = p.getYRot();
		pet.yRotO = pet.getYRot();
		pet.setYRot(yaw);
		if (pet instanceof LivingEntity le) {
			le.yBodyRotO = le.yBodyRot;
			le.yBodyRot = yaw;
			le.yHeadRotO = le.yHeadRot;
			le.yHeadRot = yaw;
		}
		pet.setGlowingTag(settings.petGlow.on());
		if (settings.petName.on()) {
			pet.setCustomName(Component.literal("✦ Питомец " + p.getName().getString()));
			pet.setCustomNameVisible(true);
		} else {
			pet.setCustomNameVisible(false);
		}
	}

	private static Vec3 petTarget(LocalPlayer p) {
		double yaw = Math.toRadians(p.yBodyRot);
		double side = settings.petLeft.on() ? 1 : -1;
		// вправо/влево от игрока и чуть позади
		double sx = Math.cos(yaw) * 0.95 * side, sz = Math.sin(yaw) * 0.95 * side;
		double bx = Math.sin(yaw) * 0.35, bz = -Math.cos(yaw) * 0.35;
		return new Vec3(p.getX() + sx + bx, p.getY() + p.getBbHeight() * 0.85, p.getZ() + sz + bz);
	}

	public static void removePet() {
		if (pet != null) {
			try {
				if (petLevel != null && !pet.isRemoved()) petLevel.removeEntity(pet.getId(), Entity.RemovalReason.DISCARDED);
			} catch (Throwable ignored) {
			}
		}
		pet = null;
		petType = null;
		petLevel = null;
	}
}
