package kz.alish.aurorahud.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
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
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Карта сервера Webcraft с его сайта (mc-webcraft.ru/map): картинка мира, границы зон, места и игроки.
 * Берём то же, что открывает страница карты, и не чаще неё. Куски 512×512 блоков лежат на диске, при повторном
 * заходе качаются только изменившиеся.
 */
public final class WebMap {
	public static final String PAGE = "https://mc-webcraft.ru/map/";
	private static final int SIZE = 512, MAX_ZOOM = 3, KEEP = 72;
	private static final long FRESH = 180_000, MISSING = 600_000, ONLINE = 15_000, DATA = 600_000;
	private static final String OVER = "minecraft:overworld";
	/** Только для проверки в тестовой игре: адрес вместо сайта. */
	public static volatile String debugBase;

	public enum Mode implements kz.alish.aurorahud.config.Labeled {
		SITE("С сайта"), MIX("Моя + сайт"), OWN("Моя");
		private final String label;

		Mode(String l) {
			label = l;
		}

		@Override
		public String label() {
			return label;
		}
	}

	/** Государство или организация: кольца — x, z подряд. */
	public record City(String title, String note, int color, int residents, String leader, long area, List<double[]> rings, java.util.Set<String> nicks) {
	}

	public record Place(String title, String kind, String city, int x, int z, int color) {
	}

	public record Online(String name, double x, double z, String dim) {
	}

	private static final class Tile {
		final int z, x, y;
		volatile boolean busy, missing, known;
		volatile NativeImage ready;
		volatile long checked, retry;
		volatile String tag;
		long used;
		DynamicTexture tex;
		Identifier id;

		Tile(int z, int x, int y) {
			this.z = z;
			this.x = x;
			this.y = y;
		}
	}

	private static final ExecutorService EX = Executors.newFixedThreadPool(3, r -> {
		Thread t = new Thread(r, "Aurora-WebMap");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	private static HttpClient http;
	private static final Map<Long, Tile> TILES = new HashMap<>();
	private static volatile List<City> cities = List.of();
	private static volatile List<Place> places = List.of();
	private static volatile List<Online> online = List.of();
	private static volatile int rev = -1, siteRev;
	private static volatile long onlineAt, dataAt, onlineOk;
	private static volatile boolean onlineBusy, dataBusy, failed;

	private WebMap() {
	}

	// ---------- когда показывать ----------

	public static boolean server(MapWorlds.Entry e) {
		if (e == null || e.server == null) return false;
		String s = e.server.toLowerCase(Locale.ROOT);
		if (!s.startsWith("mp:")) return false;
		s = s.substring(3).replaceAll(":\\d+$", "");
		return s.equals("mc-webcraft.ru") || s.endsWith(".mc-webcraft.ru");
	}

	/** Есть ли карта сайта для этого мира: сайт показывает только обычный мир. */
	public static boolean available(MapWorlds.Entry e, String dim) {
		return server(e) && OVER.equals(dim) && MapScanner.settings != null;
	}

	public static Mode mode() {
		return MapScanner.settings == null ? Mode.OWN : MapScanner.settings.web.e();
	}

	public static List<Online> online() {
		return online;
	}

	public static List<City> cities() {
		return cities;
	}

	public static int loadedTiles() {
		int n = 0;
		for (Tile t : TILES.values()) if (t.tex != null) n++;
		return n;
	}

	/** Сайт не отвечает: показываем то, что скачано раньше. */
	public static boolean failed() {
		return failed;
	}

	public static int onlineOf(City c) {
		int n = 0;
		for (Online o : online) if (c.nicks.contains(o.name.toLowerCase(Locale.ROOT))) n++;
		return n;
	}

	// ---------- сеть ----------

	private static String site() {
		return debugBase != null ? debugBase : "https://mc-webcraft.ru";
	}

	private static String tiles() {
		return (debugBase != null ? debugBase : "https://map.mc-webcraft.ru") + "/tiles/minecraft_overworld/";
	}

	private static synchronized HttpClient http() {
		if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
		return http;
	}

	private static HttpRequest.Builder req(String url) {
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "AuroraHUD (Minecraft mod; map viewer)");
	}

	private static byte[] body(HttpResponse<InputStream> r, int max) throws IOException {
		try (InputStream in = r.body()) {
			byte[] b = in.readNBytes(max + 1);
			if (b.length > max) throw new IOException("слишком большой ответ");
			return b;
		}
	}

	/** Вызывается, пока карту рисуют: обновляет зоны, а для большой карты и игроков. */
	public static void touch(boolean players) {
		long now = System.currentTimeMillis();
		if (players && !onlineBusy && now - onlineAt > ONLINE) {
			onlineAt = now;
			onlineBusy = true;
			EX.execute(WebMap::loadOnline);
		}
		if (!dataBusy && (now - dataAt > DATA || dataAt > 0 && siteRev > 0 && siteRev != rev && now - dataAt > ONLINE)) {
			dataAt = now;
			dataBusy = true;
			EX.execute(WebMap::loadData);
		}
		if (players && now - onlineOk > 60_000 && !online.isEmpty()) online = List.of();   // старые места игроков не показываем
	}

	private static void loadOnline() {
		try {
			HttpResponse<InputStream> r = http().send(req(site() + "/wp-json/webcraft/v1/online").build(), HttpResponse.BodyHandlers.ofInputStream());
			byte[] b = body(r, 2_000_000);
			if (r.statusCode() != 200) throw new IOException("ответ " + r.statusCode());
			siteRev = r.headers().firstValue("x-webcraft-map-rev").map(WebMap::integer).orElse(0);
			List<Online> l = new ArrayList<>();
			for (JsonElement e : JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonArray()) {
				JsonObject o = e.getAsJsonObject();
				String n = str(o, "name", 32);
				if (n.isEmpty() || flag(o, "spectator") || l.size() >= 500) continue;
				String w = str(o, "world", 16);
				l.add(new Online(n, num(o, "x"), num(o, "z"), w.equals("nether") ? "minecraft:the_nether" : w.equals("end") ? "minecraft:the_end" : OVER));
			}
			online = List.copyOf(l);
			onlineOk = System.currentTimeMillis();
			failed = false;
		} catch (Exception e) {
			fail("игроки", e);
		} finally {
			onlineBusy = false;
		}
	}

	private static void loadData() {
		try {
			HttpResponse<InputStream> r = http().send(req(site() + "/wp-admin/admin-ajax.php").header("Content-Type", "application/x-www-form-urlencoded")
					.POST(HttpRequest.BodyPublishers.ofString("action=wms_get_fresh_map_data")).build(), HttpResponse.BodyHandlers.ofInputStream());
			byte[] b = body(r, 16_000_000);
			if (r.statusCode() != 200) throw new IOException("ответ " + r.statusCode());
			JsonObject d = JsonParser.parseString(new String(b, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("data");
			List<City> cs = new ArrayList<>();
			JsonElement all = d.get("cities");
			List<JsonElement> list = new ArrayList<>();
			if (all != null && all.isJsonObject()) for (var e : all.getAsJsonObject().entrySet()) list.add(e.getValue());
			else if (all != null && all.isJsonArray()) all.getAsJsonArray().forEach(list::add);
			for (JsonElement e : list) {
				try {
					cs.add(city(e.getAsJsonObject()));
				} catch (Exception x) {
					AuroraHud.LOGGER.warn("Карта Webcraft: зона не прочиталась: {}", x.toString());
				}
			}
			List<Place> ps = new ArrayList<>();
			if (d.get("places") instanceof JsonArray a) for (JsonElement e : a) {
				if (!(e instanceof JsonObject o) || !str(o, "approval_status", 20).equals("published")) continue;
				if (!str(o, "world", 20).equals("overworld")) continue;
				ps.add(new Place(str(o, "title", 48), str(o, "category_label", 24), str(o, "org_title", 48), (int) num(o, "x"), (int) num(o, "z"), color(str(o, "category_color", 9))));
			}
			cities = List.copyOf(cs);
			places = List.copyOf(ps);
			rev = (int) num(d, "map_rev");
			if (siteRev == 0) siteRev = rev;
			failed = false;
		} catch (Exception e) {
			dataAt = System.currentTimeMillis() - DATA + 30_000;
			fail("зоны", e);
		} finally {
			dataBusy = false;
		}
	}

	private static City city(JsonObject o) {
		List<double[]> rings = new ArrayList<>();
		JsonElement c = o.get("coords");
		if (c != null && c.isJsonPrimitive() && !c.getAsString().isEmpty()) c = JsonParser.parseString(c.getAsString());
		if (c instanceof JsonObject f && f.get("features") instanceof JsonArray a) for (JsonElement e : a) {
			JsonObject gm = e.getAsJsonObject().getAsJsonObject("geometry");
			if (gm == null) continue;
			String t = str(gm, "type", 20);
			JsonArray k = gm.getAsJsonArray("coordinates");
			if (t.equals("Polygon")) ring(rings, k);
			else if (t.equals("MultiPolygon")) for (JsonElement p : k) ring(rings, p.getAsJsonArray());
		}
		java.util.Set<String> nicks = new java.util.HashSet<>();
		String leader = "";
		if (o.get("players") instanceof JsonArray a) for (JsonElement e : a) {
			String n = str(e.getAsJsonObject(), "nick", 32);
			nicks.add(n.toLowerCase(Locale.ROOT));
			if (leader.isEmpty() && flag(e.getAsJsonObject(), "is_leader")) leader = n;
		}
		return new City(str(o, "title", 48), str(o, "note", 60), color(str(o, "color", 9)), (int) num(o, "residents_count"), leader, (long) num(o, "area"), rings, nicks);
	}

	/** Внешнее кольцо многоугольника. */
	private static void ring(List<double[]> out, JsonArray poly) {
		if (poly.isEmpty()) return;
		JsonArray r = poly.get(0).getAsJsonArray();
		int n = Math.min(r.size(), 4000);
		if (n < 3) return;
		double[] p = new double[n * 2];
		for (int i = 0; i < n; i++) {
			p[i * 2] = r.get(i).getAsJsonArray().get(0).getAsDouble();
			p[i * 2 + 1] = r.get(i).getAsJsonArray().get(1).getAsDouble();
			if (!Double.isFinite(p[i * 2]) || !Double.isFinite(p[i * 2 + 1])) return;
		}
		out.add(p);
	}

	private static void fail(String what, Exception e) {
		if (!failed) AuroraHud.LOGGER.warn("Карта Webcraft, {}: {}", what, e.toString());
		failed = true;
	}

	private static int integer(String s) {
		try {
			return Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static String str(JsonObject o, String k, int max) {
		JsonElement e = o.get(k);
		if (e == null || !e.isJsonPrimitive()) return "";
		String s = e.getAsString().replaceAll("[§\\p{Cntrl}]", "").trim();
		return s.length() > max ? s.substring(0, max - 1) + "…" : s;
	}

	private static double num(JsonObject o, String k) {
		try {
			double d = o.get(k).getAsDouble();
			return Double.isFinite(d) ? Math.max(-3e7, Math.min(3e7, d)) : 0;
		} catch (Exception e) {
			return 0;
		}
	}

	private static boolean flag(JsonObject o, String k) {
		String s = str(o, k, 8);
		return s.equals("true") || s.equals("1");
	}

	private static int color(String s) {
		try {
			return 0xFF000000 | Integer.parseInt(s.replace("#", ""), 16) & 0xFFFFFF;
		} catch (NumberFormatException e) {
			return 0xFFB388FF;
		}
	}

	// ---------- картинка ----------

	private static Path file(Tile t) {
		return HudManager.get().dataDir().resolve("webmap").resolve(debugBase != null ? "test" : "webcraft").resolve(String.valueOf(t.z)).resolve(t.x + "_" + t.y + ".png");
	}

	/** Сначала показать сохранённое, потом спросить сайт, изменилось ли. */
	private static void load(Tile t) {
		try {
			if (System.currentTimeMillis() - t.used > 2000 && t.z > 0) return;   // уже пролистали
			Path f = file(t), tag = f.resolveSibling(f.getFileName() + ".tag");
			long now = System.currentTimeMillis();
			if (!t.known && Files.exists(f)) {
				NativeImage i = decode(Files.readAllBytes(f));
				if (i != null) {
					put(t, i);
					t.known = true;
					t.tag = Files.exists(tag) ? Files.readString(tag) : null;
					t.checked = Files.getLastModifiedTime(f).toMillis();
					if (now - t.checked < FRESH) return;
				}
			}
			HttpRequest.Builder q = req(tiles() + t.z + "/" + t.x + "_" + t.y + ".png");
			if (t.known && t.tag != null) q.header("If-None-Match", t.tag);
			HttpResponse<InputStream> r = http().send(q.build(), HttpResponse.BodyHandlers.ofInputStream());
			byte[] b = body(r, 4_000_000);
			t.checked = now;
			if (r.statusCode() == 304) {
				Files.setLastModifiedTime(f, FileTime.fromMillis(now));
			} else if (r.statusCode() == 404 || r.statusCode() == 200 && b.length == 0) {
				t.missing = !t.known;   // за краем карты сайт отвечает пустотой
			} else if (r.statusCode() == 200) {
				NativeImage i = decode(b);
				if (i == null) throw new IOException("не картинка");
				put(t, i);
				t.known = true;
				t.missing = false;
				t.tag = r.headers().firstValue("etag").filter(s -> s.length() < 200).orElse(null);
				Files.createDirectories(f.getParent());
				Path tmp = Files.createTempFile(f.getParent(), "new", ".tmp");
				Files.write(tmp, b);
				Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
				if (t.tag != null) Files.writeString(tag, t.tag);
				else Files.deleteIfExists(tag);
			} else throw new IOException("ответ " + r.statusCode());
			failed = false;
		} catch (Exception e) {
			t.retry = System.currentTimeMillis() + 30_000;
			fail("картинка", e);
		} finally {
			t.busy = false;
		}
	}

	private static void put(Tile t, NativeImage i) {
		NativeImage old;
		synchronized (t) {
			old = t.ready;
			t.ready = i;
		}
		if (old != null) old.close();
	}

	private static NativeImage decode(byte[] b) {
		// размер проверяем до распаковки
		if (b.length < 33 || (b[0] & 255) != 0x89 || b[1] != 'P' || be(b, 16) != SIZE || be(b, 20) != SIZE) return null;
		try {
			return NativeImage.read(new ByteArrayInputStream(b));
		} catch (Exception e) {
			return null;
		}
	}

	private static int be(byte[] b, int i) {
		return (b[i] & 255) << 24 | (b[i + 1] & 255) << 16 | (b[i + 2] & 255) << 8 | b[i + 3] & 255;
	}

	private static int uploads;
	private static long frame;

	private static Tile tile(int z, int x, int y) {
		long key = (long) z << 56 ^ (long) (x & 0xFFFFFFF) << 28 ^ y & 0xFFFFFFFL;
		Tile t = TILES.computeIfAbsent(key, k -> new Tile(z, x, y));
		long now = System.currentTimeMillis();
		t.used = now;
		if (!t.busy && now > t.retry && (!t.known && !t.missing || now - t.checked > (t.missing ? MISSING : FRESH))) {
			t.busy = true;
			EX.execute(() -> load(t));
		}
		if (t.ready != null && uploads < 2) {
			NativeImage i;
			synchronized (t) {
				i = t.ready;
				t.ready = null;
			}
			if (i != null) {
				uploads++;
				release(t);
				t.tex = new DynamicTexture(() -> "aurora_web_" + z + "_" + x + "_" + y, i);
				t.id = AuroraHud.id("webmap/" + z + "_" + (x < 0 ? "m" + -x : x) + "_" + (y < 0 ? "m" + -y : y));
				Minecraft.getInstance().getTextureManager().register(t.id, t.tex);
			}
		}
		return t;
	}

	private static void release(Tile t) {
		if (t.id != null) Minecraft.getInstance().getTextureManager().release(t.id);
		t.id = null;
		t.tex = null;
	}

	/** Лишнее из видеопамяти: один кусок — мегабайт. */
	private static void trim() {
		if (TILES.size() <= KEEP) return;
		long now = System.currentTimeMillis();
		List<Map.Entry<Long, Tile>> l = new ArrayList<>(TILES.entrySet());
		l.sort(java.util.Comparator.comparingLong(e -> e.getValue().used));
		for (var e : l) {
			Tile t = e.getValue();
			if (TILES.size() <= KEEP || now - t.used < 3000) return;
			if (t.busy) continue;
			synchronized (t) {
				if (t.ready != null) t.ready.close();
				t.ready = null;
			}
			release(t);
			TILES.remove(e.getKey());
		}
	}

	/** (sx, sy) — экранная точка мировой (wx, wz), scale — пикселей интерфейса на блок. */
	public static void tiles(GuiGraphicsExtractor g, float sx, float sy, double wx, double wz, float scale, int x1, int y1, int x2, int y2) {
		long f = System.nanoTime() / 16_000_000L;
		if (f != frame) {
			frame = f;
			uploads = 0;
			trim();
		}
		float px = scale * (float) Minecraft.getInstance().getWindow().getGuiScale();
		int z = px >= 0.75f ? 3 : px >= 0.375f ? 2 : px >= 0.19f ? 1 : 0;
		double span = SIZE << (MAX_ZOOM - z);
		int tx0 = (int) Math.floor((wx + (x1 - sx) / scale) / span), tx1 = (int) Math.floor((wx + (x2 - sx) / scale) / span);
		int ty0 = (int) Math.floor((wz + (y1 - sy) / scale) / span), ty1 = (int) Math.floor((wz + (y2 - sy) / scale) / span);
		if ((long) (tx1 - tx0 + 1) * (ty1 - ty0 + 1) > 60) return;
		int color = Colors.mulAlpha(0xFFFFFFFF, Draw.alpha);
		float k = (float) (span / SIZE) * scale;
		for (int ty = ty0; ty <= ty1; ty++) for (int tx = tx0; tx <= tx1; tx++) {
			Tile t = tile(z, tx, ty);
			Identifier id = t.id;
			int up = 0, u = 0, v = 0;
			if (id == null && !t.missing) for (up = 1; up <= z; up++) {   // пока грузится — кусок покрупнее
				Tile b = up == z ? tile(0, tx >> up, ty >> up) : TILES.get((long) (z - up) << 56 ^ (long) ((tx >> up) & 0xFFFFFFF) << 28 ^ (ty >> up) & 0xFFFFFFFL);
				if (b == null || b.id == null) continue;
				b.used = System.currentTimeMillis();
				id = b.id;
				u = (tx & (1 << up) - 1) * SIZE;
				v = (ty & (1 << up) - 1) * SIZE;
				break;
			}
			if (id == null) continue;
			g.pose().pushMatrix();
			g.pose().translate(sx + (float) ((tx * span - wx) * scale), sy + (float) ((ty * span - wz) * scale));
			g.pose().scale(k, k);
			g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, u, v, SIZE, SIZE, SIZE << up, SIZE << up, color);
			g.pose().popMatrix();
		}
	}

	// ---------- зоны, места, игроки ----------

	public static void zones(GuiGraphicsExtractor g, float sx, float sy, double wx, double wz, float scale, int x1, int y1, int x2, int y2, boolean big) {
		for (City c : cities) for (double[] r : c.rings) {
			int n = r.length / 2;
			float[] p = new float[r.length];
			float lx = Float.MAX_VALUE, ly = Float.MAX_VALUE, hx = -Float.MAX_VALUE, hy = -Float.MAX_VALUE;
			int m = 0;
			for (int i = 0; i < n; i++) {
				float a = sx + (float) ((r[i * 2] - wx) * scale), b = sy + (float) ((r[i * 2 + 1] - wz) * scale);
				lx = Math.min(lx, a);
				hx = Math.max(hx, a);
				ly = Math.min(ly, b);
				hy = Math.max(hy, b);
				if (m > 0 && i < n - 1 && Math.abs(p[m * 2 - 2] - a) < 1.2f && Math.abs(p[m * 2 - 1] - b) < 1.2f) continue;
				p[m * 2] = a;
				p[m * 2 + 1] = b;
				m++;
			}
			if (hx < x1 || lx > x2 || hy < y1 || ly > y2 || m < 3) continue;
			if (big) fill(g, p, m, Math.max(y1, (int) Math.floor(ly)), Math.min(y2, (int) Math.ceil(hy)), x1, x2, Colors.withAlpha(c.color, 46));
			for (int i = 0; i < m; i++) {
				int j = (i + 1) % m;
				seg(g, p[i * 2], p[i * 2 + 1], p[j * 2], p[j * 2 + 1], c.color, x1, y1, x2, y2);
			}
		}
	}

	private static void fill(GuiGraphicsExtractor g, float[] p, int n, int y0, int y1, int x1, int x2, int color) {
		float[] xs = new float[n];
		int step = 2;
		for (int y = y0; y < y1; y += step) {
			float cy = y + step / 2f;
			int k = 0;
			for (int i = 0, j = n - 1; i < n; j = i++) {
				float ay = p[i * 2 + 1], by = p[j * 2 + 1];
				if (ay > cy != by > cy) xs[k++] = p[i * 2] + (cy - ay) / (by - ay) * (p[j * 2] - p[i * 2]);
			}
			Arrays.sort(xs, 0, k);
			for (int i = 0; i + 1 < k; i += 2) {
				int a = Math.max(x1, Math.round(xs[i])), b = Math.min(x2, Math.round(xs[i + 1]));
				if (b > a) Draw.rect(g, a, y, b, Math.min(y1, y + step), color);
			}
		}
	}

	private static void seg(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, int color, int x1, int y1, int x2, int y2) {
		if (Math.max(ax, bx) < x1 || Math.min(ax, bx) > x2 || Math.max(ay, by) < y1 || Math.min(ay, by) > y2) return;
		float dx = bx - ax, dy = by - ay, len = (float) Math.hypot(dx, dy);
		if (len < 0.3f || len > 60_000) return;
		g.pose().pushMatrix();
		g.pose().translate(ax, ay);
		g.pose().rotate((float) Math.atan2(dy, dx));
		g.pose().scale(len / 64f, 0.5f);
		Draw.rect(g, 0, -1, 65, 1, Colors.withAlpha(color, 255));
		g.pose().popMatrix();
	}

	/** Подписи зон: по одной на государство, на самом большом его куске. */
	public static void names(GuiGraphicsExtractor g, float sx, float sy, double wx, double wz, float scale, boolean players) {
		for (City c : cities) {
			double[] b = biggest(c);
			if (b == null || b[2] * scale < 14) continue;
			float x = sx + (float) ((b[0] - wx) * scale), y = sy + (float) ((b[1] - wz) * scale), ts = Math.max(0.6f, Math.min(1f, (float) (b[2] * scale / 130)));
			int on = players ? onlineOf(c) : 0, w = Math.round(Draw.width(c.title) * ts), h = Math.round(9 * ts) + (on > 0 ? 8 : 0);
			Draw.rect(g, Math.round(x) - w / 2 - 4, Math.round(y) - h / 2 - 2, Math.round(x) + w / 2 + 4, Math.round(y) + h / 2 + 2, 0xB0101018);
			Draw.textScaled(g, c.title, x, y - h / 2f + 0.5f, ts, 0xFFFFFFFF, true);
			if (on > 0) Draw.textScaled(g, "онлайн " + on, x, y - h / 2f + 9 * ts + 1, 0.65f, 0xFF7DF29A, true);
		}
	}

	/** Центр самого большого куска и его ширина; null — границ нет. */
	private static double[] biggest(City c) {
		double[] best = null;
		double top = 0;
		for (double[] r : c.rings) {
			double a = 0, cx = 0, cz = 0, lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE, ox = r[0], oz = r[1];
			for (int i = 0, n = r.length / 2; i < n; i++) {
				int j = (i + 1) % n;
				double x0 = r[i * 2] - ox, z0 = r[i * 2 + 1] - oz, x1 = r[j * 2] - ox, z1 = r[j * 2 + 1] - oz, k = x0 * z1 - x1 * z0;
				a += k;
				cx += (x0 + x1) * k;
				cz += (z0 + z1) * k;
				lo = Math.min(lo, x0);
				hi = Math.max(hi, x0);
			}
			if (Math.abs(a) <= top) continue;
			top = Math.abs(a);
			best = new double[]{ox + cx / (3 * a), oz + cz / (3 * a), hi - lo};
		}
		return best;
	}

	public static City cityAt(double x, double z) {
		for (City c : cities) for (double[] r : c.rings) {
			boolean in = false;
			for (int i = 0, n = r.length / 2, j = n - 1; i < n; j = i++)
				if (r[i * 2 + 1] > z != r[j * 2 + 1] > z && x < (r[j * 2] - r[i * 2]) * (z - r[i * 2 + 1]) / (r[j * 2 + 1] - r[i * 2 + 1]) + r[i * 2]) in = !in;
			if (in) return c;
		}
		return null;
	}

	/** Места с сайта; возвращает то, что под курсором. */
	public static Place places(GuiGraphicsExtractor g, float sx, float sy, double wx, double wz, float scale, double mx, double my) {
		Place hit = null;
		for (Place p : places) {
			float x = sx + (float) ((p.x + 0.5 - wx) * scale), y = sy + (float) ((p.z + 0.5 - wz) * scale);
			boolean hov = Math.abs(mx - x) < 6 && Math.abs(my - y) < 6;
			if (hov) hit = p;
			MapDraw.badge(g, x, y, p.color, "★", p.title, hov || scale > 0.35f, hov ? 1.15f : 0.9f);
		}
		return hit;
	}

	/** Игроки с сайта: место обновляется раз в 15 секунд, как на самой карте. Возвращает того, кто под курсором. */
	public static Online players(GuiGraphicsExtractor g, String dim, float sx, float sy, double wx, double wz, float scale, boolean skipSelf, double mx, double my) {
		Minecraft mc = Minecraft.getInstance();
		String me = mc.player == null ? "" : mc.player.getGameProfile().name();
		Online hit = null;
		for (Online o : online) {
			if (!o.dim.equals(dim) || skipSelf && o.name.equalsIgnoreCase(me)) continue;
			float x = sx + (float) ((o.x + 0.5 - wx) * scale), y = sy + (float) ((o.z + 0.5 - wz) * scale);
			if (x < -20 || y < -20 || x > mc.getWindow().getGuiScaledWidth() + 20 || y > mc.getWindow().getGuiScaledHeight() + 20) continue;
			if (Math.abs(mx - x) < 6 && Math.abs(my - y) < 6) hit = o;
			PlayerInfo pi = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(o.name);
			MapRadar.head(g, pi == null ? null : pi.getSkin().body().texturePath(), x - 5, y - 5, 10);
			int w = Math.round(Draw.width(o.name) * 0.7f);
			Draw.rect(g, Math.round(x) - w / 2 - 2, Math.round(y) + 7, Math.round(x) + w / 2 + 2, Math.round(y) + 15, 0xA0000000);
			Draw.textScaled(g, o.name, x, y + 8, 0.7f, 0xFFFFFFFF, true);
		}
		return hit;
	}
}
