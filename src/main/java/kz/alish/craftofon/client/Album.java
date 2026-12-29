package kz.alish.craftofon.client;

import kz.alish.craftofon.Craftofon;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Альбом: все снимки телефона лежат файлами в screenshots/craftofon. */
public final class Album {
	private static List<String> names;

	private Album() {
	}

	private static Path dir() {
		return FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve("craftofon");
	}

	/** Сначала новые. */
	public static List<String> list() {
		if (names == null) {
			names = new ArrayList<>();
			if (Files.isDirectory(dir())) try (var s = Files.list(dir())) {
				s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".jpg")).sorted(Comparator.reverseOrder()).limit(200).forEach(names::add);
			} catch (Exception e) {
				Craftofon.LOG.warn("Альбом не открылся: {}", e.toString());
			}
		}
		return names;
	}

	public static String save(byte[] jpeg) {
		String n = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS")) + ".jpg";
		try {
			Files.createDirectories(dir());
			Files.write(dir().resolve(n), jpeg);
			list().remove(n);
			list().addFirst(n);
			return n;
		} catch (Exception e) {
			Craftofon.LOG.warn("Снимок не сохранился: {}", e.toString());
			return null;
		}
	}

	public static byte[] read(String n) {
		try {
			Path p = dir().resolve(n);
			return Files.size(p) > 5_000_000 ? null : Files.readAllBytes(p);
		} catch (Exception e) {
			return null;
		}
	}

	public static void delete(String n) {
		try {
			Files.deleteIfExists(dir().resolve(n));
		} catch (Exception ignored) {
		}
		list().remove(n);
		Cam.drop("album" + n);
	}

	/** Своё фото на фоне телефона, null — обычные обои. */
	static Cam.Tex wallpaper() {
		String n = Cfg.get().photo;
		return n.isEmpty() ? null : load("wall" + n, n);
	}

	public static Cam.Tex picture(String n) {
		return load("album" + n, n);
	}

	private static Cam.Tex load(String key, String n) {
		Cam.Tex t = Cam.get(key);
		if (t == null && Cam.ask(key)) {
			byte[] b = read(n);
			if (b != null) Cam.show(key, b);
		}
		return t;
	}
}
