package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

/** Чтение чата Twitch анонимно (как гость, через IRC по WebSocket) — авторизация не нужна. */
public final class TwitchChat {
	public record Msg(String nick, int color, String text, long time, boolean mod, boolean broadcaster) {
	}

	public static StreamSettings settings;
	public static final List<Msg> RECENT = new ArrayList<>();
	private static final ConcurrentLinkedQueue<Msg> INBOX = new ConcurrentLinkedQueue<>();
	private static volatile WebSocket ws;
	private static volatile String joined = "";
	private static volatile String status = "не подключён";
	private static long reconnectAt;
	private static int backoff = 2;
	private static String wanted = "";

	private TwitchChat() {
	}

	public static String status() {
		return status;
	}

	public static void tick(Minecraft mc) {
		if (settings == null) return;
		ChatEffects.tick(mc);
		String ch = settings.channel.s().trim().toLowerCase(Locale.ROOT).replace("#", "").replace("https://www.twitch.tv/", "").replace("twitch.tv/", "");
		boolean need = !ch.isEmpty() && (settings.chat.on() || settings.tts.on() || settings.commands.on());
		if (!need) {
			if (ws != null) close();
			status = ch.isEmpty() ? "впиши ник канала" : "выключено";
			wanted = "";
		} else if (!ch.equals(wanted) || ws == null && System.currentTimeMillis() >= reconnectAt) {
			if (!ch.equals(wanted)) backoff = 2;
			wanted = ch;
			connect(ch);
		}
		Msg m;
		while ((m = INBOX.poll()) != null) {
			RECENT.add(m);
			if (RECENT.size() > 30) RECENT.remove(0);
			if (ChatEffects.onMessage(mc, m)) continue;   // команда зрителя — эффект вместо карточки
			ChatBubbles.onMessage(mc, m);
			Tts.onChat(m);
		}
	}

	private static void close() {
		WebSocket w = ws;
		ws = null;
		joined = "";
		if (w != null) try {
			w.abort();
		} catch (Exception ignored) {
		}
	}

	private static void connect(String channel) {
		close();
		status = "подключаюсь к #" + channel + "…";
		reconnectAt = System.currentTimeMillis() + backoff * 1000L;
		backoff = Math.min(60, backoff * 2);
		HttpClient.newHttpClient().newWebSocketBuilder()
				.buildAsync(URI.create("wss://irc-ws.chat.twitch.tv:443"), new Listener(channel))
				.whenComplete((w, err) -> {
					if (err != null) {
						status = "нет связи с Twitch, переподключение…";
						AuroraHud.LOGGER.warn("Twitch: {}", err.toString());
					}
				});
	}

	private static final class Listener implements WebSocket.Listener {
		private final String channel;
		private final StringBuilder buf = new StringBuilder();

		Listener(String channel) {
			this.channel = channel;
		}

		@Override
		public void onOpen(WebSocket w) {
			ws = w;
			w.sendText("CAP REQ :twitch.tv/tags twitch.tv/commands\r\n", true);
			w.sendText("PASS SCHMOOPIIE\r\n", true);
			w.sendText("NICK justinfan" + ThreadLocalRandom.current().nextInt(10000, 99999) + "\r\n", true);
			w.sendText("JOIN #" + channel + "\r\n", true);
			WebSocket.Listener.super.onOpen(w);
		}

		@Override
		public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
			buf.append(data);
			if (last) {
				for (String line : buf.toString().split("\r\n")) handle(w, line);
				buf.setLength(0);
			}
			return WebSocket.Listener.super.onText(w, data, last);
		}

		@Override
		public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
			if (ws == w) {
				ws = null;
				status = "соединение закрыто, переподключение…";
			}
			return null;
		}

		@Override
		public void onError(WebSocket w, Throwable error) {
			if (ws == w) ws = null;
			status = "ошибка связи с Twitch, переподключение…";
		}

		private void handle(WebSocket w, String line) {
			if (line.isEmpty()) return;
			if (line.startsWith("PING")) {
				w.sendText("PONG" + line.substring(4) + "\r\n", true);
				return;
			}
			String tags = "";
			String rest = line;
			if (rest.startsWith("@")) {
				int sp = rest.indexOf(' ');
				tags = rest.substring(1, sp);
				rest = rest.substring(sp + 1);
			}
			if (rest.contains(" JOIN #" + channel)) {
				joined = channel;
				backoff = 2;
				status = "подключён к #" + channel + " ✔";
				return;
			}
			if (rest.contains(" NOTICE ") && rest.toLowerCase(Locale.ROOT).contains("does not exist")) {
				status = "канал #" + channel + " не найден";
				return;
			}
			int pm = rest.indexOf(" PRIVMSG #");
			if (pm < 0) return;
			int colon = rest.indexOf(" :", pm);
			if (colon < 0) return;
			String text = rest.substring(colon + 2);
			String login = rest.startsWith(":") ? rest.substring(1, rest.indexOf('!') > 0 ? rest.indexOf('!') : pm) : "?";
			String nick = tag(tags, "display-name");
			if (nick == null || nick.isEmpty()) nick = login;
			int color = parseColor(tag(tags, "color"), login);
			String badges = tag(tags, "badges");
			boolean mod = badges != null && badges.contains("moderator");
			boolean bc = badges != null && badges.contains("broadcaster");
			if (text.startsWith("\u0001ACTION ")) text = text.substring(8).replace("\u0001", "");
			INBOX.add(new Msg(nick, color, text, System.currentTimeMillis(), mod, bc));
		}
	}

	private static String tag(String tags, String key) {
		for (String kv : tags.split(";")) {
			int e = kv.indexOf('=');
			if (e > 0 && kv.substring(0, e).equals(key)) return kv.substring(e + 1).replace("\\s", " ");
		}
		return null;
	}

	private static final int[] DEFAULT_COLORS = {0xFF0000, 0x0000FF, 0x00FF00, 0xB22222, 0xFF7F50, 0x9ACD32, 0xFF4500, 0x2E8B57, 0xDAA520,
			0xD2691E, 0x5F9EA0, 0x1E90FF, 0xFF69B4, 0x8A2BE2, 0x00FF7F};

	private static int parseColor(String c, String login) {
		int rgb;
		if (c != null && c.startsWith("#") && c.length() == 7) {
			try {
				rgb = Integer.parseInt(c.substring(1), 16);
			} catch (Exception e) {
				rgb = DEFAULT_COLORS[Math.floorMod(login.hashCode(), DEFAULT_COLORS.length)];
			}
		} else rgb = DEFAULT_COLORS[Math.floorMod(login.hashCode(), DEFAULT_COLORS.length)];
		// слишком тёмные ники на тёмной плашке не читаются — осветляем
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		float lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
		if (lum < 0.45f) {
			float k = (0.45f - lum) / 0.55f + 0.3f;
			r += (int) ((255 - r) * k);
			g += (int) ((255 - g) * k);
			b += (int) ((255 - b) * k);
		}
		return 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
	}

	/** Тестовое сообщение (кнопка в настройках). */
	public static void test() {
		String[] nicks = {"Зритель_228", "kotik_mur", "MineFan", "Ender_Girl"};
		String[] texts = {"привет! как дела?", "го на сервер вместе", "лучший стрим!!", "а что строишь?"};
		int i = ThreadLocalRandom.current().nextInt(nicks.length);
		INBOX.add(new Msg(nicks[i], parseColor(null, nicks[i]), texts[i], System.currentTimeMillis(), false, false));
	}
}
