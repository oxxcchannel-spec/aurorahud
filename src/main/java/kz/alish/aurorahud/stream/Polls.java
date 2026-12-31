package kz.alish.aurorahud.stream;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.gui.UiMemory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Опросы из игры. Когда открыт OBS со сценами TikTok, всё делает накладка (тот же опрос, что в пульте: зрители видят его на экране).
 * Без накладки мод считает голоса сам по чату Twitch и TikTok.
 */
public final class Polls {
	/** Опрос, каким его показывать. */
	public record View(String q, List<String> o, int[] n, int left, boolean end, boolean onStream) {
		public int votes() {
			int s = 0;
			for (int v : n) s += v;
			return s;
		}

		/** Победители (несколько — ничья). */
		public List<String> best() {
			int m = 1;
			for (int v : n) m = Math.max(m, v);
			List<String> l = new ArrayList<>();
			for (int i = 0; i < n.length; i++) if (n[i] == m) l.add(o.get(i));
			return l;
		}
	}

	private static final class Local {
		String q;
		List<String> o;
		int[] n;
		long till, hideAt;
		boolean end;
		final Map<String, Integer> who = new HashMap<>();
	}

	public static KeyMapping key;
	private static Local local;
	private static long sentAt;

	private Polls() {
	}

	/** Видна ли накладка в OBS: тогда опрос выйдет на экран зрителям. */
	public static boolean onStream() {
		return TikTokChat.state() != null;
	}

	private static void ui(String a, String... kv) {
		JsonObject d = new JsonObject();
		d.addProperty("a", a);
		for (int i = 0; i + 1 < kv.length; i += 2) d.addProperty(kv[i], kv[i + 1]);
		TikTokChat.ui(d);
	}

	/** Команда пульта без параметров: raffle, raffleend, coin, next, prev, hide… */
	public static void remote(String a, String... kv) {
		ui(a, kv);
	}

	/** null — всё хорошо, иначе что не так. */
	public static String start(String q, List<String> opts, int sec) {
		List<String> o = new ArrayList<>();
		for (String s : opts) if (!s.isBlank()) o.add(s.strip());
		if (o.size() < 2) return "Нужно хотя бы два варианта";
		if (o.size() > 4) o = o.subList(0, 4);
		q = q.isBlank() ? "Голосуем!" : q.strip();
		remember(q, o, sec);
		if (onStream()) {
			local = null;
			List<String> kv = new ArrayList<>(List.of("q", q, "sec", String.valueOf(sec)));
			String[] k = {"x", "y", "z", "w"};
			for (int i = 0; i < o.size(); i++) {
				kv.add(k[i]);
				kv.add(o.get(i));
			}
			ui("poll", kv.toArray(String[]::new));
			sentAt = System.currentTimeMillis();
			return null;
		}
		Local l = new Local();
		l.q = q;
		l.o = List.copyOf(o);
		l.n = new int[o.size()];
		l.till = System.currentTimeMillis() + sec * 1000L;
		local = l;
		return null;
	}

	/** Только что отправили, накладка ещё не ответила. */
	public static boolean waiting() {
		return System.currentTimeMillis() - sentAt < 2500 && view() == null;
	}

	public static View view() {
		Local l = local;
		if (l != null) return new View(l.q, l.o, l.n, l.end ? 0 : (int) Math.max(0, Math.ceilDiv(l.till - System.currentTimeMillis(), 1000L)), l.end, false);
		JsonObject s = TikTokChat.state();
		if (s == null || !(s.get("poll") instanceof JsonObject p)) return null;
		try {
			JsonArray o = p.getAsJsonArray("o"), n = p.getAsJsonArray("n");
			List<String> ol = new ArrayList<>();
			int[] nl = new int[o.size()];
			for (int i = 0; i < nl.length; i++) {
				ol.add(o.get(i).getAsString());
				nl[i] = n.get(i).getAsInt();
			}
			boolean end = p.has("end") && p.get("end").getAsBoolean();
			int left = p.get("left").getAsInt() - (int) ((System.currentTimeMillis() - TikTokChat.stateAt) / 1000);
			return new View(p.get("q").getAsString(), ol, nl, Math.max(0, left), end, true);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Что ещё идёт на накладке: «Розыгрыш, участвуют 5». Ответ не показываем: окно игры видят зрители. */
	public static String game() {
		JsonObject s = TikTokChat.state();
		if (s == null || !(s.get("game") instanceof JsonObject g) || !g.has("k")) return null;
		if (g.has("t") && !g.get("t").getAsString().isEmpty()) return g.get("t").getAsString() + (g.has("win") && !g.get("win").getAsString().isEmpty() ? ", победил " + g.get("win").getAsString() : "");
		return switch (g.get("k").getAsString()) {
			case "raf" -> "Розыгрыш, участвуют: " + (g.has("n") ? g.get("n").getAsInt() : 0);
			case "num" -> "Угадай число";
			default -> "Монетка";
		};
	}

	public static boolean raffle() {
		JsonObject s = TikTokChat.state();
		return s != null && s.get("game") instanceof JsonObject g && g.has("k") && g.get("k").getAsString().equals("raf") && !(g.has("end") && g.get("end").getAsBoolean());
	}

	public static void more() {
		if (local != null) local.till += 30000;
		else ui("pollmore");
	}

	public static void end() {
		if (local != null) finish();
		else ui("pollend");
	}

	/** Убрать с экрана. */
	public static void hide() {
		if (local != null) local = null;
		else ui("hide");
	}

	private static void finish() {
		if (local == null || local.end) return;
		local.end = true;
		local.hideAt = System.currentTimeMillis() + 20000;
	}

	/** Сообщение из чата: цифра в начале — голос. Один человек — один голос, передумать можно. */
	static boolean onMessage(TwitchChat.Msg m) {
		Local l = local;
		if (l == null || l.end || m.event() || m.past()) return false;
		String t = m.text().strip();
		if (t.isEmpty()) return false;
		int v = t.charAt(0) - '1';
		if (v < 0 || v >= l.n.length || t.length() > 1 && Character.isDigit(t.charAt(1))) return false;
		Integer was = l.who.put(m.src() + (m.user().isEmpty() ? m.nick() : m.user()), v);
		if (was != null) l.n[was]--;
		l.n[v]++;
		return true;
	}

	public static void tick(Minecraft mc) {
		Local l = local;
		if (l != null) {
			if (!l.end && System.currentTimeMillis() >= l.till) finish();
			if (l.end && System.currentTimeMillis() > l.hideAt) local = null;
		}
		while (key.consumeClick()) if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new PollScreen(null));
	}

	// ---- недавние опросы ----

	public record Saved(String q, List<String> o, int sec) {
	}

	private static void remember(String q, List<String> o, int sec) {
		var m = UiMemory.get();
		Saved s = new Saved(q, List.copyOf(o), sec);
		m.polls.removeIf(x -> x.q().equals(q) && x.o().equals(s.o()));
		m.polls.addFirst(s);
		while (m.polls.size() > 8) m.polls.removeLast();
		m.save();
	}

	/** Недавние, а пока их нет — примеры. */
	public static List<Saved> recent() {
		var l = UiMemory.get().polls;
		return !l.isEmpty() ? l : List.of(new Saved("Во что играем дальше?", List.of("Выживание", "PvP", "Бедварс"), 60), new Saved("Идём в Незер?", List.of("Да", "Нет"), 60), new Saved("Что построить?", List.of("Дом", "Ферму", "Замок", "Мост"), 120));
	}

	public static final int DEFAULT_KEY = InputConstants.KEY_COMMA;
}
