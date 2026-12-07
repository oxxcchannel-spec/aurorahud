package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Цвета со скина игрока: волосы (верх головы) и тон кожи — чтобы ушки и хвост подходили к скину. */
public final class SkinColors {
	/** {волосы, кожа} */
	private static final Map<Identifier, int[]> CACHE = new HashMap<>();
	private static final Map<Identifier, Long> RETRY = new HashMap<>();
	private static final int[] FALLBACK = {0xFF4A3426, 0xFFE0A88A};

	private SkinColors() {
	}

	public static int[] of(Player p) {
		if (!(p instanceof AbstractClientPlayer acp)) return FALLBACK;
		Identifier tex;
		try {
			tex = acp.getSkin().body().texturePath();
		} catch (Throwable t) {
			return FALLBACK;
		}
		int[] c = CACHE.get(tex);
		if (c != null) return c;
		long now = System.currentTimeMillis();
		Long next = RETRY.get(tex);
		if (next != null && now < next) return FALLBACK;
		try {
			AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(tex);
			if (t instanceof DynamicTexture dt && dt.getPixels() != null) {
				c = sample(dt.getPixels());
				CACHE.put(tex, c);
				return c;
			}
		} catch (Throwable ignored) {
		}
		RETRY.put(tex, now + 3000);
		return FALLBACK;
	}

	private static int[] sample(NativeImage img) {
		List<Integer> hair = new ArrayList<>();
		for (int y = 0; y < 8; y++) {
			for (int x = 8; x < 16; x++) {
				int hat = img.getWidth() >= 48 ? img.getPixel(x + 32, y) : 0;
				int base = img.getPixel(x, y);
				int px = ((hat >>> 24) & 255) > 128 ? hat : base;
				if (((px >>> 24) & 255) > 128) hair.add(px | 0xFF000000);
			}
		}
		List<Integer> skin = new ArrayList<>();
		for (int y = 13; y < 16; y++) for (int x = 9; x < 15; x++) skin.add(img.getPixel(x, y) | 0xFF000000);
		return new int[]{dominant(hair, FALLBACK[0]), dominant(skin, FALLBACK[1])};
	}

	/** Средний цвет самой частой яркости — отсекает блики и обводки. */
	private static int dominant(List<Integer> px, int def) {
		if (px.isEmpty()) return def;
		int[] buckets = new int[8];
		for (int c : px) buckets[Math.min(7, lum(c) / 32)]++;
		int best = 0;
		for (int i = 1; i < 8; i++) if (buckets[i] > buckets[best]) best = i;
		long r = 0, g = 0, b = 0, n = 0;
		for (int c : px) {
			if (Math.min(7, lum(c) / 32) != best) continue;
			r += (c >> 16) & 255;
			g += (c >> 8) & 255;
			b += c & 255;
			n++;
		}
		return n == 0 ? def : 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
	}

	private static int lum(int c) {
		return (int) (0.3 * ((c >> 16) & 255) + 0.59 * ((c >> 8) & 255) + 0.11 * (c & 255));
	}
}
