package kz.alish.auroraphone.test;

import kz.alish.auroraphone.Pkt;
import kz.alish.auroraphone.client.*;
import kz.alish.auroraphone.net.PhoneNet;
import kz.alish.auroraphone.voice.Voice;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Полный прогон: настоящий телефон в игре и второй телефон-друг в той же программе. */
public class PhoneShots implements FabricClientGameTest {
	private ClientGameTestContext c;
	private int failed;

	private static final class Friend implements PhoneNet.Media {
		final ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor();
		final List<Pkt> got = new CopyOnWriteArrayList<>();
		final AtomicInteger voice = new AtomicInteger();
		volatile boolean mic;
		volatile byte[] lastFrame;
		PhoneNet n;

		Friend(String name) throws Exception {
			var dir = Files.createTempDirectory("friend");
			ex.submit(() -> {
				n = new PhoneNet(dir, new Hub.Box(), r -> ex.execute(r), p -> {
					if (p.op().equals("frame")) lastFrame = p.data();
					got.add(p);
				}, this);
				n.about(new PhoneNet.Me(name, UUID.nameUUIDFromBytes(name.getBytes()).toString(), "", ""), true);
			}).get();
			ex.scheduleAtFixedRate(() -> n.tick(), 50, 50, TimeUnit.MILLISECONDS);
		}

		public void start(String p) {
			mic = true;
		}

		public void voice(int s, byte[] o) {
			voice.incrementAndGet();
		}

		public void stop() {
			mic = false;
		}

		void run(Runnable r) {
			try {
				ex.submit(r).get();
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}

		Pkt last(String op) {
			Pkt r = null;
			for (Pkt p : got) if (p.op().equals(op)) r = p;
			return r;
		}
	}

	private void check(String what, boolean ok) {
		System.out.println("PHONETEST " + (ok ? "ок   " : "ПЛОХО ") + what);
		if (!ok) failed++;
	}

	private void shot(String n) {
		c.waitTicks(3);
		c.takeScreenshot(n);
	}

	private void screen(String page, String who) {
		c.runOnClient(mc -> {
			PhoneScreen.go(page, who);
			mc.setScreen(new PhoneScreen());
		});
		c.waitTicks(14);
	}

	private void close() {
		c.runOnClient(mc -> mc.setScreen(null));
		c.waitTicks(6);
	}

	private boolean cl(java.util.function.BooleanSupplier b) {
		return c.computeOnClient(mc -> b.getAsBoolean());
	}

	private boolean soon(java.util.function.BooleanSupplier b) {
		long t = System.currentTimeMillis();
		while (System.currentTimeMillis() - t < 9000) {
			if (cl(b)) return true;
			c.waitTicks(1);
		}
		return false;
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		this.c = c;
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(2);
			mc.options.simulationDistance().set(5);
			mc.options.framerateLimit().set(20);
			mc.options.languageCode = "ru_ru";
		});
		c.getInput().resizeWindow(320, 240);
		c.waitTicks(20);
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(5);
				mc.resizeDisplay();
			});
			for (String s : new String[]{"time set 3000", "gamemode creative @a", "fill -7 -60 -14 7 -52 -14 minecraft:stone_bricks", "fill -7 -60 -13 -5 -54 -9 minecraft:cherry_log", "fill 4 -60 -9 7 -57 -9 minecraft:oak_planks",
					"setblock 2 -60 -4 minecraft:chest", "setblock -2 -60 -5 minecraft:lantern", "summon minecraft:cat -1.2 -60 -3 {NoAI:1b}", "setblock 2 -60 6 minecraft:cherry_log", "fill -6 -60 12 9 -57 12 minecraft:oak_planks",
					"item replace entity @a armor.head with minecraft:diamond_helmet", "item replace entity @a weapon.mainhand with minecraft:diamond_sword", "tp @a 0.5 -60 0.5 0 5"}) w.getServer().runCommand(s);
			c.waitTicks(60);
			run();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		System.out.println("PHONETEST итог: ошибок " + failed);
		if (failed > 0) throw new AssertionError("ошибок: " + failed);
	}

	private void run() throws Exception {
		String helper = PhoneState.HELPER, me = PhoneState.me();
		Friend f = new Friend("Sasasako");
		c.getInput().pressKey(GLFW.GLFW_KEY_I);
		c.waitTicks(15);
		check("клавиша I открывает телефон", cl(() -> net.minecraft.client.Minecraft.getInstance().screen instanceof PhoneScreen));
		shot("p01_home");
		screen("ADD", null);
		c.getInput().typeChars("sasasako");
		shot("p02_add");
		c.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		c.waitTicks(10);
		var rq = f.last("people").o().getAsJsonArray("requests");
		check("друг получил просьбу по нику", rq.size() == 1);
		f.run(() -> f.n.allow(rq.get(0).getAsJsonObject().get("pub").getAsString(), true));
		check("друг в контактах и в сети", soon(() -> PhoneState.CONTACTS.containsKey(f.n.me) && PhoneState.CONTACTS.get(f.n.me).online));
		String a = f.n.me;
		Friend g = new Friend("Danik");
		g.run(() -> g.n.add(me));
		c.waitTicks(10);
		check("просьба ко мне", cl(() -> PhoneState.REQUESTS.size() == 1));
		screen("CONTACTS", null);
		shot("p03_contacts");
		screen("PERSON", a);
		shot("p04_person");

		screen("CHAT", a);
		c.getInput().typeChars("Привет, го на базу?");
		c.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		c.waitTicks(8);
		check("сообщение дошло", f.last("msg") != null && Pkt.s(f.last("msg").o(), "text").equals("Привет, го на базу?"));
		f.run(() -> f.n.text(me, "Иду! Я нашёл алмазы"));
		c.runOnClient(mc -> Cam.photo(b -> PhoneState.net().photo(a, b)));
		c.waitTicks(40);
		check("фото дошло", Pkt.s(f.last("msg").o(), "type").equals("photo"));
		f.run(() -> f.n.place(me, "120 64 -300 minecraft:overworld"));
		c.waitTicks(10);
		shot("p05_chat");
		screen("SETTINGS", null);
		shot("p06_settings");
		System.out.println("PHONETEST микрофоны: " + c.computeOnClient(mc -> Voice.mics()));
		close();

		// проверка связи: лицо и эхо
		c.runOnClient(mc -> PhoneState.dial(helper, true));
		c.waitTicks(4);
		check("гудки", soon(() -> Snd.current().equals("dial")));
		check("абонент ответил", soon(PhoneState::talking));
		screen("HOME", null);
		c.waitTicks(40);
		check("кадры лица идут", cl(() -> PhoneState.frames > 5));
		System.out.println("PHONETEST звук: отправлено " + Voice.sent + ", сыграно " + Voice.played + ", микрофон " + Voice.micError + ", вывод " + Voice.outError);
		shot("p07_helper_video");
		c.runOnClient(mc -> PhoneState.hangup());
		c.waitTicks(70);
		close();

		// входящий видеозвонок
		f.run(() -> f.n.dial(me, true));
		check("входящий звонок", soon(PhoneState::ringing));
		check("звучит мелодия", soon(() -> Snd.current().startsWith("ring")));
		c.waitTicks(10);
		shot("p08_ring_hud");
		c.getInput().pressKey(GLFW.GLFW_KEY_I);
		c.waitTicks(14);
		shot("p09_ring_phone");
		c.runOnClient(mc -> PhoneState.accept(true));
		check("соединились напрямую", soon(() -> PhoneState.talking() && PhoneState.call.mode == 1) && f.mic);
		c.waitTicks(40);
		check("друг видит моё лицо", f.lastFrame != null);
		System.out.println("PHONETEST кадр лица " + Cam.lastBytes + " байт, отправлено " + Cam.sent);
		byte[] fr = f.lastFrame;
		int p0 = Voice.played;
		Thread t = new Thread(() -> {
			try {
				var enc = new io.github.jaredmdobson.concentus.OpusEncoder(48000, 1, io.github.jaredmdobson.concentus.OpusApplication.OPUS_APPLICATION_VOIP);
				byte[] b = new byte[1000];
				short[] s = new short[960];
				for (int i = 0; i < 100; i++) {
					for (int k = 0; k < 960; k++) s[k] = (short) (9000 * Math.sin((i * 960 + k) * 440 * 2 * Math.PI / 48000));
					int n = enc.encode(s, 0, 960, b, 0, b.length);
					f.n.voice(java.util.Arrays.copyOf(b, n));
					if (i % 5 == 0) f.ex.execute(() -> f.n.frame(fr));
					Thread.sleep(20);
				}
			} catch (Exception e) {
				System.out.println("PHONETEST ПЛОХО голос друга: " + e);
			}
		});
		t.start();
		c.waitTicks(25);
		check("видно друга", cl(() -> Cam.get("frame" + a) != null));
		shot("p10_video_call");
		t.join();
		c.waitTicks(10);
		int got = Voice.played - p0;
		check("голос друга сыгран: " + got + " из 100", got > 85);
		check("мой голос у друга: " + f.voice.get(), f.voice.get() > 0);
		close();
		c.waitTicks(10);
		shot("p11_hand_video");
		c.runOnClient(mc -> PhoneState.state(2, false));
		c.waitTicks(30);
		check("вид из глаз передаётся", f.lastFrame != fr);
		screen("HOME", null);
		shot("p12_back_camera");
		c.runOnClient(mc -> {
			mc.setScreen(null);
			PhoneState.state(0, false);
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		c.waitTicks(10);
		shot("p13_third_person");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		f.run(() -> f.n.state(0, false));
		c.waitTicks(10);
		shot("p14_hand_voice");
		screen("HOME", null);
		shot("p15_voice");
		f.run(() -> f.n.hangup());
		c.waitTicks(6);
		check("друг ушёл — конец", cl(() -> PhoneState.call == null));
		shot("p16_ended");
		c.waitTicks(50);
		close();
		c.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeDisplay();
		});
		screen("HOME", null);
		shot("p17_scale3");
		close();
	}
}
