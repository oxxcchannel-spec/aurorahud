package kz.alish.auroraphone;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Один пакет на всё, кроме внешности: действие, поля в JSON и двоичные данные (кадр видео или фото). */
public record Pkt(String op, String json, byte[] data) implements CustomPacketPayload {
	/** Предел размера двоичной части: пакет от клиента не может быть больше 32 КБ. */
	public static final int MAX_DATA = 30000;
	private static final byte[] NONE = new byte[0];
	public static final Type<Pkt> TYPE = new Type<>(AuroraPhone.id("p"));
	public static final StreamCodec<RegistryFriendlyByteBuf, Pkt> CODEC = StreamCodec.of((b, p) -> {
		b.writeUtf(p.op, 16);
		b.writeUtf(p.json, 262144);
		b.writeByteArray(p.data);
	}, b -> new Pkt(b.readUtf(16), b.readUtf(262144), b.readByteArray(MAX_DATA + 64)));

	public Pkt(String op, JsonObject o) {
		this(op, o.toString(), NONE);
	}

	public Pkt(String op, JsonObject o, byte[] data) {
		this(op, o.toString(), data);
	}

	public JsonObject o() {
		return JsonParser.parseString(json).getAsJsonObject();
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Короткий сборщик JSON: j("a", 1, "b", "x"). */
	public static JsonObject j(Object... kv) {
		JsonObject o = new JsonObject();
		for (int i = 0; i + 1 < kv.length; i += 2) {
			Object v = kv[i + 1];
			String k = (String) kv[i];
			if (v instanceof Number n) o.addProperty(k, n);
			else if (v instanceof Boolean z) o.addProperty(k, z);
			else if (v instanceof com.google.gson.JsonElement e) o.add(k, e);
			else if (v != null) o.addProperty(k, v.toString());
		}
		return o;
	}

	public static String s(JsonObject o, String k) {
		return o.has(k) ? o.get(k).getAsString() : "";
	}

	public static long l(JsonObject o, String k) {
		return o.has(k) ? o.get(k).getAsLong() : 0;
	}

	public static boolean z(JsonObject o, String k) {
		return o.has(k) && o.get(k).getAsBoolean();
	}
}
