package kz.alish.auroraphone.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import kz.alish.auroraphone.AuroraPhone;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Переписка и список абонентов: хранится в папке мира, в auroraphone/. */
final class Store {
	static final int KEEP = 300, KEEP_PHOTOS = 60;

	static final class Msg {
		long id;
		String from;
		long time;
		/** text, photo, place, call. */
		String type;
		String text;
	}

	static final class Chat {
		List<Msg> msgs = new ArrayList<>();
		/** До какого номера прочитал каждый участник. */
		Map<String, Long> read = new HashMap<>();
	}

	static final class Data {
		long next = 1;
		Map<String, String> names = new HashMap<>();
		Map<String, Chat> chats = new HashMap<>();
	}

	private static final Gson GSON = new GsonBuilder().create();
	final Path dir;
	Data data = new Data();
	boolean dirty;

	Store(Path dir) {
		this.dir = dir;
		Path f = dir.resolve("phone.json");
		try {
			Files.createDirectories(dir.resolve("photos"));
			if (Files.exists(f)) {
				Data d = GSON.fromJson(Files.readString(f), Data.class);
				if (d != null) data = d;
			}
		} catch (Exception e) {
			AuroraPhone.LOG.error("Не прочитал переписку, сохраняю копию и начинаю новую", e);
			try {
				Files.copy(f, dir.resolve("phone.broken.json"), StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception ignored) {
			}
		}
	}

	void save() {
		if (!dirty) return;
		dirty = false;
		try {
			Path t = dir.resolve("phone.json.tmp");
			Files.writeString(t, GSON.toJson(data));
			Files.move(t, dir.resolve("phone.json"), StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			dirty = true;
			AuroraPhone.LOG.error("Не сохранил переписку", e);
		}
	}

	Chat chat(String key) {
		return data.chats.computeIfAbsent(key, k -> new Chat());
	}

	Msg add(String key, String from, String type, String text) {
		Chat c = chat(key);
		Msg m = new Msg();
		m.id = data.next++;
		m.from = from;
		m.time = System.currentTimeMillis();
		m.type = type;
		m.text = text;
		c.msgs.add(m);
		while (c.msgs.size() > KEEP) drop(c.msgs.removeFirst());
		if (type.equals("photo")) {
			List<Msg> p = c.msgs.stream().filter(x -> x.type.equals("photo")).toList();
			for (int i = 0; i < p.size() - KEEP_PHOTOS; i++) {
				drop(p.get(i));
				c.msgs.remove(p.get(i));
			}
		}
		dirty = true;
		return m;
	}

	private void drop(Msg m) {
		if (!m.type.equals("photo")) return;
		try {
			Files.deleteIfExists(photo(m.id));
		} catch (Exception ignored) {
		}
	}

	Path photo(long id) {
		return dir.resolve("photos").resolve(id + ".jpg");
	}
}
