package kz.alish.aurorahud.test;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.gui.ConfigScreen;
import kz.alish.aurorahud.gui.Finder;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.stream.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

/** 2.7: чат стрима в углу, вопросы в мире, ответы, связь с TikTok и Twitch. */
public class ChatShots implements FabricClientGameTest {
	/** Крошечный WebSocket-сервер для проверки. */
	static final class Ws {
		final ServerSocket ss;
		final List<Socket> clients = new CopyOnWriteArrayList<>();
		final List<String> got = new CopyOnWriteArrayList<>();
		final boolean irc;
		volatile boolean origin;
		volatile String hello;

		Ws(boolean irc) throws IOException {
			this.irc = irc;
			ss = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
			Thread t = new Thread(() -> {
				while (true) try {
					Socket s = ss.accept();
					new Thread(() -> serve(s)).start();
				} catch (IOException e) {
					return;
				}
			});
			t.setDaemon(true);
			t.start();
		}

		String url() {
			return "ws://127.0.0.1:" + ss.getLocalPort() + "/";
		}

		void serve(Socket s) {
			try {
				DataInputStream in = new DataInputStream(s.getInputStream());
				StringBuilder b = new StringBuilder();
				while (!b.toString().endsWith("\r\n\r\n")) b.append((char) in.readUnsignedByte());
				String key = "";
				for (String l : b.toString().split("\r\n")) {
					if (l.toLowerCase().startsWith("sec-websocket-key:")) key = l.substring(18).trim();
					if (l.toLowerCase().startsWith("origin:")) origin = true;
				}
				String acc = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes()));
				s.getOutputStream().write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + acc + "\r\n\r\n").getBytes());
				clients.add(s);
				if (hello != null) one(s, hello);
				while (true) {
					int op = in.readUnsignedByte() & 15, n = in.readUnsignedByte() & 127;
					if (n == 126) n = in.readUnsignedShort();
					byte[] m = new byte[4], d = new byte[n];
					in.readFully(m);
					in.readFully(d);
					for (int i = 0; i < n; i++) d[i] ^= m[i & 3];
					if (op == 8) break;
					if (op == 9) {
						synchronized (s) {
							s.getOutputStream().write(new byte[]{(byte) 0x8A, 0});
						}
						continue;
					}
					String t = new String(d, StandardCharsets.UTF_8);
					got.add(t);
					if (irc && t.startsWith("JOIN")) one(s, ":justinfan!j@j JOIN " + t.substring(5));
				}
			} catch (Exception ignored) {
			}
			clients.remove(s);
		}

		static void one(Socket s, String t) throws IOException {
			byte[] d = t.getBytes(StandardCharsets.UTF_8);
			ByteArrayOutputStream o = new ByteArrayOutputStream();
			o.write(0x81);
			if (d.length < 126) o.write(d.length);
			else {
				o.write(126);
				o.write(d.length >> 8);
				o.write(d.length);
			}
			o.write(d);
			synchronized (s) {
				s.getOutputStream().write(o.toByteArray());
			}
		}

		void send(String t) {
			for (Socket s : clients) try {
				one(s, t);
			} catch (IOException ignored) {
			}
		}

		void drop() {
			for (Socket s : clients) try {
				s.close();
			} catch (IOException ignored) {
			}
		}
	}

	private int failed, id;

	private void check(String n, boolean ok) {
		System.out.println("MENUTEST " + (ok ? "ок    " : "ПЛОХО ") + n);
		if (!ok) failed++;
	}

	private String tt(String ev, String nick, String text) {
		return "{\"event\":\"" + ev + "\",\"data\":{\"uniqueId\":\"u_" + nick + "\",\"nickname\":\"" + nick + "\",\"msgId\":\"" + ++id + "\",\"comment\":\"" + text + "\",\"giftName\":\"Роза\",\"giftType\":1,\"repeatEnd\":true,\"repeatCount\":5}}";
	}

	private void key(ClientGameTestContext c, int k) {
		c.getInput().pressKey(k);
		c.waitTicks(4);
	}

	private void look(ClientGameTestContext c, WorldPanels.Panel p, double x, double y) {
		for (int i = 0; i < 3; i++) {
			c.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, WorldPanels.point(p, x, y)));
			c.waitTicks(5);
			System.out.println("MENUTEST прицел " + x + "," + y + " → " + c.computeOnClient(mc -> WorldPanels.under(p) + " yaw " + mc.player.getYRot() + " pitch " + mc.player.getXRot() + " глаз " + mc.player.getEyePosition() + " камера " + mc.gameRenderer.mainCamera().position() + " панель " + p.pos() + " точка " + WorldPanels.point(p, x, y)));
		}
	}

	private void poll(ClientGameTestContext c, Ws tt, Ws irc) {
		// накладка открыта: опрос уходит в OBS той же командой, что из пульта
		tt.got.clear();
		key(c, InputConstants.KEY_COMMA);
		check("клавиша открывает опрос", c.computeOnClient(mc -> mc.gui.screen() instanceof PollScreen));
		c.takeScreenshot("p1_form");
		c.getInput().typeChars("Куда идём?");
		key(c, InputConstants.KEY_RETURN);
		c.getInput().typeChars("Незер");
		key(c, InputConstants.KEY_RETURN);
		c.getInput().typeChars("Край");
		c.waitTicks(4);
		c.takeScreenshot("p2_typed");
		key(c, InputConstants.KEY_RETURN);
		c.waitTicks(6);
		check("в OBS ушло: " + tt.got, tt.got.stream().anyMatch(x -> x.contains("\"a\":\"poll\"") && x.contains("Куда идём?") && x.contains("\"x\":\"Незер\"") && x.contains("\"y\":\"Край\"") && x.contains("\"sec\":\"60\"")));
		tt.send("{\"event\":\"state\",\"data\":{\"scene\":\"🎮 Игра\",\"kind\":\"poll\",\"q\":[],\"poll\":{\"q\":\"Куда идём?\",\"o\":[\"Незер\",\"Край\"],\"n\":[9,4],\"left\":48,\"end\":false}}}");
		c.waitTicks(30);
		c.takeScreenshot("p3_running");
		check("голоса видны", c.computeOnClient(mc -> Polls.view().votes()) == 13 && c.computeOnClient(mc -> Polls.view().left()) < 48);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(10);
		c.takeScreenshot("p4_hud");
		c.runOnClient(mc -> Polls.more());
		c.runOnClient(mc -> Polls.end());
		c.waitTicks(6);
		check("+30 и завершить", tt.got.stream().anyMatch(x -> x.contains("pollmore")) && tt.got.stream().anyMatch(x -> x.contains("pollend")));
		tt.send("{\"event\":\"state\",\"data\":{\"scene\":\"🎮 Игра\",\"kind\":\"poll\",\"q\":[],\"poll\":{\"q\":\"Куда идём?\",\"o\":[\"Незер\",\"Край\"],\"n\":[9,4],\"left\":0,\"end\":true}}}");
		c.runOnClient(mc -> mc.gui.setScreen(new PollScreen(null)));
		c.waitTicks(30);
		c.takeScreenshot("p5_end");
		tt.send("{\"event\":\"state\",\"data\":{\"scene\":\"🎮 Игра\",\"kind\":\"game\",\"q\":[],\"poll\":null,\"game\":{\"k\":\"raf\",\"n\":5}}}");
		c.waitTicks(10);
		c.takeScreenshot("p6_games");
		check("розыгрыш виден", c.computeOnClient(mc -> Polls.raffle()));
		c.runOnClient(mc -> mc.gui.setScreen(new kz.alish.aurorahud.stream.GamesScreen(null)));
		c.waitTicks(20);
		c.takeScreenshot("p7_together");
		tt.got.clear();
		c.runOnClient(mc -> Polls.remote("play", "x", "boss"));
		c.waitTicks(6);
		check("игра ушла в OBS: " + tt.got, tt.got.stream().anyMatch(x -> x.contains("\"a\":\"play\"") && x.contains("\"x\":\"boss\"")));
		tt.send("{\"event\":\"state\",\"data\":{\"scene\":\"🎮 Игра\",\"kind\":\"game\",\"q\":[],\"poll\":null,\"game\":{\"k\":\"play\",\"id\":\"quiz\",\"t\":\"Викторина\",\"n\":0,\"x\":\"2: Крипер\",\"win\":\"\"}}}");
		c.waitTicks(10);
		check("ответ не виден: " + c.computeOnClient(mc -> Polls.game()), c.computeOnClient(mc -> Polls.game()).equals("Викторина"));
		c.takeScreenshot("p8_quiz");
		c.runOnClient(mc -> mc.gui.setScreen(null));
		// OBS закрыт: считаем сами по обоим чатам
		tt.drop();
		c.waitTicks(4);
		check("накладки нет", !c.computeOnClient(mc -> Polls.onStream()));
		check("одного варианта мало", c.computeOnClient(mc -> Polls.start("x", List.of("a", " "), 60)) != null);
		c.runOnClient(mc -> Polls.start("Дом или замок?", List.of("Дом", "Замок", "Мост"), 60));
		for (int i = 0; i < 200 && tt.clients.isEmpty(); i++) c.waitTicks(4);
		c.waitTicks(10);
		tt.send(tt("chat", "Аня", "1"));
		tt.send(tt("chat", "Боря", "2 замок"));
		tt.send(tt("chat", "Вика", "12"));
		tt.send(tt("chat", "Аня", "2"));
		irc.send(":gosha!k@k PRIVMSG #finioxx :3");
		c.waitTicks(12);
		int[] n = c.computeOnClient(mc -> Polls.view().n().clone());
		check("голоса сами: " + Arrays.toString(n), n[0] == 0 && n[1] == 2 && n[2] == 1);
		c.runOnClient(mc -> Polls.end());
		c.waitTicks(4);
		check("итог", c.computeOnClient(mc -> Polls.view().end() && Polls.view().best().equals(List.of("Замок"))));
		c.runOnClient(mc -> Polls.hide());
		check("убрал", c.computeOnClient(mc -> Polls.view() == null));
		check("недавние помнит", c.computeOnClient(mc -> Polls.recent().getFirst().q().equals("Дом или замок?")));
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getenv("AURORA_CLEAN") != null) return;
		c.runOnClient(mc -> TwitchChat.settings.channel.set("finioxx"));
		Ws tt, irc;
		try {
			tt = new Ws(false);
			irc = new Ws(true);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		tt.hello = "{\"event\":\"past\",\"data\":[{\"uniqueId\":\"old\",\"nickname\":\"Ранний\",\"msgId\":\"p1\",\"comment\":\"когда начнём\",\"at\":" + (System.currentTimeMillis() - 120000) + "}]}";
		c.runOnClient(mc -> {
			TikTokChat.address = tt.url();
			TwitchChat.address = irc.url();
			TwitchChat.settings.channel.set("");
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(3);
			mc.options.framerateLimit().set(30);
			mc.getLanguageManager().setSelected("ru_ru");
			mc.reloadResourcePacks();
		});
		c.waitTicks(80);
		c.runOnClient(mc -> TwitchChat.settings.channel.set("finioxx"));
		String[] yes = {"как дела", "привет как тебя зовут", "а во что играешь", "лол?", "ты откуда", "играешь ли ты в бедварс"}, no = {"красавчик", "топ стрим", "привет финик", "???", "что"};
		for (String s : yes) check("вопрос: " + s, StreamFeed.isAsk(s));
		for (String s : no) check("не вопрос: " + s, !StreamFeed.isAsk(s));
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> mc.resizeGui());
			w.getServer().runCommand("time set noon");
			for (int i = 0; i < 200 && (tt.clients.isEmpty() || irc.clients.isEmpty()); i++) c.waitTicks(4);
			c.waitTicks(20);
			c.runOnClient(mc -> kz.alish.aurorahud.extras.ExtrasFx.settings.time.set(kz.alish.aurorahud.extras.ExtrasSettings.TimeMode.NIGHT));
			c.waitTicks(4);
			check("своё время: ночь", c.computeOnClient(mc -> mc.level.getOverworldClockTime()) == 18000);
			c.takeScreenshot("c0_night");
			c.runOnClient(mc -> kz.alish.aurorahud.extras.ExtrasFx.settings.time.set(kz.alish.aurorahud.extras.ExtrasSettings.TimeMode.OFF));
			c.runOnClient(mc -> mc.gui.setScreen(new kz.alish.aurorahud.gui.ConfigScreen(null)));
			c.waitTicks(3);
			check("в меню включён ввод букв", c.computeOnClient(mc -> org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(mc.getWindow().handle())));
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.waitTicks(3);
			check("в игре ввод букв выключен", !c.computeOnClient(mc -> org.lwjgl.sdl.SDLKeyboard.SDL_TextInputActive(mc.getWindow().handle())));
			check("связь с TikTok, без Origin", tt.clients.size() == 1 && !tt.origin);
			check("Twitch: строки по порядку " + irc.got.size(), irc.got.size() == 4 && irc.got.get(0).startsWith("CAP") && irc.got.get(3).startsWith("JOIN #finioxx"));
			check("Twitch подключён: " + TwitchChat.status(), TwitchChat.status().contains("✔"));
			check("раннее сообщение пришло", c.computeOnClient(mc -> StreamFeed.LOG.size()) == 1);
			tt.send("{\"event\":\"room\",\"data\":{\"roomId\":\"1\",\"followers\":2357,\"likes\":12400,\"viewers\":57}}");
			tt.send("{\"event\":\"state\",\"data\":{\"scene\":\"🎮 Игра\",\"kind\":null,\"q\":[]}}");
			tt.send(tt("chat", "Аружан", "привет, крутой скин!"));
			tt.send(tt("follow", "Данияр", ""));
			tt.send(tt("chat", "Маша", "а во что будем играть сегодня вечером? можно с тобой на сервер зайти, я давно хочу построить большой дом рядом со спавном и позвать друзей"));
			tt.send(tt("gift", "Тимур", ""));
			tt.send(tt("chat", "Ким", "ты откуда"));
			irc.send("@badges=moderator/1;color=#1E90FF;display-name=Kotik;id=aaa :kotik!k@k PRIVMSG #finioxx :сколько лет моду?\r\n@id=bbb;display-name=Spam :spam!k@k PRIVMSG #finioxx :купи рекламу\r\n");
			c.waitTicks(30);
			check("в чате всё: " + c.computeOnClient(mc -> StreamFeed.LOG.size()), StreamFeed.LOG.size() == 8);
			tt.send("{\"event\":\"like\",\"data\":{\"uniqueId\":\"x\",\"nickname\":\"Саша\",\"likeCount\":15,\"totalLikeCount\":12415}}");
			c.waitTicks(4);
			check("счётчики: " + TikTokChat.likes + " " + TikTokChat.followers + " " + TikTokChat.viewers + " " + TikTokChat.gifts, TikTokChat.likes == 12415 && TikTokChat.followers == 2358 && TikTokChat.viewers == 57 && TikTokChat.gifts == 5);
			check("вопросы только со знаком ?: " + Questions.LIST.size(), Questions.LIST.size() == 2);
			check("панелей с подарком 3: " + WorldPanels.ALL.size(), WorldPanels.ALL.size() == 3);
			c.waitTicks(10);
			c.takeScreenshot("c1_world");
			irc.send("@target-msg-id=bbb :tmi.twitch.tv CLEARMSG #finioxx :купи рекламу");
			c.waitTicks(6);
			check("стёртое модератором пропало", StreamFeed.LOG.size() == 7);
			// панель стоит на месте, когда я ухожу и отворачиваюсь
			var first = c.computeOnClient(mc -> WorldPanels.of(Questions.LIST.getFirst()));
			var was = first.pos();
			float wasYaw = first.yaw();
			w.getServer().runCommand("execute as @a at @s run tp @s ~4 ~ ~-3 25 0");
			c.waitTicks(20);
			check("стоит на месте и не поворачивается", first.pos().equals(was) && first.yaw() == wasYaw);
			c.takeScreenshot("c2_stays");
			// тащим за ручку; остальные убираем, чтобы не закрывали
			c.runOnClient(mc -> {
				for (var q : List.copyOf(Questions.LIST)) if (q != first.question) Questions.remove(q);
				WorldPanels.settings.gifts.set(false);
				WorldPanels.settings.answerSeconds.set(60);
			});
			c.waitTicks(10);
			look(c, first, 20, 9);
			c.takeScreenshot("c3_aim");
			c.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(4);
			check("взял прицелом", WorldPanels.held() == first);
			c.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() - 45));
			c.waitTicks(6);
			c.getInput().scroll(-3);
			c.waitTicks(12);
			c.takeScreenshot("c4_drag");
			c.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(4);
			var put = first.pos();
			check("перенёс: " + String.format("%.2f", put.distanceTo(was)), WorldPanels.held() == null && put.distanceTo(was) > 2);
			c.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 60));
			c.waitTicks(10);
			check("осталась, где поставил", first.pos().distanceTo(put) < 0.3);
			// кнопка «Ответить»
			check("OBS: на игровой сцене молчим", tt.got.isEmpty());
			tt.send("{\"event\":\"state\",\"data\":{\"scene\":\"🗨 Разговоры\",\"kind\":\"ask\",\"cur\":null,\"q\":[]}}");
			look(c, first, -30, -12);
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
			c.waitTicks(5);
			check("«Ответить» открывает ввод", c.computeOnClient(mc -> mc.gui.screen() instanceof kz.alish.aurorahud.gui.TextInputScreen));
			c.getInput().typeChars("Скоро узнаете!");
			key(c, InputConstants.KEY_RETURN);
			c.waitTicks(10);
			check("ответ записан", "Скоро узнаете!".equals(first.question.answer));
			check("OBS получил ответ", tt.got.stream().anyMatch(x -> x.contains("\"pin\"") && x.contains("Скоро узнаете!")));
			look(c, first, 60, 40);
			c.takeScreenshot("c5_answer");
			// кнопка «Убрать», блок сзади цел
			look(c, first, 30, -12);
			c.takeScreenshot("c6_remove");
			int n = Questions.LIST.size();
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(8);
			check("«Убрать» убирает", Questions.LIST.size() == n - 1 && !Questions.LIST.contains(first.question));
			key(c, InputConstants.KEY_LEFT);
			check("← возвращает", Questions.LIST.contains(first.question));
			w.getServer().runCommand("tp @a ~40 ~ ~ 0 0");
			c.waitTicks(25);
			check("ушёл далеко — табличка осталась", first.question != null && c.computeOnClient(mc -> WorldPanels.of(first.question).pos().distanceTo(mc.player.getEyePosition())) > 20);
			key(c, InputConstants.KEY_RIGHT);
			check("→ зовёт к себе", c.computeOnClient(mc -> WorldPanels.of(first.question).pos().distanceTo(mc.player.getEyePosition())) < 8);
			for (int i = 0; i < 6; i++) tt.send(tt("chat", "Гость" + i, "вопрос номер " + i + "?"));
			c.waitTicks(30);
			check("сразу не больше четырёх: " + WorldPanels.ALL.size(), WorldPanels.ALL.stream().filter(p -> p.question != null).count() == 4 && Questions.LIST.size() == 7);
			c.takeScreenshot("c13_many");
			check("четыре панели не налезают", c.computeOnClient(mc -> WorldPanels.overlaps()) == 0);
			key(c, InputConstants.KEY_DOWN);
			check("↓ убирает", Questions.LIST.size() == 6);
			c.runOnClient(mc -> mc.player.setYRot(180));
			key(c, InputConstants.KEY_RIGHT);
			c.waitTicks(20);
			c.takeScreenshot("c14_recall");
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			c.waitTicks(10);
			c.takeScreenshot("c15_third");
			c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			// следование: сначала выключено, включаем сами
			check("по умолчанию стоят", WorldPanels.settings.follow.e() == PanelSettings.Follow.STAY);
			c.runOnClient(mc -> WorldPanels.settings.follow.set(PanelSettings.Follow.AUTO));
			c.runOnClient(mc -> mc.player.setYRot(0));
			key(c, InputConstants.KEY_RIGHT);
			c.waitTicks(25);
			var fp = c.computeOnClient(mc -> WorldPanels.ALL.getFirst());
			double d0 = c.computeOnClient(mc -> fp.pos().distanceTo(mc.player.getEyePosition()));
			var before = fp.pos();
			w.getServer().runCommand("execute as @a at @s run summon oak_boat ~ ~ ~ {Tags:[\"b\"]}");
			w.getServer().runCommand("ride @p mount @e[tag=b,limit=1]");
			c.waitTicks(10);
			check("в лодке — режим «за мной»", c.computeOnClient(mc -> mc.player.isPassenger() && WorldPanels.following(mc)));
			c.getInput().holdKey(InputConstants.KEY_W);
			c.waitTicks(60);
			c.takeScreenshot("c17_boat");
			c.getInput().releaseKey(InputConstants.KEY_W);
			double moved = fp.pos().distanceTo(before), d1 = c.computeOnClient(mc -> fp.pos().distanceTo(mc.player.getEyePosition()));
			check(String.format("лодка: панель проехала %.1f, расстояние %.1f → %.1f", moved, d0, d1), moved > 1 && Math.abs(d1 - d0) < 1.2);
			w.getServer().runCommand("ride @p dismount");
			w.getServer().runCommand("kill @e[tag=b]");
			c.waitTicks(20);
			check("вышел — снова стоят", !c.computeOnClient(WorldPanels::following));
			var stay = fp.pos();
			w.getServer().runCommand("execute as @a at @s run tp @s ~3 ~ ~2");
			c.waitTicks(15);
			check("пешком не следуют", fp.pos().distanceTo(stay) < 0.05);
			key(c, InputConstants.KEY_X);
			check("X переключает: " + WorldPanels.settings.follow.e(), WorldPanels.settings.follow.e() == PanelSettings.Follow.ALWAYS);
			c.waitTicks(4);
			w.getServer().runCommand("execute as @a at @s run tp @s ~5 ~ ~5");
			c.waitTicks(15);
			check(String.format("«всегда»: сдвинулась на %.1f", fp.pos().distanceTo(stay)), fp.pos().distanceTo(stay) > 5);
			c.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 170));
			c.waitTicks(30);
			c.takeScreenshot("c18_turned");
			check("развернулся — панель снова впереди", c.computeOnClient(mc -> fp.pos().subtract(mc.player.getEyePosition()).multiply(1, 0, 1).normalize().dot(mc.player.getLookAngle())) > 0.9);
			key(c, InputConstants.KEY_X);
			key(c, InputConstants.KEY_X);
			check("X по кругу", WorldPanels.settings.follow.e() == PanelSettings.Follow.AUTO);
			// как у Алиша: широкий обзор, смайлы и «красивые» ники
			c.runOnClient(mc -> {
				Questions.clear();
				mc.options.fov().set(103);
				mc.player.setYRot(0);
				mc.player.setXRot(0);
				WorldPanels.settings.gifts.set(true);
			});
			c.waitTicks(10);
			tt.send(tt("chat", "𝚝𝚝𝙺𝚘𝚏𝚎𝚢𝚘𝚌𝚑𝚎𝚔", "привет 😂😂🔥 ты с какого города? 🇰🇿❤️"));
			tt.send(tt("chat", "🎄𝐓𝐖𝐈𝐗_𝟎𝟏𝟒🇷🇺", "а можно с вами играть? я уже давно смотрю тебя и строю похожий дом, но у меня не получается крыша, подскажи пожалуйста как её сделать ровной 🥺🙏"));
			tt.send(tt("gift", "꧁༒♛Bogdan♛༒꧂", ""));
			tt.send(tt("chat", "raccoon🎄", "[laughwithtears] [heart] топ"));
			tt.send(tt("chat", "Дима👨‍👩‍👧👍🏽", "+++"));
			tt.send(tt("emote", "стикерщик", "[стикер]"));
			c.waitTicks(30);
			check("стикер дошёл", StreamFeed.LOG.stream().anyMatch(m -> m.nick().equals("стикерщик")));
			check("буквы ника: " + ChatText.clean("𝚝𝚝𝙺𝚘𝚏𝚎𝚢"), ChatText.clean("𝚝𝚝𝙺𝚘𝚏𝚎𝚢").equals("ttKofey"));
			check("флаг — один знак", ChatText.clean("🇰🇿").length() == 1 && ChatText.clean("👨‍👩‍👧").length() == 1 && ChatText.clean("👍🏽").length() == 1);
			check("обычный текст не меняется", ChatText.clean("Привет, как дела? Қазақша №5 ёй <3 100%").equals("Привет, как дела? Қазақша №5 ёй <3 100%"));
			c.takeScreenshot("d1_front");
			check("панели не налезают", c.computeOnClient(mc -> WorldPanels.overlaps()) == 0);
			for (int i = 1; i < 4; i++) {
				int y = i * 17;
				c.runOnClient(mc -> mc.player.setYRot(y));
				c.waitTicks(8);
				c.takeScreenshot("d2_turn" + i);
			}
			var dp = c.computeOnClient(mc -> WorldPanels.ALL.getFirst());
			// обходим табличку: сбоку и сзади
			var at = c.computeOnClient(mc -> dp.pos());
			float ay = dp.yaw();
			String[] steps = {"3 ~ ~-1", "4 ~ ~3", "0 ~ ~6.5"};
			for (int i = 0; i < 3; i++) {
				w.getServer().runCommand("execute as @a at @s run tp @s ~" + steps[i]);
				c.waitTicks(6);
				c.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at.add(0, -0.6, 0)));
				c.waitTicks(6);
				c.takeScreenshot("d5_walk" + i);
				w.getServer().runCommand("execute as @a at @s run tp @s ~-" + steps[i].split(" ")[0] + " ~ ~" + (steps[i].split("~")[2].startsWith("-") ? "1" : "-" + steps[i].split("~")[2]));
				c.waitTicks(4);
			}
			check("обошёл — не сдвинулась", dp.pos().equals(at) && dp.yaw() == ay);
			look(c, dp, 60, 40);
			c.takeScreenshot("d3_aim");
			look(c, dp, 30, -12);
			c.takeScreenshot("d4_button");
			c.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(8);
			check("«Убрать» при широком обзоре", !WorldPanels.ALL.contains(dp));
			check("список игроков безопасен", c.computeOnClient(mc -> {
				for (var fl : net.minecraft.client.multiplayer.ClientPacketListener.class.getDeclaredFields()) if (fl.getName().equals("playerInfoMap")) try {
					fl.setAccessible(true);
					return fl.get(mc.getConnection()) instanceof ConcurrentHashMap;
				} catch (ReflectiveOperationException e) {
					return false;
				}
				return false;
			}));
			c.runOnClient(mc -> mc.options.fov().set(70));
			// без панели под прицелом мышь работает как обычно
			c.runOnClient(mc -> Questions.clear());
			w.getServer().runCommand("gamemode creative @a");
			w.getServer().runCommand("tp @a ~ ~ ~ 0 60");
			c.waitTicks(10);
			var hit = c.computeOnClient(mc -> ((net.minecraft.world.phys.BlockHitResult) mc.hitResult).getBlockPos());
			c.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			c.waitTicks(5);
			check("блоки ломаются как раньше", c.computeOnClient(mc -> mc.level.getBlockState(hit).isAir()));
			c.runOnClient(mc -> mc.player.setXRot(0));
			tt.send(tt("chat", "Маша", "а во что будем играть сегодня вечером? можно с тобой на сервер зайти?"));
			for (int i = 0; i < 250; i++) tt.send(tt("chat", "Зритель" + i % 9, "сообщение номер " + i));
			c.waitTicks(20);
			check("250 сообщений залпом дошли", StreamFeed.LOG.stream().filter(m -> m.text().startsWith("сообщение номер")).count() == 250);
			poll(c, tt, irc);
			tt.send("{\"event\":\"chat\",\"data\":{\"nickname\":null}}");
			tt.send("мусор");
			tt.drop();
			irc.drop();
			c.waitTicks(10);
			for (int i = 0; i < 200 && (tt.clients.isEmpty() || irc.clients.isEmpty()); i++) c.waitTicks(4);
			tt.send(tt("chat", "После", "связь вернулась"));
			irc.send(":vasya!k@k PRIVMSG #finioxx :и тут тоже");
			c.waitTicks(20);
			check("после обрыва оба чата вернулись", StreamFeed.LOG.stream().anyMatch(m -> m.text().equals("связь вернулась")) && StreamFeed.LOG.stream().anyMatch(m -> m.text().equals("и тут тоже")));
			check("ранний вопрос не задвоился", Questions.LIST.stream().filter(q -> q.msg.nick().equals("Ранний")).count() <= 1 && StreamFeed.LOG.stream().filter(m -> m.nick().equals("Ранний")).count() <= 1);
			key(c, InputConstants.KEY_Z);
			check("Z открывает список", c.computeOnClient(mc -> mc.gui.screen() instanceof StreamChatScreen));
			c.runOnClient(mc -> StreamChatScreen.tab(false));
			c.waitTicks(8);
			c.takeScreenshot("c7_list");
			c.runOnClient(mc -> StreamChatScreen.tab(true));
			c.waitTicks(20);
			c.takeScreenshot("c8_log");
			c.setScreen(() -> new ConfigScreen(null, "stream"));
			c.waitTicks(12);
			c.takeScreenshot("c9_settings");
			c.setScreen(() -> new ConfigScreen(null, "stream_chat"));
			c.waitTicks(12);
			c.takeScreenshot("c10_corner");
			c.setScreen(() -> new ConfigScreen(null, "stream_panels"));
			c.waitTicks(12);
			c.takeScreenshot("c16_panels");
			c.runOnClient(mc -> mc.gui.setScreen(null));
			c.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.resizeGui();
			});
			c.waitTicks(10);
			c.takeScreenshot("c11_scale3");
			c.runOnClient(mc -> Questions.clear());
			c.waitTicks(10);
			c.takeScreenshot("c12_none");
			for (String[] q : new String[][]{{"чат", "stream"}, {"тикток", "stream"}, {"вопросы", "stream_panels"}, {"лайки", "stream_chat"}, {"подарки", "stream"}, {"опрос", "stream_poll"}}) {
				String b = c.computeOnClient(mc -> best(q[0]));
				check("поиск «" + q[0] + "» → " + b, b.startsWith(q[1]));
			}
		}
		System.out.println("MENUTEST ошибок " + failed);
		if (failed > 0) throw new AssertionError("ошибок: " + failed);
	}

	private static String best(String q) {
		int b = 0;
		String id = "";
		for (var g : HudManager.get().groups()) {
			String words;
			try {
				var m = Finder.class.getDeclaredMethod("words", String.class);
				m.setAccessible(true);
				words = (String) m.invoke(null, g.id);
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			int s = Finder.score(q, g.title, g.description + " " + words);
			if (s > b) {
				b = s;
				id = g.id;
			}
		}
		return id;
	}
}
