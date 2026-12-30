package kz.alish.craftofon.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import kz.alish.craftofon.Craftofon;
import kz.alish.craftofon.Pkt;
import kz.alish.craftofon.net.Clip;
import kz.alish.craftofon.render.Shapes;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Камера: уменьшает кадр игры на видеокарте, сжимает в JPEG в отдельном потоке.
 * Если компьютер не успевает, кадры пропускаются, а игра не тормозит.
 */
public final class Cam {
	/** Кадр звонка вертикальный, как экран телефона: высота, а ширина — три четверти от неё. */
	private static final int[] SIZE = {240, 360, 480};
	private static final int[] FPS = {15, 24, 30};
	private static final float[] QUALITY = {0.55f, 0.64f, 0.7f};
	/** Сейчас рисуется кадр фронтальной камеры. */
	public static boolean selfie;

	private static ThreadPoolExecutor pool(String name, int queue) {
		ThreadPoolExecutor p = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(queue), r -> {
			Thread t = new Thread(r, name);
			t.setDaemon(true);
			t.setPriority(Thread.NORM_PRIORITY - 1);
			return t;
		}, new ThreadPoolExecutor.DiscardOldestPolicy());
		p.allowCoreThreadTimeOut(true);
		return p;
	}

	/** Сжатие и фото: терять нельзя, лишнего туда не попадает. */
	private static final ThreadPoolExecutor POOL = pool("craftofon-camera", 256);
	/** Входящее видео: не успели — старый кадр выбрасывается. */
	private static final ThreadPoolExecutor VIDEO = pool("craftofon-video", 4);

	/** Картинка на видеокарте и её размер. */
	public record Tex(Identifier id, int w, int h) {
	}

	private static final Map<String, Tex> TEX = new HashMap<>();
	private static final AtomicInteger BUSY = new AtomicInteger();
	private static final Map<Integer, RenderTarget> TARGETS = new HashMap<>();
	private static long lastFrame;
	private static Consumer<byte[]> photo;
	private static int photoMode;
	public static int sent, lastBytes;

	static {
		ImageIO.setUseCache(false);
	}

	private Cam() {
	}

	/** Отдельный снимок для видоискателя и фото: без руки, меча и телефона в кадре. */
	public static boolean clean;
	/** Снимается кадр: свой телефон в нём не нужен. */
	public static boolean filming;
	/** Насколько далеко рука с фронтальной камерой. */
	public static float dist = 2.4f;
	private static int finder;
	private static long finderAt;
	private static final java.util.Set<String> ASKED = new java.util.HashSet<>();

	/** Видоискатель открыт: 1 — селфи, 2 — обычная камера. Вызывать каждый кадр. */
	static void finder(int mode) {
		finder = mode;
		finderAt = System.nanoTime();
	}

	private static int finder() {
		if (rec != null) return clipMode;
		return System.nanoTime() - finderAt < 300_000_000L ? finder : 0;
	}

	/** Первый ли раз просят эту картинку. */
	static boolean ask(String key) {
		return ASKED.add(key);
	}

	/** Снять фото: 1 — селфи, 2 — то, что вижу. */
	public static void photo(int mode, Consumer<byte[]> done) {
		photo = done;
		photoMode = mode;
	}

	/** Пора ли снимать следующий кадр звонка. */
	private static boolean due() {
		long now = System.nanoTime(), step = 1_000_000_000L / (rec != null ? CLIP_FPS : narrow() ? 15 : FPS[quality()]);
		if (now - lastFrame < step || BUSY.get() > 2) return false;
		// отсчёт ровный: если кадр чуть опоздал, следующий придёт вовремя
		lastFrame = Math.max(lastFrame + step, now - step);
		return true;
	}

	private static int quality() {
		if (finder() != 0) return 2;
		int q = Cfg.get().video;
		// каждому собеседнику уходит своя копия, поэтому в группе картинка скромнее
		return narrow() ? 0 : PhoneState.call != null && PhoneState.others().size() > 1 ? Math.min(q, PhoneState.others().size() > 2 ? 0 : 1) : q;
	}

	/** Все на запасном пути: туда идут только маленькие кадры. */
	private static boolean narrow() {
		return finder() == 0 && rec == null && PhoneState.call != null && PhoneState.net().ways() == 2;
	}

	// ---------- кружок ----------

	public static final int CLIP = 200, CLIP_FPS = 15;

	private static final class Rec {
		final long start = System.nanoTime();
		final java.util.List<Clip.Frame> frames = new java.util.ArrayList<>();
	}

	private static volatile Rec rec;

	/** Чем снимается кружок: 1 — лицо, 2 — то, что вижу. */
	static int clipMode = 1;

	/** Какая камера сейчас работает: 0 — никакая, 1 — лицо, 2 — обычная. */
	public static int mode() {
		int f = finder();
		return f != 0 ? f : PhoneState.streaming();
	}

	public static void clipStart() {
		clipMode = 1;
		rec = new Rec();
	}

	public static boolean clipping() {
		return rec != null;
	}

	/** Сколько миллисекунд уже записано. */
	public static int clipTime() {
		Rec r = rec;
		return r == null ? 0 : (int) ((System.nanoTime() - r.start) / 1_000_000);
	}

	/** Закончить запись и забрать кадры. */
	public static java.util.List<Clip.Frame> clipStop() {
		Rec r = rec;
		rec = null;
		if (r == null) return java.util.List.of();
		synchronized (r.frames) {
			return java.util.List.copyOf(r.frames);
		}
	}

	/** Середина кадра, уменьшенная до квадрата n×n. */
	private static BufferedImage shrink(int[] px, int w, int h, int cw, int ch, int nw, int nh) {
		BufferedImage a = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB), b = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
		a.setRGB(0, 0, cw, ch, px, (h - ch) / 2 * w + (w - cw) / 2, w);
		var g = b.createGraphics();
		g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(a, 0, 0, nw, nh, null);
		g.dispose();
		return b;
	}

	private static int[] crop(int[] px, int w, int h, int cw) {
		if (cw == w) return px;
		int[] o = new int[cw * h];
		for (int y = 0; y < h; y++) System.arraycopy(px, y * w + (w - cw) / 2, o, y * cw, cw);
		return o;
	}

	private static void own(String key, int[] px, int w, int h) {
		Minecraft.getInstance().execute(() -> upload(key, px, w, h));
	}

	private static long smallAt;

	/** Кадр звонка, видоискателя или кружка. */
	private static void call() {
		int q = quality(), h = SIZE[q], cw = h * 3 / 4;
		var win = Minecraft.getInstance().getWindow();
		int w = Math.max(cw, Math.round(h * win.getWidth() / (float) Math.max(1, win.getHeight())));
		Rec r = rec;
		int at = clipTime(), fx = Fx.filter;
		boolean live = r == null && PhoneState.streaming() != 0;
		int ways = live ? PhoneState.net().ways() : 0;
		String me = PhoneState.me();
		grab(w, h, src -> {
			int[] px = Fx.apply(fx, crop(src, w, h, cw), cw, h, System.currentTimeMillis() % 100_000_000);
			if (r != null) {
				BufferedImage im = shrink(px, cw, h, cw, cw, CLIP, CLIP);
				byte[] b = jpeg(im, 0.6f, 3900);
				if (b != null) synchronized (r.frames) {
					if (r == rec && at <= Clip.SECONDS * 1000) r.frames.add(new Clip.Frame(at, b));
				}
				own("clipme", im.getRGB(0, 0, CLIP, CLIP, null, 0, CLIP), CLIP, CLIP);
				return;
			}
			own("frame" + me, px, cw, h);
			if (!live) return;
			byte[] big = (ways & 1) == 0 ? null : jpeg(image(px, cw, h), QUALITY[q], 60000), small = null;
			long now = System.currentTimeMillis();
			if ((ways & 2) != 0 && now - smallAt >= 110) {
				smallAt = now;
				small = jpeg(shrink(px, cw, h, cw, h, 150, 200), 0.55f, 3700);
			}
			byte[] s = small;
			if (big != null || s != null) Minecraft.getInstance().execute(() -> {
				lastBytes = big != null ? big.length : s.length;
				if (PhoneState.streaming() != 0 && PhoneState.net().frame(big, s)) sent++;
			});
		});
	}

	/** Дополнительный кадр мира перед обычным: фронтальная камера, видоискатель или фото. */
	public static void selfie(GameRenderer r, DeltaTracker t) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || PhoneState.net() == null) return;
		Consumer<byte[]> shot = photo;
		int f = finder(), m = shot != null ? photoMode : f != 0 ? f : PhoneState.streaming();
		if (m == 0 || shot == null && !due()) return;
		photo = null;
		CameraType old = mc.options.getCameraType();
		selfie = m == 1;
		filming = true;
		// в звонке друг видит, что у меня в правой руке, а на фото рук нет
		clean = m == 1 || shot != null || f != 0;
		try {
			mc.options.setCameraType(m == 1 ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
			// полный кадр, но без интерфейса (см. GuiMixin); следом игра рисует свой обычный кадр поверх
			r.update(t);
			r.extract(t, true);
			r.render();
			if (shot == null) call();
			else {
				var win = mc.getWindow();
				int w = Math.max(540, Math.round(720f * win.getWidth() / Math.max(1, win.getHeight()))), fx = Fx.filter;
				grab(w, 720, px -> {
					byte[] b = jpeg(image(Fx.apply(fx, crop(px, w, 720, 540), 540, 720, System.currentTimeMillis() % 100_000_000), 540, 720), 0.88f, Pkt.MAX_DATA);
					if (b != null) mc.execute(() -> shot.accept(b));
				});
			}
		} finally {
			selfie = clean = filming = false;
			mc.options.setCameraType(old);
		}
	}

	/** Снять главный экран в размере w×h; done — в отдельном потоке. */
	private static void grab(int w, int h, Consumer<int[]> done) {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.gameRenderer.mainRenderTarget();
		if (main.getColorTexture() == null) return;
		RenderTarget t = TARGETS.computeIfAbsent(w * 10000 + h, k -> new TextureTarget("craftofon " + w, w, h, GpuFormat.RGBA8_UNORM, null));
		BUSY.incrementAndGet();
		try {
			// без смешивания: у неба прозрачность кадра бывает нулевой, и оно стало бы чёрным
			try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "craftofon camera", t.getColorTextureView(), Optional.empty())) {
				p.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT));
				p.setUniform("InSampler", main.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
				p.draw(3, 1, 0, 0);
			}
			Screenshot.takeScreenshot(t, img -> {
				int[] px;
				try (img) {
					px = img.getPixels();
				}
				POOL.execute(() -> {
					try {
						done.accept(px);
					} catch (RuntimeException e) {
						Craftofon.LOG.warn("Кадр: {}", e.toString());
					} finally {
						BUSY.decrementAndGet();
					}
				});
			});
		} catch (RuntimeException e) {
			BUSY.set(0);
			Craftofon.LOG.warn("Не удалось снять кадр: {}", e.toString());
		}
	}

	private static BufferedImage image(int[] px, int w, int h) {
		BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		im.setRGB(0, 0, w, h, px, 0, w);
		return im;
	}

	private static byte[] jpeg(BufferedImage im, float quality, int limit) {
		try {
			for (float q = quality; q > 0.1f; q -= 0.12f) {
				ImageWriter wr = ImageIO.getImageWritersByFormatName("jpeg").next();
				ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
				try (MemoryCacheImageOutputStream s = new MemoryCacheImageOutputStream(out)) {
					ImageWriteParam p = wr.getDefaultWriteParam();
					p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
					p.setCompressionQuality(q);
					wr.setOutput(s);
					wr.write(null, new IIOImage(im, null, null), p);
				} finally {
					wr.dispose();
				}
				if (out.size() <= limit) return out.toByteArray();
			}
		} catch (Exception e) {
			Craftofon.LOG.warn("Не сжал кадр: {}", e.toString());
		}
		return null;
	}

	/** Раскодировать JPEG и положить в текстуру с этим именем. */
	public static void show(String key, byte[] data) {
		(key.startsWith("frame") || key.startsWith("clip") ? VIDEO : POOL).execute(() -> {
			try {
				BufferedImage im;
				// размер проверяется до раскодирования: чужая картинка не должна съесть память
				try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
					var it = ImageIO.getImageReadersByFormatName("jpeg");
					var rd = it.next();
					try {
						rd.setInput(in, true, true);
						if (rd.getWidth(0) > 1024 || rd.getHeight(0) > 1024) return;
						im = rd.read(0);
					} finally {
						rd.dispose();
					}
				}
				int w = im.getWidth(), h = im.getHeight();
				int[] px = im.getRGB(0, 0, w, h, null, 0, w);
				Minecraft.getInstance().execute(() -> upload(key, px, w, h));
			} catch (Exception e) {
				Craftofon.LOG.warn("Не открыл картинку: {}", e.toString());
			}
		});
	}

	private static void upload(String key, int[] px, int w, int h) {
		Minecraft mc = Minecraft.getInstance();
		Tex old = TEX.get(key);
		if (old != null && old.w == w && old.h == h && mc.getTextureManager().getTexture(old.id) instanceof Shapes.Smooth s && s.getPixels() != null) {
			fill(s.getPixels(), px, w, h, key.startsWith("clip"));
			s.upload();
			return;
		}
		NativeImage img = new NativeImage(w, h, false);
		fill(img, px, w, h, key.startsWith("clip"));
		Identifier id = Craftofon.id("dyn/img_" + key.replaceAll("[^a-z0-9_]", "_"));
		mc.getTextureManager().register(id, new Shapes.Smooth("phone " + key, img));
		TEX.put(key, new Tex(id, w, h));
	}

	/** round — кружок: углы прозрачные, край сглажен. */
	private static void fill(NativeImage img, int[] px, int w, int h, boolean round) {
		float r = w / 2f - 1;
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
			int a = 255;
			if (round) {
				float dx = x + 0.5f - w / 2f, dy = y + 0.5f - h / 2f;
				a = (int) (255 * Math.max(0, Math.min(1, r - (float) Math.sqrt(dx * dx + dy * dy))));
			}
			img.setPixel(x, y, px[y * w + x] & 0xFFFFFF | a << 24);
		}
	}

	public static Tex get(String key) {
		return TEX.get(key);
	}

	public static void drop(String prefix) {
		ASKED.removeIf(k -> k.startsWith(prefix));
		TEX.entrySet().removeIf(e -> {
			if (!e.getKey().startsWith(prefix)) return false;
			Minecraft.getInstance().getTextureManager().release(e.getValue().id);
			return true;
		});
	}
}
