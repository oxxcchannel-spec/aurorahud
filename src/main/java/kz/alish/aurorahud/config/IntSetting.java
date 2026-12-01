package kz.alish.aurorahud.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class IntSetting extends Setting<Integer> {
	public final int min, max;
	/** Суффикс для отображения: «px», «%», « сек» и т.п. */
	public String suffix = "";

	public IntSetting(String key, String label, int def, int min, int max) {
		super(key, label, def);
		this.min = min;
		this.max = max;
	}

	public IntSetting suffix(String s) {
		this.suffix = s;
		return this;
	}

	public int i() {
		return value;
	}

	@Override
	public void set(Integer v) {
		super.set(v == null ? null : Math.max(min, Math.min(max, v)));
	}

	public String display() {
		return value + suffix;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(value);
	}

	@Override
	public void fromJson(JsonElement e) {
		if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
			value = Math.max(min, Math.min(max, e.getAsInt()));
		}
	}
}
