package kz.alish.aurorahud.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Синхронный текст песни из открытой базы LRCLIB. Найденное хранится в config/aurorahud/lyrics. */
public final class Lyrics {
	public record Word(String text, long start, long end) {
	}

	public record Line(long start, long end, String text, List<Word> words) {
	}

	public record Song(List<Line> lines, boolean wordSync, boolean instrumental) {
		/** Номер строки, которая звучит сейчас (или последняя прозвучавшая), -1 — ещё не началось. */
		public int at(long ms) {
			int lo = 0, hi = lines.size() - 1, r = -1;
			while (lo <= hi) {
				int m = (lo + hi) >>> 1;
				if (lines.get(m).start <= ms) {
					r = m;
					lo = m + 1;
				} else hi = m - 1;
			}
			return r;
		}
	}

	private static final String API = "https://lrclib.net/api/";
	private static final String UA = "AuroraHUD/2.0 (https://github.com/oxxcchannel-spec/aurorahud)";
	private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Aurora lyrics");
		t.setDaemon(true);
		return t;
	});
	private static HttpClient http;
	private static volatile Song song;
	private static volatile String status = "";
	private static volatile int gen;

	private Lyrics() {
	}

	public static Song song() {
		return song;
	}

	/** Короткое объяснение, почему текста нет (для экрана плеера). */
	public static String status() {
		return status;
	}

	static void clear() {
		gen++;
		song = null;
		status = "";
	}

	static void set(Song s) {
		gen++;
		song = s;
		status = "";
	}

	/** Время песни с поправкой пользователя. */
	public static long time() {
		return Music.position() + (Music.settings == null ? 0 : Music.settings.offset.i());
	}

	public static void load(Music.Track t) {
		int my = ++gen;
		song = null;
		status = "ищу текст…";
		POOL.execute(() -> {
			try {
				// длительность приходит чуть позже названия, а при быстром листании лишние запросы не нужны
				Thread.sleep(700);
				if (my != gen) return;
				Song s = find(t, my);
				if (my != gen) return;
				song = s;
				status = s == null ? "текста для этой песни нет" : s.instrumental ? "инструментал — слов нет" : "";
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (Exception e) {
				if (my == gen) status = "не получилось загрузить текст";
				AuroraHud.LOGGER.debug("Текст песни", e);
			}
		});
	}

	private static Path cacheFile(Music.Track t) {
		String k = (t.artist() + " - " + t.title()).toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N} \\-]", "").trim();
		if (k.length() > 90) k = k.substring(0, 90);
		return HudManager.get().dataDir().resolve("lyrics").resolve(k + "_" + Integer.toHexString((t.artist() + t.title()).hashCode()) + ".json");
	}

	private static Song find(Music.Track t, int my) throws Exception {
		Path f = cacheFile(t);
		if (Files.exists(f)) {
			try {
				Song s = parse(JsonParser.parseString(Files.readString(f)).getAsJsonObject());
				if (s != null) return s;
			} catch (RuntimeException e) {
				Files.deleteIfExists(f);
			}
		}
		long dur = Math.round(Music.duration() / 1000.0);
		String artist = t.artist().split("(?i),|;| feat\\.?| ft\\.?| & | x ")[0].trim();
		String title = t.title().replaceAll("(?i)\\s*[(\\[](feat|ft|with|prod)[^)\\]]*[)\\]]", "")
				.replaceAll("(?i)\\s+-\\s+(remaster|single|radio|live|\\d{4}).*$", "").trim();
		if (title.isEmpty()) title = t.title();
		JsonObject best = null;
		if (!artist.isEmpty()) {
			String q = "get?track_name=" + enc(title) + "&artist_name=" + enc(artist) + (dur > 0 && dur <= 3600 ? "&duration=" + dur : "");
			JsonElement e = get(q);
			if (e != null && e.isJsonObject()) best = e.getAsJsonObject();
		}
		if (best == null || (!synced(best) && !flag(best, "instrumental"))) {
			if (my != gen) return null;
			Thread.sleep(300);
			JsonElement e = get("search?track_name=" + enc(title) + (artist.isEmpty() ? "" : "&artist_name=" + enc(artist)));
			JsonObject c = pick(e, dur);
			if (c == null && my == gen) {
				Thread.sleep(300);
				c = pick(get("search?q=" + enc((artist + " " + title).trim())), dur);
			}
			if (c != null) best = c;
		}
		if (best == null) return null;
		Song s = parse(best);
		if (s != null) {
			Files.createDirectories(f.getParent());
			Files.writeString(f, best.toString());
		}
		return s;
	}

	/** Из результатов поиска — синхронный текст с ближайшей длительностью. */
	private static JsonObject pick(JsonElement e, long dur) {
		if (e == null || !e.isJsonArray()) return null;
		JsonArray a = e.getAsJsonArray();
		List<JsonObject> l = new ArrayList<>();
		for (JsonElement x : a) if (x.isJsonObject() && synced(x.getAsJsonObject())) l.add(x.getAsJsonObject());
		if (l.isEmpty()) return null;
		if (dur <= 0) return l.get(0);
		l.sort(Comparator.comparingDouble(o -> Math.abs(o.get("duration").getAsDouble() - dur)));
		return Math.abs(l.get(0).get("duration").getAsDouble() - dur) <= 8 ? l.get(0) : null;
	}

	private static String str(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
	}

	private static boolean flag(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() && o.get(k).getAsBoolean();
	}

	private static boolean synced(JsonObject o) {
		return !str(o, "syncedLyrics").isBlank() || flag(o, "hasWordSync");
	}

	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	private static JsonElement get(String path) throws Exception {
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
		HttpRequest rq = HttpRequest.newBuilder(URI.create(API + path)).timeout(Duration.ofSeconds(20)).header("User-Agent", UA).build();
		for (int i = 0; ; i++) {
			HttpResponse<String> r = http.send(rq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
			if (r.statusCode() == 200) return JsonParser.parseString(r.body());
			if (r.statusCode() == 404 || r.statusCode() == 400) return null;
			if (i >= 2) throw new IllegalStateException("LRCLIB " + r.statusCode());
			long wait = 1;
			try {
				wait = Long.parseLong(r.headers().firstValue("Retry-After").orElse("2"));
			} catch (NumberFormatException ignored) {
			}
			Thread.sleep(Math.min(30, Math.max(1, wait)) * 1300);
		}
	}

	// ------------------------------------------------------------------ разбор

	/** Запись LRCLIB → строки. null — синхронного текста нет. */
	public static Song parse(JsonObject o) {
		if (flag(o, "instrumental")) return new Song(List.of(), false, true);
		if (flag(o, "hasWordSync")) {
			List<Line> l = parseFile(str(o, "lyricsfile"));
			if (!l.isEmpty()) return new Song(l, true, false);
		}
		List<Line> l = parseLrc(str(o, "syncedLyrics"));
		return l.isEmpty() ? null : new Song(l, false, false);
	}

	private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
	private static final Pattern WSTAMP = Pattern.compile("<(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?>");

	private static long ms(Matcher m) {
		String f = m.group(3);
		long fr = f == null ? 0 : Long.parseLong((f + "00").substring(0, 3));
		return Long.parseLong(m.group(1)) * 60000 + Long.parseLong(m.group(2)) * 1000 + fr;
	}

	/** Обычный LRC; понимает и пословные метки <mm:ss.xx>. */
	public static List<Line> parseLrc(String lrc) {
		record Raw(long t, String s) {
		}
		List<Raw> raw = new ArrayList<>();
		for (String row : lrc.split("\\R")) {
			Matcher m = STAMP.matcher(row);
			List<Long> ts = new ArrayList<>();
			int end = 0;
			while (m.find() && m.start() == end) {
				ts.add(ms(m));
				end = m.end();
				while (end < row.length() && row.charAt(end) == ' ' && end + 1 < row.length() && row.charAt(end + 1) == '[') end++;
			}
			for (long t : ts) raw.add(new Raw(t, row.substring(end).trim()));
		}
		raw.sort(Comparator.comparingLong(Raw::t));
		List<Line> out = new ArrayList<>();
		for (int i = 0; i < raw.size(); i++) {
			Raw r = raw.get(i);
			String text = WSTAMP.matcher(r.s).replaceAll("").replaceAll("\\s+", " ").trim();
			if (text.isEmpty() || text.equals("♪")) continue;
			long next = i + 1 < raw.size() ? raw.get(i + 1).t : r.t + 6000;
			long end = Math.min(next, r.t + estimate(text));
			List<Word> w = r.s.indexOf('<') >= 0 ? taggedWords(r.s, r.t, end) : List.of();
			out.add(new Line(r.t, Math.max(end, r.t + 300), text, w.isEmpty() ? spread(text, r.t, Math.max(end, r.t + 300)) : w));
		}
		return out;
	}

	/** Сколько примерно поётся строка: длинная пауза после неё не должна растягивать слова. */
	private static long estimate(String text) {
		return 900 + text.length() * 115L;
	}

	private static List<Word> taggedWords(String s, long start, long end) {
		List<Word> out = new ArrayList<>();
		Matcher m = WSTAMP.matcher(s);
		long t = start;
		int at = 0;
		while (true) {
			boolean f = m.find();
			String part = s.substring(at, f ? m.start() : s.length()).trim();
			long nt = f ? ms(m) : end;
			if (!part.isEmpty()) out.add(new Word(part, t, Math.max(t + 60, nt)));
			if (!f) break;
			t = nt;
			at = m.end();
		}
		return out;
	}

	/** Меток слов нет — делим время строки по длине слов. */
	static List<Word> spread(String text, long start, long end) {
		String[] w = text.split(" ");
		double total = 0;
		for (String x : w) total += x.length() + 1.5;
		List<Word> out = new ArrayList<>();
		double t = start, span = (end - start) * 0.94;
		for (String x : w) {
			double d = span * (x.length() + 1.5) / total;
			out.add(new Word(x, Math.round(t), Math.round(t + d)));
			t += d;
		}
		return out;
	}

	private static final Pattern KV = Pattern.compile("^(\\s*)(- )?(text|start_ms|end_ms|words)\\s*:\\s*(.*)$");

	/** Формат Lyricsfile (простой YAML): нужны только lines[].text/start_ms/end_ms/words[]. */
	public static List<Line> parseFile(String yaml) {
		List<Line> out = new ArrayList<>();
		boolean in = false;
		int lineIndent = -1;
		String text = null;
		long st = 0, en = -1;
		List<Object[]> words = new ArrayList<>();
		for (String row : yaml.split("\\R")) {
			if (!row.isEmpty() && !Character.isWhitespace(row.charAt(0)) && !row.startsWith("-")) {
				in = row.startsWith("lines:");
				continue;
			}
			if (!in) continue;
			Matcher m = KV.matcher(row);
			if (!m.matches()) continue;
			int ind = m.group(1).length();
			boolean item = m.group(2) != null;
			if (item && lineIndent < 0) lineIndent = ind;
			if (item && ind == lineIndent) {
				flush(out, text, st, en, words);
				text = null;
				en = -1;
				words = new ArrayList<>();
			}
			boolean inWord = item ? ind > lineIndent : ind > lineIndent + 2;
			if (inWord && item) words.add(new Object[]{"", 0L, -1L});
			String k = m.group(3), v = m.group(4).trim();
			if (k.equals("words")) continue;
			if (inWord) {
				if (words.isEmpty()) continue;
				Object[] w = words.get(words.size() - 1);
				switch (k) {
					case "text" -> w[0] = unquote(v);
					case "start_ms" -> w[1] = num(v);
					default -> w[2] = num(v);
				}
			} else {
				switch (k) {
					case "text" -> text = unquote(v);
					case "start_ms" -> st = num(v);
					default -> en = num(v);
				}
			}
		}
		flush(out, text, st, en, words);
		out.sort(Comparator.comparingLong(Line::start));
		// у строк без конца он — начало следующей
		for (int i = 0; i < out.size(); i++) {
			Line l = out.get(i);
			if (l.end >= 0) continue;
			long e = Math.min(i + 1 < out.size() ? out.get(i + 1).start : l.start + 6000, l.start + estimate(l.text));
			out.set(i, new Line(l.start, e, l.text, l.words.isEmpty() ? spread(l.text, l.start, e) : l.words));
		}
		return out;
	}

	private static void flush(List<Line> out, String text, long st, long en, List<Object[]> ws) {
		if (text == null || text.isBlank()) return;
		List<Word> w = new ArrayList<>();
		// части одного слова (слоги без пробела) склеиваем, чтобы строка читалась правильно
		StringBuilder cur = new StringBuilder();
		long cs = 0;
		for (int i = 0; i < ws.size(); i++) {
			String t = (String) ws.get(i)[0];
			long s = (Long) ws.get(i)[1], e = (Long) ws.get(i)[2];
			if (e < 0) e = i + 1 < ws.size() ? (Long) ws.get(i + 1)[1] : en > 0 ? en : s + 400;
			if (cur.isEmpty()) cs = s;
			cur.append(t.strip());
			boolean glue = i + 1 < ws.size() && !t.endsWith(" ") && !((String) ws.get(i + 1)[0]).startsWith(" ")
					&& !text.contains(cur + " ") && text.contains(cur + ((String) ws.get(i + 1)[0]).strip());
			if (glue) continue;
			if (!cur.isEmpty()) w.add(new Word(cur.toString(), cs, Math.max(cs + 60, e)));
			cur.setLength(0);
		}
		if (w.isEmpty() && en > 0) w = spread(text.trim(), st, en);
		out.add(new Line(st, en, text.trim(), w));
	}

	private static long num(String v) {
		try {
			return Math.round(Double.parseDouble(v));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static String unquote(String v) {
		if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
			try {
				return JsonParser.parseString(v).getAsString();
			} catch (RuntimeException e) {
				return v.substring(1, v.length() - 1);
			}
		}
		if (v.length() >= 2 && v.startsWith("'") && v.endsWith("'")) return v.substring(1, v.length() - 1).replace("''", "'");
		return v;
	}
}
