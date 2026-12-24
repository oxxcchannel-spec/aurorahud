package kz.alish.aurorahud.bots;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** Бот-игрок: настоящая модель и механика игрока (кулдаун, криты, щит, тотемы), управляется BotBrain. */
public final class AuroraBot extends ServerPlayer {
	public final BotBrain brain;
	public final String kit;
	public final FightStats stats = new FightStats();
	/** Бой ведёт Duel: победу он засчитает сам. */
	public boolean duel;
	Vec3 pendingMotion;
	private Vec3 lastPos, moved = Vec3.ZERO;

	public AuroraBot(MinecraftServer server, ServerLevel level, GameProfile profile, Skill skill, String kit, String mode) {
		super(server, level, profile, ClientInformation.createDefault());
		this.kit = kit;
		this.brain = new BotBrain(this, skill, kit, mode);
		this.connection = new BotConnection(server, this);
	}

	/**
	 * У живого игрока падение и скорость считает его клиент. У бота клиента нет — считаем на сервере,
	 * иначе не работают криты, удар булавы с высоты, разгон копья и урон от падения.
	 */
	@Override
	public boolean isClientAuthoritative() {
		return false;
	}

	@Override
	public Vec3 getKnownMovement() {
		return moved == null ? Vec3.ZERO : moved;
	}

	@Override
	public Vec3 getKnownSpeed() {
		return moved == null ? Vec3.ZERO : moved;
	}

	@Override
	public void tick() {
		if (pendingMotion != null) {
			setDeltaMovement(pendingMotion);
			pendingMotion = null;
		}
		if (tickCount % 10 == 0) {
			connection.resetPosition();
			level().getChunkSource().move(this);
		}
		if (isAlive()) brain.tick();
		super.tick();
		doTick();
		stats.track(getHealth() + getAbsorptionAmount());
		Vec3 p = position();
		// телепорт (жемчуг) — это не скорость
		moved = lastPos == null || p.distanceToSqr(lastPos) > 25 ? Vec3.ZERO : p.subtract(lastPos);
		lastPos = p;
	}

	/** Бот повержен — сообщаем датапаку (победа игрока). */
	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (BotManager.DEBUG) System.out.println("DEBUGBOT погиб " + kit + " от " + source.getMsgId() + " y=" + getY() + " высота " + fallDistance);
		if (duel) return;
		ServerPlayer killer = source.getEntity() instanceof ServerPlayer sp ? sp : null;
		if (killer == null && getKillCredit() instanceof ServerPlayer sp2) killer = sp2;
		if (killer != null && !(killer instanceof AuroraBot)) BotManager.function(killer, "event/bot_down");
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		// снаряжение бота не выпадает
	}

	@Override
	protected void dropEquipment(ServerLevel level) {
	}
}
