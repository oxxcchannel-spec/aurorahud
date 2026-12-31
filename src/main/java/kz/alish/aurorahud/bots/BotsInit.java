package kz.alish.aurorahud.bots;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Серверная часть Aurora: боты-игроки и редактор наборов (работает в одиночной игре и на LAN). */
public final class BotsInit implements ModInitializer {
	/** Боты и наборы — хозяину мира и операторам. Гостям LAN — только на карте для тренировок, иначе в выживании можно взять вещи даром. */
	private static boolean allowed(net.minecraft.commands.CommandSourceStack s) {
		if (!(s.getEntity() instanceof ServerPlayer p)) return true;
		var srv = s.getServer();
		return srv.isSingleplayerOwner(p.nameAndId()) || srv.getPlayerList().isOp(p.nameAndId())
				|| srv.getPackRepository().getSelectedIds().stream().anyMatch(i -> i.contains("aurora_pvp"));
	}

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> {
			dispatcher.register(Commands.literal("aurorabot").requires(BotsInit::allowed)
					.then(Commands.literal("spawn")
							.then(Commands.argument("kit", StringArgumentType.word())
									.executes(c -> spawn(c, "normal", "duel", 1))
									.then(Commands.argument("difficulty", StringArgumentType.word())
											.executes(c -> spawn(c, StringArgumentType.getString(c, "difficulty"), "duel", 1))
											.then(Commands.argument("mode", StringArgumentType.word())
													.executes(c -> spawn(c, StringArgumentType.getString(c, "difficulty"), StringArgumentType.getString(c, "mode"), 1))
													.then(Commands.argument("count", IntegerArgumentType.integer(1, 8))
															.executes(c -> spawn(c, StringArgumentType.getString(c, "difficulty"),
																	StringArgumentType.getString(c, "mode"), IntegerArgumentType.getInteger(c, "count"))))))))
					.then(Commands.literal("duel")
							.then(Commands.argument("kit", StringArgumentType.word())
									.then(Commands.argument("difficulty", StringArgumentType.word())
											.executes(c -> duel(c, "duel", 1, 3))
											.then(Commands.argument("style", StringArgumentType.word())
													.then(Commands.argument("count", IntegerArgumentType.integer(1, 4))
															.then(Commands.argument("rounds", IntegerArgumentType.integer(1, 10))
																	.executes(c -> duel(c, StringArgumentType.getString(c, "style"), IntegerArgumentType.getInteger(c, "count"),
																			IntegerArgumentType.getInteger(c, "rounds")))))))))
					.then(Commands.literal("rematch").executes(c -> rematch(c, 0)))
					.then(Commands.literal("harder").executes(c -> rematch(c, 1)))
					.then(Commands.literal("easier").executes(c -> rematch(c, -1)))
					.then(Commands.literal("leave").executes(c -> {
						if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
						BotManager.function(p, "tp/lobby");
						return 1;
					}))
					.then(Commands.literal("score").executes(c -> {
						if (c.getSource().getEntity() instanceof ServerPlayer p) DuelManager.scoreboard(p);
						return 1;
					}))
					.then(Commands.literal("report").executes(BotsInit::report))
					.then(Commands.literal("clear").executes(c -> {
						DuelManager.stopAll();
						int n = BotManager.clear();
						if (n > 0) c.getSource().sendSuccess(() -> Component.literal("Убрано ботов: " + n), false);
						return n;
					}).then(Commands.literal("silent").executes(c -> {
						DuelManager.stopAll();
						BotManager.clear();
						return 1;
					})))
					.then(Commands.literal("count").executes(c -> BotManager.count())));

			dispatcher.register(Commands.literal("aurorakit").requires(BotsInit::allowed)
					.then(Commands.literal("apply").then(Commands.argument("kit", StringArgumentType.word()).executes(c -> {
						if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
						return KitLayouts.apply(p, StringArgumentType.getString(c, "kit")) ? 1 : 0;
					})))
					.then(Commands.literal("save").executes(c -> saveLayout(c, null))
							.then(Commands.argument("kit", StringArgumentType.word()).executes(c -> saveLayout(c, StringArgumentType.getString(c, "kit")))))
					.then(Commands.literal("reset").executes(c -> {
						if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
						String k = KitLayouts.last(p);
						boolean ok = k != null && KitLayouts.reset(p, k);
						c.getSource().sendSuccess(() -> Component.literal(ok ? "Раскладка набора сброшена" : "Своей раскладки у этого набора нет"), false);
						return ok ? 1 : 0;
					})));
		});
		DuelManager.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			DuelManager.tick();
			BotManager.tick(server);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> BotManager.onJoin(handler.player));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			DuelManager.stopAll();
			BotManager.clear();
		});
	}

	private static int saveLayout(CommandContext<CommandSourceStack> c, String kit) {
		if (!(c.getSource().getEntity() instanceof ServerPlayer p)) return 0;
		String k = kit != null ? kit : KitLayouts.last(p);
		if (k == null) {
			c.getSource().sendFailure(Component.literal("Сначала возьми набор, разложи предметы и снова нажми «Сохранить раскладку»"));
			return 0;
		}
		KitLayouts.save(p, k);
		c.getSource().sendSuccess(() -> Component.literal("Раскладка набора «" + k + "» сохранена — дальше он будет выдаваться так"), false);
		return 1;
	}

	private static int duel(CommandContext<CommandSourceStack> c, String style, int count, int rounds) {
		if (!(c.getSource().getEntity() instanceof ServerPlayer p) || p instanceof AuroraBot) return 0;
		DuelManager.start(p, StringArgumentType.getString(c, "kit"), StringArgumentType.getString(c, "difficulty"), style, count, rounds);
		return 1;
	}

	private static int rematch(CommandContext<CommandSourceStack> c, int step) {
		return c.getSource().getEntity() instanceof ServerPlayer p && DuelManager.rematch(p, step) ? 1 : 0;
	}

	/** Что боты успели сделать — для проверки и настройки. */
	private static int report(CommandContext<CommandSourceStack> c) {
		for (AuroraBot b : BotManager.BOTS) {
			FightStats s = b.stats;
			c.getSource().sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT, "BOT %s %s ур %.1f хп %.1f удары %d криты %d потерял %.0f худший %.1f комбо %d тотемы %d щит %d сейчас: %s @%.0f %.0f %.0f цель %.1f | %s",
					b.getGameProfile().name(), b.kit, b.brain.skill().level, b.getHealth(), s.hits, s.crits, s.taken, s.worst, s.bestCombo, s.pops, s.blocked, b.brain.doing(), b.getX(), b.getY(), b.getZ(), b.brain.dist, s.acts)), false);
		}
		return BotManager.BOTS.size();
	}

	private static int spawn(CommandContext<CommandSourceStack> c, String diff, String mode, int count) {
		CommandSourceStack src = c.getSource();
		String kit = StringArgumentType.getString(c, "kit");
		Vec3 pos = src.getPosition();
		Vec2 rot = src.getRotation();
		List<String> tags = new ArrayList<>();
		if (mode.equals("wave")) tags.add("pvp_wave");
		for (int i = 0; i < count; i++) {
			double ox = count == 1 ? 0 : (i - (count - 1) / 2.0) * 2.5;
			BotManager.spawn(src.getLevel(), pos.add(ox, 0, 0), rot.y, kit, Skill.parse(diff), mode, tags);
		}
		return count;
	}
}
