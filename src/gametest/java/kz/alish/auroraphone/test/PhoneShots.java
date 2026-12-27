package kz.alish.auroraphone.test;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import kz.alish.auroraphone.Pkt;
import kz.alish.auroraphone.client.*;
import kz.alish.auroraphone.server.PhoneServer;
import kz.alish.auroraphone.voice.PhoneVoice;
import kz.alish.auroraphone.voice.VoiceBridge;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/** Полный прогон телефона: один настоящий клиент и двое «игроков» на сервере. */
public class PhoneShots implements FabricClientGameTest {
	private ClientGameTestContext c;
	private TestSingleplayerContext w;
	private int failed;
	private final Map<UUID, List<Pkt>> got = new HashMap<>();
	private final Map<UUID, FakePlayer> fakes = new HashMap<>();
	private UUID me;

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
		c.waitTicks(12);
	}

	private void close() {
		c.runOnClient(mc -> mc.setScreen(null));
		c.waitTicks(2);
	}

	@SuppressWarnings("unchecked")
	private UUID fake(String name, double x, double z) {
		UUID id = UUID.nameUUIDFromBytes(name.getBytes());
		got.put(id, new CopyOnWriteArrayList<>());
		PhoneServer.TAPS.put(id, got.get(id)::add);
		w.getServer().runOnServer(s -> {
			FakePlayer f = FakePlayer.get(s.overworld(), new GameProfile(id, name));
			f.setPos(x, -60, z);
			fakes.put(id, f);
			try {
				var a = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
				var b = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
				a.setAccessible(true);
				b.setAccessible(true);
				((List<ServerPlayer>) a.get(s.getPlayerList())).add(f);
				((Map<UUID, ServerPlayer>) b.get(s.getPlayerList())).put(id, f);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			PhoneServer.of(s).joined(f);
		});
		c.waitTicks(3);
		return id;
	}

	@SuppressWarnings("unchecked")
	private void unfake() {
		w.getServer().runOnServer(s -> {
			for (var e : fakes.entrySet()) {
				PhoneServer.of(s).left(e.getKey());
				try {
					var a = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
					var b = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
					a.setAccessible(true);
					b.setAccessible(true);
					((List<ServerPlayer>) a.get(s.getPlayerList())).remove(e.getValue());
					((Map<UUID, ServerPlayer>) b.get(s.getPlayerList())).remove(e.getKey());
				} catch (Exception x) {
					throw new RuntimeException(x);
				}
			}
		});
	}

	/** «Игрок» нажал что-то в своём телефоне. */
	private void act(UUID who, String op, byte[] data, Object... kv) {
		w.getServer().runOnServer(s -> PhoneServer.of(s).handle(fakes.get(who), data == null ? new Pkt(op, Pkt.j(kv)) : new Pkt(op, Pkt.j(kv), data)));
		c.waitTicks(3);
	}

	private JsonObject lastOf(UUID who, String op) {
		JsonObject r = null;
		for (Pkt p : got.get(who)) if (p.op().equals(op)) r = p.o();
		return r;
	}

	private boolean cl(java.util.function.BooleanSupplier b) {
		return c.computeOnClient(mc -> b.getAsBoolean());
	}

	private static byte[] jpeg(int seed) throws Exception {
		var im = new java.awt.image.BufferedImage(240, 136, 1);
		for (int y = 0; y < 136; y++) for (int x = 0; x < 240; x++) im.setRGB(x, y, y < 60 ? 0x7FB2FF : ((x / 16 + y / 16 + seed) % 2 == 0 ? 0x5B9A3C : 0x6FB04A));
		var o = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(im, "jpg", o);
		return o.toByteArray();
	}

	private long seq = 1;

	/** Пакет с порядковым номером, как у настоящего микрофона. */
	private static de.maxhenkel.voicechat.api.packets.ConvertablePacket numbered(de.maxhenkel.voicechat.api.packets.ConvertablePacket p, long n) {
		return (de.maxhenkel.voicechat.api.packets.ConvertablePacket) java.lang.reflect.Proxy.newProxyInstance(PhoneShots.class.getClassLoader(), new Class<?>[]{de.maxhenkel.voicechat.api.packets.ConvertablePacket.class}, (o, m, a) -> {
			Object r = m.invoke(p, a);
			if (r instanceof de.maxhenkel.voicechat.api.packets.SoundPacket.Builder<?, ?> b) b.sequenceNumber(n);
			return r;
		});
	}

	/** Полсекунды тона 440 Гц через тот же путь, что и настоящий микрофон. */
	private void speak(UUID from) {
		var api = PhoneVoice.server;
		Thread t = new Thread(() -> {
			var enc = api.createEncoder();
			for (int f = 0; f < 40; f++) {
				short[] a = new short[960];
				for (int i = 0; i < 960; i++) a[i] = (short) (9000 * Math.sin(2 * Math.PI * 440 * (f * 960 + i) / 48000.0));
				PhoneVoice.route(api, from, numbered(api.createPacket(), seq++), enc.encode(a));
				try {
					Thread.sleep(20);
				} catch (InterruptedException e) {
					return;
				}
			}
			enc.close();
		});
		t.setUncaughtExceptionHandler((x, e) -> System.out.println("PHONETEST ПЛОХО голос: " + e));
		t.start();
		try {
			t.join(3000);
		} catch (InterruptedException ignored) {
		}
		System.out.println("PHONETEST голос: отправлено " + VoiceBridge.SENT + ", получено " + VoiceBridge.GOT + ", прочее " + VoiceBridge.OTHER + ", каналы " + VoiceBridge.phoneChannels.size());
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
		var save = c.worldBuilder().setUseConsistentSettings(true).create();
		try {
			w = save;
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> {
				mc.options.renderDistance().set(4);
				mc.resizeDisplay();
			});
			me = c.computeOnClient(mc -> mc.player.getUUID());
			w.getServer().runCommand("time set 3000");
			w.getServer().runCommand("setblock 0 -60 4 minecraft:cherry_log");
			w.getServer().runCommand("summon minecraft:cat 1.5 -60 4 {NoAI:1b}");
			w.getServer().runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
			w.getServer().runCommand("tp @a 0.5 -60 0.5 0 10");
			c.waitTicks(60);
			run();
		} catch (Exception e) {
			throw new RuntimeException(e);
		} finally {
			unfake();
			c.waitTicks(3);
			save.close();
		}
		System.out.println("PHONETEST итог: ошибок " + failed);
		if (failed > 0) throw new AssertionError("ошибок: " + failed);
	}

	/** Пройти первую настройку голосового чата и включить звук — как это делает игрок в его окне. */
	private void enableVoice() {
		c.runOnClient(mc -> {
			try {
				Object cfg = Class.forName("de.maxhenkel.voicechat.VoicechatClient").getField("CLIENT_CONFIG").get(null);
				Object e = cfg.getClass().getField("onboardingFinished").get(cfg);
				for (var m : e.getClass().getMethods()) if (m.getName().equals("set") && m.getParameterCount() == 1) {
					m.setAccessible(true);
					m.invoke(e, true);
					break;
				}
				Object st = Class.forName("de.maxhenkel.voicechat.voice.client.ClientManager").getMethod("getPlayerStateManager").invoke(null);
				st.getClass().getMethod("setDisabled", boolean.class).invoke(st, false);
			} catch (Exception e) {
				System.out.println("PHONETEST ПЛОХО включить голос: " + e);
			}
		});
		c.waitTicks(20);
	}

	private void run() throws Exception {
		enableVoice();
		check("сервер телефонии найден", cl(() -> PhoneState.serverHas));
		check("голосовой чат на сервере есть", cl(() -> PhoneState.serverVoice));
		c.getInput().pressKey(GLFW.GLFW_KEY_I);
		c.waitTicks(15);
		check("клавиша I открывает телефон", cl(() -> net.minecraft.client.Minecraft.getInstance().screen instanceof PhoneScreen));
		shot("p01_home");
		String helper = PhoneServer.HELPER.toString();
		screen("CONTACTS", null);
		shot("p02_contacts");

		// переписка с тестовым абонентом: набор с клавиатуры
		screen("CHAT", helper);
		c.getInput().typeChars("Привет, как слышно?");
		c.waitTicks(2);
		c.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
		c.waitTicks(10);
		check("сообщение ушло и пришёл ответ", cl(() -> PhoneState.CHATS.containsKey(helper) && PhoneState.CHATS.get(helper).msgs.size() == 2 && PhoneState.CHATS.get(helper).msgs.get(0).text().equals("Привет, как слышно?")));
		check("прочитано", cl(() -> PhoneState.CHATS.get(helper).peerRead >= PhoneState.CHATS.get(helper).msgs.get(0).id()));
		c.runOnClient(mc -> {
			PhoneState.act("place", "peer", helper);
			Cam.photo(b -> PhoneState.sendPhoto(helper, b));
		});
		c.waitTicks(40);
		long pid = c.computeOnClient(mc -> PhoneState.CHATS.get(helper).msgs.stream().filter(m -> m.type().equals("photo")).mapToLong(PhoneState.Msg::id).findFirst().orElse(0));
		check("фото отправлено", pid > 0);
		check("фото вернулось с сервера", cl(() -> Cam.get("photo" + pid) != null));
		shot("p03_chat");
		screen("CAMERA", helper);
		shot("p04_camera");
		screen("SETTINGS", helper);
		shot("p05_settings");

		// видеозвонок тестовому абоненту
		c.runOnClient(mc -> PhoneState.dial(helper, true));
		c.waitTicks(10);
		check("идёт дозвон", cl(PhoneState::dialing));
		check("гудки", cl(() -> Snd.current().equals("dial")));
		shot("p06_dialing");
		c.waitTicks(60);
		check("абонент ответил", cl(PhoneState::talking));
		check("гудки замолчали", cl(() -> Snd.current().isEmpty()));
		check("внешность приходит", cl(() -> !PhoneState.LOOKS.isEmpty()));
		check("голосовой чат подключён", c.computeOnClient(mc -> PhoneState.mine().mic) == 0);
		speak(me);
		c.waitTicks(28);
		check("свой голос вернулся от абонента (эхо)", VoiceBridge.HEARD.containsKey(VoiceBridge.channel(PhoneServer.HELPER)));
		shot("p07_video_front");
		int f0 = c.computeOnClient(mc -> PhoneState.frames);
		c.runOnClient(mc -> {
			PhoneState.state(2, false, false);
			mc.setScreen(null);
		});
		c.waitTicks(60);
		int f1 = c.computeOnClient(mc -> PhoneState.frames);
		System.out.println("PHONETEST видео: кадров за 3 с " + (f1 - f0) + ", размер " + Cam.lastBytes + " байт");
		check("основная камера передаётся", f1 - f0 > 8);
		shot("p08_overlay");
		c.runOnClient(mc -> PhoneState.hangup());
		c.waitTicks(5);
		check("звонок завершён", cl(() -> PhoneState.call == null));
		w.getServer().runOnServer(s -> check("на сервере линия свободна", PhoneServer.of(s).lineSize(me) == 0));

		c.waitTicks(60);
		// второй игрок
		UUID a = fake("Sasasako", 60, 60), b = fake("Danik", 5, 0);
		check("новый контакт в сети", cl(() -> PhoneState.CONTACTS.containsKey(a.toString()) && PhoneState.CONTACTS.get(a.toString()).online));
		act(a, "msg", null, "peer", me.toString(), "text", "Го на базу, я нашёл алмазы");
		act(a, "msg", null, "peer", "all", "text", "Всем привет!");
		check("непрочитанные", c.computeOnClient(mc -> PhoneState.unreadAll()) == 2);
		c.waitTicks(10);
		shot("p09_toast");
		screen("HOME", null);
		shot("p10_home_unread");
		screen("CHAT", a.toString());
		check("отправитель видит «прочитано»", lastOf(a, "read") != null);
		close();

		act(a, "call", null, "to", me.toString(), "video", true);
		c.waitTicks(8);
		check("входящий звонок", cl(PhoneState::ringing));
		check("звучит мелодия", cl(() -> Snd.current().startsWith("ring")));
		shot("p11_ring_hud");
		act(b, "call", null, "to", me.toString(), "video", false);
		check("занято для третьего", lastOf(b, "ended") != null && Pkt.s(lastOf(b, "ended"), "why").equals("busy"));
		c.getInput().pressKey(GLFW.GLFW_KEY_I);
		c.waitTicks(12);
		shot("p12_ring_phone");
		c.runOnClient(mc -> PhoneState.accept(true));
		c.waitTicks(10);
		check("разговор начался", cl(PhoneState::talking));
		check("на линии двое", Pkt.l(lastOf(a, "callstate"), "secs") >= 0);
		speak(a);
		c.waitTicks(12);
		check("слышно собеседника", VoiceBridge.HEARD.containsKey(VoiceBridge.channel(a)));
		shot("p13_video_player");
		act(a, "state", null, "video", 2, "muted", false, "speaker", false);
		for (int i = 0; i < 4; i++) act(a, "frame", jpeg(i));
		c.waitTicks(6);
		check("видно экран собеседника", cl(() -> Cam.get("frame" + a) != null));
		shot("p14_video_back");

		// микрофон выключен — голос не идёт
		act(a, "state", null, "video", 0, "muted", true, "speaker", false);
		c.waitTicks(8);
		VoiceBridge.HEARD.clear();
		speak(a);
		c.waitTicks(10);
		check("с выключенным микрофоном тишина", VoiceBridge.HEARD.isEmpty());
		act(a, "state", null, "video", 1, "muted", false, "speaker", false);

		// третий в звонке
		c.runOnClient(mc -> PhoneState.act("call", "to", b, "video", false));
		c.waitTicks(5);
		check("третьему звонит", lastOf(b, "callstate") != null);
		act(b, "accept", null, "video", false);
		c.waitTicks(6);
		w.getServer().runOnServer(s -> check("на линии трое", PhoneServer.of(s).lineSize(me) == 3));
		VoiceBridge.HEARD.clear();
		speak(b);
		c.waitTicks(10);
		check("рядом стоящего по телефону не дублируем", VoiceBridge.HEARD.isEmpty());
		w.getServer().runOnServer(s -> fakes.get(b).setPos(80, -60, 0));
		c.waitTicks(8);
		speak(b);
		c.waitTicks(10);
		check("ушёл далеко — слышно по телефону", VoiceBridge.HEARD.containsKey(VoiceBridge.channel(b)));
		shot("p15_group");
		act(b, "hangup", null);
		check("после ухода третьего разговор продолжается", cl(PhoneState::talking));
		act(a, "hangup", null);
		c.waitTicks(4);
		check("второй ушёл — конец", cl(() -> PhoneState.call == null));
		shot("p16_ended");
		close();

		// голосовой звонок, без видео
		c.waitTicks(50);
		c.runOnClient(mc -> PhoneState.dial(a.toString(), false));
		c.waitTicks(4);
		act(a, "accept", null, "video", false);
		screen("HOME", null);
		shot("p17_voice");
		close();
		shot("p18_voice_overlay");
		c.runOnClient(mc -> PhoneState.hangup());
		c.waitTicks(5);

		c.waitTicks(50);
		// отклонил и пропустил
		c.runOnClient(mc -> PhoneState.dial(a.toString(), false));
		c.waitTicks(4);
		act(a, "hangup", null);
		check("отклонён", cl(() -> PhoneState.endText.equals("Звонок отклонён")));
		act(a, "call", null, "to", me.toString(), "video", false);
		act(a, "hangup", null);
		c.waitTicks(4);
		check("пропущенный записан", cl(() -> PhoneState.CHATS.get(a.toString()).msgs.getLast().text().startsWith("missed")));
		check("мелодия замолчала", cl(() -> Snd.current().isEmpty()));

		// чужое и мусор
		int n = got.get(b).size();
		act(a, "msg", null, "peer", me.toString(), "text", "секрет");
		check("чужая переписка третьему не приходит", got.get(b).size() == n);
		act(b, "getphoto", null, "id", pid);
		check("чужое фото не отдаётся", lastOf(b, "photo") == null);
		act(b, "msg", null, "peer", "не-uuid", "text", "x");
		act(b, "call", null, "to", "мусор");
		act(b, "frame", new byte[]{1, 2, 3});
		for (int i = 0; i < 30; i++) {
			int q = i;
			w.getServer().runOnServer(s -> PhoneServer.of(s).handle(fakes.get(b), new Pkt("msg", Pkt.j("peer", me.toString(), "text", "спам " + q))));
		}
		c.waitTicks(4);
		int spam = c.computeOnClient(mc -> PhoneState.CHATS.get(b.toString()).msgs.size());
		check("защита от спама (" + spam + " из 30)", spam < 15);

		c.waitTicks(50);
		screen("CHAT", a.toString());
		shot("p19_chat_calls");
		screen("CHATS", null);
		shot("p20_chats");
		close();
		// ночь и маленький интерфейс
		c.runOnClient(mc -> {
			mc.options.guiScale().set(3);
			mc.resizeDisplay();
		});
		screen("HOME", null);
		shot("p21_scale3");
		close();
		w.getServer().runCommand("give @a auroraphone:phone");
		c.waitTicks(20);
		shot("p22_item");
		w.getServer().runOnServer(s -> {
			for (int i = 0; i < 200; i++) PhoneServer.of(s).tick();
			var f = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("auroraphone/phone.json");
			try {
				check("переписка на диске", java.nio.file.Files.readString(f).contains("алмазы"));
			} catch (Exception e) {
				check("переписка на диске: " + e, false);
			}
		});
	}
}
