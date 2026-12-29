package kz.alish.craftofon.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import kz.alish.craftofon.Craftofon;
import kz.alish.craftofon.Pkt;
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
import java.util.OptionalInt;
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
	private static final int[] SIZE = {200, 320, 440};
	private static final int[] FPS = {8, 14, 18};
	private static final float[] QUALITY = {0.6f, 0.7f, 0.75f};
	/** Сейчас рисуется кадр фронтальной камеры. */
	public static boolean selfie;

	private static ThreadPoolExecutor pool(String name, int queue) {
		ThreadPoolExecutor p = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(queue), r -> {
			Thread t = new Thread(r, name);
			t.setDaemon(true);
			t.setPriority(Thread.MIN_PRIORITY);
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
	public static float dist = 1.5f;
	/** Поза для селфи: 0 — обычная, 1 — привет, 2 — руки вверх. */
	public static int pose;
	private static int finder;
	private static long finderAt;
	private static final java.util.Set<String> ASKED = new java.util.HashSet<>();

	/** Видоискатель открыт: 1 — селфи, 2 — обычная камера. Вызывать каждый кадр. */
	static void finder(int mode) {
		finder = mode;
		finderAt = System.nanoTime();
	}

	private static int finder() {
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
		long now = System.nanoTime();
		if (now - lastFrame < 1_000_000_000L / (narrow() ? 2 : FPS[quality()]) || BUSY.get() > 1) return false;
		lastFrame = now;
		return true;
	}

	private static int quality() {
		if (finder() != 0) return 1;
		int q = Cfg.get().video;
		// каждому собеседнику уходит своя копия, поэтому в группе картинка скромнее
		return narrow() ? 0 : PhoneState.call != null && PhoneState.others().size() > 1 ? Math.min(q, PhoneState.others().size() > 2 ? 0 : 1) : q;
	}

	/** Все на запасном пути: видео идёт редкими кадрами. */
	private static boolean narrow() {
		return finder() == 0 && PhoneState.call != null && PhoneState.others().stream().allMatch(m -> m.mode != 1);
	}

	private static void call() {
		int q = quality(), h = SIZE[q], cw = h * 3 / 4;
		var win = Minecraft.getInstance().getWindow();
		int w = Math.max(cw, Math.round(h * win.getWidth() / (float) Math.max(1, win.getHeight())));
		grab(w, h, cw, QUALITY[q], narrow() ? 14000 : 60000, b -> {
			lastBytes = b.length;
			if (PhoneState.streaming() != 0 && PhoneState.net().frame(b)) sent++;
			show("frame" + PhoneState.me(), b);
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
			r.updateCamera(t);
			r.renderLevel(t);
			if (shot == null) call();
			else {
				var win = mc.getWindow();
				grab(Math.max(540, Math.round(720f * win.getWidth() / Math.max(1, win.getHeight()))), 720, 540, 0.88f, Pkt.MAX_DATA, shot);
			}
		} finally {
			selfie = clean = filming = false;
			mc.options.setCameraType(old);
			r.updateCamera(t);
		}
	}

	private static void grab(int w, int h, int cw, float quality, int limit, Consumer<byte[]> done) {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.getMainRenderTarget();
		if (main.getColorTexture() == null) return;
		RenderTarget t = TARGETS.computeIfAbsent(w * 10000 + h, k -> new TextureTarget("craftofon " + w, w, h, false));
		BUSY.incrementAndGet();
		try {
			// без смешивания: у неба прозрачность кадра бывает нулевой, и оно стало бы чёрным
			try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "craftofon camera", t.getColorTextureView(), OptionalInt.empty())) {
				p.setPipeline(RenderPipelines.TRACY_BLIT);
				p.bindTexture("InSampler", main.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
				p.draw(0, 3);
			}
			Screenshot.takeScreenshot(t, img -> {
				int[] px;
				try (img) {
					px = img.getPixels();
				}
				POOL.execute(() -> {
					try {
						byte[] b = jpeg(px, w, h, cw, quality, limit);
						if (b != null) mc.execute(() -> done.accept(b));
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

	/** cw — сколько оставить по ширине, из середины. */
	static byte[] jpeg(int[] argb, int w, int h, int cw, float quality, int limit) {
		try {
			BufferedImage im = new BufferedImage(cw, h, BufferedImage.TYPE_INT_RGB);
			im.setRGB(0, 0, cw, h, argb, (w - cw) / 2, w);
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
		(key.startsWith("frame") ? VIDEO : POOL).execute(() -> {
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
			fill(s.getPixels(), px, w, h);
			s.upload();
			return;
		}
		NativeImage img = new NativeImage(w, h, false);
		fill(img, px, w, h);
		Identifier id = Craftofon.id("dyn/img_" + key.replaceAll("[^a-z0-9_]", "_"));
		mc.getTextureManager().register(id, new Shapes.Smooth("phone " + key, img));
		TEX.put(key, new Tex(id, w, h));
	}

	private static void fill(NativeImage img, int[] px, int w, int h) {
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setPixel(x, y, px[y * w + x] | 0xFF000000);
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
