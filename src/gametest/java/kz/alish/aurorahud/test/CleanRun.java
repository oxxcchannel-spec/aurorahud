package kz.alish.aurorahud.test;

import com.google.gson.JsonParser;
import kz.alish.aurorahud.config.Setting;
import kz.alish.aurorahud.gui.ConfigScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.SettingsGroup;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Новый человек: только Fabric API, папка config пустая. */
public class CleanRun implements FabricClientGameTest {
	private int failed;

	private void check(String n, boolean ok) {
		System.out.println("CLEANTEST " + (ok ? "ок    " : "ПЛОХО ") + n);
		if (!ok) failed++;
	}

	private static Setting<?> find(String group, String key) {
		for (SettingsGroup g : HudManager.get().groups()) if (g.id.equals(group)) for (Setting<?> s : g.settings) if (s.key.equals(key)) return s;
		throw new IllegalArgumentException(group + "." + key);
	}

	private static String get(String origin) {
		try (Socket s = new Socket("127.0.0.1", 4457)) {
			s.setSoTimeout(3000);
			s.getOutputStream().write(("GET / HTTP/1.1\r\nHost: x\r\n" + (origin == null ? "" : "Origin: " + origin + "\r\n") + "\r\n").getBytes(StandardCharsets.ISO_8859_1));
			byte[] b = new byte[12];
			int n = s.getInputStream().readNBytes(b, 0, 12);
			return new String(b, 0, n, StandardCharsets.ISO_8859_1);
		} catch (Exception e) {
			return "закрыт";
		}
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getenv("AURORA_CLEAN") == null) return;
		System.out.println("CLEANTEST модов: " + FabricLoader.getInstance().getAllMods().stream().map(m -> m.getMetadata().getId()).filter(i -> !i.startsWith("fabric-")).toList());
		String[][] def = {{"stream", "channel", ""}, {"stream", "avatar_input", "false"}, {"cosmetics", "share", "false"}, {"extras", "inv_move", "false"}, {"extras", "auto_tool", "false"}, {"extras", "auto_refill", "false"}, {"map", "players_radar", "false"}, {"combat", "hitboxes", "false"}};
		for (String[] d : def) {
			String v = c.computeOnClient(mc -> find(d[0], d[1]).toJson().getAsString());
			check(d[0] + "." + d[1] + " = «" + v + "»", v.equals(d[2]));
		}
		c.waitTicks(40);
		c.takeScreenshot("x0_title");
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(2);
		});
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> mc.resizeGui());
			c.waitTicks(200);
			c.takeScreenshot("x1_world");
			check("порт клавиш закрыт", get(null).equals("закрыт"));
			for (String s : new String[]{"home", "hud", "ui", "map", "combat", "sound", "music", "world", "anim", "tools", "speed", "stream", "keys", "profiles"}) {
				c.setScreen(() -> ConfigScreen.at(s));
				c.waitTicks(8);
				c.takeScreenshot("x_" + s);
			}
			for (String id : c.computeOnClient(mc -> HudManager.get().groups().stream().map(g -> g.id).toList())) {
				c.setScreen(() -> new ConfigScreen(null, id));
				c.waitTicks(3);
			}
			check("все разделы открылись", true);
			c.setScreen(() -> new kz.alish.aurorahud.stream.PollScreen(null));
			c.waitTicks(10);
			c.takeScreenshot("x2_poll");
			c.setScreen(() -> new kz.alish.aurorahud.voice.SoundboardScreen());
			c.waitTicks(40);
			c.takeScreenshot("x3_sounds");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			// у прежних игроков их настройки остаются
			c.runOnClient(mc -> HudManager.get().fromJson(JsonParser.parseString("{\"format\":3,\"groups\":{\"stream\":{\"channel\":\"abc\",\"avatar_input\":true},\"extras\":{\"auto_tool\":true}}}").getAsJsonObject()));
			check("старые настройки целы", c.computeOnClient(mc -> find("stream", "channel").toJson().getAsString().equals("abc") && find("extras", "auto_tool").toJson().getAsBoolean()));
			c.waitTicks(20);
			for (String[] o : new String[][]{{null, "200"}, {"null", "200"}, {"http://absolute", "200"}, {"https://example.com", "403"}, {"http://localhost.example.com", "403"}}) {
				String r = get(o[0]);
				check("клавиши для " + o[0] + ": " + r, r.contains(o[1]));
			}
			w.getServer().runOnServer(s -> {
				var p = s.getPlayerList().getPlayers().get(0);
				var root = s.getCommands().getDispatcher().getRoot();
				check("хозяину боты можно", root.getChild("aurorabot").canUse(p.createCommandSourceStack()));
				var g = new net.minecraft.server.players.NameAndId(java.util.UUID.randomUUID(), "Guest");
				check("гость не хозяин", !s.isSingleplayerOwner(g) && !s.getPlayerList().isOp(g));
			});
			c.waitTicks(20);
		}
		System.out.println("CLEANTEST ИТОГ, ошибок: " + failed);
	}
}
