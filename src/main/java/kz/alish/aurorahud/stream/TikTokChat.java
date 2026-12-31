package kz.alish.aurorahud.stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/** Чат TikTok: берём его у программы «Связь с TikTok», которая запускается вместе с OBS на этом же компьютере. */
public final class TikTokChat {
	/** Меняется только в проверках. */
	public static String address = "ws://127.0.0.1:21213/";
	private static HttpClient http;
	private static volatile WebSocket ws;
	private static volatile boolean connecting;
	private static volatile int gen;
	private static long retryAt, pingAt;
	private static volatile long heard;
	private static volatile boolean live;
	/** Счётчики эфира; -1 — ещё не знаем. */
	public static volatile int likes = -1, followers = -1, viewers = -1, gifts;
	/** Последний раз, когда счётчик вырос (для вспышки). */
	public static volatile long likedAt, followedAt, giftAt;
	private static final java.util.Map<String, long[]> LIKERS = new java.util.concurrent.ConcurrentHashMap<>();
	private static String room = "";

	public static boolean live() {
		return ws != null && live;
	}

	private static int num(JsonObject o, String k) {
		try {
			return o.has(k) ? (int) Math.min(Integer.MAX_VALUE, o.get(k).getAsDouble()) : 0;
		} catch (RuntimeException e) {
			return 0;
		}
	}

	private static void likes(int v) {
		if (v <= likes) return;
		if (likes >= 0) likedAt = System.currentTimeMillis();
		likes = v;
	}

	private static void stats(String ev, JsonObject d) {
		switch (ev) {
			case "room" -> {
				String id = str(d, "roomId");
				if (!id.isEmpty() && !id.equals(room)) {   // новый эфир — считаем заново
					room = id;
					likes = -1;
					viewers = -1;
					gifts = 0;
					LIKERS.clear();
				}
				likes(num(d, "likes"));
				if (num(d, "followers") > 0) followers = num(d, "followers");
				if (num(d, "viewers") > 0) viewers = num(d, "viewers");
			}
			case "viewers" -> viewers = num(d, "n");
			case "like" -> {
				int n = num(d, "likeCount");
				likes(Math.max(num(d, "totalLikeCount"), 0));
				if (TwitchChat.settings.likers.on() && n > 0) {
					long now = System.currentTimeMillis();
					long[] l = LIKERS.computeIfAbsent(str(d, "uniqueId"), k -> new long[2]);
					l[0] += n;
					if (now - l[1] > 20000) {
						String nick = str(d, "nickname").isBlank() ? "Зритель" : str(d, "nickname");
						TwitchChat.INBOX.add(new TwitchChat.Msg(nick, TwitchChat.parseColor(null, str(d, "uniqueId")), "поставил ❤ " + l[0], now, false, false, StreamFeed.Source.TIKTOK, "", str(d, "uniqueId"), true, false, false));
						l[0] = 0;
						l[1] = now;
					}
				}
			}
			case "follow" -> {
				followers = Math.max(followers + (followers >= 0 ? 1 : 0), num(d, "followCount"));
				followedAt = System.currentTimeMillis();
			}
			case "gift" -> {
				if (str(d, "giftType").equals("1") && str(d, "repeatEnd").equals("false")) return;
				gifts += Math.max(1, num(d, "repeatCount"));
				giftAt = System.currentTimeMillis();
			}
			default -> {
			}
		}
	}
	private static volatile JsonObject state;
	/** Когда накладка последний раз сообщила своё состояние. */
	static volatile long stateAt;
	private static CompletableFuture<?> tail = CompletableFuture.completedFuture(null);

	private TikTokChat() {
	}

	public static boolean connected() {
		return ws != null;
	}

	public static String status() {
		var s = TwitchChat.settings;
		if (s == null || !s.chat.on() || !s.tiktok.on()) return "выключен";
		if (ws == null) return "связь не запущена (включается вместе с OBS)";
		return live ? "эфир идёт ✔" : "связь есть, жду эфир";
	}

	public static void tick(Minecraft mc) {
		var s = TwitchChat.settings;
		if (!s.chat.on() || !s.tiktok.on()) {
			if (ws != null || connecting) close();
			return;
		}
		WebSocket c = ws;
		if (c != null) {
			// Java не всегда сообщает, что соединение оборвалось, поэтому проверяем сами
			long now = System.currentTimeMillis();
			if (now - heard > 14000 || c.isInputClosed() || c.isOutputClosed()) {
				close();
				retryAt = now + 1000;
			} else if (now - pingAt > 4000) {
				pingAt = now;
				synchronized (TikTokChat.class) {
					tail = tail.handle((a, b) -> null).thenCompose(x -> c.sendPing(java.nio.ByteBuffer.allocate(0))).orTimeout(5, java.util.concurrent.TimeUnit.SECONDS);
				}
			}
			return;
		}
		if (ws != null || connecting || System.currentTimeMillis() < retryAt) return;
		connecting = true;
		retryAt = System.currentTimeMillis() + 5000;
		int me = ++gen;
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
		http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(4)).buildAsync(URI.create(address), new Listener(me)).whenComplete((w, e) -> {
			if (me == gen) connecting = false;
		});
	}

	public static void close() {
		gen++;
		connecting = false;
		live = false;
		state = null;
		WebSocket w = ws;
		ws = null;
		if (w != null) w.abort();
	}

	/** Что сейчас показывает накладка в OBS (null — не знаем). */
	static JsonObject state() {
		return ws == null ? null : state;
	}

	/** Команда накладке в OBS. */
	static void ui(JsonObject data) {
		WebSocket w = ws;
		if (w == null) return;
		JsonObject o = new JsonObject();
		o.addProperty("event", "ui");
		o.add("data", data);
		String t = o.toString();
		synchronized (TikTokChat.class) {
			tail = tail.handle((a, b) -> null).thenCompose(x -> w.sendText(t, true)).orTimeout(5, java.util.concurrent.TimeUnit.SECONDS);
		}
	}

	private static String str(JsonObject o, String k) {
		return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
	}

	private static void event(String ev, JsonObject d) {
		String user = str(d, "uniqueId"), nick = str(d, "nickname");
		if (nick.isBlank()) nick = user.isBlank() ? "Зритель" : user;
		String text = switch (ev) {
			case "chat", "emote" -> str(d, "comment").strip();
			case "follow" -> "подписался";
			case "share" -> "поделился эфиром";
			case "gift" -> {
				// серию подарков показываем один раз, когда она закончилась
				if (d.has("giftType") && str(d, "giftType").equals("1") && str(d, "repeatEnd").equals("false")) yield "";
				String n = str(d, "repeatCount");
				yield "подарил " + (str(d, "giftName").isBlank() ? "подарок" : str(d, "giftName")) + (n.isEmpty() || n.equals("1") || n.equals("0") ? "" : " ×" + n);
			}
			default -> "";
		};
		if (text.isEmpty()) return;
		long at = d.has("at") ? d.get("at").getAsLong() : 0;
		boolean chat = ev.equals("chat") || ev.equals("emote");
		String id = str(d, "msgId");
		TwitchChat.INBOX.add(new TwitchChat.Msg(nick, TwitchChat.parseColor(null, user.isEmpty() ? nick : user), text, at > 0 ? at : System.currentTimeMillis(), false, false,
				StreamFeed.Source.TIKTOK, id, user, !chat, str(d, "ask").equals("true"), at > 0));
	}

	private static void handle(String s) {
		try {
			JsonObject m = JsonParser.parseString(s).getAsJsonObject();
			String ev = str(m, "event");
			if (ev.equals("past") && m.get("data") instanceof JsonArray a) {
				a.forEach(x -> event("chat", x.getAsJsonObject()));
				return;
			}
			if (!(m.get("data") instanceof JsonObject d)) {
				if (ev.equals("offline")) live = false;
				return;
			}
			stats(ev, d);
			switch (ev) {
				case "state" -> {
					state = d;
					stateAt = System.currentTimeMillis();
				}
				case "ui" -> {
					// накладка сообщает своё состояние этой же командой
					if (str(d, "a").equals("state") && d.get("s") instanceof JsonObject st) {
						state = st;
						stateAt = System.currentTimeMillis();
					}
				}
				case "offline" -> live = false;
				case "room", "viewers", "like" -> live = true;
				case "chat", "emote", "follow", "share", "gift" -> {
					live = true;
					event(ev, d);
				}
				default -> {
				}
			}
		} catch (RuntimeException ignored) {
			// непонятное сообщение не должно рвать связь
		}
	}

	private static final class Listener implements WebSocket.Listener {
		private final int me;
		private final StringBuilder buf = new StringBuilder();

		Listener(int me) {
			this.me = me;
		}

		@Override
		public void onOpen(WebSocket w) {
			if (me != gen) {
				w.abort();
				return;
			}
			heard = System.currentTimeMillis();
			ws = w;
			w.request(1);
		}

		@Override
		public CompletionStage<?> onText(WebSocket w, CharSequence data, boolean last) {
			heard = System.currentTimeMillis();
			buf.append(data);
			if (last) {
				String s = buf.toString();
				buf.setLength(0);
				if (me == gen) handle(s);
			}
			w.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onPong(WebSocket w, java.nio.ByteBuffer m) {
			heard = System.currentTimeMillis();
			w.request(1);
			return null;
		}

		private void lost() {
			if (me != gen) return;
			ws = null;
			live = false;
			state = null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
			lost();
			return null;
		}

		@Override
		public void onError(WebSocket w, Throwable e) {
			lost();
		}
	}
}
