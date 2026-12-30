package kz.alish.aurorahud.map;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Цвет блока для карты как у Xaero: средний цвет текстуры его верхней грани × окраска биома.
 * Считается один раз на состояние блока и кешируется.
 */
public final class BlockTextures {
	private record Entry(int rgb, int tintIndex) {
	}

	private static final Map<BlockState, Entry> STATES = new HashMap<>();
	private static final Map<Identifier, Integer> SPRITES = new HashMap<>();
	private static final RandomSource RANDOM = RandomSource.create(42);

	private BlockTextures() {
	}

	public static void clear() {
		STATES.clear();
		SPRITES.clear();
	}

	/** RGB без альфы. fallback — цвет MapColor, если текстуру взять не удалось. */
	public static int color(BlockState st, BlockAndTintGetter level, BlockPos pos, MapColor fallback) {
		Entry e = STATES.get(st);
		if (e == null) {
			e = compute(st, fallback);
			STATES.put(st, e);
		}
		int rgb = e.rgb;
		if (e.tintIndex >= 0) {
			try {
				var src = Minecraft.getInstance().getBlockColors().getTintSource(st, e.tintIndex);
				int tint = src == null ? -1 : src.colorInWorld(st, level, pos);
				if (tint != -1) rgb = multiply(rgb, tint);
			} catch (Throwable ignored) {
			}
		}
		return rgb;
	}

	private static Entry compute(BlockState st, MapColor fallback) {
		Minecraft mc = Minecraft.getInstance();
		int fb = fallback == null ? 0x808080 : fallback.col;
		try {
			// вода и лава — без квадов модели; вода красится цветом биома
			if (!st.getFluidState().isEmpty() && st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
				boolean water = st.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
				return new Entry(water ? 0xFFFFFF : 0xE0641A, water ? 0 : -1);
			}
			BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(st);
			TextureAtlasSprite sprite = null;
			int tint = -1;
			List<BlockStateModelPart> parts = new java.util.ArrayList<>();
			model.collectParts(RANDOM, parts);
			outer:
			for (Direction d : new Direction[]{Direction.UP, null}) {
				for (BlockStateModelPart part : parts) {
					for (BakedQuad q : part.getQuads(d)) {
						sprite = q.materialInfo().sprite();
						tint = q.materialInfo().tintIndex();
						break outer;
					}
				}
			}
			if (sprite == null) sprite = model.particleMaterial().sprite();
			if (sprite == null) return new Entry(fb, -1);
			Integer avg = SPRITES.computeIfAbsent(sprite.contents().name(), BlockTextures::average);
			if (avg == null || avg == -1) return new Entry(fb, -1);
			if (tint >= 0) {
				// окрашиваемые текстуры (трава, листва) серые и тёмные: после умножения на цвет биома
				// получается бурая каша. Высветляем серую основу почти до белого — как Xaero.
				int r = (avg >> 16) & 255, g = (avg >> 8) & 255, b = avg & 255;
				float lum = (0.3f * r + 0.59f * g + 0.11f * b);
				float k = Math.min(2.2f, 232f / Math.max(1f, lum));
				avg = brighten(avg, k);
			}
			return new Entry(avg, tint);
		} catch (Throwable t) {
			return new Entry(fb, -1);
		}
	}

	/** Средний цвет непрозрачных пикселей первого кадра текстуры. -1 — не получилось. */
	private static Integer average(Identifier name) {
		Identifier file = Identifier.fromNamespaceAndPath(name.getNamespace(), "textures/" + name.getPath() + ".png");
		try {
			Optional<net.minecraft.server.packs.resources.Resource> res = Minecraft.getInstance().getResourceManager().getResource(file);
			if (res.isEmpty()) return -1;
			try (InputStream in = res.get().open(); NativeImage img = NativeImage.read(in)) {
				int w = img.getWidth(), h = Math.min(img.getHeight(), w); // анимация — кадры столбиком
				long r = 0, g = 0, b = 0, n = 0;
				for (int y = 0; y < h; y++) {
					for (int x = 0; x < w; x++) {
						int p = img.getPixel(x, y);
						int a = (p >>> 24) & 255;
						if (a < 40) continue;
						r += (p >> 16) & 255;
						g += (p >> 8) & 255;
						b += p & 255;
						n++;
					}
				}
				if (n == 0) return -1;
				return (int) ((r / n) << 16 | (g / n) << 8 | (b / n));
			}
		} catch (Throwable t) {
			return -1;
		}
	}

	public static int multiply(int a, int b) {
		int r = ((a >> 16) & 255) * ((b >> 16) & 255) / 255;
		int g = ((a >> 8) & 255) * ((b >> 8) & 255) / 255;
		int bl = (a & 255) * (b & 255) / 255;
		return (r << 16) | (g << 8) | bl;
	}

	private static int brighten(int rgb, float f) {
		int r = Math.min(255, Math.round(((rgb >> 16) & 255) * f));
		int g = Math.min(255, Math.round(((rgb >> 8) & 255) * f));
		int b = Math.min(255, Math.round((rgb & 255) * f));
		return (r << 16) | (g << 8) | b;
	}
}
