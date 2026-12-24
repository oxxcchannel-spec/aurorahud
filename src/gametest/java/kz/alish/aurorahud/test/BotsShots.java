package kz.alish.aurorahud.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Карта тренера в настоящей игре: стройка, виды арен, раунды с живым игроком, окна меню. */
public class BotsShots implements FabricClientGameTest {
	private static void copy(Path from, Path to) {
		try (var st = Files.walk(from)) {
			for (Path p : st.toList()) {
				Path q = to.resolve(from.relativize(p).toString());
				if (Files.isDirectory(p)) Files.createDirectories(q);
				else Files.copy(p, q);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private TestSingleplayerContext w;
	private ClientGameTestContext c;

	private void cmd(String s) {
		w.getServer().runCommand(s);
	}

	private void me(String s) {
		cmd("execute as @a at @s run " + s);
	}

	private void view(String name, String tp) {
		cmd("gamemode spectator @a");
		cmd("tp @a " + tp);
		c.waitTicks(70);
		c.takeScreenshot(name);
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		this.c = c;
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(2);
			mc.options.simulationDistance().set(5);
			mc.options.framerateLimit().set(10);
		});
		c.getInput().resizeWindow(320, 240);
		c.waitTicks(20);
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).adjustSettings(s -> {
			s.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			s.setAllowCommands(true);
		}).create()) {
			this.w = w;
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(6);
				mc.options.framerateLimit().set(20);
				mc.resizeDisplay();
			});
			Path dp = w.getServer().computeOnServer(s -> s.getWorldPath(LevelResource.DATAPACK_DIR));
			copy(Path.of(System.getenv("AURORA_PACK")), dp.resolve("aurora_pvp"));
			cmd("reload");
			c.waitTicks(400);
			c.takeScreenshot("p01_lobby");
			me("tp @s 0 101 5 90 0");
			c.waitTicks(30);
			c.takeScreenshot("p02_lobby_west");
			view("p03_lobby_out", "-26 116 -24 -45 32");
			view("p04_arena", "-26 118 34 -45 32");
			view("p05_crystal", "-82 116 -24 -45 32");
			view("p06_mace", "82 118 82 135 30");
			view("p07_joust", "-84 116 84 -135 30");
			view("p08_uhc", "-26 122 150 -135 35");
			view("p09_bow", "0 112 -42 180 25");
			view("p10_dummies", "44 110 14 -130 25");
			cmd("gamemode survival @a");
			me("function pvp:tp/lobby");
			me("aurorabot duel sword easy duel 1 1");
			c.waitTicks(35);
			c.takeScreenshot("p11_countdown");
			c.waitTicks(110);
			c.takeScreenshot("p12_fight");
			for (int i = 0; i < 80; i++) {
				c.waitTicks(10);
				boolean over = w.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getHealth() >= 19.9f);
				if (over && i > 8) break;
			}
			c.waitTicks(8);
			c.takeScreenshot("p13_lose");
			c.waitTicks(90);
			for (String k : new String[]{"mace", "crystal", "spear", "uhc", "nethpot"}) {
				me("aurorabot duel " + k + " hard duel 1 1");
				cmd("effect give @a minecraft:resistance infinite 4 true");
				c.waitTicks(130);
				c.takeScreenshot("p2_" + k + "_a");
				c.waitTicks(70);
				c.takeScreenshot("p2_" + k + "_b");
				cmd("aurorabot report");
				if (k.equals("spear")) {
					cmd("kill @e[tag=pvp_duel]");
					c.waitTicks(20);
					c.takeScreenshot("p14_win");
				}
				cmd("effect clear @a minecraft:resistance");
			}
			me("aurorabot duel boxing master duel 1 1");
			c.waitTicks(500);
			c.takeScreenshot("p15_boxing");
			cmd("aurorabot report");
			c.waitTicks(1300);
			c.takeScreenshot("p16_boxing_end");
			me("aurorabot duel mace hard shield 1 1");
			c.waitTicks(130);
			c.takeScreenshot("p17_shield");
			me("aurorabot leave");
			c.waitTicks(20);
			me("dialog show @s pvp:bots");
			c.waitTicks(20);
			c.takeScreenshot("p18_menu");
			c.setScreen(() -> null);
			me("dialog show @s pvp:setup");
			c.waitTicks(20);
			c.takeScreenshot("p19_setup");
			c.setScreen(() -> null);
			me("function pvp:pbot/ffa");
			c.waitTicks(160);
			c.takeScreenshot("p20_ffa");
			cmd("aurorabot report");
		}
	}
}
