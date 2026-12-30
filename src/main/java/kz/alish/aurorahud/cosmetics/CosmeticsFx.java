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
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.DyeColor;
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
	private static CapeImage.Fit lastFit;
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
		return capeSkin(skin, settings.cape.e());
	}

	/** Скин с плащом Aurora (для себя и для других игроков с Aurora). */
	public static PlayerSkin capeSkin(PlayerSkin skin, CosmeticsSettings.Cape c) {
		if (c == null || c == CosmeticsSettings.Cape.NONE) return skin;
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
			if (lastFit != settings.capeFit.e()) {
				if (lastFit != null) CapeImage.recompose(settings.capeFit.e());
				lastFit = settings.capeFit.e();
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
		remoteTrails(mc, level);
	}

	/** След из частиц у других игроков с Aurora. */
	private static void remoteTrails(Minecraft mc, ClientLevel level) {
		if (!settings.showOthers.on()) return;
		ThreadLocalRandom rnd = ThreadLocalRandom.current();
		for (var o : level.players()) {
			if (o == mc.player || o.isInvisible() || o.isSpectator() || o.distanceToSqr(mc.player) > 48 * 48) continue;
			Look l = CosmeticSync.lookFor(o);
			if (l == null || l.trail == CosmeticsSettings.Trail.NONE) continue;
			double dx = o.getX() - o.xo, dz = o.getZ() - o.zo;
			if (dx * dx + dz * dz < 0.0004) continue;
			ParticleOptions opt = l.trail == CosmeticsSettings.Trail.DUST ? dust(l.trailColor, 0.9f) : trailParticle(l.trail, rnd);
			if (opt == null || rnd.nextFloat() > 0.6f) continue;
			level.addParticle(opt, o.getX() + (rnd.nextDouble() - 0.5) * 0.5, o.getY() + 0.1 + rnd.nextDouble() * 0.4,
					o.getZ() + (rnd.nextDouble() - 0.5) * 0.5, 0, 0.01, 0);
		}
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
			case ALLAY -> net.minecraft.world.entity.EntityTypes.ALLAY;
			case BEE -> net.minecraft.world.entity.EntityTypes.BEE;
			case VEX -> net.minecraft.world.entity.EntityTypes.VEX;
			case BAT -> net.minecraft.world.entity.EntityTypes.BAT;
			case PARROT -> net.minecraft.world.entity.EntityTypes.PARROT;
			case PHANTOM -> net.minecraft.world.entity.EntityTypes.PHANTOM;
			case AXOLOTL -> net.minecraft.world.entity.EntityTypes.AXOLOTL;
			case FOX -> net.minecraft.world.entity.EntityTypes.FOX;
			case CAT -> net.minecraft.world.entity.EntityTypes.CAT;
			case WOLF -> net.minecraft.world.entity.EntityTypes.WOLF;
			case SHEEP -> net.minecraft.world.entity.EntityTypes.SHEEP;
			case CHICKEN -> net.minecraft.world.entity.EntityTypes.CHICKEN;
			case RABBIT -> net.minecraft.world.entity.EntityTypes.RABBIT;
			case FROG -> net.minecraft.world.entity.EntityTypes.FROG;
			case SLIME -> net.minecraft.world.entity.EntityTypes.SLIME;
			case SNOW_GOLEM -> net.minecraft.world.entity.EntityTypes.SNOW_GOLEM;
			case HAPPY_GHAST -> net.minecraft.world.entity.EntityTypes.HAPPY_GHAST;
			case SPIRIT, CUBE_SLIME, DRAGON, GHOST -> net.minecraft.world.entity.EntityTypes.ARMOR_STAND; // невидимая подставка только для имени
			default -> null;
		};
	}

	/** Имя питомца: один цвет, градиент, радуга или &-коды. */
	public static Component petName(String raw) {
		CosmeticsSettings s = settings;
		String name = raw == null || raw.isBlank() ? "Питомец" : raw;
		boolean bold = s.petNameBold.on();
		switch (s.petNameStyle.e()) {
			case CODES -> {
				return Component.literal((bold ? "§l" : "") + name.replace('&', '§'));
			}
			case SOLID -> {
				MutableComponent c = Component.literal(name).withColor(s.petNameColor.c() & 0xFFFFFF);
				return bold ? c.withStyle(ChatFormatting.BOLD) : c;
			}
			default -> {
				MutableComponent out = Component.empty();
				int n = name.codePointCount(0, name.length());
				int i = 0;
				for (int off = 0; off < name.length(); ) {
					int cp = name.codePointAt(off);
					float k = n <= 1 ? 0 : i / (float) (n - 1);
					int rgb;
					if (s.petNameStyle.is(CosmeticsSettings.NameStyle.RAINBOW)) {
						rgb = Colors.hsv((k * 0.8f + tick * 0.01f) % 1f, 0.6f, 1f);
					} else {
						rgb = Colors.lerp(s.petNameColor.c(), s.petNameColor2.c(), k) & 0xFFFFFF;
					}
					MutableComponent ch = Component.literal(new String(Character.toChars(cp))).withColor(rgb);
					if (bold) ch = ch.withStyle(ChatFormatting.BOLD);
					out.append(ch);
					off += Character.charCount(cp);
					i++;
				}
				return out;
			}
		}
	}

	/** Цвет контура свечения питомца или -1. */
	public static int petGlowColor(Entity e) {
		if (e == null || e != pet || settings == null || !settings.petGlow.on()) return -1;
		return settings.petGlowColor.c() & 0xFFFFFF;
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
			e.setPermanentlyInvulnerable(true);
			if (e instanceof Mob m) m.setNoAi(true);
			if (want.voxel()) e.setInvisible(true);
			lastSize = -1;
			Vec3 t = petTarget(p);
			e.setPos(t.x, t.y, t.z);
			level.addEntity(e);
			pet = e;
			petType = want;
			petLevel = level;
		}
		if (want.voxel()) {
			updateVoxel(p);
			return;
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
		if (settings.petShowName.on()) {
			pet.setCustomName(petName(settings.petName.s()));
			pet.setCustomNameVisible(true);
		} else {
			pet.setCustomNameVisible(false);
		}
		applyLook();
	}

	// ---- питомец из кубиков ----
	private static Vec3 voxelPrev, voxelCur;
	private static float voxelYawPrev, voxelYawCur;

	public static boolean voxelPetActive() {
		return pet != null && petType != null && petType.voxel() && voxelCur != null;
	}

	public static CosmeticsSettings.Pet voxelType() {
		return petType;
	}

	public static Vec3 voxelPos(float pt) {
		if (voxelPrev == null) return voxelCur;
		return voxelPrev.lerp(voxelCur, pt);
	}

	public static float voxelYaw(float pt) {
		return net.minecraft.util.Mth.rotLerp(pt, voxelYawPrev, voxelYawCur);
	}

	/** Верх модели (в блоках, при размере 1) — чтобы имя висело над ней. */
	private static float modelTop(CosmeticsSettings.Pet t) {
		return switch (t) {
			case CUBE_SLIME -> 0.52f;
			case DRAGON -> 0.5f;
			case GHOST -> 0.56f;
			default -> 0.55f;
		};
	}

	private static void updateVoxel(LocalPlayer p) {
		double yaw = Math.toRadians(p.yBodyRot);
		double side = settings.petLeft.on() ? 1 : -1;
		double d = settings.petDistance.f();
		double sx = Math.cos(yaw) * d * side * p.getScale(), sz = Math.sin(yaw) * d * side * p.getScale();
		double bx = Math.sin(yaw) * 0.45, bz = -Math.cos(yaw) * 0.45;
		float size = settings.petSize.f() * 1.6f;
		Vec3 target = new Vec3(p.getX() + sx + bx, p.getY() + p.getBbHeight() * 0.62 + Math.sin(tick * 0.12) * 0.05, p.getZ() + sz + bz);
		if (voxelCur == null || voxelCur.distanceToSqr(target) > 64) {
			voxelCur = target;
			voxelPrev = target;
		}
		voxelPrev = voxelCur;
		voxelCur = voxelCur.add(target.subtract(voxelCur).scale(0.25));
		voxelYawPrev = voxelYawCur;
		voxelYawCur = p.getYRot();
		// подставка с именем — над моделью
		double standY = voxelCur.y + modelTop(petType) * size + 0.12 - 2.475;
		pet.xo = pet.getX();
		pet.yo = pet.getY();
		pet.zo = pet.getZ();
		pet.setPos(voxelCur.x, standY, voxelCur.z);
		pet.setInvisible(true);
		if (settings.petShowName.on()) {
			pet.setCustomName(petName(settings.petName.s()));
			pet.setCustomNameVisible(true);
		} else {
			pet.setCustomNameVisible(false);
		}
	}

	private static float lastSize = -1;
	private static boolean lastBaby;
	private static CosmeticsSettings.WoolColor lastWool;

	/** Размер, детёныш, цвет шерсти — применяем только при изменении. */
	private static void applyLook() {
		float size = settings.petSize.f();
		if (pet instanceof LivingEntity le && size != lastSize && petType != null && !petType.voxel()) {
			try {
				var attr = le.getAttribute(Attributes.SCALE);
				if (attr != null) attr.setBaseValue(size);
			} catch (Throwable ignored) {
			}
			lastSize = size;
		}
		boolean baby = settings.petBaby.on();
		if (pet instanceof AgeableMob am && (baby != lastBaby || am.isBaby() != baby)) {
			am.setBaby(baby);
			lastBaby = baby;
		}
		if (pet instanceof Sheep sh && settings.petWool.e() != lastWool) {
			sh.setColor(DyeColor.valueOf(settings.petWool.e().name()));
			lastWool = settings.petWool.e();
		}
	}

	private static Vec3 petTarget(LocalPlayer p) {
		double yaw = Math.toRadians(p.yBodyRot);
		double side = settings.petLeft.on() ? 1 : -1;
		double d = settings.petDistance.f();
		// сбоку от игрока, чуть позади и на уровне головы
		double sx = Math.cos(yaw) * d * side * p.getScale(), sz = Math.sin(yaw) * d * side * p.getScale();
		double bx = Math.sin(yaw) * 0.45, bz = -Math.cos(yaw) * 0.45;
		float h = pet == null ? 0.5f : pet.getBbHeight();
		return new Vec3(p.getX() + sx + bx, p.getY() + p.getBbHeight() + 0.1 - h * 0.5, p.getZ() + sz + bz);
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
		voxelCur = null;
		voxelPrev = null;
	}
}
