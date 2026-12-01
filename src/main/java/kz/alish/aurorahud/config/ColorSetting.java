package kz.alish.aurorahud.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kz.alish.aurorahud.render.Theme;

/**
 * Цвет ARGB. Может «следовать теме» — тогда берётся цвет из текущей палитры,
 * и смена темы перекрашивает все такие элементы разом.
 */
public class ColorSetting extends Setting<Integer> {
	/** Ключ цвета палитры, к которому привязан этот цвет (null — без привязки). */
	public final Theme.Slot themeSlot;
	private boolean followTheme;

	public ColorSetting(String key, String label, Theme.Slot slot) {
		super(key, label, slot.fallback);
		this.themeSlot = slot;
		this.followTheme = true;
	}

	public ColorSetting(String key, String label, int argb) {
		super(key, label, argb);
		this.themeSlot = null;
		this.followTheme = false;
	}

	/** Итоговый цвет с учётом темы. */
	public int c() {
		if (followTheme && themeSlot != null) return Theme.get(themeSlot);
		return value;
	}

	public boolean followsTheme() {
		return followTheme && themeSlot != null;
	}

	public void setFollowTheme(boolean f) {
		if (themeSlot == null) return;
		if (!f && followTheme) value = Theme.get(themeSlot);
		followTheme = f;
		if (onChange != null) onChange.run();
	}

	/** Задать свой цвет (отвязывает от темы). */
	public void setCustom(int argb) {
		followTheme = false;
		set(argb);
	}

	@Override
	public void reset() {
		followTheme = themeSlot != null;
		super.reset();
	}

	@Override
	public JsonElement toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("color", String.format("#%08X", value));
		if (themeSlot != null) o.addProperty("theme", followTheme);
		return o;
	}

	@Override
	public void fromJson(JsonElement e) {
		if (e == null || !e.isJsonObject()) return;
		JsonObject o = e.getAsJsonObject();
		if (o.has("color")) {
			try {
				String s = o.get("color").getAsString().replace("#", "");
				value = (int) Long.parseLong(s, 16);
			} catch (Exception ignored) {
			}
		}
		if (o.has("theme") && themeSlot != null) followTheme = o.get("theme").getAsBoolean();
	}
}
