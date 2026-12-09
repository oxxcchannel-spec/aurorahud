package kz.alish.aurorahud.cosmetics;

import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.HudManager;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * Любая картинка (PNG, JPG, BMP, GIF, любого размера и пропорций) → текстура плаща в высоком разрешении.
 * Раскладка как у ванильного плаща 64×32, только крупнее: картинка ложится на внешнюю и внутреннюю сторону
 * плаща и на крылья элитр, края закрашиваются средним цветом.
 */
public final class CapeImage {
	public enum Fit implements Labeled {
		COVER("Заполнить (обрезать края)"), CONTAIN("Вписать целиком"), STRETCH("Растянуть");
		private final String l;

		Fit(String l) {
			this.l = l;
		}

		@Override
		public String label() {
			return l;
		}
	}

	private CapeImage() {
	}

	public static Path dir() {
		return HudManager.get().dataDir().resolve("capes");
	}

	public static Path source() {
		try (var s = Files.list(dir())) {
			return s.filter(p -> p.getFileName().toString().startsWith("source.")).findFirst().orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	public static boolean isImage(Path p) {
		String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
		return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".bmp") || n.endsWith(".gif");
	}

	/** Импорт: копируем исходник и собираем cape.png. Возвращает текст ошибки или null. */
	public static String importImage(Path src, Fit fit) {
		try {
			BufferedImage img = ImageIO.read(src.toFile());
			if (img == null) return "Не получилось прочитать картинку (нужен PNG, JPG, BMP или GIF)";
			Files.createDirectories(dir());
			Path old = source();
			if (old != null && !old.equals(src)) Files.deleteIfExists(old);
			String ext = src.getFileName().toString().substring(src.getFileName().toString().lastIndexOf('.')).toLowerCase(Locale.ROOT);
			Path keep = dir().resolve("source" + ext);
			if (!keep.equals(src)) Files.copy(src, keep, StandardCopyOption.REPLACE_EXISTING);
			compose(img, fit);
			return null;
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Картинка для плаща", e);
			return "Ошибка: " + e.getMessage();
		}
	}

	/** Пересобрать из сохранённого исходника (например, сменили режим вписывания). */
	public static boolean recompose(Fit fit) {
		Path s = source();
		if (s == null) return false;
		try {
			BufferedImage img = ImageIO.read(s.toFile());
			if (img == null) return false;
			compose(img, fit);
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	private static void compose(BufferedImage img, Fit fit) throws Exception {
		// масштаб: под исходник, но в разумных пределах (от 64×32 до 1024×512)
		int k = Math.max(1, Math.min(16, (int) Math.ceil(img.getHeight() / 16.0)));
		boolean pixelArt = img.getHeight() <= 64;
		BufferedImage out = new BufferedImage(64 * k, 32 * k, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
				pixelArt ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		Color avg = average(img);
		Color edge = avg.darker();
		// вся область плаща и элитр — фоном, края темнее
		g.setColor(edge);
		g.fillRect(0, 0, 46 * k, 22 * k);
		// внешняя сторона плаща (видна со спины): u 1..11, v 1..17
		draw(g, img, fit, avg, k, 1, 1, 10, 16, false);
		// внутренняя сторона: u 12..22, v 1..17 (зеркально — чтобы картинка совпадала)
		draw(g, img, fit, avg, k, 12, 1, 10, 16, true);
		// крылья элитр: u 22..46, v 0..22
		draw(g, img, fit, avg, k, 22, 0, 24, 22, false);
		g.dispose();
		Files.createDirectories(dir());
		ImageIO.write(out, "png", dir().resolve("cape.png").toFile());
	}

	private static void draw(Graphics2D g, BufferedImage img, Fit fit, Color bg, int k, int u, int v, int w, int h, boolean mirror) {
		int dx = u * k, dy = v * k, dw = w * k, dh = h * k;
		int sw = img.getWidth(), sh = img.getHeight();
		int sx = 0, sy = 0, cw = sw, ch = sh;
		int tx = dx, ty = dy, tw = dw, th = dh;
		double target = (double) dw / dh, srcR = (double) sw / sh;
		if (fit == Fit.COVER) {
			if (srcR > target) {
				cw = (int) Math.round(sh * target);
				sx = (sw - cw) / 2;
			} else {
				ch = (int) Math.round(sw / target);
				sy = (sh - ch) / 2;
			}
		} else if (fit == Fit.CONTAIN) {
			g.setColor(bg);
			g.fillRect(dx, dy, dw, dh);
			if (srcR > target) {
				th = (int) Math.round(dw / srcR);
				ty = dy + (dh - th) / 2;
			} else {
				tw = (int) Math.round(dh * srcR);
				tx = dx + (dw - tw) / 2;
			}
		}
		if (mirror) g.drawImage(img, tx + tw, ty, tx, ty + th, sx, sy, sx + cw, sy + ch, null);
		else g.drawImage(img, tx, ty, tx + tw, ty + th, sx, sy, sx + cw, sy + ch, null);
	}

	private static Color average(BufferedImage img) {
		long r = 0, gg = 0, b = 0, n = 0;
		int step = Math.max(1, Math.min(img.getWidth(), img.getHeight()) / 32);
		for (int y = 0; y < img.getHeight(); y += step)
			for (int x = 0; x < img.getWidth(); x += step) {
				int c = img.getRGB(x, y);
				if ((c >>> 24) < 40) continue;
				r += (c >> 16) & 255;
				gg += (c >> 8) & 255;
				b += c & 255;
				n++;
			}
		if (n == 0) return new Color(40, 30, 60);
		return new Color((int) (r / n), (int) (gg / n), (int) (b / n));
	}

	/** Окно выбора файла (если в игре есть TinyFileDialogs), иначе null. Вызывать не из потока рендера. */
	public static String pickFile() {
		try {
			Class<?> c = Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
			var m = c.getMethod("tinyfd_openFileDialog", CharSequence.class, CharSequence.class, org.lwjgl.PointerBuffer.class, CharSequence.class, boolean.class);
			try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
				org.lwjgl.PointerBuffer filters = stack.mallocPointer(5);
				for (String f : new String[]{"*.png", "*.jpg", "*.jpeg", "*.bmp", "*.gif"}) filters.put(stack.UTF8(f));
				filters.flip();
				return (String) m.invoke(null, "Картинка для плаща", "", filters, "Картинки", false);
			}
		} catch (Throwable t) {
			return "\0nodialog";
		}
	}
}
