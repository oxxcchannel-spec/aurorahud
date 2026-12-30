package kz.alish.aurorahud.test;

import kz.alish.aurorahud.gui.MapScreen;
import kz.alish.aurorahud.gui.MapWorldsScreen;
import kz.alish.aurorahud.map.MapWorlds;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Карта: миры одного адреса не должны писаться друг поверх друга. */
public class MapShots implements FabricClientGameTest {
	private ClientGameTestContext c;
	private TestSingleplayerContext w;
	private int failed;

	/** Холмы: у каждого номера мира свои. */
	private void terrain(int n) {
		c.runOnClient(mc -> kz.alish.aurorahud.map.MapScanner.settings.enabled.set(false));
		w.getServer().runOnServer(s -> {
			var lv = s.overworld();
			BlockState[] top = {Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.SAND.defaultBlockState(), Blocks.RED_TERRACOTTA.defaultBlockState()};
			for (int x = -56; x < 56; x++) for (int z = -56; z < 56; z++) {
				int h = (int) (6 + 4 * Math.sin((x + n * 37) / (5.0 + n)) + 4 * Math.cos((z - n * 53) / (6.0 - n)));
				for (int y = 0; y < 16; y++) {
					BlockState b = y > h ? Blocks.AIR.defaultBlockState() : top[n - 1];
					BlockPos p = new BlockPos(x, -59 + y, z);
					if (lv.getBlockState(p) != b) lv.setBlock(p, b, 2);
				}
			}
			s.getPlayerList().getPlayers().getFirst().teleportTo(0.5, -30, 0.5);
		});
		c.waitTicks(60);
	}

	private String join(String server, long seed, int ticks) {
		c.runOnClient(mc -> {
			MapWorlds.debugServer = server;
			MapWorlds.debugSeed = seed;
			MapWorlds.reenter();
			kz.alish.aurorahud.map.MapScanner.settings.enabled.set(true);
		});
		c.waitTicks(ticks);
		return c.computeOnClient(mc -> MapWorlds.currentId());
	}

	private void check(String what, boolean ok) {
		System.out.println("MAPTEST " + (ok ? "ок   " : "ПЛОХО ") + what + "   карт: " + c.computeOnClient(mc -> MapWorlds.all().size()));
		if (!ok) failed++;
	}

	private void shot(String name, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> s) {
		c.setScreen(s);
		c.waitTicks(25);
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
		String first;
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			this.w = w;
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(4);
				mc.options.framerateLimit().set(20);
				mc.resizeGui();
			});
			w.getServer().runCommand("gamemode spectator @a");
			first = c.computeOnClient(mc -> MapWorlds.currentId());
			terrain(1);
			String a = join("play.test", 11, 160);
			c.runOnClient(mc -> kz.alish.aurorahud.map.Waypoints.get().add(new kz.alish.aurorahud.map.Waypoint("База", 5, 70, 5, 0xFFB388FF, "minecraft:overworld")));
			shot("m1_first", MapScreen::new);
			c.setScreen(() -> null);
			terrain(2);
			String b = join("play.test", 22, 160);
			check("другое зерно и рельеф — новая карта", !b.equals(a));
			check("метки первого мира не попали во второй", c.computeOnClient(mc -> kz.alish.aurorahud.map.Waypoints.get().all().isEmpty()));
			shot("m2_second", MapScreen::new);
			c.setScreen(() -> null);
			terrain(1);
			check("вернулся по зерну в первый", join("play.test", 11, 160).equals(a));
			check("метка на месте", c.computeOnClient(mc -> kz.alish.aurorahud.map.Waypoints.get().all().size() == 1));
			check("новое зерно, знакомый рельеф — первый мир", join("play.test", 33, 200).equals(a));
			terrain(2);
			check("зерно первого, рельеф второго — второй мир", join("play.test", 11, 260).equals(b));
			terrain(3);
			String d = join("play.test", 11, 260);
			check("зерно первого, рельеф незнакомый — третий мир", !d.equals(a) && !d.equals(b));
			terrain(1);
			check("первая карта не испорчена", join("play.test", 33, 200).equals(a));
			check("метка первой карты цела", c.computeOnClient(mc -> kz.alish.aurorahud.map.Waypoints.get().all().size() == 1));
			// карта прошлой версии для этого адреса
			c.runOnClient(mc -> {
				MapWorlds.reenter();
				var maps = kz.alish.aurorahud.hud.HudManager.get().dataDir().resolve("maps");
				try (var st = java.nio.file.Files.walk(maps.resolve(a))) {
					for (var q : st.toList()) {
						var to = maps.resolve("mp_old.test").resolve(maps.resolve(a).relativize(q).toString());
						if (java.nio.file.Files.isDirectory(q)) java.nio.file.Files.createDirectories(to);
						else java.nio.file.Files.copy(q, to);
					}
				} catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
				MapWorlds.forget();
			});
			String o = join("old.test", 77, 220);
			check("старая карта узнана по рельефу, метка перенесена", !o.equals("mp_old.test") && c.computeOnClient(mc -> kz.alish.aurorahud.map.Waypoints.get().all().size() == 1));
			check("старая карта осталась архивом", c.computeOnClient(mc -> MapWorlds.all().stream().anyMatch(e -> e.id.equals("mp_old.test") && e.legacy)));
			terrain(3);
			join("old.test", 78, 220);
			check("чужой мир старую карту не получил", c.computeOnClient(mc -> kz.alish.aurorahud.map.Waypoints.get().all().isEmpty()));
			shot("m5_banner", MapScreen::new);
			c.setScreen(() -> null);
			terrain(1);
			check("другой адрес с тем же зерном и рельефом — своя карта", !join("other.test", 11, 160).equals(a));
			check("в списке нет пустых карт", c.computeOnClient(mc -> MapWorlds.all().stream().noneMatch(e -> e != MapWorlds.live() && MapWorlds.dimensions(e).isEmpty())));
			c.runOnClient(mc -> mc.gui.setScreen(new MapWorldsScreen(v -> mc.gui.setScreen(new MapScreen(v)))));
			c.waitTicks(20);
			c.takeScreenshot("m3_worlds");
			var eb = c.computeOnClient(mc -> MapWorlds.all().stream().filter(e -> e.id.equals(b)).findFirst().orElseThrow());
			c.runOnClient(mc -> mc.gui.setScreen(new MapScreen(new kz.alish.aurorahud.map.MapView(eb, "minecraft:overworld"))));
			c.waitTicks(25);
			c.takeScreenshot("m4_view");
			// старая карта прошлых версий с этим же адресом
			c.setScreen(() -> null);
			c.runOnClient(mc -> MapWorlds.reenter());
			c.waitTicks(20);
			c.runOnClient(mc -> MapWorlds.debugServer = null);
		}
		c.getInput().resizeWindow(320, 240);
		c.runOnClient(mc -> {
			mc.options.renderDistance().set(2);
			mc.options.framerateLimit().set(10);
		});
		c.waitTicks(20);
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			this.w = w;
			c.waitTicks(100);
			String second = c.computeOnClient(mc -> MapWorlds.currentId());
			check("два мира с одинаковым названием — разные карты", !second.equals(first));
		}
		System.out.println("MAPTEST ИТОГ ошибок: " + failed);
		if (failed > 0) throw new AssertionError("карта: " + failed);
	}
}
