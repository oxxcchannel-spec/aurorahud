package kz.alish.aurorahud.map;

import com.mojang.blaze3d.platform.NativeImage;
import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Участок карты 512×512 блоков: цвета пикселей (0 — не исследовано) и GPU-текстура для отрисовки. */
public final class MapRegion {
	public static final int SIZE = 512;

	/** Слой глубины, см. {@link MapDepth}. */
	public final int layer;
	public final int rx, rz;
	/** ARGB цвет каждого блока; null, пока регион грузится с диска. */
	public volatile int[] colors;
	/** Блок, биом и высота каждого пикселя (см. {@link MapPalette}); null — старый регион без данных. */
	public volatile int[] info;

	public enum Mode {NORMAL, BIOMES, HEIGHT}

	/** Режим большой карты; при смене все текстуры перерисовываются. */
	public static volatile Mode mode = Mode.NORMAL;
	private static volatile int modeVersion;
	private int uploadedVersion = -1;

	public static void setMode(Mode m) {
		if (m == mode) return;
		mode = m;
		modeVersion++;
	}
	/** Есть несохранённые изменения. */
	public volatile boolean dirty;
	/** Текстура устарела и её надо перезалить. */
	public volatile boolean texDirty = true;
	public long lastUsed;

	private DynamicTexture texture;
	private Identifier id;

	public MapRegion(int layer, int rx, int rz) {
		this.layer = layer;
		this.rx = rx;
		this.rz = rz;
	}

	public boolean loaded() {
		return colors != null;
	}

	public void set(int lx, int lz, int argb) {
		int[] c = colors;
		if (c == null) return;
		int i = lz * SIZE + lx;
		if (c[i] != argb) {
			c[i] = argb;
			dirty = true;
			texDirty = true;
		}
	}

	public void setInfo(int lx, int lz, int v) {
		int[] c = info;
		if (c == null) return;
		int i = lz * SIZE + lx;
		if (c[i] != v) {
			c[i] = v;
			dirty = true;
		}
	}

	public int info(int lx, int lz) {
		int[] c = info;
		return c == null ? 0 : c[lz * SIZE + lx];
	}

	public int get(int lx, int lz) {
		int[] c = colors;
		return c == null ? 0 : c[lz * SIZE + lx];
	}

	/** Идентификатор текстуры для blit; при необходимости создаёт/обновляет её. Только на потоке рендера. */
	public Identifier texture(boolean allowUpload) {
		if (colors == null) return null;
		Minecraft mc = Minecraft.getInstance();
		if (texture == null) {
			if (!allowUpload) return null;
			try {
				texture = new DynamicTexture(() -> "aurora_map_" + rx + "_" + rz, SIZE, SIZE, true);
				id = AuroraHud.id("map/" + (rx < 0 ? "m" + (-rx) : rx) + "_" + (rz < 0 ? "m" + (-rz) : rz) + "_" + System.identityHashCode(this));
				mc.getTextureManager().register(id, texture);
				texDirty = true;
			} catch (Throwable t) {
				AuroraHud.LOGGER.error("Не удалось создать текстуру карты", t);
				return null;
			}
		}
		if ((texDirty || uploadedVersion != modeVersion) && allowUpload) {
			NativeImage img = texture.getPixels();
			if (img != null) {
				int[] c = colors, inf = info;
				Mode m = mode;
				for (int z = 0; z < SIZE; z++) {
					int row = z * SIZE;
					for (int x = 0; x < SIZE; x++) img.setPixel(x, z, m == Mode.NORMAL ? c[row + x] : MapModes.pixel(m, c, inf, x, z));
				}
				texture.upload();
			}
			texDirty = false;
			uploadedVersion = modeVersion;
		}
		return id;
	}

	public boolean needsUpload() {
		return texture == null || texDirty || uploadedVersion != modeVersion;
	}

	public void release() {
		if (id != null) {
			try {
				Minecraft.getInstance().getTextureManager().release(id);
			} catch (Throwable ignored) {
			}
		}
		texture = null;
		id = null;
	}
}
