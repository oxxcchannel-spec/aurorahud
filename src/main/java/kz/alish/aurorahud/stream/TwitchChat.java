package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

/** Чтение чата Twitch анонимно (как гость, через IRC по WebSocket) — авторизация не нужна. */
public final class TwitchChat {
	/** event — «подписался», подарок и т. п.; ask — зритель сам отметил как вопрос; past — было до запуска игры. */
	public record Msg(String nick, int color, String text, long time, boolean mod, boolean broadcaster, StreamFeed.Source src, String id, String user, boolean event, boolean ask, boolean past) {
	}

	public static StreamSettings settings;
	static final ConcurrentLinkedQueue<Msg> INBOX = new ConcurrentLinkedQueue<>();
	private static volatile WebSocket ws;
	private static volatile String joined = "";
	private static volatile int gen;
	private static volatile long heard;
	private static volatile boolean pinged;
	private static volatile Listener link;
	private static HttpClient http;
	private static volatile String status = "не подключён";
	private static long reconnectAt;
	private static int backoff = 2;
	private static String wanted = "";
	/** Меняется только в проверках. */
	public static String address = "wss://irc-ws.chat.twitch.tv:443";

	private TwitchChat() {
	}

	public static String status() {
		return status;
	}

	public static void tick(Minecraft mc) {
		if (settings == null) return;
		ChatEffects.tick(mc);
		TikTokChat.tick(mc);
		String ch = settings.channel.s().trim().toLowerCase(Locale.ROOT).replace("#", "").replace("https://www.twitch.tv/", "").replace("twitch.tv/", "");
		boolean need = !ch.isEmpty() && (settings.chat.on() || settings.tts.on() || settings.commands.on());
		if (!need) {
			if (ws != null) close();
			status = ch.isEmpty() ? "впиши ник канала" : "выключено";
			wanted = "";
		} else if (ws != null && ch.equals(wanted) && System.currentTimeMillis() - heard > (joined.isEmpty() ? 15000 : pinged ? 75000 : 60000)) {
			// тишина: проверяем связь, и если она умерла молча — подключаемся заново
			if (!joined.isEmpty() && !pinged) {
				pinged = true;
				link.send(ws, "PING :aurora");
			} else {
				boolean was = !joined.isEmpty();
				close();
				status = "связь пропала, переподключение…";
				reconnectAt = System.currentTimeMillis() + (was ? 0 : backoff * 1000L);
			}
		} else if (!ch.equals(wanted) || ws == null && System.currentTimeMillis() >= reconnectAt) {
			if (!ch.equals(wanted)) backoff = 2;
			wanted = ch;
			connect(ch);
		}
		Msg m;
		while ((m = INBOX.poll()) != null) {
			if (m.id().startsWith("!erase")) StreamFeed.erase(m.text().isEmpty() ? null : m.text(), m.user().isEmpty() ? null : m.user());
			else StreamFeed.accept(mc, m);
		}
	}

	private static void close() {
		gen++;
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
		// ждём не меньше 12 с: иначе вторая попытка начнётся раньше, чем закончится первая
		reconnectAt = System.currentTimeMillis() + Math.max(12, backoff) * 1000L;
		int me = gen;
		if (http == null) http = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
		backoff = Math.min(60, backoff * 2);
		http.newWebSocketBuilder().connectTimeout(java.time.Duration.ofSeconds(10))
				.buildAsync(URI.create(address), new Listener(channel, me))
				.whenComplete((w, err) -> {
					if (err != null && me == gen) {
						reconnectAt = System.currentTimeMillis() + backoff * 1000L;
						status = "нет связи с Twitch, переподключение…";
						AuroraHud.LOGGER.warn("Twitch: {}", err.toString());
					}
				});
	}

	private static final class Listener implements WebSocket.Listener {
		private final String channel;
		private final int me;
		private final StringBuilder buf = new StringBuilder();
		private java.util.concurrent.CompletableFuture<?> tail = java.util.concurrent.CompletableFuture.completedFuture(null);

		Listener(String channel, int me) {
			this.channel = channel;
			this.me = me;
		}

		/** Строго по очереди: пока не ушла прошлая строка, следующую WebSocket не принимает и она теряется. */
		synchronized void send(WebSocket w, String line) {
			tail = tail.handle((a, b) -> null).thenCompose(x -> w.sendText(line + "\r\n", true));
		}

		@Override
		public void onOpen(WebSocket w) {
			if (me != gen) {
				w.abort();
				return;
			}
			heard = System.currentTimeMillis();
			pinged = false;
			link = this;
			ws = w;
			send(w, "CAP REQ :twitch.tv/tags twitch.tv/commands");
			send(w, "PASS SCHMOOPIIE");
			send(w, "NICK justinfan" + ThreadLocalRandom.current().nextInt(10000, 99999));
			send(w, "JOIN #" + channel);
			WebSocket.Listener.super.onOpen(w);
		}

		@Override
		public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
			buf.append(data);
			if (me == gen && !joined.isEmpty()) {
				heard = System.currentTimeMillis();
				pinged = false;
			}
			if (last) {
				String all = buf.toString();
				buf.setLength(0);
				for (String line : all.split("\r?\n")) try {
					handle(w, line);
				} catch (RuntimeException e) {
					AuroraHud.LOGGER.warn("Twitch, строка: {}", e.toString());   // одна кривая строка не должна терять остальные
				}
			}
			return WebSocket.Listener.super.onText(w, data, last);
		}

		@Override
		public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
			if (ws == w) {
				ws = null;
				reconnectAt = System.currentTimeMillis() + 2000;
				status = "соединение закрыто, переподключение…";
			}
			return null;
		}

		@Override
		public void onError(WebSocket w, Throwable error) {
			if (ws != w) return;
			ws = null;
			reconnectAt = System.currentTimeMillis() + 2000;
			status = "ошибка связи с Twitch, переподключение…";
		}

		private void handle(WebSocket w, String line) {
			if (line.isEmpty()) return;
			if (line.startsWith("PING")) {
				send(w, "PONG" + line.substring(4));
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
				heard = System.currentTimeMillis();
				backoff = 2;
				status = "подключён к #" + channel + " ✔";
				return;
			}
			if (rest.contains(" NOTICE ") && rest.toLowerCase(Locale.ROOT).contains("does not exist")) {
				status = "канал #" + channel + " не найден";
				return;
			}
			if (rest.contains(" CLEARCHAT #") || rest.contains(" CLEARMSG #")) {   // модератор стёр сообщения
				String id = tag(tags, "target-msg-id");
				int c = rest.indexOf(" :");
				if (id != null || c > 0 && rest.contains(" CLEARCHAT #"))
					INBOX.add(new Msg("", 0, id == null ? "" : id, 0, false, false, StreamFeed.Source.TWITCH, "!erase", id == null ? rest.substring(c + 2).strip() : "", false, false, false));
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
			String id = tag(tags, "id");
			INBOX.add(new Msg(nick, color, text, System.currentTimeMillis(), mod, bc, StreamFeed.Source.TWITCH, id == null ? "" : id, login, false, false, false));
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

	static int parseColor(String c, String login) {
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
		// мягче: чистые красный и зелёный режут глаз
		r = Math.min(255, r) + (255 - Math.min(255, r)) * 3 / 10;
		g = Math.min(255, g) + (255 - Math.min(255, g)) * 3 / 10;
		b = Math.min(255, b) + (255 - Math.min(255, b)) * 3 / 10;
		return 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
	}

	private static void fake(String nick, String text, boolean event) {
		INBOX.add(new Msg(nick, parseColor(null, nick), text, System.currentTimeMillis(), false, false, StreamFeed.Source.TIKTOK, "", nick, event, false, false));
	}

	public static void testQuestion() {
		String[] q = {"во что сегодня играем?", "можно к тебе на сервер?", "а сколько лет моду?", "ты откуда?", "когда следующий стрим?"};
		fake("Зритель_" + ThreadLocalRandom.current().nextInt(100, 999), q[ThreadLocalRandom.current().nextInt(q.length)], false);
	}

	public static void testGift() {
		fake("Зритель_" + ThreadLocalRandom.current().nextInt(100, 999), "подарил Роза ×" + ThreadLocalRandom.current().nextInt(2, 20), true);
	}

	/** Тестовое сообщение (кнопка в настройках). */
	public static void test() {
		String[] nicks = {"Зритель_228", "kotik_mur", "MineFan", "Ender_Girl"};
		String[] texts = {"привет! как дела?", "го на сервер вместе", "лучший стрим!!", "а что строишь?"};
		int i = ThreadLocalRandom.current().nextInt(nicks.length);
		INBOX.add(new Msg(nicks[i], parseColor(null, nicks[i]), texts[i], System.currentTimeMillis(), false, false,
				ThreadLocalRandom.current().nextBoolean() ? StreamFeed.Source.TIKTOK : StreamFeed.Source.TWITCH, "", nicks[i], false, false, false));
	}
}
