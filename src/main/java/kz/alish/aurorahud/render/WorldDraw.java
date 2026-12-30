package kz.alish.aurorahud.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Рисование в мире. Игра собирает геометрию кадра и рисует её позже, поэтому вершины сначала
 * записываются сюда, а в конце сдаются одним куском на каждый слой.
 */
public final class WorldDraw {
	private final Map<Key, Rec> open = new LinkedHashMap<>();
	private LevelRenderContext ctx;

	private record Key(RenderType type, int order) {
	}

	public WorldDraw begin(LevelRenderContext c) {
		ctx = c;
		for (Rec r : open.values()) r.n = 0;
		return this;
	}

	public LevelRenderState worldState() {
		return ctx.levelState();
	}

	public WorldDraw consumers() {
		return this;
	}

	public VertexConsumer getBuffer(RenderType type) {
		return getBuffer(type, 0);
	}

	/** order — слой: меньшие рисуются раньше. */
	public VertexConsumer getBuffer(RenderType type, int order) {
		return open.computeIfAbsent(new Key(type, order), k -> new Rec());
	}

	/** Текст в мире. order — слой: меньшие рисуются раньше. */
	public void text(Matrix4f m, FormattedCharSequence t, float x, float y, int color, boolean through, int light, int order) {
		PoseStack ps = new PoseStack();
		ps.mulPose(m);
		out().order(order).submitText(ps, x, y, t, false, through ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, light, color, 0, 0);
	}

	private SubmitNodeCollector out() {
		return ctx.submitNodeCollector();
	}

	public void end() {
		PoseStack ps = new PoseStack();
		for (Map.Entry<Key, Rec> e : open.entrySet()) {
			Rec r = e.getValue();
			if (r.n > 0) out().order(e.getKey().order).submitCustomGeometry(ps, e.getKey().type, (pose, v) -> r.play(v));
		}
	}

	/** Запись вершин. */
	private static final class Rec implements VertexConsumer {
		private float[] f = new float[1024 * 8];
		private int[] i = new int[1024 * 3];
		private boolean full;
		private int n;

		private void play(VertexConsumer v) {
			for (int k = 0; k < n; k++) {
				int a = k * 8, b = k * 3;
				v.addVertex(f[a], f[a + 1], f[a + 2]).setColor(i[b]);
				if (full) v.setUv(f[a + 3], f[a + 4]).setOverlay(i[b + 1]).setLight(i[b + 2]).setNormal(f[a + 5], f[a + 6], f[a + 7]);
			}
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			if ((n + 1) * 8 > f.length) {
				f = Arrays.copyOf(f, f.length * 2);
				i = Arrays.copyOf(i, i.length * 2);
			}
			f[n * 8] = x;
			f[n * 8 + 1] = y;
			f[n * 8 + 2] = z;
			n++;
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return setColor(a << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255);
		}

		@Override
		public VertexConsumer setColor(int c) {
			i[(n - 1) * 3] = c;
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			full = true;
			f[(n - 1) * 8 + 3] = u;
			f[(n - 1) * 8 + 4] = v;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			i[(n - 1) * 3 + 1] = u & 0xFFFF | v << 16;
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			i[(n - 1) * 3 + 2] = u & 0xFFFF | v << 16;
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			f[(n - 1) * 8 + 5] = x;
			f[(n - 1) * 8 + 6] = y;
			f[(n - 1) * 8 + 7] = z;
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float w) {
			return this;
		}
	}
}
