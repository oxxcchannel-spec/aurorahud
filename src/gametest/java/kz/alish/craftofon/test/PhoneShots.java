package kz.alish.craftofon.test;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.craftofon.Pkt;
import kz.alish.craftofon.client.*;
import kz.alish.craftofon.net.PhoneNet;
import kz.alish.craftofon.voice.Voice;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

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
	private net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server;
	private Friend buddy;
	private final List<Friend> crowd = new java.util.ArrayList<>();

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

		final List<String> sounds = new CopyOnWriteArrayList<>();

		public void start() {
			mic = true;
		}

		public void add(String p) {
		}

		public void remove(String p) {
		}

		public void slow(String p, boolean b) {
		}

		public void sound(String p, String w) {
			sounds.add(w);
		}

		public void voice(String p, int s, byte[] o) {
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
			mc.gui.setScreen(new PhoneScreen());
		});
		c.waitTicks(14);
	}

	private static int X(int i) {
		return 6 + 4 + i * 54 + 24;
	}

	private void mouse(int x, int y) {
		double[] a = c.computeOnClient(mc -> ((PhoneScreen) mc.gui.screen()).at(x, y));
		c.getInput().setCursorPos(a[0], a[1]);
		c.waitTicks(1);
	}

	private void close() {
		c.runOnClient(mc -> mc.gui.setScreen(null));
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
				mc.resizeGui();
			});
			for (String s : new String[]{"time set 3000", "gamemode creative @a", "fill -7 -60 -14 7 -52 -14 minecraft:stone_bricks", "fill -7 -60 -13 -5 -54 -9 minecraft:cherry_log", "fill 4 -60 -9 7 -57 -9 minecraft:oak_planks",
					"setblock 2 -60 -4 minecraft:chest", "setblock -2 -60 -5 minecraft:lantern", "summon minecraft:cat -1.2 -60 -3 {NoAI:1b}", "setblock 2 -60 6 minecraft:cherry_log", "fill -6 -60 12 9 -57 12 minecraft:oak_planks",
					"item replace entity @a weapon.mainhand with minecraft:diamond_sword", "tp @a 0.5 -60 0.5 0 5"}) w.getServer().runCommand(s);
			server = w.getServer();
			c.waitTicks(60);
			run();
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		c.waitTicks(20);
		check("вышел из мира — звонок закончился", cl(() -> PhoneState.call == null && Snd.current().isEmpty()));
		check("и у друга тоже", !buddy.mic && buddy.last("ended") != null);
		buddy.run(() -> buddy.n.dial(PhoneState.me(), false));
		c.waitTicks(20);
		check("в главном меню не звонят", cl(() -> PhoneState.call == null) && Pkt.s(buddy.last("ended").o(), "why").equals("away"));
		System.out.println("PHONETEST итог: ошибок " + failed);
		if (failed > 0) throw new AssertionError("ошибок: " + failed);
	}

	/** Шумоподавление: речь остаётся, шум уходит. */
	private void noise() throws Exception {
		var f = java.nio.file.Path.of("/tmp/speech.raw");
		if (!Files.exists(f)) {
			System.out.println("PHONETEST нет записи речи");
			return;
		}
		short[] sp = new short[(int) (Files.size(f) / 2)];
		java.nio.ByteBuffer.wrap(Files.readAllBytes(f)).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(sp);
		for (int m = 0; m < 4; m++) {
			var r = new java.util.Random(5);
			var cl = new kz.alish.craftofon.voice.Clean();
			var lv = new kz.alish.craftofon.voice.Level(0.4f, 14);
			int n = 0, on = 0, loud = 0, kept = 0;
			double in = 0, out = 0, quiet = 0;
			float hum = 0;
			for (int i = 0; i + 960 <= sp.length; i += 960) {
				short[] b = new short[960];
				double e = 0;
				for (int k = 0; k < 960; k++) {
					e += (double) sp[i + k] * sp[i + k];
					hum += 0.05f * ((float) r.nextGaussian() - hum);
					// стук клавиш четыре раза в секунду и шум вентилятора
					double no = 900 * r.nextGaussian() * 0.4 + hum * 2500 + ((i + k) % 12000 < 300 ? 5000 * r.nextGaussian() * (1 - (i + k) % 12000 / 300.0) : 0);
					b[k] = (short) Math.max(-32767, Math.min(32767, (m == 0 || m == 3 ? 0 : no) + (m == 1 ? 0 : sp[i + k] * (m == 3 ? 0.12 : 0.6))));
				}
				boolean talk = Math.sqrt(e / 960) > 700;
				double a = 0, z = 0;
				for (short v : b) a += v * v;
				cl.process(b, 960, true);
				for (short v : b) z += v * v;
				lv.process(b, 960, 1, true, cl.voice);
				if (i < 48000) continue;
				n++;
				in += a;
				out += z;
				if (talk) {
					loud++;
					if (lv.speech) kept++;
				} else if (lv.speech) on++;
			}
			cl.close();
			System.out.printf("PHONETEST шум %s: громкость %.0f -> %.0f, речь передана %d из %d, лишнего %d из %d%n", new String[]{"только речь", "только шум", "речь с шумом", "тихая речь"}[m], Math.sqrt(in / n / 960), Math.sqrt(out / n / 960), kept, loud, on, n - loud);
		}
		check("шумоподавление работает", kz.alish.craftofon.voice.Clean.works());
		c.runOnClient(mc -> {
			Cfg.get().denoise = false;
			Cfg.get().apply();
		});
	}

	private void run() throws Exception {
		String helper = PhoneState.HELPER, me = PhoneState.me();
		Friend f = new Friend("Sasasako");
		c.getInput().pressKey(InputConstants.KEY_I);
		c.waitTicks(15);
		check("клавиша I открывает телефон", cl(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof PhoneScreen));
		check("включён ввод букв", c.computeOnClient(mc -> org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(mc.getWindow().handle())));
		shot("p01_home");
		close();
		c.runOnClient(mc -> mc.gui.setScreen(new PhoneScreen()));
		c.waitTicks(2);
		c.takeScreenshot("p00_rise");
		close();
		f.run(() -> f.n.where(List.of(PhoneClient.room()), x -> true));
		c.waitTicks(30);
		String a = f.n.me;
		check("кого нет в списке игроков — нет в книжке", !cl(() -> PhoneState.CONTACTS.containsKey(a) && PhoneState.CONTACTS.get(a).online));
		PhoneClient.testNearby.addAll(List.of("Sasasako", "Danik", "Steve_2009"));
		for (String n : new String[]{"Danik", "Steve_2009"}) {
			Friend x = new Friend(n);
			crowd.add(x);
			x.run(() -> x.n.where(List.of(PhoneClient.room()), q -> true));
		}
		c.waitTicks(25);
		f.run(() -> f.n.where(List.of(), x -> true));
		f.run(() -> f.n.where(List.of(PhoneClient.room()), x -> true));
		check("все трое появились сами", soon(() -> PhoneState.contacts().size() == 4));
		Friend far = new Friend("Aldiar");
		far.run(() -> far.n.where(List.of("другой сервер"), x -> false));
		far.run(() -> far.n.add(me));
		c.waitTicks(10);
		check("просьба с другого сервера", cl(() -> PhoneState.REQUESTS.size() == 1));
		screen("ADD", null);
		shot("p02b_add");
		screen("BOOK", null);
		shot("p02c_request");
		c.runOnClient(mc -> PhoneState.net().allow(PhoneState.REQUESTS.getFirst().pub(), true));
		check("друг с другого сервера в книжке", soon(() -> PhoneState.CONTACTS.values().stream().anyMatch(x -> x.name.equals("Aldiar") && x.online && !x.here && x.saved)));
		c.runOnClient(mc -> PhoneState.net().keep(a, true));
		screen("BOOK", null);
		shot("p02_book");
		screen("PERSON", a);
		shot("p04_person");

		// селфи: видоискатель, поза, снимок, альбом, отправка
		c.runOnClient(mc -> PhoneState.mark("Sasasako", "120 -60 40 minecraft:overworld"));
		close();
		shot("p21_mark");
		c.runOnClient(mc -> PhoneState.mark = null);
		screen("CAMERA", null);
		c.waitTicks(20);
		shot("p03_selfie");
		c.runOnClient(mc -> Fx.pose = 2);
		c.waitTicks(10);
		c.getInput().pressKey(InputConstants.KEY_SPACE);
		check("селфи в альбоме", soon(() -> Album.list().size() == 1));
		c.waitTicks(10);
		shot("p03b_photo");
		c.runOnClient(mc -> Fx.pose = 0);
		byte[] pic = c.computeOnClient(mc -> Album.read(Album.list().getFirst()));
		System.out.println("PHONETEST селфи " + pic.length + " байт");
		screen("CAMERA", null);
		c.runOnClient(mc -> {
			Cam.dist = 1.6f;
			PhoneScreen.tray(true, 0);
		});
		c.waitTicks(8);
		shot("p40_tray");
		c.runOnClient(mc -> PhoneScreen.tray(false, 0));
		for (int i = 1; i < Fx.MASKS.length; i++) {
			int v = i;
			c.runOnClient(mc -> Fx.mask = v);
			c.waitTicks(7);
			shot("m" + (i < 10 ? "0" : "") + i);
		}
		c.runOnClient(mc -> Fx.mask = 1);
		for (int i = 1; i < Fx.FILTERS.length; i++) {
			int v = i;
			c.runOnClient(mc -> Fx.filter = v);
			c.waitTicks(7);
			shot("f" + (i < 10 ? "0" : "") + i);
		}
		c.runOnClient(mc -> {
			Fx.mask = Fx.filter = 0;
			Cam.dist = 2.9f;
		});
		for (int i = 1; i < Fx.POSES.length; i++) {
			int v = i;
			c.runOnClient(mc -> Fx.pose = v);
			c.waitTicks(7);
			shot("s" + (i < 10 ? "0" : "") + i);
		}
		for (String x : new String[]{"head diamond_helmet", "chest diamond_chestplate", "legs diamond_leggings", "feet diamond_boots"}) server.runCommand("item replace entity @a armor." + x.replace(" ", " with minecraft:"));
		c.runOnClient(mc -> Fx.pose = 4);
		c.waitTicks(12);
		shot("a1_dab");
		c.runOnClient(mc -> {
			Fx.pose = 11;
			Fx.mask = 1;
		});
		c.waitTicks(8);
		shot("a2_sit");
		c.runOnClient(mc -> {
			Fx.pose = 1;
			Fx.mask = 0;
		});
		c.waitTicks(8);
		shot("a3_hi");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		c.runOnClient(mc -> {
			Fx.pose = 0;
			Cam.dist = 2.4f;
		});
		c.runOnClient(mc -> PhoneScreen.choose("photo"));
		screen("SELECT", null);
		shot("p03c_pick");
		screen("CHAT", a);
		c.getInput().typeChars("Привет, го на базу?");
		c.getInput().pressKey(InputConstants.KEY_RETURN);
		c.waitTicks(8);
		check("сообщение дошло", f.last("msg") != null && Pkt.s(f.last("msg").o(), "text").equals("Привет, го на базу?"));
		f.run(() -> f.n.text(me, "Иду! Я нашёл алмазы"));
		c.runOnClient(mc -> PhoneState.net().photo(a, pic));
		c.waitTicks(20);
		check("селфи дошло", Pkt.s(f.last("msg").o(), "type").equals("photo"));
		f.run(() -> f.n.place(me, "120 64 -300 minecraft:overworld"));
		c.waitTicks(20);
		shot("p05_chat");
		f.run(() -> f.n.server(me, "play.webcraft.example", "Webcraft"));
		c.runOnClient(mc -> kz.alish.craftofon.voice.Memo.start());
		c.waitTicks(40);
		shot("p05r_record");
		c.runOnClient(mc -> {
			int s = kz.alish.craftofon.voice.Memo.seconds();
			byte[] b = kz.alish.craftofon.voice.Memo.finish();
			System.out.println("PHONETEST голосовое: " + s + " с, " + (b == null ? -1 : b.length) + " байт, " + kz.alish.craftofon.voice.Memo.error);
			if (b != null) PhoneState.net().voice(a, b, s);
		});
		c.waitTicks(10);
		check("голосовое дошло", Pkt.s(f.last("msg").o(), "type").equals("voice"));
		byte[] vo = f.n.photoBytes(Pkt.l(f.last("msg").o(), "id"));
		f.run(() -> f.n.voice(me, vo, 7));
		c.waitTicks(10);
		c.runOnClient(mc -> kz.alish.craftofon.voice.Memo.play(PhoneState.CHATS.get(a).msgs.getLast().id(), vo));
		c.waitTicks(12);
		check("голосовое играет", kz.alish.craftofon.voice.Memo.progress > 0.1f);
		shot("p05v_voice");
		// кружок
		c.runOnClient(mc -> {
			((PhoneScreen) mc.gui.screen()).clip("start");
		});
		c.waitTicks(3);
		check("телефон убран, запись идёт", cl(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() == null && Cam.clipping()));
		c.runOnClient(mc -> Fx.mask = 1);
		double x0 = c.computeOnClient(mc -> mc.player.getZ());
		c.getInput().holdKey(InputConstants.KEY_W);
		c.waitTicks(20);
		shot("p41_clip_walk");
		c.getInput().releaseKey(InputConstants.KEY_W);
		double x1 = c.computeOnClient(mc -> mc.player.getZ());
		check("во время кружка можно идти: " + (x1 - x0), Math.abs(x1 - x0) > 1);
		c.getInput().pressKey(InputConstants.KEY_I);
		c.waitTicks(16);
		shot("p41_clip_rec");
		c.getInput().holdKey(InputConstants.KEY_S);
		c.waitTicks(20);
		c.getInput().releaseKey(InputConstants.KEY_S);
		check("и с открытым телефоном тоже", Math.abs(c.computeOnClient(mc -> mc.player.getZ()) - x1) > 0.7);
		c.getInput().pressKey(InputConstants.KEY_I);
		c.waitTicks(6);
		c.getInput().holdKey(InputConstants.KEY_RETURN);
		c.waitTicks(4);
		c.getInput().releaseKey(InputConstants.KEY_RETURN);
		c.waitTicks(3);
		check("после кружка маска снята", Fx.mask == 0 && !Cam.clipping());
		screen("CHAT", a);
		check("кружок дошёл", soon(() -> Pkt.s(f.last("msg").o(), "type").equals("clip")));
		byte[] cb = f.n.photoBytes(Pkt.l(f.last("msg").o(), "id"));
		var cl = kz.alish.craftofon.net.Clip.read(cb);
		System.out.println("PHONETEST кружок: " + cb.length + " байт, кадров " + (cl == null ? -1 : cl.frames().size()) + ", " + (cl == null ? 0 : cl.frames().getLast().at()) + " мс, звук " + (cl == null ? 0 : cl.sound().length));
		f.run(() -> f.n.clip(me, cb, 3));
		check("кружок от друга", soon(() -> PhoneState.CHATS.get(a).msgs.getLast().type().equals("clip") && PhoneState.CHATS.get(a).msgs.getLast().from().equals(a)));
		c.waitTicks(10);
		shot("p42_clip_chat");
		c.runOnClient(mc -> ((PhoneScreen) mc.gui.screen()).clip("play"));
		c.waitTicks(20);
		shot("p43_clip_play");
		screen("CHATS", null);
		shot("p05b_chats");
		screen("ALBUM", null);
		shot("p05c_album");
		c.runOnClient(mc -> Cfg.get().photo = Album.list().getFirst());
		screen("CHATS", null);
		shot("p22_wall");
		c.runOnClient(mc -> Cfg.get().photo = "");
		// чёрный список
		String st = crowd.get(1).n.me;
		c.runOnClient(mc -> PhoneState.net().block(st));
		c.waitTicks(10);
		screen("BLOCKED", null);
		shot("p50_blocked");
		check("заблокирован", cl(() -> PhoneState.BLOCKED.size() == 1 && !PhoneState.CONTACTS.containsKey(st)));
		screen("BOOK", null);
		shot("p51_book_blocked");
		c.runOnClient(mc -> PhoneState.net().unblock(PhoneState.BLOCKED.getFirst().pub()));
		check("разблокирован и снова виден", soon(() -> PhoneState.BLOCKED.isEmpty() && PhoneState.CONTACTS.containsKey(st) && PhoneState.CONTACTS.get(st).online));
		noise();
		screen("SETTINGS", null);
		shot("p06_settings");
		// быстрые ответы
		String pal = c.computeOnClient(mc -> PhoneState.CONTACTS.values().stream().filter(x -> x.name.equals("Sasasako")).findFirst().orElseThrow().id);
		screen("CHAT", pal);
		mouse(19, 215);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		shot("n2_replies");
		int had = c.computeOnClient(mc -> PhoneState.CHATS.get(pal).msgs.size());
		mouse(25, 167);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(5);
		check("быстрый ответ ушёл", c.computeOnClient(mc -> PhoneState.CHATS.get(pal).msgs.size() == had + 1 && PhoneState.CHATS.get(pal).msgs.getLast().text().equals("Иду!")));
		shot("n3_sent");
		// новый вид: шторка, живые обои, цвета корпуса и темы
		screen("HOME", null);
		mouse(40, 11);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		shot("n0_quick");
		boolean was = cl(() -> Cfg.get().silent);
		mouse(30, 45);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
		check("шторка: без звука переключается", cl(() -> Cfg.get().silent) != was);
		c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
		c.getInput().pressKey(InputConstants.KEY_ESCAPE);
		c.waitTicks(3);
		check("Esc закрывает только шторку", cl(() -> net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof PhoneScreen));
		for (int i = 0; i < 8; i++) {
			int n = i;
			c.runOnClient(mc -> {
				Cfg.get().wallpaper = n;
				Cfg.get().body = n % 6;
				Cfg.get().theme = n % 6;
				mc.gui.setScreen(null);
				mc.gui.setScreen(new PhoneScreen());
			});
			c.waitTicks(14);
			shot("n1_look" + i);
		}
		c.runOnClient(mc -> {
			Cfg.get().wallpaper = 4;
			Cfg.get().body = Cfg.get().theme = 0;
			Cfg.get().save();
		});
		c.runOnClient(mc -> {
			Cfg.get().blocks = "137 2 1100220011002200000333000000300044000000440055000000550066666600 13:0 9:4 3:7";
			Cfg.get().best = 420;
		});
		screen("GAME", null);
		shot("p06b_blocks");
		int s0 = c.computeOnClient(mc -> PhoneScreen.score());
		f.run(() -> f.n.best(560));
		c.waitTicks(6);
		mouse(140, 26);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		shot("p06t_tops");
		check("рекорд друга виден", cl(() -> PhoneState.CONTACTS.get(a).best == 560));
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		mouse(X(1), 196);
		c.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
		// фигура 2×2 в правый нижний угол: закрывает нижний ряд
		mouse(24 + 7 * 16, 38 + 8 * 16 + 4);
		c.waitTicks(2);
		shot("p06c_drag");
		c.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(2);
		shot("p06d_clear");
		int s1 = c.computeOnClient(mc -> PhoneScreen.score());
		check("фигура поставлена мышкой, ряд исчез: " + s0 + " -> " + s1, s1 >= s0 + 14);
		// остальные игры
		screen("GAMES", null);
		shot("g1_games");
		c.runOnClient(mc -> PhoneScreen.test(new Games.Snake(), "snake"));
		screen("PLAY", null);
		c.getInput().pressKey(InputConstants.KEY_UP);
		c.waitTicks(8);
		shot("g2_snake");
		c.waitTicks(50);
		shot("g2_snake_over");
		Games.Game mg = c.computeOnClient(mc -> PhoneScreen.test(new Games.Merge(), "merge"));
		for (int i = 0; i < 60; i++) c.getInput().pressKey(new int[]{InputConstants.KEY_LEFT, InputConstants.KEY_DOWN, InputConstants.KEY_RIGHT, InputConstants.KEY_DOWN}[i % 4]);
		c.waitTicks(4);
		shot("g3_merge");
		check("2048 считает: " + mg.score, mg.score > 50);
		c.runOnClient(mc -> PhoneScreen.test(new Games.Chicken(), "chicken"));
		for (int i = 0; i < 4; i++) {
			c.getInput().pressKey(InputConstants.KEY_SPACE);
			c.waitTicks(13);
		}
		shot("g4_chicken");
		c.runOnClient(mc -> PhoneScreen.test(new Games.Mines(), "mines"));
		c.waitTicks(1);
		mouse(80, 130);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		mouse(14, 48);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		c.waitTicks(3);
		shot("g5_mines");
		f.run(() -> f.n.play(me, "ask", "abc123", ""));
		check("друг зовёт играть", soon(() -> Games.invite != null));
		screen("HOME", null);
		shot("g6_invite_home");
		screen("GAMES", null);
		shot("g6_invite");
		c.runOnClient(mc -> {
			Games.accept();
			PhoneScreen.test(Games.row, "four");
		});
		c.waitTicks(4);
		check("друг узнал о согласии", f.got.stream().anyMatch(x -> x.op().equals("play") && Pkt.s(x.o(), "a").equals("yes")));
		f.run(() -> f.n.play(me, "state", "abc123", "3"));
		c.waitTicks(4);
		screen("PLAY", null);
		mouse(6 + 5 + 22 * 2 + 8, 150);
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(6);
		check("мой ход дошёл", Pkt.s(f.last("play").o(), "m").equals("32"));
		f.run(() -> f.n.play(me, "state", "abc123", "323231"));
		c.waitTicks(6);
		f.run(() -> f.n.play(me, "state", "abc123", "323"));
		c.waitTicks(10);
		shot("g7_four");
		f.run(() -> f.n.play(me, "state", "abc123", "3232314"));
		c.waitTicks(4);
		f.run(() -> f.n.play(me, "no", "abc123", ""));
		c.waitTicks(4);
		c.runOnClient(mc -> {
			Games.leave();
			Games.start(null);
			PhoneScreen.test(Games.row, "four");
			Games.row.put(3);
		});
		check("компьютер ответил", soon(() -> Games.row.moves.length() == 2));
		shot("g8_bot");
		screen("BOOK", null);
		mouse(60, 70);
		c.waitTicks(3);
		shot("p06e_hover");
		c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		c.waitTicks(3);
		check("нажал на имя — пошёл звонок", cl(() -> PhoneState.call != null && !PhoneState.call.video && PhoneState.mine().in));
		c.runOnClient(mc -> PhoneState.hangup());
		c.waitTicks(50);
		close();

		// фейерверки вдалеке: на них вылетала Aurora HUD 2.5.0
		for (int i = 0; i < 6; i++) server.runCommand("summon minecraft:firework_rocket " + (i * 5 - 12) + " -50 " + (18 + i * 3) + " {LifeTime:1,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,components:{\"minecraft:fireworks\":{explosions:[{shape:\"large_ball\",colors:[I;16711680,65280],has_trail:1b,has_twinkle:1b}]}}}}");
		c.waitTicks(30);
		check("фейерверки не роняют игру", cl(() -> net.minecraft.client.Minecraft.getInstance().level != null));

		// группа: чат и звонок втроём
		String gid = c.computeOnClient(mc -> PhoneState.net().makeGroup("Банда", List.of(a, crowd.get(0).n.me)));
		c.waitTicks(12);
		f.run(() -> f.n.text(gid, "Все на базу!"));
		crowd.get(0).run(() -> crowd.get(0).n.text(gid, "Уже бегу"));
		c.waitTicks(12);
		check("сообщения группы пришли", cl(() -> PhoneState.CHATS.containsKey(gid) && PhoneState.CHATS.get(gid).msgs.size() == 2));
		screen("HOME", null);
		shot("p01b_home");
		screen("CHATS", null);
		shot("p30_chats");
		screen("CHAT", gid);
		shot("p31_group_chat");
		screen("GROUP", gid);
		shot("p32_group");
		c.runOnClient(mc -> PhoneScreen.choose("group"));
		screen("SELECT", null);
		shot("p33_new_group");
		screen("RECENT", null);
		shot("p34_recent");
		c.runOnClient(mc -> PhoneState.dial(gid, false));
		c.waitTicks(10);
		f.run(() -> f.n.accept(false));
		c.waitTicks(10);
		crowd.get(0).run(() -> crowd.get(0).n.accept(false));
		check("звонок втроём", soon(() -> PhoneState.talking() && PhoneState.others().stream().allMatch(m -> m.in && m.mode != 0)));
		c.waitTicks(10);
		shot("p35_group_call");
		c.runOnClient(mc -> mc.level.playLocalSound(mc.player.getX() + 2, mc.player.getY(), mc.player.getZ(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1, false));
		c.waitTicks(6);
		System.out.println("PHONETEST звуки у друга: " + f.sounds);
		check("друг слышит наковальню рядом со мной", f.sounds.stream().anyMatch(x -> x.contains("anvil")));
		c.runOnClient(mc -> PhoneState.hangup());
		c.waitTicks(10);
		check("двое остались говорить без меня", f.mic);
		f.run(() -> f.n.hangup());
		c.waitTicks(50);
		close();

		// проверка связи: лицо и эхо
		c.runOnClient(mc -> PhoneState.dial(helper, true));
		c.waitTicks(4);
		check("гудки", soon(() -> Snd.current().equals("dial")));
		check("абонент ответил", soon(PhoneState::talking));
		screen("BOOK", null);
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
		c.getInput().pressKey(InputConstants.KEY_I);
		c.waitTicks(14);
		shot("p09_ring_phone");
		c.runOnClient(mc -> PhoneState.accept(true));
		check("соединились запасным путём", soon(() -> PhoneState.talking() && PhoneState.call.mode == 2) && f.mic);
		c.waitTicks(20);
		shot("p09b_slow");
		c.runOnClient(mc -> PhoneState.net().direct(a, true));
		f.run(() -> f.n.direct(me, true));
		check("оба согласились — напрямую", soon(() -> PhoneState.call.mode == 1));
		c.waitTicks(40);
		check("друг видит моё лицо", f.lastFrame != null);
		long s0f = Cam.sent, ms0 = System.currentTimeMillis();
		c.waitTicks(40);
		System.out.println("PHONETEST видео: кадров в секунду " + (Cam.sent - s0f) * 1000 / (System.currentTimeMillis() - ms0) + ", игра " + c.computeOnClient(mc -> mc.getFps()));
		screen("BOOK", null);
		c.runOnClient(mc -> {
			Fx.mask = 4;
			PhoneScreen.tray(true, 0);
		});
		c.waitTicks(10);
		shot("p44_call_tray");
		c.runOnClient(mc -> {
			PhoneScreen.tray(false, 0);
			PhoneState.state(2, false);
		});
		c.waitTicks(5);
		check("переключил камеру — маска снята", Fx.mask == 0);
		c.runOnClient(mc -> PhoneState.state(1, false));
		c.waitTicks(5);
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
		screen("BOOK", null);
		shot("p12_back_camera");
		c.runOnClient(mc -> {
			mc.gui.setScreen(null);
			PhoneState.state(0, false);
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		c.waitTicks(10);
		shot("p13_third_person");
		check("друг видит телефон у меня в руке", f.last("hold") != null || f.got.stream().anyMatch(x -> x.op().equals("hold")));
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		c.waitTicks(6);
		shot("p13b_back");
		c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
		f.run(() -> f.n.state(0, false));
		c.waitTicks(10);
		shot("p14_hand_voice");
		screen("BOOK", null);
		shot("p15_voice");
		f.run(() -> f.n.hangup());
		c.waitTicks(6);
		check("друг ушёл — конец", cl(() -> PhoneState.call == null));
		shot("p16_ended");
		c.waitTicks(50);
		close();
		c.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeGui();
		});
		screen("BOOK", null);
		shot("p17_scale3");
		close();
		// чужой игрок рядом: сначала с телефоном, потом делает селфи
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
			int i = 0;
			for (String n : new String[]{"Sasasako", "Danik"}) {
				var o = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(n.getBytes()), n));
				o.setId(90000 + i);
				o.setPos(-0.6 + 2.2 * i++, -60, 3.4);
				o.setYRot(150);
				o.setYHeadRot(150);
				o.setYBodyRot(150);
				mc.level.addEntity(o);
			}
		});
		f.run(() -> f.n.hold(1));
		c.waitTicks(12);
		shot("p18_other");
		f.run(() -> f.n.hold(4));
		c.waitTicks(12);
		shot("p19_other_selfie");
		// ушёл в другой мир сервера и вернулся: телефон в его руке должен остаться
		f.run(() -> f.n.where(List.of("лобби"), x -> true));
		c.waitTicks(30);
		f.run(() -> f.n.where(List.of(PhoneClient.room()), x -> true));
		c.waitTicks(40);
		shot("p19b_back");
		f.run(() -> f.n.hold(0));
		c.waitTicks(12);
		shot("p20_other_none");
		c.runOnClient(mc -> PhoneState.dial(a, false));
		soon(() -> f.last("callstate") != null && PhoneState.call != null);
		c.waitTicks(10);
		f.run(() -> f.n.accept(false));
		check("звонок перед выходом", soon(PhoneState::talking));
		buddy = f;
		close();
	}
}
