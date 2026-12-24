package kz.alish.aurorahud.test;

import kz.alish.aurorahud.ambient.AmbientFx;
import kz.alish.aurorahud.gui.ConfigScreen;
import kz.alish.aurorahud.gui.EditorScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.music.Beat;
import kz.alish.aurorahud.music.Lyrics;
import kz.alish.aurorahud.music.Music;
import kz.alish.aurorahud.music.MusicScreen;
import kz.alish.aurorahud.motion.MotionFx;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import org.spongepowered.asm.mixin.MixinEnvironment;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

/** Проверка в настоящей игре: проходим по экранам и эффектам, снимаем скриншоты. */
public class ShotsTest implements FabricClientGameTest {
	private static final String LRC = """
			[00:01.00]Ночь зажигает фонари
			[00:04.00]Я иду домой по крышам
			[00:07.00]Город тихо говорит
			[00:10.00]Только мы его услышим
			[00:13.00]Лети со мной над облаками, где кончаются дороги и начинается весна
			[00:18.00]Держи меня двумя руками
			[00:21.00]Пока поёт полярная звезда
			[00:30.00]Утро смоет наши тени
			[00:33.00]И останется мотив
			""";

	private static byte[] cover() {
		BufferedImage b = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
		var g = b.createGraphics();
		g.setPaint(new GradientPaint(0, 0, new Color(0x2B1055), 300, 300, new Color(0xFF5E9C)));
		g.fillRect(0, 0, 300, 300);
		g.setColor(new Color(0xFFD27A));
		g.fillOval(90, 70, 120, 120);
		g.setColor(new Color(0x1A0A33));
		g.fillPolygon(new int[]{0, 90, 170, 240, 300, 300, 0}, new int[]{230, 160, 220, 170, 210, 300, 300}, 7);
		g.dispose();
		var o = new ByteArrayOutputStream();
		try {
			ImageIO.write(b, "png", o);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		return o.toByteArray();
	}

	private static void play(ClientGameTestContext c, long pos) {
		c.runOnClient(mc -> Music.demo(new Music.Track("Полярная звезда", "Северный свет", "Крыши", "Spotify"), cover(),
				new Lyrics.Song(Lyrics.parseLrc(LRC), false, false), pos, 200_000, true));
	}

	/** Подождать, изображая удары музыки. */
	private static void beats(ClientGameTestContext c, int ticks) {
		for (int i = 0; i < ticks; i++) {
			int k = i;
			c.runOnClient(mc -> {
				for (int j = 0; j < 3; j++) Beat.level(k % 9 == 0 ? 0.95f : 0.25f + 0.1f * (float) Math.sin(k));
			});
			c.waitTick();
		}
	}

	private static void load(ClientGameTestContext c, String what) {
		play(c, 18_200);
		beats(c, 50);
		c.runOnClient(mc -> System.out.printf("НАГРУЗКА %s: HUD %.2f мир %.2f тик %.2f%n", what, kz.alish.aurorahud.perf.Prof.ms(0), kz.alish.aurorahud.perf.Prof.ms(1), kz.alish.aurorahud.perf.Prof.ms(2)));
	}

	private static void shot(ClientGameTestContext c, String n) {
		c.takeScreenshot(n);
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(2);
			mc.options.simulationDistance().set(5);
			mc.options.framerateLimit().set(10);
		});
		c.waitTicks(20);
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).adjustSettings(s -> {
			s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			s.setAllowCommands(true);
		}).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(6);
				mc.options.framerateLimit().set(30);
				mc.resizeDisplay();
			});
			w.getServer().runCommand("gamerule minecraft:advance_time false");
			w.getServer().runCommand("gamerule minecraft:advance_weather false");
			w.getServer().runCommand("time set 1500");
			w.getServer().runCommand("give @a diamond_sword");
			w.getServer().runCommand("gamemode survival @a");
			w.getServer().runCommand("effect give @a minecraft:resistance infinite 5 true");
			c.waitTicks(200);
			MixinEnvironment.getCurrentEnvironment().audit();
			c.runOnClient(mc -> {
				if (mc.player != null) {
					mc.player.setXRot(4);
					mc.player.setYRot(20);
				}
			});
			// ровная площадка на берегу, чтобы было видно эффекты
			w.getServer().runCommand("tp @a 76 90 -52");
			w.getServer().runCommand("fill 58 88 -70 94 88 -34 minecraft:grass_block");
			w.getServer().runCommand("fill 70 89 -66 78 92 -66 minecraft:stone_bricks");
			w.getServer().runCommand("fill 60 89 -60 62 89 -40 minecraft:sand");
			c.waitTicks(60);
			System.out.println("СВЕТ на сервере: " + w.getServer().computeOnServer(sv -> sv.overworld().getBrightness(net.minecraft.world.level.LightLayer.SKY, new net.minecraft.core.BlockPos(76, 89, -52))
					+ ", на земле плоского мира " + sv.overworld().getBrightness(net.minecraft.world.level.LightLayer.SKY, new net.minecraft.core.BlockPos(40, -60, -52))));
			for (int i = 0; i < 4; i++) {
				c.runOnClient(mc -> {
					StringBuilder m = new StringBuilder("КАРТА ");
					for (int x = 59; x < 94; x += 8) for (int z = -69; z < -34; z += 8) m.append(mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, new net.minecraft.core.BlockPos(x, 93, z))).append(mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, new net.minecraft.core.BlockPos(x, 90, z)) == 0 ? "! " : " ");
					System.out.println(m);
					var b = new net.minecraft.core.BlockPos(76, 89, -52);
					System.out.println("КЛИЕНТ: небо " + mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, b) + ", выше " + mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, b.above(12))
							+ ", блок " + mc.level.getBlockState(b.below()) + ", у края " + mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, new net.minecraft.core.BlockPos(61, 90, -45)));
				});
				c.waitTicks(40);
			}
			if (true) return;
			// живая загрузка текста: печатаем только количество строк
			for (String[] t : new String[][]{{"Blinding Lights", "The Weeknd", "200"}, {"Shape of You", "Ed Sheeran", "234"}, {"Кукушка", "Кино", "399"}}) {
				c.runOnClient(mc -> {
					Music.demo(new Music.Track(t[0], t[1], "", "Spotify"), null, null, 0, Long.parseLong(t[2]) * 1000, true);
					Lyrics.load(Music.track());
				});
				c.waitTicks(100);
				c.runOnClient(mc -> System.out.println("LRCLIB " + t[1] + ": строк " + (Lyrics.song() == null ? 0 : Lyrics.song().lines().size())
						+ ", по словам " + (Lyrics.song() != null && Lyrics.song().wordSync()) + ", статус «" + Lyrics.status() + "»"));
			}
			c.runOnClient(mc -> MotionFx.hands.enabled.set(false));
			c.waitTicks(10);
			shot(c, "hand_vanilla");
			c.runOnClient(mc -> MotionFx.hands.enabled.set(true));
			play(c, 4_000);
			beats(c, 24);
			shot(c, "karaoke_day");
			c.runOnClient(mc -> {
				Music.settings.karaoke.set(false);
				Music.settings.ground.set(true);
				mc.player.setXRot(38);
			});
			play(c, 9_800);
			beats(c, 60);
			shot(c, "ground");
			c.runOnClient(mc -> {
				Music.settings.ground.set(false);
				Music.settings.sky.set(true);
				mc.player.setXRot(-14);
			});
			w.getServer().runCommand("time set 18000");
			c.waitTicks(30);
			play(c, 13_100);
			beats(c, 50);
			shot(c, "sky_night");
			c.runOnClient(mc -> {
				Music.settings.sky.set(false);
				Music.settings.karaoke.set(true);
				mc.player.setYRot(180);
				mc.player.setXRot(-22);
			});
			play(c, 18_200);
			beats(c, 30);
			shot(c, "aurora");
			load(c, "всё");
			c.runOnClient(mc -> Music.settings.karaoke.set(false));
			load(c, "без караоке");
			c.runOnClient(mc -> AmbientFx.settings.aurora.set(false));
			load(c, "без караоке и сияния");
			c.runOnClient(mc -> {
				AmbientFx.settings.enabled.set(false);
				Beat.settings.enabled.set(false);
			});
			load(c, "без новых эффектов");
			c.runOnClient(mc -> {
				AmbientFx.settings.enabled.set(true);
				AmbientFx.settings.aurora.set(true);
				Beat.settings.enabled.set(true);
				Music.settings.karaoke.set(true);
			});
			c.runOnClient(mc -> {
				mc.player.setXRot(12);
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			play(c, 21_100);
			beats(c, 40);
			shot(c, "third_person");
			c.runOnClient(mc -> {
				mc.options.setCameraType(CameraType.FIRST_PERSON);
				Music.settings.ground.set(true);
				Music.settings.karaoke.set(false);
				mc.player.setXRot(4);
			});
			w.getServer().runCommand("tp @a 74 89 -61 180 4");
			play(c, 9_800);
			beats(c, 60);
			shot(c, "wall");
			c.runOnClient(mc -> {
				Music.settings.ground.set(false);
				Music.settings.karaoke.set(true);
			});
			w.getServer().runCommand("time set 1500");
			c.waitTicks(20);
			c.runOnClient(mc -> mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
			c.waitTicks(3);
			shot(c, "swing");

			// перенос настроек пользователя версии 1
			c.runOnClient(mc -> {
				String old = "{\"format\":2,\"groups\":{\"info\":{\"x\":77}}}";
				var h = HudManager.get();
				h.theme.preset.set(kz.alish.aurorahud.render.Theme.Preset.VIOLET_NIGHT);
				h.theme.applyPreset();
				h.importString(old);
				if (!h.theme.preset.is(kz.alish.aurorahud.render.Theme.Preset.GLASS)) throw new AssertionError("тема не перенеслась");
				for (var m : h.modules()) if (m.id.equals("info") && m.offX.i() != 77) throw new AssertionError("раскладка потерялась");
				for (var m : h.modules()) if (m.id.equals("info")) m.offX.reset();
				System.out.println("ПЕРЕНОС ок");
			});
			for (String s : new String[]{"music", "ambient", "theme", "hands", "music_hud", "hotbar"}) {
				c.setScreen(() -> new ConfigScreen(null, s));
				c.waitTicks(20);
				shot(c, "menu_" + s);
			}
			c.runOnClient(mc -> mc.setScreen(new MusicScreen(null)));
			play(c, 13_300);
			beats(c, 30);
			shot(c, "player");
			for (String s : new String[]{"home", "hud", "world", "tools", "profiles"}) {
				c.setScreen(() -> ConfigScreen.at(s));
				c.waitTicks(20);
				shot(c, "cat_" + s);
			}
			c.setScreen(() -> new EditorScreen(null));
			c.waitTicks(15);
			shot(c, "editor");
			c.setScreen(() -> null);
			c.runOnClient(mc -> mc.setScreen(new InventoryScreen(mc.player)));
			c.waitTicks(10);
			shot(c, "inventory");
			c.setScreen(() -> null);
			// маленький экран ноутбука
			c.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.resizeDisplay();
			});
			c.setScreen(() -> ConfigScreen.at("home"));
			c.waitTicks(15);
			shot(c, "small_home");
			c.setScreen(() -> new ConfigScreen(null, "music"));
			c.waitTicks(15);
			shot(c, "small_music");
			c.setScreen(() -> null);
			boolean ok = c.computeOnClient(mc -> !AmbientFx.failed() && !kz.alish.aurorahud.music.LyricWorld.failed() && MotionFx.frames() > 0);
			if (!ok) throw new AssertionError("эффекты отключились из-за ошибки");
			c.runOnClient(mc -> HudManager.get().save());
		}
	}
}
