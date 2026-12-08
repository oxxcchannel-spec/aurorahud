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
	Vec3 pendingMotion;

	public AuroraBot(MinecraftServer server, ServerLevel level, GameProfile profile, Difficulty diff, String kit, boolean ffa) {
		super(server, level, profile, ClientInformation.createDefault());
		this.kit = kit;
		this.brain = new BotBrain(this, diff, kit, ffa);
		this.connection = new BotConnection(server, this);
	}

	@Override
	public void tick() {
		if (pendingMotion != null) {
			setDeltaMovement(pendingMotion);
			pendingMotion = null;
		}
		if (isAlive()) brain.tick();
		super.tick();
		doTick();
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		// снаряжение бота не выпадает
	}

	@Override
	protected void dropEquipment(ServerLevel level) {
	}
}
