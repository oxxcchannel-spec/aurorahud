package kz.alish.aurorahud.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class FloatSetting extends Setting<Float> {
	public final float min, max, step;
	/** Показывать как проценты (0..1 → 0..100%). */
	public boolean percent;
	public String suffix = "";

	public FloatSetting(String key, String label, float def, float min, float max, float step) {
		super(key, label, def);
		this.min = min;
		this.max = max;
		this.step = step;
	}

	public FloatSetting percent() {
		this.percent = true;
		return this;
	}

	public FloatSetting suffix(String s) {
		this.suffix = s;
		return this;
	}

	public float f() {
		return value;
	}

	@Override
	public void set(Float v) {
		if (v == null) {
			super.set(null);
			return;
		}
		float c = Math.max(min, Math.min(max, v));
		if (step > 0) c = Math.round(c / step) * step;
		c = Math.max(min, Math.min(max, c));
		super.set(c);
	}

	public String display() {
		if (percent) return Math.round(value * 100) + "%";
		if (step >= 1) return Math.round(value) + suffix;
		if (step >= 0.1f) return String.format(java.util.Locale.ROOT, "%.1f", value) + suffix;
		return String.format(java.util.Locale.ROOT, "%.2f", value) + suffix;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(value);
	}

	@Override
	public void fromJson(JsonElement e) {
		if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
			value = Math.max(min, Math.min(max, e.getAsFloat()));
		}
	}
}
