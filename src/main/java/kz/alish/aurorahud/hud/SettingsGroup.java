package kz.alish.aurorahud.hud;

import com.google.gson.JsonObject;
import kz.alish.aurorahud.config.Setting;

import java.util.ArrayList;
import java.util.List;

/** Именованный набор настроек (модуль, «Общие», «Тема»). */
public class SettingsGroup {
	public final String id;
	public final String title;
	public final String description;
	public final List<Setting<?>> settings = new ArrayList<>();

	public SettingsGroup(String id, String title, String description) {
		this.id = id;
		this.title = title;
		this.description = description;
	}

	public <S extends Setting<?>> S add(S s) {
		settings.add(s);
		return s;
	}

	public void resetAll() {
		for (Setting<?> s : settings) s.reset();
	}

	public JsonObject toJson() {
		JsonObject o = new JsonObject();
		for (Setting<?> s : settings) o.add(s.key, s.toJson());
		return o;
	}

	public void fromJson(JsonObject o) {
		for (Setting<?> s : settings) {
			if (o.has(s.key)) {
				try {
					s.fromJson(o.get(s.key));
				} catch (Exception ignored) {
				}
			}
		}
	}

	/** Вызывается после загрузки конфига. */
	public void afterLoad() {
	}
}
