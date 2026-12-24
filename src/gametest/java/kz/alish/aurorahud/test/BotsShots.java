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
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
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
			if (!MENU_ONLY) fights();
			save = w.getWorldSave();
		}
		menus(save);
	}

	private static final boolean MENU_ONLY = false;

	private void fights() {
			me("tp @s 0 101 5 90 0");
			c.waitTicks(30);
			c.takeScreenshot("p02_lobby_west");
			view("p03_lobby_out", "-26 116 -24 -45 32");
			view("p04_arena", "-26 118 34 -45 32");
			view("p06_mace", "82 118 82 135 30");
			cmd("gamemode survival @a");
			me("function pvp:tp/lobby");
			me("aurorabot duel sword master duel 1 2");
			c.waitTicks(35);
			c.takeScreenshot("p11_countdown");
			for (int i = 0; i < 90; i++) {
				c.waitTicks(10);
				boolean over = w.getServer().computeOnServer(sv -> java.nio.file.Files.exists(sv.getWorldPath(LevelResource.ROOT).resolve("aurora_duels.json")));
				if (i == 8) c.takeScreenshot("p12_fight");
				if (over) break;
			}
			c.waitTicks(8);
			c.takeScreenshot("p13_lose");
			c.waitTicks(120);
			c.takeScreenshot("p13_round2");
			for (String k : new String[]{"mace", "spear"}) {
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
			c.waitTicks(200);
			c.takeScreenshot("p15_boxing");
			cmd("aurorabot report");
			c.waitTicks(20);
			c.takeScreenshot("p16_boxing_end");
			me("aurorabot duel mace hard shield 1 1");
			c.waitTicks(130);
			c.takeScreenshot("p17_shield");
			me("aurorabot leave");
			c.waitTicks(20);
	}

	private void menus(net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save) {
		c.getInput().resizeWindow(320, 240);
		c.runOnClient(mc -> {
			mc.options.renderDistance().set(2);
			mc.options.framerateLimit().set(10);
		});
		c.waitTicks(20);
		// окна меню игра читает только при входе в мир
		try (TestSingleplayerContext w = save.open()) {
			this.w = w;
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(5);
				mc.options.framerateLimit().set(20);
				mc.resizeDisplay();
			});
			c.waitTicks(60);
			c.takeScreenshot("p30_reopen");
			for (String d : new String[]{"menu", "bots", "setup", "kits"}) {
				me("dialog show @s pvp:" + d);
				c.waitTicks(20);
				c.takeScreenshot("p31_" + d);
				if (d.equals("setup")) {
					c.getInput().setCursorPos(682, 498);
					c.waitTicks(3);
					c.getInput().pressMouse(0);
					c.waitTicks(100);
					c.takeScreenshot("p32_from_menu");
					me("aurorabot leave");
				} else c.setScreen(() -> null);
				c.waitTicks(10);
			}
			me("function pvp:wave/start");
			c.waitTicks(260);
			cmd("aurorabot report");
			c.takeScreenshot("p34_wave");
			me("function pvp:wave/stop");
			c.waitTicks(10);
			cmd("aurorabot count");
			cmd("scoreboard players get kills pvp.side");
			me("function pvp:tp/uhc");
			c.waitTicks(40);
			c.takeScreenshot("p35_uhc");
			me("tp @s -60 101 5 0 0");
			c.waitTicks(40);
			c.takeScreenshot("p33_signs");
		}
	}
}
