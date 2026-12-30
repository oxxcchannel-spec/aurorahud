package kz.alish.aurorahud.test;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.gui.*;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.map.*;
import kz.alish.aurorahud.perf.FpsCheck;
import kz.alish.aurorahud.stream.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.nio.file.Files;
import java.util.List;

/** Моменты, режим съёмки, профили, путь, след и проверка FPS. */
public class StreamShots implements FabricClientGameTest {
	private ClientGameTestContext c;
	private int failed;

	private void check(String what, boolean ok) {
		System.out.println("MAPTEST " + (ok ? "ок   " : "ПЛОХО ") + what);
		if (!ok) failed++;
	}

	private static String marks() {
		try (var s = Files.list(Moments.folder())) {
			StringBuilder b = new StringBuilder();
			for (var f : s.toList()) b.append(Files.readString(f));
			return b.toString();
		} catch (Exception e) {
			return "";
		}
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
				MapScanner.settings.trailWorld.set(true);
			});
			w.getServer().runCommand("gamemode creative @a");
			// след: несколько точек и метка вдали
			int[][] path = {{0, 0}, {6, 4}, {12, 6}, {18, 2}, {24, -6}, {28, -14}, {26, -22}, {18, -26}, {10, -24}, {4, -18}};
			for (int[] p : path) {
				w.getServer().runCommand("tp @a " + p[0] + ".5 -60 " + p[1] + ".5 0 10");
				c.waitTicks(4);
			}
			check("след записан", c.computeOnClient(mc -> Trail.size()) >= 9);
			c.runOnClient(mc -> {
				var wp = new Waypoint("База", 300, -50, 160, 0xFFFFD36E, "minecraft:overworld");
				Waypoints.get().add(wp);
				Route.set(wp);
			});
			c.waitTicks(20);
			c.takeScreenshot("s1_route");
			c.setScreen(MapScreen::new);
			c.waitTicks(20);
			c.takeScreenshot("s2_map_route");
			c.setScreen(() -> MarkEditScreen.waypoint(null, Waypoints.get().all().getFirst(), false));
			c.waitTicks(5);
			c.takeScreenshot("s3_mark_edit");
			c.setScreen(() -> null);

			c.getInput().pressKey(InputConstants.KEY_GRAVE);
			c.waitTicks(10);
			check("ручная метка", marks().contains("\"manual\""));
			c.getInput().pressKey(InputConstants.KEY_F7);
			c.waitTicks(5);
			check("F7 включает режим съёмки", c.computeOnClient(mc -> Filming.on()));
			c.getInput().pressKey(InputConstants.KEY_Y);
			c.waitTicks(5);
			check("карта в режиме съёмки не открывается", c.computeOnClient(mc -> mc.gui.screen() == null));
			c.waitTicks(60);
			c.takeScreenshot("s4_filming");
			c.getInput().pressKey(InputConstants.KEY_F3);
			c.waitTicks(15);
			c.takeScreenshot("s5_filming_f3");
			c.getInput().pressKey(InputConstants.KEY_F3);

			String normal = c.computeOnClient(mc -> HudManager.get().exportString());
			c.runOnClient(mc -> HudManager.get().readyProfiles());
			String n1 = c.computeOnClient(mc -> HudManager.get().nextProfile());
			boolean combo = c.computeOnClient(mc -> HudManager.get().modules().stream().filter(m -> m.id.equals("combo")).findFirst().orElseThrow().enabled.on());
			check("F6 → PvP, комбо включено: " + n1, n1.contains("PvP") && combo);
			check("режим съёмки пережил смену профиля", c.computeOnClient(mc -> Filming.on()));
			String n2 = c.computeOnClient(mc -> HudManager.get().nextProfile() + HudManager.get().nextProfile() + HudManager.get().nextProfile());
			boolean same = normal.equals(c.computeOnClient(mc -> HudManager.get().exportString()));
			check("по кругу до обычного: " + n2, n2.endsWith("Обычный") && same);
			c.runOnClient(mc -> Filming.toggle(mc));
			c.setScreen(() -> ConfigScreen.at("profiles"));
			c.waitTicks(20);
			c.takeScreenshot("s6_profiles");
			c.setScreen(() -> ConfigScreen.at("stream"));
			c.waitTicks(20);
			c.takeScreenshot("s7_stream");
			c.setScreen(() -> null);

			// Незер: та же цель, координаты делятся на 8
			w.getServer().runCommand("gamemode spectator @a");
			w.getServer().runCommand("execute in minecraft:the_nether run tp @a 0.5 60 0.5");
			c.waitTicks(100);
			var g = c.computeOnClient(mc -> Route.goal());
			check("путь в Незере 1:8 (" + g + ")", g != null && g.portal() && Math.abs(g.x() - 37.5) < 0.1 && Math.abs(g.z() - 20) < 0.1);
			w.getServer().runCommand("execute in minecraft:overworld run tp @a 0.5 -60 0.5");
			c.waitTicks(60);
			check("путь вернулся в обычный мир", c.computeOnClient(mc -> Route.goal() != null && !Route.goal().portal()));
			w.getServer().runCommand("tp @a 300.5 -50 160.5");
			c.waitTicks(20);
			check("на месте путь убрался", c.computeOnClient(mc -> Route.goal() == null));
			w.getServer().runCommand("gamemode survival @a");
			c.waitTicks(5);
			w.getServer().runCommand("give @a totem_of_undying");
			w.getServer().runCommand("item replace entity @a weapon.offhand with totem_of_undying");
			c.waitTicks(5);
			System.out.println("MAPTEST перед: " + c.computeOnClient(mc -> mc.player.getOffhandItem() + " hp " + mc.player.getHealth() + " " + mc.gameMode.getPlayerMode()));
			w.getServer().runOnServer(s -> {
				var pl = s.getPlayerList().getPlayers().getFirst();
				System.out.println("MAPTEST урон " + pl.hurtServer(pl.level(), pl.level().damageSources().generic(), 100) + " hp " + pl.getHealth() + " " + pl.getOffhandItem());
			});
			c.waitTicks(20);
			System.out.println("MAPTEST после: " + c.computeOnClient(mc -> mc.player.getOffhandItem() + " hp " + mc.player.getHealth()) + " " + marks());
			check("метка тотема", marks().contains("\"totem\""));
			w.getServer().runCommand("clear @a");
			c.waitTicks(25);
			w.getServer().runCommand("kill @a");
			c.waitTicks(20);
			check("метка смерти", marks().contains("\"death\""));
			c.runOnClient(mc -> mc.player.respawn());
			c.waitTicks(20);
			c.setScreen(() -> null);
			w.getServer().runCommand("gamemode creative @a");
			c.waitTicks(20);

			String before = c.computeOnClient(mc -> HudManager.get().exportString());
			c.runOnClient(mc -> {
				FpsCheck.TEST = true;
				FpsCheck.start(mc);
			});
			c.waitTicks(30);
			c.takeScreenshot("s8_fps_run");
			for (int i = 0; i < 400 && c.computeOnClient(mc -> FpsCheck.running()); i++) c.waitTicks(20);
			c.waitTicks(10);
			System.out.println("MAPTEST FPS: " + c.computeOnClient(mc -> FpsCheck.failed + " " + FpsCheck.baseFps + " " + FpsCheck.results.size()));
			check("проверка FPS дошла до конца", c.computeOnClient(mc -> FpsCheck.failed == null && FpsCheck.results.size() >= 6 && mc.gui.screen() instanceof kz.alish.aurorahud.perf.FpsScreen));
			check("после проверки настройки прежние", before.equals(c.computeOnClient(mc -> HudManager.get().exportString())));
			c.takeScreenshot("s9_fps_result");
			c.setScreen(() -> null);
		}
		System.out.println("MAPTEST ИТОГ стрим, ошибок: " + failed);
		if (failed > 0) throw new AssertionError("стрим: " + failed);
	}
}
