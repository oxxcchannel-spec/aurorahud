package kz.alish.aurorahud.test;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.gui.ConfigScreen;
import kz.alish.aurorahud.gui.Finder;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.voice.OnlineSounds;
import kz.alish.aurorahud.voice.SoundboardScreen;
import kz.alish.aurorahud.voice.VoiceFx;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** Меню 2.6: поиск, разделы, клавиши и звуки из интернета. */
public class MenuShots implements FabricClientGameTest {
	private int failed;

	private void check(String n, boolean ok) {
		System.out.println("MENUTEST " + (ok ? "ок    " : "ПЛОХО ") + n);
		if (!ok) failed++;
	}

	private static String best(String q) {
		int b = 0;
		String id = "";
		for (SettingsGroup g : HudManager.get().groups()) {
			int s = Finder.score(q, g.title, g.description + " " + words(g.id));
			if (s > b) {
				b = s;
				id = g.id;
			}
		}
		return id;
	}

	private static String words(String id) {
		try {
			var m = Finder.class.getDeclaredMethod("words", String.class);
			m.setAccessible(true);
			return (String) m.invoke(null, id);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getenv("AURORA_CLEAN") != null) return;
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.languageCode = "ru_ru";
			mc.options.renderDistance().set(2);
			mc.options.framerateLimit().set(30);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> {
			mc.getLanguageManager().setSelected("ru_ru");
			mc.reloadResourcePacks();
		});
		c.waitTicks(80);
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> mc.resizeGui());
			c.waitTicks(60);
			Map<String, String> want = new java.util.LinkedHashMap<>();
			String[][] t = {{"прицел", "crosshair"}, {"ghbwtk", "crosshair"}, {"лаги", "perf"}, {"фпс", "perf|performance|info"}, {"мемы", "voice"}, {"крылья", "cosmetics"}, {"кординаты", "info|filming"}, {"координат", "info|filming"},
					{"скорборд", "vanilla_ui"}, {"погода", "extras"}, {"зум", "zoom"}, {"ютуб", ""}, {"zvuk", "voice|alerts"}, {"хитбокс", "combat"}, {"сундуки", "chest_sort|inventory"}, {"твич", "stream"}, {"шрифт", "general"}, {"метка", "markers|map"}, {"миникарта", "minimap"}, {"голос", "voice|voice_hud"}};
			for (String[] x : t) {
				String b = c.computeOnClient(mc -> best(x[0]));
				check("поиск «" + x[0] + "» → " + b, x[1].isEmpty() ? b.isEmpty() : List.of(x[1].split("\\|")).contains(b));
			}
			for (String s : new String[]{"home", "hud", "ui", "map", "combat", "sound", "music", "world", "anim", "tools", "speed", "stream", "keys", "profiles"}) {
				c.setScreen(() -> ConfigScreen.at(s));
				c.waitTicks(16);
				c.takeScreenshot("n_" + s);
			}
			for (String s : new String[]{"прицел", "кординаты", "zvuk", "лаги", "ъъъ"}) {
				c.setScreen(() -> ConfigScreen.find(s));
				c.waitTicks(16);
				c.takeScreenshot("q_" + s.length() + "_" + Integer.toHexString(s.hashCode()));
			}
			for (String s : new String[]{"crosshair", "voice", "perf", "general"}) {
				c.setScreen(() -> new ConfigScreen(null, s));
				c.waitTicks(16);
				c.takeScreenshot("o_" + s);
			}
			check("клавиша U — звуки", c.computeOnClient(mc -> {
				for (var k : mc.options.keyMappings) if (k.getName().equals("key.aurorahud.soundboard")) return k.saveString().equals("key.keyboard.u");
				return false;
			}));
			c.setScreen(() -> null);
			c.waitTicks(3);
			c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_U);
			c.waitTicks(5);
			check("U открывает звуки", c.computeOnClient(mc -> mc.gui.screen() instanceof SoundboardScreen));

			OnlineSounds.Feed f = c.computeOnClient(mc -> OnlineSounds.feed(""));
			for (int i = 0; i < 200 && c.computeOnClient(mc -> f.loading); i++) c.waitTicks(2);
			check("популярное с сайта: " + f.items.size() + " " + f.error, f.items.size() > 20);
			c.waitTicks(10);
			c.takeScreenshot("z1_popular");
			c.runOnClient(mc -> SoundboardScreen.open("", "vine boom"));
			c.setScreen(SoundboardScreen::new);
			OnlineSounds.Feed q = c.computeOnClient(mc -> OnlineSounds.feed("vine boom"));
			for (int i = 0; i < 200 && c.computeOnClient(mc -> q.loading); i++) c.waitTicks(2);
			check("поиск на сайте: " + q.items.size(), q.items.size() > 10);
			c.runOnClient(mc -> OnlineSounds.more(q));
			int was = q.items.size();
			for (int i = 0; i < 200 && c.computeOnClient(mc -> q.loading); i++) c.waitTicks(2);
			check("вторая страница: " + was + " → " + q.items.size(), q.items.size() > was);
			List<OnlineSounds.Item> l = new ArrayList<>(f.items.subList(0, Math.min(24, f.items.size())));
			l.add(q.items.getFirst());
			int good = 0;
			for (OnlineSounds.Item i : l) {
				AtomicReference<Path> p = new AtomicReference<>();
				AtomicReference<String> e = new AtomicReference<>();
				c.runOnClient(mc -> OnlineSounds.load(i, p::set, e::set));
				for (int k = 0; k < 200 && p.get() == null && e.get() == null; k++) c.waitTicks(1);
				if (p.get() == null) {
					System.out.println("MENUTEST не скачался " + i + ": " + e.get());
					continue;
				}
				c.runOnClient(mc -> VoiceFx.play(p.get(), i.name(), false));
				int peak = 0, frames = 0;
				long end = System.currentTimeMillis() + 900;
				while (System.currentTimeMillis() < end) {
					short[] s = VoiceFx.soundboardFrame();
					if (s == null) {
						try {
							Thread.sleep(4);
						} catch (InterruptedException x) {
							break;
						}
						continue;
					}
					frames++;
					for (short v : s) peak = Math.max(peak, Math.abs(v));
				}
				System.out.println("MENUTEST звук «" + i.name() + "»: кадров " + frames + ", пик " + peak);
				if (frames > 5 && peak > 200) good++;
				c.runOnClient(mc -> VoiceFx.stop());
			}
			check("звуки скачиваются и играют в голосовой чат: " + good + " из " + l.size(), good == l.size());
			c.runOnClient(mc -> {
				for (int i = 0; i < 5; i++) if (!OnlineSounds.favorite(l.get(i))) OnlineSounds.toggleFavorite(l.get(i));
				SoundboardScreen.open("fav", "");
			});
			c.setScreen(SoundboardScreen::new);
			c.waitTicks(10);
			c.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1);
			c.waitTicks(6);
			check("клавиша 1 играет избранное: " + VoiceFx.playingName, l.getFirst().name().equals(VoiceFx.playingName));
			c.takeScreenshot("z2_favorites");
			c.runOnClient(mc -> {
				VoiceFx.stop();
				SoundboardScreen.open("", "vine boom");
			});
			c.setScreen(SoundboardScreen::new);
			c.waitTicks(16);
			c.takeScreenshot("z3_search");
			c.runOnClient(mc -> SoundboardScreen.open("files", ""));
			c.setScreen(SoundboardScreen::new);
			c.waitTicks(16);
			c.takeScreenshot("z4_files");
			c.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.resizeGui();
			});
			c.setScreen(() -> ConfigScreen.at("home"));
			c.waitTicks(16);
			c.takeScreenshot("n3_home");
			c.setScreen(() -> null);
		}
		System.out.println("MENUTEST ИТОГ, ошибок: " + failed);
		if (failed > 0) throw new AssertionError("меню: " + failed);
	}
}
