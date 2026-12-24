package kz.alish.aurorahud.bots;

import com.mojang.authlib.GameProfile;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

/** Появление, учёт и уборка ботов-игроков. */
public final class BotManager {
	/** -Daurora.botdebug=true: писать в лог, отчего погиб бот. */
	static final boolean DEBUG = Boolean.getBoolean("aurora.botdebug");
	static final List<AuroraBot> BOTS = new CopyOnWriteArrayList<>();
	private static final String[] NAMES = {"Stormy", "CritKing", "ShieldMain", "PotGod", "AxeEnjoyer", "Ghost_W", "Tapper", "ComboLord",
			"Sk1lledBot", "NoDelay", "Strafer", "Kirill_PvP", "Dimas_228", "Arsen_Top", "TotemPopper", "PearlMan", "Sanya_GG", "Nurik_KZ",
			"Daulet_PvP", "Temirlan_X", "Aibek_W", "VortexBot", "Hitreg", "RodMaster", "Clutch", "ZeroPing", "Lag_Switch", "Bl1tz"};

	private BotManager() {
	}

	private static String name() {
		for (int i = 0; i < 20; i++) {
			String n = NAMES[ThreadLocalRandom.current().nextInt(NAMES.length)];
			boolean used = false;
			for (AuroraBot b : BOTS) if (b.getGameProfile().name().equals(n)) used = true;
			if (!used) return n;
		}
		return "Bot_" + ThreadLocalRandom.current().nextInt(1000, 9999);
	}

	public static AuroraBot spawn(ServerLevel level, Vec3 pos, float yaw, String kit, Skill skill, String mode, List<String> tags) {
		MinecraftServer server = level.getServer();
		GameProfile gp = new GameProfile(UUID.randomUUID(), name());
		AuroraBot bot = new AuroraBot(server, level, gp, skill, kit, mode);
		bot.setGameMode(GameType.SURVIVAL);
		bot.snapTo(pos.x, pos.y, pos.z, yaw, 0f);
		bot.setYHeadRot(yaw);
		bot.addTag("pvp_pbot");
		for (String t : tags) bot.addTag(t);
		server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(bot)));
		level.addNewPlayer(bot);
		BOTS.add(bot);
		// набор выдаёт датапак тренировочного мира (если он есть)
		function(bot, "kit/" + kit);
		bot.setHealth(bot.getMaxHealth());
		return bot;
	}

	/** Выполнить функцию датапака тренировки от имени игрока. */
	static void function(ServerPlayer p, String name) {
		MinecraftServer server = p.level().getServer();
		var src = server.createCommandSourceStack().withEntity(p).withPosition(p.position()).withLevel(p.level()).withSuppressedOutput();
		server.getCommands().performPrefixedCommand(src, "function pvp:" + name);
	}

	public static void remove(AuroraBot bot) {
		BOTS.remove(bot);
		MinecraftServer server = bot.level().getServer();
		if (!bot.isRemoved()) bot.level().removePlayerImmediately(bot, Entity.RemovalReason.DISCARDED);
		server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(bot.getUUID())));
	}

	public static int clear() {
		int n = BOTS.size();
		for (AuroraBot b : new ArrayList<>(BOTS)) remove(b);
		return n;
	}

	public static int count() {
		int n = 0;
		for (AuroraBot b : BOTS) if (b.isAlive()) n++;
		return n;
	}

	/** Убрать погибших (игрок удаляется из мира через 20 тиков после смерти). */
	public static void tick(MinecraftServer server) {
		for (AuroraBot b : BOTS) {
			if (DEBUG && b.getY() < 20) System.out.println("DEBUGBOT упал " + b.kit + " " + b.position() + " " + b.stats.acts);
			if (b.isRemoved() || b.deathTime >= 19 || b.getY() < 20) remove(b);
		}
	}

	/** Новому игроку (LAN) — сведения о ботах, иначе клиент их не нарисует. */
	public static void onJoin(ServerPlayer p) {
		if (BOTS.isEmpty() || p instanceof AuroraBot) return;
		p.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(new ArrayList<>(BOTS)));
	}
}
