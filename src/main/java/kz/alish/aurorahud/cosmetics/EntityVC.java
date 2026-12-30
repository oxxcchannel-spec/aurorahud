package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.AuroraHud;
import net.minecraft.client.Minecraft;
import kz.alish.aurorahud.render.WorldDraw;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/**
 * Косметика рисуется настоящим слоем сущностей (белая текстура × цвет вершины): пишет глубину — вода и стекло
 * корректно перекрывают её, — и освещается как игрок (ночью темнее, у факела светлее).
 * Код косметики по-прежнему зовёт addVertex(...).setColor(...); остальное дописываем здесь.
 */
public final class EntityVC implements VertexConsumer {
	private static final Identifier WHITE = AuroraHud.id("textures/misc/white.png");
	private final VertexConsumer d;
	private final int light;

	private EntityVC(VertexConsumer d, int light) {
		this.d = d;
		this.light = light;
	}

	public static VertexConsumer of(WorldDraw src, Vec3 at) {
		return new EntityVC(src.getBuffer(RenderTypes.entityTranslucent(WHITE)), lightAt(at));
	}

	public static int lightAt(Vec3 p) {
		var level = Minecraft.getInstance().level;
		if (level == null || p == null) return 0xF000F0;
		BlockPos bp = BlockPos.containing(p);
		int block = level.getBrightness(LightLayer.BLOCK, bp), sky = level.getBrightness(LightLayer.SKY, bp);
		return (block << 4) | (sky << 20);
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		d.addVertex(x, y, z);
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		d.setColor(r, g, b, a);
		finish();
		return this;
	}

	@Override
	public VertexConsumer setColor(int argb) {
		d.setColor(argb);
		finish();
		return this;
	}

	private void finish() {
		d.setUv(0.5f, 0.5f);
		d.setOverlay(OverlayTexture.NO_OVERLAY);
		d.setLight(light);
		d.setNormal(0f, 1f, 0f);
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer setUv3(float u, float v) {
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		return this;
	}

	@Override
	public VertexConsumer setLineWidth(float w) {
		return this;
	}
}
