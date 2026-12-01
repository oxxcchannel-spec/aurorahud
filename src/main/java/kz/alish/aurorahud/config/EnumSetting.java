package kz.alish.aurorahud.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class EnumSetting<E extends Enum<E> & Labeled> extends Setting<E> {
	private final E[] values;

	public EnumSetting(String key, String label, E def) {
		super(key, label, def);
		this.values = def.getDeclaringClass().getEnumConstants();
	}

	public E e() {
		return value;
	}

	public boolean is(E v) {
		return value == v;
	}

	public void cycle(int dir) {
		int i = (value.ordinal() + dir) % values.length;
		if (i < 0) i += values.length;
		set(values[i]);
	}

	public E[] values() {
		return values;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(value.name());
	}

	@Override
	public void fromJson(JsonElement e) {
		if (e == null || !e.isJsonPrimitive()) return;
		String n = e.getAsString();
		for (E v : values) {
			if (v.name().equals(n)) {
				value = v;
				return;
			}
		}
	}
}
