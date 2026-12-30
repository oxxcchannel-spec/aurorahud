package kz.alish.aurorahud.test;

import kz.alish.aurorahud.gui.MapScreen;
import kz.alish.aurorahud.map.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import java.nio.file.Files;
import java.util.List;

/** Карта по глубине: этажи не должны писаться друг поверх друга. */
public class DepthShots implements FabricClientGameTest {
	private ClientGameTestContext c;
	private int failed;

	private void check(String what, boolean ok) {
		System.out.println("MAPTEST " + (ok ? "ок   " : "ПЛОХО ") + what + "   слой " + c.computeOnClient(mc -> MapDepth.current())
				+ " есть " + c.computeOnClient(mc -> MapStorage.get().layers().toString()));
		if (!ok) failed++;
	}

	private void shot(String name, boolean screen) {
		c.setScreen(() -> screen ? new MapScreen() : null);
		c.waitTicks(25);
		c.takeScreenshot(name);
		c.setScreen(() -> null);
	}

	/** Отпечаток записанного слоя вокруг нуля. */
	private int[] layer(int l) {
		return c.computeOnClient(mc -> {
			int[] out = new int[65 * 65];
			for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) {
				MapRegion r = MapStorage.get().region(l, x >> 9, z >> 9, false);
				out[(x + 32) * 65 + z + 32] = r == null ? 0 : r.info(x & 511, z & 511);
			}
			return out;
		});
	}

	private static int count(int[] a) {
		int n = 0;
		for (int v : a) if (v != 0) n++;
		return n;
	}

	private static int differ(int[] a, int[] b) {
		int n = 0;
		for (int i = 0; i < a.length; i++) if (a[i] != 0 && a[i] != b[i]) n++;
		return n;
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
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(4);
				mc.options.framerateLimit().set(20);
				mc.resizeGui();
			});
			w.getServer().runCommand("gamemode spectator @a");
			// гора с тремя этажами ходов: y 2, 20 и 40
			w.getServer().runOnServer(s -> {
				var lv = s.overworld();
				for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) for (int y = -8; y < 60; y++) {
					boolean a = y >= 2 && y < 6 && (Math.abs(x) < 3 || Math.abs(z) < 3);
					boolean b = y >= 20 && y < 25 && Math.abs(Math.hypot(x, z) - 20) < 4;
					boolean d = y >= 40 && y < 45 && (Math.abs(x - z) < 4 || Math.hypot(x + 15, z - 15) < 9);
					var st = a || b || d ? Blocks.AIR : y == 59 ? Blocks.GRASS_BLOCK : y < 10 ? Blocks.DEEPSLATE : y < 30 ? Blocks.STONE : Blocks.GRANITE;
					if (y == 1 && a && x > 10) st = Blocks.GOLD_BLOCK;
					if (y == 39 && Math.hypot(x + 15, z - 15) < 6) st = Blocks.WATER;
					lv.setBlock(new BlockPos(x, y, z), st.defaultBlockState(), 2);
				}
			});
			w.getServer().runCommand("tp @a 0.5 62 0.5");
			c.waitTicks(120);
			// гора появилась уже после первого прохода — перечитать всё
			c.runOnClient(mc -> MapWorlds.reenter());
			c.waitTicks(160);
			check("на горе — поверхность", c.computeOnClient(mc -> MapDepth.current()) == MapDepth.SURFACE);
			int[] top = layer(MapDepth.SURFACE);
			w.getServer().runCommand("tp @a 0.5 40 0.5");
			c.waitTicks(100);
			int[] l2 = layer(2);
			check("верхний этаж записан", c.computeOnClient(mc -> MapDepth.current()) == 2 && count(l2) > 300);
			shot("d1_floor40", true);
			w.getServer().runCommand("tp @a 20.5 20 0.5");
			c.waitTicks(100);
			int[] l1 = layer(1);
			check("средний этаж записан", c.computeOnClient(mc -> MapDepth.current()) == 1 && count(l1) > 300);
			w.getServer().runCommand("tp @a 0.5 2 0.5");
			c.waitTicks(100);
			int[] l0 = layer(0);
			check("нижний этаж записан", c.computeOnClient(mc -> MapDepth.current()) == 0 && count(l0) > 300);
			shot("d2_floor2", true);
			shot("d3_minimap", false);
			check("верхний этаж не затёрт", differ(l2, layer(2)) == 0);
			check("средний этаж не затёрт", differ(l1, layer(1)) == 0);
			check("поверхность не затёрта (отличий " + differ(top, layer(MapDepth.SURFACE)) + ")", differ(top, layer(MapDepth.SURFACE)) == 0);
			check("этажи разные", differ(l0, l1) > 200 && differ(l1, l2) > 200);

			// настоящий Незер
			w.getServer().runCommand("execute in minecraft:the_nether run tp @a 0.5 40 0.5");
			c.waitTicks(260);
			int[] n40 = layer(2);
			check("Незер, y 40", c.computeOnClient(mc -> MapDepth.current()) == 2 && count(n40) > 500);
			shot("d4_nether40", true);
			w.getServer().runCommand("execute in minecraft:the_nether run tp @a 0.5 85 0.5");
			c.waitTicks(200);
			int[] n85 = layer(5);
			check("Незер, y 85", c.computeOnClient(mc -> MapDepth.current()) == 5 && count(n85) > 500);
			shot("d5_nether85", true);
			w.getServer().runCommand("execute in minecraft:the_nether run tp @a 0.5 130 0.5");
			c.waitTicks(160);
			check("Незер, над крышей", c.computeOnClient(mc -> MapDepth.current()) == MapDepth.SURFACE && count(layer(MapDepth.SURFACE)) > 2000);
			int d = differ(n40, layer(2));
			check("нижний слой Незера цел (отличий " + d + ")", d < 40);

			// Энд
			w.getServer().runCommand("execute in minecraft:the_end run tp @a 0.5 90 0.5");
			c.waitTicks(260);
			check("Энд сверху", c.computeOnClient(mc -> MapDepth.current()) == MapDepth.SURFACE && count(layer(MapDepth.SURFACE)) > 2000);
			w.getServer().runCommand("execute in minecraft:the_end run fill -12 30 -2 12 33 2 air");
			w.getServer().runCommand("execute in minecraft:the_end run tp @a 0.5 30 0.5");
			c.waitTicks(100);
			check("Энд, ход внутри острова", c.computeOnClient(mc -> MapDepth.current()) == 1 && count(layer(1)) > 80);

			// Незер, записанный прошлой версией: все высоты в одном файле
			String id = c.computeOnClient(mc -> MapWorlds.currentId());
			w.getServer().runCommand("execute in minecraft:overworld run tp @a 0.5 62 0.5");
			c.waitTicks(100);
			c.runOnClient(mc -> {
				try {
					var maps = kz.alish.aurorahud.hud.HudManager.get().dataDir().resolve("maps");
					var from = maps.resolve(id);
					var to = maps.resolve("mp_nether.test");
					Files.createDirectories(to.resolve("minecraft_the_nether"));
					Files.copy(from.resolve("palette.json"), to.resolve("palette.json"));
					Files.copy(from.resolve("minecraft_the_nether/y32/r.0.0.bin"), to.resolve("minecraft_the_nether/r.0.0.bin"));
				} catch (java.io.IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
				MapWorlds.forget();
			});
			c.runOnClient(mc -> {
				var e = MapWorlds.all().stream().filter(o -> o.id.equals("mp_nether.test")).findFirst().orElseThrow();
				MapView v = new MapView(e, "minecraft:the_nether");
				mc.gui.setScreen(new MapScreen(v));
			});
			c.waitTicks(40);
			c.takeScreenshot("d6_old_nether");
			check("старый Незер открылся на своём слое", c.computeOnClient(mc -> ((MapScreen) mc.gui.screen()).shownLayer()) == 2);
			var dir = c.computeOnClient(mc -> kz.alish.aurorahud.hud.HudManager.get().dataDir().resolve("maps/mp_nether.test/minecraft_the_nether"));
			System.out.println("MAPTEST старый Незер: " + List.of(dir.toFile().list()));
			check("старый Незер разложен по слоям, исходник сохранён", Files.exists(dir.resolve("y32/r.0.0.bin")) && Files.exists(dir.resolve("old/r.0.0.bin")) && !Files.exists(dir.resolve("r.0.0.bin")));
			c.setScreen(() -> null);
		}
		System.out.println("MAPTEST ИТОГ глубина, ошибок: " + failed);
		if (failed > 0) throw new AssertionError("глубина: " + failed);
	}
}
