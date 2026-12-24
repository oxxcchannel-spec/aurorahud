package kz.alish.aurorahud.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Копит буквы по текстурам и рисует каждую текстуру одним вызовом. Обычный буфер игры при каждой
 * смене текстуры рисует сразу, и строка гладким шрифтом превращается в десятки вызовов.
 */
public final class TextBatch implements MultiBufferSource {
	private final Map<RenderType, ByteBufferBuilder> memory = new HashMap<>();
	private final Map<RenderType, BufferBuilder> open = new LinkedHashMap<>();

	@Override
	public VertexConsumer getBuffer(RenderType type) {
		return open.computeIfAbsent(type, t -> new BufferBuilder(memory.computeIfAbsent(t, k -> new ByteBufferBuilder(16384)), t.mode(), t.format()));
	}

	public void flush() {
		for (Map.Entry<RenderType, BufferBuilder> e : open.entrySet()) {
			MeshData mesh = e.getValue().build();
			if (mesh != null) e.getKey().draw(mesh);
		}
		open.clear();
	}

	/** Освободить память (сменился шрифт — старые текстуры больше не нужны). */
	public void reset() {
		open.clear();
		memory.values().forEach(ByteBufferBuilder::close);
		memory.clear();
	}
}
