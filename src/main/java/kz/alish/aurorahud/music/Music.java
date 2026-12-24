package kz.alish.aurorahud.music;

import com.mojang.blaze3d.platform.NativeImage;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Shapes;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;

/**
 * Что сейчас играет. Данные даёт маленький фоновый процесс PowerShell, который читает
 * системные медиа-кнопки Windows (SMTC): название, обложка, позиция, управление.
 */
public final class Music {
	public static MusicSettings settings;

	/** Меняется целиком — его безопасно читать из любого потока. */
	public record Track(String title, String artist, String album, String app) {
		public boolean spotify() {
			return app.toLowerCase(Locale.ROOT).contains("spotify");
		}

		public String appName() {
			String a = app.toLowerCase(Locale.ROOT);
			if (a.contains("spotify")) return "Spotify";
			if (a.contains("yandex") && a.contains("music")) return "Яндекс Музыка";
			if (a.contains("yandex")) return "Яндекс Браузер";
			if (a.contains("chrome")) return "Chrome";
			if (a.contains("msedge") || a.contains("edge")) return "Edge";
			if (a.contains("opera")) return "Opera";
			if (a.contains("firefox") || a.startsWith("308046b0af4a39cb")) return "Firefox";
			if (a.contains("vlc")) return "VLC";
			return "Плеер";
		}
	}

	private static volatile Track track;
	private static volatile boolean playing, shuffle;
	private static volatile long basePos, baseAt, duration;
	private static volatile double rate = 1;
	private static volatile float volume = -1;
	private static volatile String status = "ещё не запускалось";
	private static double smoothPos = -1;
	private static long smoothAt;

	private static Process proc;
	private static Writer in;
	private static long startedAt;
	private static int fails;
	private static String sentSource;
	private static Boolean sentMeter;

	private static final Identifier COVER = AuroraHud.id("dyn/cover");
	private static volatile boolean hasCover;
	private static volatile int coverColor = 0;
	private static long trackSince;
	/** Подставные данные для проверки без Windows. */
	private static boolean demo;

	private Music() {
	}

	// ------------------------------------------------------------------ состояние

	public static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	public static Track track() {
		return track;
	}

	public static boolean playing() {
		return track != null && playing;
	}

	public static boolean shuffle() {
		return shuffle;
	}

	public static long duration() {
		return duration;
	}

	/** Громкость плеера 0..1 или -1, если Windows её не отдаёт. */
	public static float volume() {
		return volume;
	}

	public static String status() {
		return status;
	}

	public static boolean hasCover() {
		return hasCover;
	}

	public static Identifier cover() {
		return COVER;
	}

	public static long trackAge() {
		return System.currentTimeMillis() - trackSince;
	}

	private static long rawPos() {
		long p = basePos;
		if (playing) p += (long) ((System.currentTimeMillis() - baseAt) * rate);
		return Math.max(0, duration > 0 ? Math.min(duration, p) : p);
	}

	/**
	 * Позиция в мс. Плееры сообщают её рывками, поэтому между отчётами часы идут сами,
	 * а мелкие расхождения сглаживаются. Большой скачок — это перемотка, её принимаем сразу.
	 */
	public static long position() {
		long now = System.currentTimeMillis();
		long raw = rawPos();
		if (smoothPos < 0 || !playing) {
			smoothPos = raw;
			smoothAt = now;
			return raw;
		}
		double dt = Math.min(1000, now - smoothAt);
		smoothAt = now;
		smoothPos += dt * rate;
		double err = raw - smoothPos;
		if (Math.abs(err) > 900) smoothPos = raw;
		else smoothPos += err * Math.min(1, dt / 700.0);
		return Math.max(0, Math.round(smoothPos));
	}

	/** Главный цвет музыки (для текста и эффектов). */
	public static int color() {
		if (settings == null) return Theme.get(Theme.Slot.ACCENT) | 0xFF000000;
		return switch (settings.tint.e()) {
			case THEME -> Theme.get(Theme.Slot.ACCENT) | 0xFF000000;
			case CUSTOM -> settings.color.c() | 0xFF000000;
			case RAINBOW -> 0xFF000000 | Colors.hsv((System.currentTimeMillis() % 12000) / 12000f, 0.55f, 1f);
			case COVER -> hasCover && coverColor != 0 ? coverColor : Theme.get(Theme.Slot.ACCENT) | 0xFF000000;
		};
	}

	// ------------------------------------------------------------------ управление

	public static void toggle() {
		if (demo) {
			basePos = rawPos();
			baseAt = System.currentTimeMillis();
			playing = !playing;
			return;
		}
		send("TOGGLE");
	}

	public static void next() {
		send("NEXT");
	}

	public static void prev() {
		send("PREV");
	}

	public static void seek(long ms) {
		basePos = ms;
		baseAt = System.currentTimeMillis();
		smoothPos = -1;
		send("SEEK|" + ms);
	}

	public static void shuffle(boolean v) {
		shuffle = v;
		send("SHUFFLE|" + (v ? 1 : 0));
	}

	public static void volume(float v) {
		volume = Math.max(0, Math.min(1, v));
		send(String.format(Locale.ROOT, "VOL|%.2f", volume));
	}

	// ------------------------------------------------------------------ процесс

	private static boolean windows() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
	}

	public static void tick(Minecraft mc) {
		if (settings == null) return;
		if (demo) return;
		if (!settings.enabled.on()) {
			if (proc != null) stop();
			return;
		}
		if (!windows()) {
			status = "работает только в Windows";
			return;
		}
		if (proc == null || !proc.isAlive()) {
			long wait = Math.min(120_000, 4000L << Math.min(5, fails));
			if (System.currentTimeMillis() - startedAt > wait) start();
			return;
		}
		String src = settings.source.e().id;
		if (!src.equals(sentSource)) {
			sentSource = src;
			send("SRC|" + src);
		}
		boolean meter = Beat.wanted();
		if (sentMeter == null || sentMeter != meter) {
			sentMeter = meter;
			send("METER|" + (meter ? 1 : 0));
		}
		if (settings.stopGameMusic.on() && playing() && mc.level != null) mc.getMusicManager().stopPlaying();
	}

	private static synchronized void start() {
		startedAt = System.currentTimeMillis();
		sentSource = null;
		sentMeter = null;
		try {
			Path dir = HudManager.get().dataDir();
			Files.createDirectories(dir);
			Path file = dir.resolve("media.ps1");
			try (InputStream is = Music.class.getResourceAsStream("/assets/aurorahud/media/media.ps1")) {
				if (is == null) throw new IllegalStateException("нет media.ps1");
				Files.write(file, is.readAllBytes());
			}
			ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-File",
					file.toAbsolutePath().toString(), "-GamePid", String.valueOf(ProcessHandle.current().pid()));
			pb.redirectError(ProcessBuilder.Redirect.DISCARD);
			Process p = proc = pb.start();
			in = new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8);
			status = "подключаюсь…";
			Thread t = new Thread(() -> read(p), "Aurora media");
			t.setDaemon(true);
			t.start();
		} catch (Exception e) {
			fails++;
			status = "не удалось запустить PowerShell";
			AuroraHud.LOGGER.warn("Музыка: {}", e.toString());
		}
	}

	private static void read(Process p) {
		try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			String l;
			while ((l = r.readLine()) != null) {
				try {
					line(l);
				} catch (RuntimeException e) {
					AuroraHud.LOGGER.debug("Музыка: строка не разобрана", e);
				}
			}
		} catch (Exception ignored) {
		}
		if (p == proc) {
			fails++;
			track = null;
			playing = false;
			Beat.level(0);
			status = "связь с Windows потеряна, пробую снова";
		}
	}

	private static String b64(String s) {
		return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8).trim();
	}

	static void line(String l) {
		if (l.isEmpty()) return;
		switch (l.charAt(0)) {
			case 'L' -> Beat.level(Float.parseFloat(l.substring(2)));
			case 'P' -> {
				String[] a = l.split("\\|");
				long pos = Long.parseLong(a[2]), dur = Long.parseLong(a[3]), age = Long.parseLong(a[4]);
				boolean pl = a[1].equals("1");
				rate = Double.parseDouble(a[5]);
				if (pl && age > 0 && age < 3_600_000) pos += (long) (age * rate);
				basePos = pos;
				baseAt = System.currentTimeMillis();
				duration = dur;
				playing = pl;
				shuffle = a.length > 6 && a[6].equals("1");
				fails = 0;
			}
			case 'T' -> {
				String[] a = l.split("\\|", -1);
				Track t = clean(new Track(b64(a[1]), b64(a[2]), b64(a[3]), b64(a[4])));
				if (t.title().isEmpty()) return;
				hasCover = false;
				setTrack(t);
			}
			case 'C' -> cover(Base64.getDecoder().decode(l.substring(2)), track != null && track.spotify());
			case 'V' -> volume = Float.parseFloat(l.substring(2));
			case 'N' -> {
				track = null;
				playing = false;
				hasCover = false;
				Beat.level(0);
				status = "ничего не играет";
				Lyrics.clear();
			}
			case 'R' -> {
				if (track == null) status = "подключено, включи музыку";
			}
			case 'E' -> {
				AuroraHud.LOGGER.warn("Музыка: {}", l);
				if (l.contains("smtc")) status = "Windows не отдаёт данные о музыке";
			}
			default -> {
			}
		}
	}

	private static void setTrack(Track t) {
		track = t;
		trackSince = System.currentTimeMillis();
		smoothPos = -1;
		status = "подключено: " + t.appName();
		Lyrics.load(t);
	}

	/** «Артист - Песня (Official Video)» с YouTube → нормальные название и артист. */
	static Track clean(Track t) {
		String title = t.title(), artist = t.artist();
		if (!t.spotify()) {
			title = title.replaceAll("(?i)\\s*[(\\[][^)\\]]*(official|video|audio|lyric|клип|премьера|visuali[sz]er|mv|hd|4k)[^)\\]]*[)\\]]", "").trim();
			int d = title.indexOf(" - ");
			if (d < 0) d = title.indexOf(" — ");
			if (d > 0 && d < title.length() - 3) {
				artist = title.substring(0, d).trim();
				title = title.substring(d + 3).trim();
			}
			artist = artist.replaceAll("(?i)(\\s*-\\s*topic|vevo)$", "").trim();
		}
		return new Track(title, artist, t.album(), t.app());
	}

	// ------------------------------------------------------------------ обложка

	private static void cover(byte[] data, boolean spotify) {
		try {
			BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
			if (img == null) return;
			img = crop(img, spotify);
			int n = 256;
			BufferedImage out = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
			var g = out.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			int s = Math.min(img.getWidth(), img.getHeight()), ox = (img.getWidth() - s) / 2, oy = (img.getHeight() - s) / 2;
			g.drawImage(img, 0, 0, n, n, ox, oy, ox + s, oy + s, null);
			g.dispose();
			int[] px = out.getRGB(0, 0, n, n, null, 0, n);
			int col = vivid(px);
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> {
				NativeImage ni = new NativeImage(n, n, false);
				for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) ni.setPixel(x, y, (cornerAlpha(x, y, n, 26) << 24) | (px[y * n + x] & 0xFFFFFF));
				mc.getTextureManager().register(COVER, new Shapes.Smooth("aurora cover", ni));
				coverColor = col;
				hasCover = true;
			});
		} catch (Exception e) {
			AuroraHud.LOGGER.debug("Обложка", e);
		}
	}

	/** Прозрачность скруглённых углов обложки. */
	private static int cornerAlpha(int x, int y, int n, int r) {
		float dx = Math.max(0, Math.max(r - x - 0.5f, x + 0.5f - (n - r))), dy = Math.max(0, Math.max(r - y - 0.5f, y + 0.5f - (n - r)));
		return Math.round(255 * Math.max(0, Math.min(1, r - (float) Math.hypot(dx, dy) + 0.5f)));
	}

	/** Spotify отдаёт Windows картинку 300×300 с полями и логотипом снизу — оставляем саму обложку. */
	private static BufferedImage crop(BufferedImage i, boolean spotify) {
		if (!spotify || i.getWidth() != 300 || i.getHeight() != 300) return i;
		int ref = i.getRGB(2, 150);
		for (int y = 10; y < 290; y += 7)
			for (int x = 2; x < 28; x += 5) {
				int c = i.getRGB(x, y);
				if (Math.abs(Colors.r(c) - Colors.r(ref)) + Math.abs(Colors.g(c) - Colors.g(ref)) + Math.abs(Colors.b(c) - Colors.b(ref)) > 40) return i;
			}
		return i.getSubimage(34, 0, 233, 233);
	}

	/** Самый заметный насыщенный цвет, поднятый до читаемой яркости. */
	static int vivid(int[] px) {
		float[] w = new float[24], sum = new float[24], val = new float[24];
		for (int i = 0; i < px.length; i += 7) {
			float[] h = Colors.toHsv(px[i]);
			float k = h[1] * h[1] * h[2];
			if (h[1] < 0.18f || h[2] < 0.15f) continue;
			int b = Math.min(23, (int) (h[0] * 24));
			w[b] += k;
			sum[b] += h[1] * k;
			val[b] += h[0] * k;
		}
		int best = 0;
		float total = 0;
		for (int i = 0; i < 24; i++) {
			total += w[i];
			if (w[i] > w[best]) best = i;
		}
		if (total < px.length / 7f * 0.01f) return 0xFFECE6FF;
		float hue = val[best] / w[best], sat = Math.max(0.35f, Math.min(0.72f, sum[best] / w[best]));
		return 0xFF000000 | Colors.hsv(hue, sat, 1f);
	}

	// ------------------------------------------------------------------ прочее

	private static synchronized void send(String s) {
		if (proc == null || !proc.isAlive()) return;
		try {
			in.write(s + "\n");
			in.flush();
		} catch (Exception e) {
			AuroraHud.LOGGER.debug("Музыка: команда не ушла", e);
		}
	}

	public static synchronized void stop() {
		Process p = proc;
		proc = null;
		if (p != null) p.destroyForcibly();
		track = null;
		playing = false;
		hasCover = false;
		startedAt = 0;
		sentSource = null;
		status = "выключено";
		Beat.level(0);
	}

	/** Для автоматической проверки: подставить трек, обложку и текст. */
	public static void demo(Track t, byte[] coverPng, Lyrics.Song song, long pos, long dur, boolean play) {
		demo = true;
		track = t;
		trackSince = System.currentTimeMillis();
		basePos = pos;
		baseAt = System.currentTimeMillis();
		smoothPos = -1;
		duration = dur;
		playing = play;
		volume = 0.7f;
		status = "демо";
		Lyrics.set(song);
		if (coverPng != null) cover(coverPng, false);
	}
}
