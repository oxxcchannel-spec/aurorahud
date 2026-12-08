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
	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, reg, env) -> {
			dispatcher.register(Commands.literal("aurorabot")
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
					.then(Commands.literal("clear").executes(c -> {
						int n = BotManager.clear();
						if (n > 0) c.getSource().sendSuccess(() -> Component.literal("Убрано ботов: " + n), false);
						return n;
					}).then(Commands.literal("silent").executes(c -> {
						BotManager.clear();
						return 1;
					})))
					.then(Commands.literal("count").executes(c -> BotManager.count())));

			dispatcher.register(Commands.literal("aurorakit")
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
		ServerTickEvents.END_SERVER_TICK.register(BotManager::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> BotManager.onJoin(handler.player));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> BotManager.clear());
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

	private static int spawn(CommandContext<CommandSourceStack> c, String diff, String mode, int count) {
		CommandSourceStack src = c.getSource();
		String kit = StringArgumentType.getString(c, "kit");
		Vec3 pos = src.getPosition();
		Vec2 rot = src.getRotation();
		List<String> tags = new ArrayList<>();
		if (mode.equals("wave")) tags.add("pvp_wave");
		for (int i = 0; i < count; i++) {
			double ox = count == 1 ? 0 : (i - (count - 1) / 2.0) * 2.5;
			BotManager.spawn(src.getLevel(), pos.add(ox, 0, 0), rot.y, kit, Difficulty.parse(diff), mode, tags);
		}
		return count;
	}
}
