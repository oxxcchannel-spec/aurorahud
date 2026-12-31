package kz.alish.aurorahud.gui;

import com.google.gson.Gson;
import kz.alish.aurorahud.hud.HudManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Что меню помнит само, отдельно от профилей: последние открытые разделы. */
public final class UiMemory {
	public List<String> recent = new ArrayList<>();
	/** Клавиша панели звуков уже назначалась: если её убрали, назад не возвращать. */
	public boolean soundKey;
	/** Последние опросы, чтобы повторить одним нажатием. */
	public List<kz.alish.aurorahud.stream.Polls.Saved> polls = new ArrayList<>();
	private static UiMemory inst;

	private static Path file() {
		return HudManager.get().dataDir().resolve("ui.json");
	}

	public static UiMemory get() {
		if (inst == null) {
			try {
				inst = new Gson().fromJson(Files.readString(file()), UiMemory.class);
			} catch (Exception ignored) {
			}
			if (inst == null) inst = new UiMemory();
			if (inst.recent == null) inst.recent = new ArrayList<>();
			if (inst.polls == null) inst.polls = new ArrayList<>();
			inst.polls.removeIf(p -> p == null || p.q() == null || p.o() == null);
		}
		return inst;
	}

	public void opened(String id) {
		if (!recent.isEmpty() && recent.getFirst().equals(id)) return;
		recent.remove(id);
		recent.addFirst(id);
		while (recent.size() > 6) recent.removeLast();
		save();
	}

	public void save() {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), new Gson().toJson(this));
		} catch (Exception ignored) {
		}
	}
}
