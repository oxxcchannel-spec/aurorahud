package kz.alish.aurorahud.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Строка (имя питомца и т.п.). Редактируется в отдельном окне ввода. */
public class TextSetting extends Setting<String> {
	public final int maxLength;

	public TextSetting(String key, String label, String def, int maxLength) {
		super(key, label, def);
		this.maxLength = maxLength;
	}

	public String s() {
		return value;
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(value);
	}

	@Override
	public void fromJson(JsonElement e) {
		if (e != null && e.isJsonPrimitive()) {
			String v = e.getAsString();
			value = v.length() > maxLength ? v.substring(0, maxLength) : v;
		}
	}
}
