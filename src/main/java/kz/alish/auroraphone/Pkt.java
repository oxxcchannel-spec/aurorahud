package kz.alish.auroraphone;

import com.google.gson.JsonObject;

/** Событие для экрана телефона: действие, поля в JSON и двоичные данные (кадр видео или фото). */
public record Pkt(String op, JsonObject o, byte[] data) {
	/** Предел размера фото. */
	public static final int MAX_DATA = 30000;

	public Pkt(String op, JsonObject o) {
		this(op, o, new byte[0]);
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
