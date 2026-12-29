package kz.alish.aurorahud.voice;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Звуки с сайта Myinstants: список, поиск и загрузка в кэш. Всё — в отдельном потоке, игра не ждёт. */
public final class OnlineSounds {
	private static final String HOST = "www.myinstants.com", AGENT = "AuroraHUD (Minecraft mod; soundboard)";
	private static final int MAX_FILE = 8_000_000, MAX_PAGE = 3_000_000, KEEP = 200;

	/** path — /media/sounds/…, color — цвет кнопки на сайте. */
	public record Item(String name, String path, int color) {
	}

	/** Список: популярное, раздел или поиск; страницы подгружаются по одной. */
	public static final class Feed {
		final String url;
		public final List<Item> items = new ArrayList<>();
		public boolean loading, done;
		public String error;
		int page;

		Feed(String url) {
			this.url = url;
		}
	}

	private static final ExecutorService EX = Executors.newFixedThreadPool(2, r -> {
		Thread t = new Thread(r, "Aurora-Sounds");
		t.setDaemon(true);
		return t;
	});
	private static HttpClient http;
	private static final Map<String, Feed> FEEDS = new HashMap<>();
	private static List<Item> favorites;
	private static final Pattern ITEM = Pattern.compile("background-color:\\s*(#[0-9A-Fa-f]{3,6})?.{0,60}?play\\('(/media/sounds/[^']{1,200})'.{0,900}?class=\"instant-link[^\"]*\"[^>]*>([^<]{1,200})</a>", Pattern.DOTALL);

	private OnlineSounds() {
	}

	/** where: "" — популярное, "/memes" — раздел, иначе — поиск. */
	public static Feed feed(String where) {
		if (FEEDS.size() > 40) FEEDS.clear();
		Feed f = FEEDS.computeIfAbsent(where, k -> new Feed(k.isEmpty() ? "/ru/index/ru/?" : k.startsWith("/") ? "/ru/categories" + k + "/ru/?" : "/ru/search/?name=" + URLEncoder.encode(k, StandardCharsets.UTF_8) + "&"));
		if (f.page == 0 && !f.loading && f.error == null) more(f);
		return f;
	}

	public static void more(Feed f) {
		if (f.loading || f.done) return;
		f.loading = true;
		f.error = null;
		int page = f.page + 1;
		EX.execute(() -> {
			List<Item> l = null;
			String err = null;
			try {
				l = parse(new String(get(URI.create("https://" + HOST + f.url + "page=" + page), MAX_PAGE), StandardCharsets.UTF_8));
			} catch (Missing e) {
				l = List.of();
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Myinstants: {}", e.toString());
				err = "Сайт со звуками не отвечает";
			}
			List<Item> got = l;
			String bad = err;
			Minecraft.getInstance().execute(() -> {
				f.loading = false;
				f.error = bad;
				if (got == null) return;
				f.page = page;
				Set<String> seen = new HashSet<>();
				f.items.forEach(i -> seen.add(i.path));
				int n = f.items.size();
				for (Item i : got) if (seen.add(i.path)) f.items.add(i);
				if (f.items.size() == n || page >= 20) f.done = true;
			});
		});
	}

	public static void retry(Feed f) {
		f.error = null;
		more(f);
	}

	private static String plain(String s) {
		return s.replace("&#x27;", "'").replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replaceAll("[\\p{Cntrl}§]", " ").strip();
	}

	public static List<Item> parse(String html) {
		List<Item> l = new ArrayList<>();
		Matcher m = ITEM.matcher(html);
		while (m.find()) {
			String p = plain(m.group(2)), n = plain(m.group(3));
			if (!good(p) || n.isEmpty()) continue;
			int c = 0xFF0000;
			String h = m.group(1);
			if (h != null && h.length() == 7) c = Integer.parseInt(h.substring(1), 16);
			else if (h != null && h.length() == 4) c = Integer.parseInt("" + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2) + h.charAt(3) + h.charAt(3), 16);
			l.add(new Item(n, p, 0xFF000000 | c));
		}
		return l;
	}

	private static boolean good(String p) {
		String s = p.toLowerCase();
		return p.startsWith("/media/sounds/") && !p.contains("..") && (s.endsWith(".mp3") || s.endsWith(".wav"));
	}

	private static final class Missing extends Exception {
	}

	private static byte[] get(URI u, int max) throws Exception {
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
		HttpResponse<InputStream> r = http.send(HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(20)).header("User-Agent", AGENT).build(), HttpResponse.BodyHandlers.ofInputStream());
		try (InputStream in = r.body()) {
			if (r.statusCode() == 404) throw new Missing();
			if (r.statusCode() != 200 || !HOST.equals(r.uri().getHost())) throw new java.io.IOException("ответ " + r.statusCode());
			byte[] b = in.readNBytes(max + 1);
			if (b.length > max) throw new java.io.IOException("слишком большой файл");
			return b;
		}
	}

	private static Path dir() {
		return VoiceFx.folder().resolve("online");
	}

	private static Path file(Item i) {
		String n = i.path.substring(i.path.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
		if (n.length() > 80) n = n.substring(n.length() - 80);
		return dir().resolve(Integer.toHexString(i.path.hashCode()) + "_" + n);
	}

	/** Достать файл из кэша или скачать; err — что не так. */
	public static void load(Item i, Consumer<Path> done, Consumer<String> err) {
		if (!good(i.path)) return;
		EX.execute(() -> {
			Path f = file(i);
			try {
				if (!Files.exists(f)) {
					byte[] b = get(i.path.contains("%") ? URI.create("https://" + HOST + i.path) : new URI("https", HOST, i.path, null), MAX_FILE);
					Files.createDirectories(f.getParent());
					Path t = Files.createTempFile(f.getParent(), "new", ".tmp");
					Files.write(t, b);
					Files.move(t, f, StandardCopyOption.REPLACE_EXISTING);
				} else Files.setLastModifiedTime(f, FileTime.fromMillis(System.currentTimeMillis()));
				Minecraft.getInstance().execute(() -> done.accept(f));
			} catch (Missing e) {
				Minecraft.getInstance().execute(() -> err.accept("Этого звука больше нет на сайте"));
			} catch (Exception e) {
				AuroraHud.LOGGER.warn("Myinstants, {}: {}", i.path, e.toString());
				Minecraft.getInstance().execute(() -> err.accept("Не скачалось. Проверь интернет"));
			}
		});
	}

	// ---------- избранное ----------

	public static List<Item> favorites() {
		if (favorites == null) {
			favorites = new ArrayList<>();
			try {
				List<Item> l = new Gson().fromJson(Files.readString(dir().resolve("favorites.json")), new TypeToken<List<Item>>() {
				}.getType());
				for (Item i : l) if (i != null && i.name != null && i.path != null && good(i.path)) favorites.add(i);
			} catch (Exception ignored) {
			}
			clean();
		}
		return favorites;
	}

	public static boolean favorite(Item i) {
		return favorites().stream().anyMatch(f -> f.path.equals(i.path));
	}

	public static void toggleFavorite(Item i) {
		if (!favorites().removeIf(f -> f.path.equals(i.path))) favorites.add(i);
		try {
			Files.createDirectories(dir());
			Files.writeString(dir().resolve("favorites.json"), new Gson().toJson(favorites));
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Избранные звуки не сохранились: {}", e.toString());
		}
		// избранное должно играть и без интернета
		if (favorite(i)) load(i, p -> {
		}, e -> {
		});
	}

	/** В кэше остаются избранные и последние двести звуков. */
	private static void clean() {
		Set<Path> keep = new HashSet<>();
		favorites.forEach(i -> keep.add(file(i)));
		EX.execute(() -> {
			try (var s = Files.list(dir())) {
				List<Path> l = new ArrayList<>(s.filter(p -> !p.toString().endsWith(".json") && !keep.contains(p)).toList());
				l.sort(Comparator.comparingLong(p -> -p.toFile().lastModified()));
				for (int i = KEEP; i < l.size(); i++) Files.deleteIfExists(l.get(i));
			} catch (Exception ignored) {
			}
		});
	}
}
