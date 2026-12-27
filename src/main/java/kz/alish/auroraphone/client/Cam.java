package kz.alish.auroraphone.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import kz.alish.auroraphone.AuroraPhone;
import kz.alish.auroraphone.Pkt;
import kz.alish.auroraphone.render.Shapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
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
	private static final int[][] SIZE = {{160, 90}, {240, 136}, {320, 180}};
	private static final int[] FPS = {5, 8, 12};
	private static final float[] QUALITY = {0.45f, 0.5f, 0.6f};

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
	private static final ThreadPoolExecutor POOL = pool("aurora-phone-camera", 256);
	/** Входящее видео: не успели — старый кадр выбрасывается. */
	private static final ThreadPoolExecutor VIDEO = pool("aurora-phone-video", 4);

	/** Картинка на видеокарте и её размер. */
	public record Tex(Identifier id, int w, int h) {
	}

	private static final Map<String, Tex> TEX = new HashMap<>();
	private static final AtomicInteger BUSY = new AtomicInteger();
	private static final Map<Integer, RenderTarget> TARGETS = new HashMap<>();
	private static long lastFrame;
	private static Consumer<byte[]> photo;
	public static int sent, lastBytes;

	static {
		ImageIO.setUseCache(false);
	}

	private Cam() {
	}

	/** Снять фото на ближайшем кадре (без интерфейса). */
	public static void photo(Consumer<byte[]> done) {
		photo = done;
	}

	/** Вызывается каждый кадр после мира и до интерфейса. */
	public static void onFrame() {
		if (photo != null) {
			Consumer<byte[]> d = photo;
			photo = null;
			grab(480, 270, 0.8f, Pkt.MAX_DATA, d);
		}
		if (!PhoneState.streaming()) return;
		int q = Cfg.get().video;
		long now = System.nanoTime();
		if (now - lastFrame < 1_000_000_000L / FPS[q] || BUSY.get() > 1) return;
		lastFrame = now;
		grab(SIZE[q][0], SIZE[q][1], QUALITY[q], 24000, b -> {
			sent++;
			lastBytes = b.length;
			PhoneState.sendFrame(b);
		});
	}

	private static void grab(int w, int h, float quality, int limit, Consumer<byte[]> done) {
		Minecraft mc = Minecraft.getInstance();
		RenderTarget main = mc.getMainRenderTarget();
		if (main.getColorTexture() == null) return;
		RenderTarget t = TARGETS.computeIfAbsent(w * 10000 + h, k -> new TextureTarget("aurora phone " + w, w, h, false));
		BUSY.incrementAndGet();
		try {
			// без смешивания: у неба прозрачность кадра бывает нулевой, и оно стало бы чёрным
			try (RenderPass p = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "aurora phone camera", t.getColorTextureView(), OptionalInt.empty())) {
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
						byte[] b = jpeg(px, w, h, quality, limit);
						if (b != null) mc.execute(() -> done.accept(b));
					} finally {
						BUSY.decrementAndGet();
					}
				});
			});
		} catch (RuntimeException e) {
			BUSY.set(0);
			AuroraPhone.LOG.warn("Не удалось снять кадр: {}", e.toString());
		}
	}

	static byte[] jpeg(int[] argb, int w, int h, float quality, int limit) {
		try {
			BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
			im.setRGB(0, 0, w, h, argb, 0, w);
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
			AuroraPhone.LOG.warn("Не сжал кадр: {}", e.toString());
		}
		return null;
	}

	/** Раскодировать JPEG и положить в текстуру с этим именем. */
	public static void show(String key, byte[] data) {
		(key.startsWith("frame") ? VIDEO : POOL).execute(() -> {
			try {
				BufferedImage im = ImageIO.read(new ByteArrayInputStream(data));
				if (im == null || im.getWidth() > 1024 || im.getHeight() > 1024) return;
				int w = im.getWidth(), h = im.getHeight();
				int[] px = im.getRGB(0, 0, w, h, null, 0, w);
				Minecraft.getInstance().execute(() -> upload(key, px, w, h));
			} catch (Exception e) {
				AuroraPhone.LOG.warn("Не открыл картинку: {}", e.toString());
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
		Identifier id = AuroraPhone.id("dyn/img_" + key.replaceAll("[^a-z0-9_]", "_"));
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
		TEX.entrySet().removeIf(e -> {
			if (!e.getKey().startsWith(prefix)) return false;
			Minecraft.getInstance().getTextureManager().release(e.getValue().id);
			return true;
		});
	}
}
