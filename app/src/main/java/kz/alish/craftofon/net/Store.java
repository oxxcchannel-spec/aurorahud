package kz.alish.craftofon.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Всё, что хранится на этом компьютере: ключ телефона, контакты, переписка и фото. */
final class Store {
	static final int KEEP = 300, KEEP_PHOTOS = 60;

	static final class Msg {
		long id;
		/** Общий для обоих телефонов номер сообщения. */
		String rid;
		String from;
		long time;
		/** text, photo, voice, clip, place, server, call. */
		String type;
		String text;
		/** Дошло до собеседника. */
		boolean ok;
		/** Кто из группы ещё не получил. */
		Set<String> wait;
	}

	static final class Group {
		String id, name;
		Set<String> members = new java.util.LinkedHashSet<>();
	}

	static final class Chat {
		List<Msg> msgs = new ArrayList<>();
		long myRead, peerRead;
	}

	static final class Contact {
		String id, pub, name = "?", uuid = "", tex = "", sig = "";
		/** Разрешил прямую связь: собеседник сможет узнать мой IP. */
		boolean direct;
		/** saved — я сохранил его в книжку, theirs — он меня. Когда оба, звонить можно с любых серверов. */
		boolean saved, theirs;
	}

	/** Заблокированный: всё о нём хранится, чтобы разблокировать без потерь. */
	static final class Banned {
		Contact contact;
		Chat chat;
		List<String> groups = new ArrayList<>();
	}

	/** Кого я попросил добавить меня: ник или номер. */
	static final class Ask {
		String to, token;
		long time;
	}

	static final class Data {
		long next = 1;
		String priv, pub;
		Map<String, Contact> contacts = new LinkedHashMap<>();
		Map<String, Chat> chats = new LinkedHashMap<>();
		Map<String, Group> groups = new LinkedHashMap<>();
		List<Ask> asks = new ArrayList<>();
		Set<String> blocked = new HashSet<>();
		Map<String, Banned> banned = new LinkedHashMap<>();
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	final Path dir;
	Data data = new Data();
	Keys keys;
	boolean dirty;

	Store(Path dir) {
		this.dir = dir;
		Path f = dir.resolve("phone.json");
		try {
			Files.createDirectories(dir.resolve("photos"));
			if (Files.exists(f)) {
				Data d = GSON.fromJson(new String(Files.readAllBytes(f), java.nio.charset.StandardCharsets.UTF_8), Data.class);
				if (d != null) {
					keys = Keys.load(Base64.getDecoder().decode(d.priv), Base64.getDecoder().decode(d.pub));
					data = d;
					// случайные прохожие не копятся
					data.contacts.values().removeIf(c -> !c.direct && !c.saved && !c.theirs && !data.chats.containsKey(c.id) && data.groups.values().stream().noneMatch(g -> g.members.contains(c.id)));
				}
			}
		} catch (Exception e) {
			keys = null;
			data = new Data();
			try {
				Files.copy(f, dir.resolve("phone.broken.json"), StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception ignored) {
			}
		}
		if (keys == null) {
			keys = Keys.fresh();
			data.priv = Base64.getEncoder().encodeToString(keys.priv.getEncoded());
			data.pub = Base64.getEncoder().encodeToString(keys.pub);
			dirty = true;
			save();
		}
	}

	void save() {
		if (!dirty) return;
		dirty = false;
		try {
			Path t = dir.resolve("phone.json.tmp");
			Files.write(t, Keys.utf(GSON.toJson(data)));
			Files.move(t, dir.resolve("phone.json"), StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			dirty = true;
		}
	}

	Chat chat(String peer) {
		return data.chats.computeIfAbsent(peer, k -> new Chat());
	}

	Msg add(String peer, String rid, String from, long time, String type, String text) {
		Chat c = chat(peer);
		Msg m = new Msg();
		m.id = data.next++;
		m.rid = rid;
		m.from = from;
		m.time = time;
		m.type = type;
		m.text = text;
		c.msgs.add(m);
		while (c.msgs.size() > KEEP) drop(c.msgs.remove(0));
		if (heavy(type)) {
			List<Msg> p = c.msgs.stream().filter(x -> heavy(x.type)).collect(java.util.stream.Collectors.toList());
			for (int i = 0; i < p.size() - KEEP_PHOTOS; i++) {
				drop(p.get(i));
				c.msgs.remove(p.get(i));
			}
		}
		dirty = true;
		return m;
	}

	Msg find(String peer, String rid) {
		Chat c = data.chats.get(peer);
		if (c != null) for (int i = c.msgs.size() - 1; i >= 0; i--) if (rid.equals(c.msgs.get(i).rid)) return c.msgs.get(i);
		return null;
	}

	void forget(String peer) {
		Chat c = data.chats.remove(peer);
		if (c != null) c.msgs.forEach(this::drop);
		data.contacts.remove(peer);
		dirty = true;
	}

	private void drop(Msg m) {
		if (!heavy(m.type)) return;
		try {
			Files.deleteIfExists(photo(m.id));
		} catch (Exception ignored) {
		}
	}

	/** Сообщения, у которых есть файл: фото и голосовые. */
	private static boolean heavy(String type) {
		return type.equals("photo") || type.equals("voice") || type.equals("clip");
	}

	Path photo(long id) {
		return dir.resolve("photos").resolve(id + ".dat");
	}
}
