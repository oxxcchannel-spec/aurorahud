package kz.alish.aurorahud.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Обмен косметикой между игроками с Aurora HUD. Без своего сервера: через публичный сервис
 * сообщений ntfy.sh. Каждый клиент время от времени публикует свою внешность в общий канал
 * и забирает чужие. Серверы Minecraft ничего не передают и ничего не знают.
 */
public final class CosmeticSync {
	private record Entry(String name, Look look, long seen) {
	}

	private static final Map<UUID, Entry> LOOKS = new ConcurrentHashMap<>();
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

	private static volatile boolean busyPoll, busyPub;
	private static long nextPoll, nextKeepalive, backoffUntil, changedAt;
	private static String since = "12h";
	private static String lastPublished = "", pending = "";
	private static String topic = "";

	private CosmeticSync() {
	}

	private static String topicFor(String channel) {
		String c = channel == null ? "" : channel.trim().toLowerCase().replaceAll("[^a-z0-9_-]", "");
		if (c.isEmpty()) c = "public";
		if (c.length() > 40) c = c.substring(0, 40);
		return "aurorahud-v1-" + c;
	}

	/** Внешность игрока с Aurora (только если он сейчас рядом и ник совпадает). */
	public static Look lookFor(Player p) {
		CosmeticsSettings s = CosmeticsFx.settings;
		if (s == null || !s.showOthers.on() || p == null) return null;
		Entry e = LOOKS.get(p.getUUID());
		if (e == null || !e.name.equalsIgnoreCase(p.getName().getString())) return null;
		return e.look;
	}

	public static Look lookFor(UUID id, String name) {
		CosmeticsSettings s = CosmeticsFx.settings;
		if (s == null || !s.showOthers.on() || id == null) return null;
		Entry e = LOOKS.get(id);
		if (e == null || name == null || !e.name.equalsIgnoreCase(name)) return null;
		return e.look;
	}

	public static boolean isAuroraUser(UUID id) {
		return id != null && LOOKS.containsKey(id);
	}

	public static int known() {
		return LOOKS.size();
	}

	public static void tick(Minecraft mc) {
		CosmeticsSettings s = CosmeticsFx.settings;
		if (s == null || mc.player == null || mc.getConnection() == null) return;
		long now = System.currentTimeMillis();
		if (now < backoffUntil) return;
		String t = topicFor(s.channel.s());
		if (!t.equals(topic)) {
			topic = t;
			LOOKS.clear();
			since = "12h";
			lastPublished = "";
			nextPoll = 0;
		}
		// публикация: при изменении (через 6 с покоя) и раз в 8 минут, чтобы не забыли
		if (s.share.on() && s.enabled.on()) {
			String body = payload(mc, s);
			if (!body.equals(pending)) {
				pending = body;
				changedAt = now;
			}
			boolean changed = !body.equals(lastPublished) && now - changedAt > 6000;
			if ((changed || now > nextKeepalive) && !busyPub) publish(body);
		}
		if (s.showOthers.on() && now > nextPoll && !busyPoll) poll();
	}

	private static String payload(Minecraft mc, CosmeticsSettings s) {
		JsonObject o = new JsonObject();
		o.addProperty("v", 1);
		o.addProperty("u", mc.player.getUUID().toString());
		o.addProperty("n", mc.player.getName().getString());
		o.add("l", JsonParser.parseString(Look.of(s).toJson()));
		return o.toString();
	}

	private static void publish(String body) {
		busyPub = true;
		nextKeepalive = System.currentTimeMillis() + 8 * 60_000;
		HttpRequest req = HttpRequest.newBuilder(URI.create("https://ntfy.sh/" + topic))
				.timeout(Duration.ofSeconds(10))
				.header("Content-Type", "text/plain; charset=utf-8")
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8)).build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding()).whenComplete((r, ex) -> {
			busyPub = false;
			if (ex != null) {
				nextKeepalive = System.currentTimeMillis() + 60_000;
				return;
			}
			if (r.statusCode() == 429) backoffUntil = System.currentTimeMillis() + 5 * 60_000;
			else if (r.statusCode() / 100 == 2) lastPublished = body;
		});
	}

	private static void poll() {
		busyPoll = true;
		nextPoll = System.currentTimeMillis() + 45_000;
		HttpRequest req = HttpRequest.newBuilder(URI.create("https://ntfy.sh/" + topic + "/json?poll=1&since=" + since))
				.timeout(Duration.ofSeconds(15)).GET().build();
		HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((r, ex) -> {
			busyPoll = false;
			if (ex != null || r == null) return;
			if (r.statusCode() == 429) {
				backoffUntil = System.currentTimeMillis() + 5 * 60_000;
				return;
			}
			if (r.statusCode() / 100 != 2) return;
			int n = 0;
			for (String line : r.body().split("\n")) {
				if (line.isBlank()) continue;
				try {
					JsonObject ev = JsonParser.parseString(line).getAsJsonObject();
					if (!"message".equals(ev.has("event") ? ev.get("event").getAsString() : "")) continue;
					if (ev.has("id")) since = ev.get("id").getAsString();
					String msg = ev.has("message") ? ev.get("message").getAsString() : "";
					if (msg.length() > 4000) continue;
					JsonObject o = JsonParser.parseString(msg).getAsJsonObject();
					if (!o.has("u") || !o.has("n") || !o.has("l")) continue;
					UUID id = UUID.fromString(o.get("u").getAsString());
					String name = o.get("n").getAsString();
					if (name.length() > 16) continue;
					LOOKS.put(id, new Entry(name, Look.fromJson(o.getAsJsonObject("l")), System.currentTimeMillis()));
					n++;
				} catch (Exception ignored) {
				}
			}
			if (n > 0) AuroraHud.LOGGER.debug("Косметика: получено профилей {}", n);
		});
	}
}
