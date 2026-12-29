package kz.alish.craftofon.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import kz.alish.craftofon.Pkt;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static kz.alish.craftofon.Pkt.j;
import static kz.alish.craftofon.Pkt.l;
import static kz.alish.craftofon.Pkt.s;
import static kz.alish.craftofon.Pkt.z;

/**
 * Телефонная связь без своего сервера. Открытые почтовые серверы передают только зашифрованные записки
 * («звоню», «ответил», сообщения), а голос и видео идут напрямую. Всё выполняется в одном потоке (exec).
 */
public final class PhoneNet {
	/** Тестовый абонент: живёт на этом же компьютере, повторяет голос и видео. */
	public static final String HELPER = "helper";
	private static final String ROOT = "craftofon/3/";
	private static final long RING = 45_000, BEAT = 45_000, GONE = 110_000, SKEW = 15 * 60_000;
	private static final int MAX_CONTACTS = 200;

	/** Что рассказать о себе знакомым: имя и скин. */
	public record Me(String name, String uuid, String tex, String sig) {
	}

	/** Звук: получает голос собеседника и узнаёт, когда включать микрофон. */
	public interface Media {
		void start(String peer);

		void voice(int seq, byte[] opus);

		void stop();
	}

	private static final class Live {
		long seen, sent;
		boolean online, here;
		int hold, best;
		/** Метки серверов, на которых он сейчас. */
		List<String> rooms = List.of();
		boolean peerDirect;
		double budget = 30;
		long at = System.currentTimeMillis();
	}

	private static final class Call {
		String id, peer;
		boolean out, video, peerIn, meIn, muted, peerMuted, ringing;
		int myVideo, peerVideo;
		long at = System.currentTimeMillis(), started, answered, lostAt;
		Keys eph;
		byte[] peerEph;
		String box;
		int mode;
		long again, apart;
		List<String> mine = List.of(), theirs = new ArrayList<>();
	}

	private record Request(String pub, String id, Me who, String token) {
	}

	private record Waiting(String name, long at) {
	}

	private record Echo(long at, int seq, byte[] data, boolean video) {
	}

	private final Bus bus;
	private final Executor exec;
	private final Consumer<Pkt> ui;
	private final Media media;
	private final Store store;
	public final String me;
	private final byte[] myPub;
	private Me about = new Me("", "", "", "");
	/** Ящики серверов, где я сейчас: там отмечаются все, у кого есть мод. */
	private List<String> rooms = List.of();
	private Predicate<String> nearby = n -> false;
	private final Map<String, Live> live = new HashMap<>();
	private final Map<String, byte[]> secrets = new HashMap<>();
	private final LinkedHashSet<String> seenNotes = new LinkedHashSet<>();
	private final ArrayDeque<Echo> echo = new ArrayDeque<>();
	private Call call;
	private volatile Link link;
	private volatile boolean helperLine, micOpen;
	private int echoSeq;
	private long lastTick, lastSave, lastLook, hereAt;
	private double strangers = 60;
	private final Map<String, Waiting> waiting = new HashMap<>();
	private final Map<String, Request> requests = new java.util.LinkedHashMap<>();
	private boolean findable = true, playing;
	private int hold, best;
	private String nickTopic;
	private long askedAt;
	private boolean closed;

	public PhoneNet(Path dir, Bus bus, Executor exec, Consumer<Pkt> ui, Media media) {
		this.bus = bus;
		this.exec = exec;
		this.ui = ui;
		this.media = media;
		store = new Store(dir);
		myPub = store.keys.pub;
		me = Keys.number(myPub);
		bus.subscribe(box(me));
		bus.start((t, d) -> exec.execute(() -> note(t, d)), () -> exec.execute(this::connected));
	}

	private static String topic(String kind, String v) {
		return ROOT + Keys.hex(Keys.sha(Keys.utf(kind + ":" + v)), 16);
	}

	private static String box(String number) {
		return topic("number", number);
	}

	private static String b64(byte[] b) {
		return Base64.getEncoder().encodeToString(b);
	}

	private static byte[] un64(String s) {
		return Base64.getDecoder().decode(s);
	}

	private void emit(String op, Object... kv) {
		ui.accept(new Pkt(op, j(kv)));
	}

	private Live live(String id) {
		return live.computeIfAbsent(id, k -> new Live());
	}

	public boolean online() {
		return bus.online();
	}

	// ---------- о себе ----------

	public void about(Me m, boolean findable) {
		if (m.equals(about) && findable == this.findable) return;
		about = m;
		this.findable = findable;
		String want = findable && !m.name.isEmpty() ? topic("nick", m.name.toLowerCase()) : null;
		if (nickTopic != null && !nickTopic.equals(want)) bus.unsubscribe(nickTopic);
		if (want != null && !want.equals(nickTopic)) bus.subscribe(want);
		nickTopic = want;
		for (Store.Contact c : store.data.contacts.values()) if (live(c.id).online || c.saved) presence(c.id, true, false);
	}

	/**
	 * Где я сейчас. Один сервер может быть известен под разными именами, поэтому меток несколько,
	 * а окончательно решает nearby: виден ли человек в списке игроков.
	 */
	public void where(List<String> places, Predicate<String> nearby) {
		this.nearby = nearby;
		boolean was = playing;
		if (was && places.isEmpty()) {
			// вышел из мира: звонок заканчивается, для остальных меня нет в сети
			if (call != null) hangup();
			for (String id : store.data.contacts.keySet()) if (live(id).online) to(id, "off");
			hold = 0;
		}
		playing = !places.isEmpty();
		List<String> t = places.stream().map(p -> topic("server", p)).distinct().sorted().toList();
		if (t.equals(rooms) && was == playing) return;
		for (String x : rooms) if (!t.contains(x)) bus.unsubscribe(x);
		for (String x : t) if (!rooms.contains(x)) bus.subscribe(x);
		rooms = t;
		waiting.clear();
		for (Store.Contact c : store.data.contacts.values()) if (live(c.id).online || c.saved) presence(c.id, !was, !was);
		here();
	}

	/** Отметиться в ящиках сервера: «я тут, у меня есть телефон». */
	private void here() {
		hereAt = System.currentTimeMillis();
		if (about.name.isEmpty()) return;
		for (String t : rooms) try {
			byte[] nonce = Keys.random(12);
			byte[] c = Keys.seal(Keys.sha(Keys.utf("here " + t)), nonce, myPub, Keys.utf(j("t", "here", "name", about.name, "at", hereAt).toString()));
			bus.publish(t, ByteBuffer.allocate(45 + c.length).put((byte) 0).put(myPub).put(nonce).put(c).array());
		} catch (Exception ignored) {
		}
	}

	/** Мой рекорд в «Блоках»: его видят люди из книжки. */
	public void best(int v) {
		if (best == v) return;
		best = v;
		for (String id : store.data.contacts.keySet()) if (live(id).online) presence(id, false, false);
	}

	/** Держу ли я телефон: видно всем с модом на этом сервере. */
	public void hold(int v) {
		hold = v;
		for (String id : store.data.contacts.keySet()) if (live(id).here) to(id, "hold", "v", v);
	}

	private void held(Store.Contact c, long v) {
		Live l = live(c.id);
		int n = l.here && v > 0 && v < 5 ? (int) v : 0;
		if (l.hold == n) return;
		l.hold = n;
		emit("hold", "name", c.name, "v", n);
	}

	/** Можно ли позвонить: мы на одном сервере или сохранили друг друга. */
	private boolean reach(String id) {
		Store.Contact c = store.data.contacts.get(id);
		return c != null && (together(id) || c.saved && c.theirs && System.currentTimeMillis() - live(id).seen < GONE);
	}

	/** На одном сервере со мной прямо сейчас. */
	private boolean together(String id) {
		Live v = live(id);
		Store.Contact c = store.data.contacts.get(id);
		return c != null && System.currentTimeMillis() - v.seen < GONE && v.rooms.stream().anyMatch(rooms::contains) && nearby.test(c.name);
	}

	private JsonObject card(JsonObject o) {
		o.addProperty("name", about.name);
		o.addProperty("uuid", about.uuid);
		o.addProperty("tex", about.tex);
		o.addProperty("sig", about.sig);
		return o;
	}

	private static String cut(String s, int n) {
		s = s.replaceAll("[\\p{Cntrl}§]", " ").strip();
		return s.length() > n ? s.substring(0, n) : s;
	}

	private static Me readCard(JsonObject o) {
		String u = s(o, "uuid"), t = s(o, "tex"), g = s(o, "sig");
		if (!u.matches("[0-9a-fA-F-]{36}")) u = "";
		return new Me(cut(s(o, "name"), 16), u, t.length() > 4000 ? "" : t, g.length() > 2000 ? "" : g);
	}

	// ---------- шифрованные записки ----------

	private byte[] secret(String pub) throws Exception {
		byte[] k = secrets.get(pub);
		if (k == null) secrets.put(pub, k = Keys.derive(store.keys.agree(un64(pub)), "craftofon note"));
		return k;
	}

	/** Записка знакомому: прочитать может только он, подделать не может никто. */
	private void send(String pub, JsonObject o) {
		try {
			byte[] to = un64(pub), nonce = Keys.random(12);
			o.addProperty("at", System.currentTimeMillis());
			byte[] c = Keys.seal(secret(pub), nonce, to, Keys.utf(o.toString()));
			bus.publish(box(Keys.number(to)), ByteBuffer.allocate(45 + c.length).put((byte) 1).put(myPub).put(nonce).put(c).array());
		} catch (Exception ignored) {
		}
	}

	private void to(String id, String t, Object... kv) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) return;
		JsonObject o = j(kv);
		o.addProperty("t", t);
		send(c.pub, o);
	}

	private void note(String topic, byte[] d) {
		if (closed) return;
		Call k = call;
		if (k != null && topic.equals(k.box)) {
			Link l = link;
			if (l != null) l.relayed(d);
			return;
		}
		if (d.length < 62 || d.length > 160_000) return;
		byte[] from = Arrays.copyOfRange(d, 1, 33), nonce = Arrays.copyOfRange(d, 33, 45);
		if (Arrays.equals(from, myPub)) return;
		// один и тот же конверт приходит через несколько серверов
		if (!seenNotes.add(Keys.hex(nonce, 12))) return;
		if (seenNotes.size() > 4000) seenNotes.remove(seenNotes.iterator().next());
		String pub = b64(from);
		try {
			if (d[0] == 0) {
				if (strangers < 1 || store.data.blocked.contains(pub)) return;
				strangers--;
				if (topic.equals(box(me)) || topic.equals(nickTopic)) {
					JsonObject q = JsonParser.parseString(new String(Keys.open(Keys.sha(Keys.utf("hello " + topic)), nonce, from, d, 45, d.length - 45), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
					if (Math.abs(System.currentTimeMillis() - l(q, "at")) < SKEW) asked(pub, from, q);
					return;
				}
				if (!rooms.contains(topic)) return;
				JsonObject o = JsonParser.parseString(new String(Keys.open(Keys.sha(Keys.utf("here " + topic)), nonce, from, d, 45, d.length - 45), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
				// отметка ничего не доказывает: отвечаем шифром, и показываем человека, только когда он ответит тем же
				if (Math.abs(System.currentTimeMillis() - l(o, "at")) < SKEW) greet(pub, s(o, "name"));
				return;
			}
			if (d[0] != 1 || !topic.equals(box(me)) || store.data.blocked.contains(pub)) return;
			Store.Contact c = null;
			for (Store.Contact x : store.data.contacts.values()) if (x.pub.equals(pub)) c = x;
			if (c == null) {
				if (strangers < 1) return;
				strangers--;
			}
			if (c != null) {
				Live v = live(c.id);
				long now = System.currentTimeMillis();
				v.budget = Math.min(60, v.budget + (now - v.at) / 1000.0 * 8);
				v.at = now;
				if (v.budget < 1) return;
				v.budget--;
			}
			JsonObject o = JsonParser.parseString(new String(Keys.open(secret(pub), nonce, myPub, d, 45, d.length - 45), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
			if (Math.abs(System.currentTimeMillis() - l(o, "at")) > SKEW) {
				if (c != null) emit("clock");
				return;
			}
			if (c == null) c = meet(pub, from, o);
			if (c != null) read(c, o);
		} catch (Exception e) {
			// чужая или испорченная записка
		}
	}

	// ---------- знакомство ----------

	/** Сохранить в книжку или убрать из неё. */
	public void keep(String id, boolean on) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) return;
		c.saved = on;
		store.dirty = true;
		store.save();
		presence(id, true, true);
		look(id);
		emit("contact", "c", contactJson(c));
	}

	/** Попросить добавить меня: по нику или по номеру. Для тех, кто на другом сервере. */
	public void add(String who) {
		String w = who.strip(), digits = w.replaceAll("[\\s-]", "");
		if (digits.matches("\\d{12}")) w = digits;
		else if (!w.matches("[A-Za-z0-9_.*]{2,17}")) {
			emit("note", "text", "Нужен ник или номер из 12 цифр");
			return;
		}
		String f = w;
		if (w.equals(me) || w.equalsIgnoreCase(about.name)) {
			emit("note", "text", "Это ты сам");
			return;
		}
		for (Store.Contact c : store.data.contacts.values()) if (c.id.equals(f) || c.name.equalsIgnoreCase(f) && live(c.id).here) {
			emit("note", "text", c.saved ? "Уже в книжке" : "Сохранён в книжку");
			keep(c.id, true);
			return;
		}
		store.data.asks.removeIf(a -> a.to.equalsIgnoreCase(f));
		if (store.data.asks.size() >= 20) store.data.asks.removeFirst();
		Store.Ask a = new Store.Ask();
		a.to = w;
		a.token = Keys.hex(Keys.random(12), 12);
		a.time = System.currentTimeMillis();
		store.data.asks.add(a);
		store.dirty = true;
		hello(a);
		people();
		emit("note", "text", bus.online() ? "Запрос отправлен" : "Отправлю, когда будет сеть");
	}

	public void unask(String who) {
		store.data.asks.removeIf(a -> a.to.equals(who));
		store.dirty = true;
		people();
	}

	/** Собеседник ещё не знаком, поэтому просьба шифруется только ключом из адреса. */
	private void hello(Store.Ask a) {
		String t = a.to.matches("\\d{12}") ? box(a.to) : topic("nick", a.to.toLowerCase());
		try {
			byte[] nonce = Keys.random(12);
			byte[] c = Keys.seal(Keys.sha(Keys.utf("hello " + t)), nonce, myPub, Keys.utf(card(j("t", "hello", "token", a.token, "at", System.currentTimeMillis())).toString()));
			bus.publish(t, ByteBuffer.allocate(45 + c.length).put((byte) 0).put(myPub).put(nonce).put(c).array());
		} catch (Exception ignored) {
		}
	}

	/** Кто-то просит сохранить его. */
	private void asked(String pub, byte[] raw, JsonObject o) {
		Me who = readCard(o);
		String id = Keys.number(raw), token = s(o, "token");
		if (who.name.isEmpty() || token.length() > 64) return;
		Store.Contact c = store.data.contacts.get(id);
		boolean known = requests.containsKey(pub);
		if (!known && requests.size() >= 10) return;
		requests.put(pub, new Request(pub, id, who, token));
		// уже сохранён у меня, или я сам просил его по номеру
		if (c != null && c.saved || store.data.asks.stream().anyMatch(a -> a.to.equals(id))) {
			allow(pub, true);
			return;
		}
		people();
		if (!known) emit("toast", "title", who.name, "text", "Просится в книжку");
	}

	/** Ответ на просьбу. */
	public void allow(String pub, boolean yes) {
		Request r = requests.remove(pub);
		if (r == null) return;
		if (yes) {
			friend(pub, r.id, r.who);
			send(pub, card(j("t", "ok", "token", r.token)));
			store.data.asks.removeIf(a -> a.to.equals(r.id) || a.to.equalsIgnoreCase(r.who.name));
			presence(r.id, true, true);
		}
		people();
	}

	/** Мою просьбу приняли. */
	private void agreed(String pub, byte[] raw, JsonObject o) {
		Me who = readCard(o);
		String id = Keys.number(raw);
		for (Store.Ask a : List.copyOf(store.data.asks)) {
			if (!a.token.equals(s(o, "token")) || !(a.to.equals(id) || !a.to.matches("\\d{12}") && a.to.equalsIgnoreCase(who.name))) continue;
			store.data.asks.remove(a);
			requests.remove(pub);
			friend(pub, id, who);
			presence(id, true, true);
			people();
			emit("toast", "title", who.name, "text", "Теперь в твоей книжке", "peer", id);
			return;
		}
	}

	/** Оба согласны: сохранён с двух сторон. */
	private void friend(String pub, String id, Me who) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) {
			if (store.data.contacts.size() >= MAX_CONTACTS * 2) return;
			c = new Store.Contact();
			c.id = id;
			c.pub = pub;
			store.data.contacts.put(id, c);
		}
		card(c, who);
		c.saved = c.theirs = store.dirty = true;
		store.save();
	}

	/** Поздороваться с телефоном. Если игрока ещё нет в списке (он только заходит) — чуть позже. */
	private void greet(String pub, String name) {
		if (nearby.test(name)) send(pub, card(on(true)));
		else if (waiting.size() < 100 && name.length() <= 16) waiting.put(pub, new Waiting(name, System.currentTimeMillis()));
	}

	/** Ещё один телефон на этом сервере. */
	private Store.Contact meet(String pub, byte[] raw, JsonObject o) {
		if (s(o, "t").equals("ok")) agreed(pub, raw, o);
		if (!s(o, "t").equals("on")) return null;
		Me who = readCard(o);
		if (who.name.isEmpty()) return null;
		if (!nearby.test(who.name)) {
			greet(pub, who.name);
			return null;
		}
		Map<String, Store.Contact> all = store.data.contacts;
		if (all.size() >= MAX_CONTACTS) {
			all.values().removeIf(c -> !c.direct && !c.saved && !live(c.id).online && !store.data.chats.containsKey(c.id));
			if (all.size() >= MAX_CONTACTS) return null;
		}
		Store.Contact c = new Store.Contact();
		c.id = Keys.number(raw);
		c.pub = pub;
		if (all.containsKey(c.id)) return null;
		all.put(c.id, c);
		card(c, who);
		return c;
	}

	private boolean card(Store.Contact c, Me w) {
		if (w.name.isEmpty() || w.equals(new Me(c.name, c.uuid, c.tex, c.sig))) return false;
		c.name = w.name;
		c.uuid = w.uuid;
		c.tex = w.tex;
		c.sig = w.sig;
		return store.dirty = true;
	}

	public void remove(String id, boolean block) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) return;
		if (call != null && call.peer.equals(id)) hangup();
		to(id, "off");
		if (block) store.data.blocked.add(c.pub);
		store.forget(id);
		live.remove(id);
		store.save();
		sync();
	}

	/** Прямая связь с этим человеком: быстро, но он сможет узнать мой IP. */
	public void direct(String id, boolean on) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) return;
		c.direct = store.dirty = true;
		c.direct = on;
		if (call != null && call.peer.equals(id)) {
			if (on && link != null) link.direct();
			state(call.myVideo, call.muted);
		}
		emit("contact", "c", contactJson(c));
	}

	public void unblockAll() {
		store.data.blocked.clear();
		store.dirty = true;
		people();
	}

	// ---------- состояние для экрана ----------

	private JsonObject contactJson(Store.Contact c) {
		return j("id", c.id, "name", c.name, "uuid", c.uuid, "tex", c.tex, "sig", c.sig, "online", live(c.id).online, "here", live(c.id).here, "best", live(c.id).best, "saved", c.saved, "theirs", c.theirs, "direct", c.direct, "peerDirect", live(c.id).peerDirect, "twin", twin(c));
	}

	/** Под этим ником уже был другой телефон: возможно, кто-то притворяется. */
	private boolean twin(Store.Contact c) {
		for (Store.Contact x : store.data.contacts.values()) if (x != c && x.name.equalsIgnoreCase(c.name)) return true;
		return false;
	}

	/** Люди: контакты, просьбы ко мне и мои. */
	public void people() {
		JsonArray cs = new JsonArray(), rs = new JsonArray(), as = new JsonArray();
		for (Request q : requests.values()) rs.add(j("pub", q.pub, "id", q.id, "name", q.who.name));
		for (Store.Ask a : store.data.asks) as.add(j("to", a.to));
		cs.add(j("id", HELPER, "name", "Проверка связи", "uuid", "", "tex", "", "sig", "", "online", true, "here", true));
		for (Store.Contact c : store.data.contacts.values()) cs.add(contactJson(c));
		emit("people", "contacts", cs, "requests", rs, "asks", as, "blocked", store.data.blocked.size());
	}

	private static JsonObject msg(Store.Msg m) {
		return j("id", m.id, "from", m.from, "time", m.time, "type", m.type, "text", m.text, "ok", m.ok);
	}

	/** Полное состояние: при открытии мира и после крупных перемен. */
	public void sync() {
		emit("reset");
		people();
		for (Map.Entry<String, Store.Chat> e : store.data.chats.entrySet()) {
			JsonArray a = new JsonArray();
			for (Store.Msg m : e.getValue().msgs) a.add(msg(m));
			emit("chat", "peer", e.getKey(), "msgs", a, "myRead", e.getValue().myRead, "peerRead", e.getValue().peerRead);
		}
		emit("net", "online", bus.online());
		show();
	}

	private void connected() {
		emit("net", "online", bus.online());
		if (!bus.online()) return;
		for (String c : store.data.contacts.keySet()) if (live(c).online || store.data.contacts.get(c).saved) presence(c, true, true);
		askedAt = 0;
		here();
	}

	private JsonObject on(boolean ask) {
		JsonArray a = new JsonArray();
		rooms.forEach(a::add);
		return j("t", "on", "ask", ask, "rooms", a, "hold", hold, "best", best);
	}

	private void presence(String id, boolean full, boolean answer) {
		live(id).sent = System.currentTimeMillis();
		Store.Contact c = store.data.contacts.get(id);
		if (c == null || !playing) return;
		JsonObject o = full ? card(on(answer)) : on(answer);
		o.addProperty("saved", c.saved);
		send(c.pub, o);
	}

	private void online(String id, boolean on) {
		Live v = live(id);
		if (v.online == on) return;
		v.online = on;
		Store.Contact c = store.data.contacts.get(id);
		if (c != null) emit("contact", "c", contactJson(c));
	}

	private void look(String id) {
		boolean was = live(id).online, now = reach(id), here = together(id);
		if (live(id).here != here) {
			live(id).here = here;
			if (!here && store.data.contacts.containsKey(id)) held(store.data.contacts.get(id), 0);
			live(id).online = !now;
		}
		online(id, now);
		if (now && !was) resend(id);
	}

	// ---------- записки от знакомых ----------

	private void read(Store.Contact c, JsonObject o) {
		String t = s(o, "t"), id = c.id;
		Live v = live(id);
		v.seen = System.currentTimeMillis();
		if (t.equals("off")) {
			online(id, false);
			return;
		}
		switch (t) {
			case "on" -> {
				List<String> rs = new ArrayList<>();
				for (var x : o.getAsJsonArray("rooms")) if (rs.size() < 6) rs.add(x.getAsString());
				v.rooms = rs;
				if (o.has("saved") && z(o, "saved") != c.theirs) {
					c.theirs = !c.theirs;
					store.dirty = true;
					if (c.theirs && !c.saved) emit("toast", "title", c.name, "text", "Сохранил тебя в книжку", "peer", id);
					emit("contact", "c", contactJson(c));
				}
				if (o.has("name") && card(c, readCard(o))) emit("contact", "c", contactJson(c));
				if (z(o, "ask")) presence(id, true, false);
				look(id);
				held(c, l(o, "hold"));
				int b = (int) Math.max(0, Math.min(9_999_999, l(o, "best")));
				if (b != v.best) {
					v.best = b;
					emit("contact", "c", contactJson(c));
				}
			}
			case "hold" -> held(c, l(o, "v"));
			case "ok" -> agreed(c.pub, un64(c.pub), o);
			case "msg" -> message(c, o);
			case "ack" -> {
				Store.Msg m = store.find(id, s(o, "id"));
				if (m != null && !m.ok && m.from.equals(me)) {
					m.ok = store.dirty = true;
					emit("ack", "peer", id, "id", m.id);
				}
			}
			case "read" -> {
				Store.Msg m = store.find(id, s(o, "id"));
				Store.Chat h = store.chat(id);
				if (m != null && m.id > h.peerRead) {
					h.peerRead = m.id;
					store.dirty = true;
					emit("read", "peer", id, "id", m.id);
				}
			}
			case "call" -> ring(c, o);
			case "ring" -> {
				if (mine(id, o)) {
					call.ringing = true;
					show();
				}
			}
			case "accept" -> {
				if (mine(id, o) && call.out && !call.peerIn) {
					call.peerIn = true;
					call.peerVideo = z(o, "video") ? 1 : 0;
					call.peerEph = un64(s(o, "key"));
					peerDirect(c, z(o, "direct"));
					connect();
				}
			}
			case "addr" -> {
				if (mine(id, o)) {
					call.theirs.clear();
					for (var x : o.getAsJsonArray("a")) if (call.theirs.size() < 8) call.theirs.add(x.getAsString());
					if (link != null) link.peer(call.theirs);
				}
			}
			case "state" -> {
				if (mine(id, o)) {
					call.peerVideo = (int) Math.max(0, Math.min(2, l(o, "video")));
					call.peerMuted = z(o, "muted");
					peerDirect(c, z(o, "direct"));
					show();
				}
			}
			case "end" -> {
				if (mine(id, o)) finish(s(o, "why"), false);
			}
			default -> {
			}
		}
	}

	private void peerDirect(Store.Contact c, boolean on) {
		if (live(c.id).peerDirect == on) return;
		live(c.id).peerDirect = on;
		emit("contact", "c", contactJson(c));
	}

	private boolean mine(String id, JsonObject o) {
		return call != null && call.peer.equals(id) && call.id.equals(s(o, "call"));
	}

	// ---------- сообщения ----------

	private static boolean jpeg(byte[] d) {
		return d.length > 100 && d.length <= Pkt.MAX_DATA && (d[0] & 255) == 0xFF && (d[1] & 255) == 0xD8;
	}

	public void text(String peer, String text) {
		text = cut(text, 256);
		if (!text.isEmpty()) post(peer, "text", text, null);
	}

	public void place(String peer, String where) {
		post(peer, "place", where, null);
	}

	public void photo(String peer, byte[] d) {
		if (jpeg(d)) post(peer, "photo", "Фото", d);
	}

	public void voice(String peer, byte[] d, int seconds) {
		if (memo(d)) post(peer, "voice", "" + Math.max(1, seconds), d);
	}

	/** Позвать на сервер: адрес и название. */
	public void server(String peer, String address, String name) {
		String t = address + "|" + cut(name.replace('|', ' '), 60);
		if (t.matches(SERVER)) post(peer, "server", t, null);
	}

	private static final String SERVER = "[A-Za-z0-9._:\\[\\]-]{3,120}\\|.{0,60}";

	/** Похоже ли на голосовое: кадры по порядку и не длиннее тридцати секунд. */
	private static boolean memo(byte[] d) {
		int p = 0, n = 0;
		while (p + 2 <= d.length) {
			int k = (d[p] & 255) << 8 | d[p + 1] & 255;
			if (k == 0 || k > 400) return false;
			p += 2 + k;
			n++;
		}
		return p == d.length && n > 0 && n <= 1550 && d.length <= Pkt.MAX_DATA;
	}

	private void post(String peer, String type, String text, byte[] d) {
		boolean helper = peer.equals(HELPER);
		if (!helper && !store.data.contacts.containsKey(peer)) return;
		Store.Msg m = store.add(peer, Keys.hex(Keys.random(12), 12), me, System.currentTimeMillis(), type, text);
		if (d != null) save(m, d);
		store.chat(peer).myRead = m.id;
		m.ok = helper;
		show(peer, m);
		if (!helper) {
			deliver(peer, m);
			return;
		}
		store.chat(peer).peerRead = m.id;
		emit("read", "peer", peer, "id", m.id);
		if (type.equals("voice")) {
			Store.Msg v = store.add(peer, "", HELPER, System.currentTimeMillis(), "voice", text);
			save(v, d);
			show(peer, v);
			return;
		}
		show(peer, store.add(peer, "", HELPER, System.currentTimeMillis(), "text", switch (type) {
			case "photo" -> "Фото вижу, выглядит хорошо!";
			case "place" -> "Вижу тебя на карте";
			case "server" -> "Адрес сервера дошёл: " + text.replace('|', ' ');
			default -> "Получил: «" + text + "». Позвони мне, проверим микрофон и камеру.";
		}));
	}

	private void save(Store.Msg m, byte[] d) {
		try {
			Files.write(store.photo(m.id), d);
		} catch (Exception ignored) {
		}
	}

	private void show(String peer, Store.Msg m) {
		JsonObject o = msg(m);
		o.addProperty("peer", peer);
		ui.accept(new Pkt("msg", o));
	}

	private void deliver(String peer, Store.Msg m) {
		String b = "";
		if (m.type.equals("photo") || m.type.equals("voice")) try {
			b = b64(Files.readAllBytes(store.photo(m.id)));
		} catch (Exception e) {
			return;
		}
		to(peer, "msg", "id", m.rid, "time", m.time, "type", m.type, "text", m.text, "data", b);
	}

	/** Не дошло в прошлый раз — отправить снова: собеседник снова в сети. */
	private void resend(String peer) {
		Store.Chat c = store.data.chats.get(peer);
		if (c == null) return;
		int n = 0;
		for (Store.Msg m : c.msgs) if (!m.ok && m.from.equals(me) && !m.type.equals("call") && n++ < 15) deliver(peer, m);
	}

	private void message(Store.Contact c, JsonObject o) {
		String rid = s(o, "id"), type = s(o, "type"), text = cut(s(o, "text"), 256);
		if (rid.isEmpty() || rid.length() > 40) return;
		if (store.find(c.id, rid) == null) {
			byte[] d = null;
			switch (type) {
				case "text" -> {
					if (text.isEmpty()) return;
				}
				case "place" -> {
					if (!text.matches("-?\\d+ -?\\d+ -?\\d+ [a-z0-9_.:/-]+")) return;
				}
				case "photo" -> {
					d = un64(s(o, "data"));
					if (!jpeg(d)) return;
				}
				case "voice" -> {
					d = un64(s(o, "data"));
					if (!memo(d) || !text.matches("\\d{1,2}")) return;
				}
				case "server" -> {
					if (!text.matches(SERVER)) return;
				}
				default -> {
					return;
				}
			}
			Store.Msg m = store.add(c.id, rid, c.id, Math.min(System.currentTimeMillis(), l(o, "time")), type, text);
			if (d != null) save(m, d);
			show(c.id, m);
		}
		to(c.id, "ack", "id", rid);
	}

	public void markRead(String peer, long id) {
		Store.Chat c = store.data.chats.get(peer);
		if (c == null || id <= c.myRead) return;
		c.myRead = id;
		store.dirty = true;
		for (int i = c.msgs.size() - 1; i >= 0; i--) {
			Store.Msg m = c.msgs.get(i);
			if (m.id > id || m.from.equals(me) || m.type.equals("call")) continue;
			to(peer, "read", "id", m.rid);
			break;
		}
	}

	public void loadPhoto(long id) {
		try {
			ui.accept(new Pkt("photo", j("id", id), Files.readAllBytes(store.photo(id))));
		} catch (Exception ignored) {
		}
	}

	/** Фото из переписки: чтобы сохранить или переслать. */
	public byte[] photoBytes(long id) {
		try {
			return Files.readAllBytes(store.photo(id));
		} catch (Exception e) {
			return null;
		}
	}

	private void log(String peer, boolean out, String what, boolean video) {
		Store.Msg m = store.add(peer, "", out ? me : peer, System.currentTimeMillis(), "call", what + (video ? " video" : ""));
		m.ok = true;
		show(peer, m);
	}

	// ---------- звонки ----------

	private boolean trust(String id) {
		Store.Contact c = store.data.contacts.get(id);
		return c != null && c.direct;
	}

	private void failed(String peer, String why) {
		emit("ended", "why", why, "who", peer, "mine", true);
	}

	public void dial(String peer, boolean video) {
		if (call != null) return;
		boolean helper = peer.equals(HELPER);
		if (!helper && !store.data.contacts.containsKey(peer)) return;
		if (!helper && !bus.online()) {
			failed(peer, "nonet");
			return;
		}
		if (!playing || !helper && !reach(peer)) {
			failed(peer, "away");
			return;
		}
		Call c = new Call();
		c.id = Keys.hex(Keys.random(12), 12);
		c.peer = peer;
		c.out = c.meIn = true;
		c.video = video;
		c.myVideo = video ? 1 : 0;
		call = c;
		if (!helper) {
			c.eph = Keys.fresh();
			to(peer, "call", "call", c.id, "video", video, "key", b64(c.eph.pub), "direct", trust(c.peer));
		}
		show();
	}

	private void ring(Store.Contact p, JsonObject o) {
		String id = s(o, "call");
		if (!playing || !reach(p.id)) {
			to(p.id, "end", "call", id, "why", "away");
			return;
		}
		if (id.isEmpty() || id.length() > 40 || System.currentTimeMillis() - l(o, "at") > SKEW) return;
		if (call != null) {
			if (call.id.equals(id)) return;
			// позвонили друг другу одновременно: остаётся звонок с меньшим номером
			if (call.peer.equals(p.id) && call.out && !call.peerIn && id.compareTo(call.id) < 0) call = null;
			else {
				if (call.peer.equals(p.id) && call.out && !call.peerIn) return;
				to(p.id, "end", "call", id, "why", "busy");
				log(p.id, false, "missed", z(o, "video"));
				return;
			}
		}
		Call c = new Call();
		c.id = id;
		c.peer = p.id;
		c.peerIn = true;
		c.video = z(o, "video");
		c.peerVideo = c.video ? 1 : 0;
		c.peerEph = un64(s(o, "key"));
		peerDirect(p, z(o, "direct"));
		call = c;
		to(p.id, "ring", "call", id);
		show();
	}

	public void accept(boolean video) {
		Call c = call;
		if (c == null || c.out || c.meIn) return;
		c.meIn = true;
		c.myVideo = video ? 1 : 0;
		c.eph = Keys.fresh();
		to(c.peer, "accept", "call", c.id, "video", video, "key", b64(c.eph.pub), "direct", trust(c.peer));
		connect();
	}

	/** Оба согласились: общий ключ на этот звонок и поиск прямой дороги. */
	private void connect() {
		Call c = call;
		c.answered = System.currentTimeMillis();
		try {
			byte[] fixed = store.keys.agree(un64(store.data.contacts.get(c.peer).pub));
			byte[] k = Keys.sha(c.eph.agree(c.peerEph), fixed, Keys.utf(c.id));
			String mineL = c.out ? "caller" : "callee", peerL = c.out ? "callee" : "caller";
			c.box = ROOT + Keys.hex(Keys.derive(k, "box " + mineL), 16);
			String peerBox = ROOT + Keys.hex(Keys.derive(k, "box " + peerL), 16);
			bus.subscribe(c.box);
			link = new Link(Keys.derive(k, mineL), Keys.derive(k, peerL), d -> bus.publish(peerBox, d), new Link.Sink() {
				@Override
				public void addresses(List<String> a) {
					exec.execute(() -> {
						if (call != c) return;
						c.mine = a;
						sendAddr(c);
					});
				}

				@Override
				public void mode(int m) {
					exec.execute(() -> {
						if (call == c) linked(m);
					});
				}

				@Override
				public void voice(int seq, byte[] opus) {
					media.voice(seq, opus);
				}

				@Override
				public void frame(byte[] jpeg) {
					exec.execute(() -> {
						if (call == c && c.peerVideo != 0) ui.accept(new Pkt("frame", j("from", c.peer), jpeg));
					});
				}
			});
		} catch (Exception e) {
			finish("nolink", true);
			return;
		}
		c.again = c.answered;
		link.peer(c.theirs);
		if (trust(c.peer)) link.direct();
		show();
	}

	private void sendAddr(Call c) {
		if (c.mine.isEmpty()) return;
		JsonArray x = new JsonArray();
		c.mine.forEach(x::add);
		to(c.peer, "addr", "call", c.id, "a", x);
	}

	private void linked(int m) {
		Call c = call;
		c.mode = m;
		c.lostAt = m == 0 ? System.currentTimeMillis() : 0;
		if (m != 0 && c.started == 0) {
			c.started = System.currentTimeMillis();
			micOpen = true;
			media.start(c.peer);
		}
		show();
	}

	public void hangup() {
		if (call != null) finish(call.meIn ? "end" : "declined", true);
	}

	public void state(int video, boolean muted) {
		Call c = call;
		if (c == null) return;
		c.myVideo = video;
		c.muted = muted;
		micOpen = c.started != 0 && !muted;
		to(c.peer, "state", "call", c.id, "video", video, "muted", muted, "direct", trust(c.peer));
		show();
	}

	/** Конец звонка. tell — сообщить собеседнику. */
	private void finish(String why, boolean tell) {
		Call c = call;
		if (c == null) return;
		if (!List.of("end", "declined", "busy", "noanswer", "nolink", "away").contains(why)) why = "end";
		if (tell) to(c.peer, "end", "call", c.id, "why", why);
		call = null;
		helperLine = micOpen = false;
		echo.clear();
		if (link != null) link.close();
		link = null;
		if (c.box != null) bus.unsubscribe(c.box);
		if (c.started != 0) {
			media.stop();
			log(c.peer, c.out, "" + (System.currentTimeMillis() - c.started) / 1000, c.video);
		} else if (!c.peer.equals(HELPER)) log(c.peer, c.out, why.equals("declined") ? "declined" : "missed", c.video);
		emit("ended", "why", why, "who", c.peer, "mine", c.out);
		show();
	}

	private void show() {
		Call c = call;
		if (c == null) {
			emit("nocall");
			return;
		}
		JsonArray a = new JsonArray();
		a.add(j("id", me, "name", about.name, "in", c.meIn, "video", c.myVideo, "muted", c.muted));
		Store.Contact p = store.data.contacts.get(c.peer);
		a.add(j("id", c.peer, "name", p == null ? "Проверка связи" : p.name, "in", c.peerIn, "video", c.peerVideo, "muted", c.peerMuted));
		emit("callstate", "id", c.id, "from", c.out ? me : c.peer, "video", c.video, "started", c.started, "linking", c.answered != 0 && c.started == 0, "ringing", c.ringing, "mode", c.mode, "members", a);
	}

	/** Голос с микрофона. Вызывается из потока звука. */
	public void voice(byte[] opus) {
		if (!micOpen) return;
		Link l = link;
		if (l != null) l.voice(opus);
		else if (helperLine) synchronized (echo) {
			if (echo.size() < 300) echo.add(new Echo(System.currentTimeMillis() + 1200, echoSeq++, opus, false));
		}
	}

	/** Кадр с камеры. */
	public boolean frame(byte[] jpeg) {
		if (call == null || call.started == 0 || call.myVideo == 0) return false;
		if (helperLine) {
			if (call.peerVideo != 0) ui.accept(new Pkt("frame", j("from", HELPER), jpeg));
			return true;
		}
		return link != null && link.frame(jpeg);
	}

	// ---------- ход времени ----------

	/** Двадцать раз в секунду. */
	public void tick() {
		long now = System.currentTimeMillis();
		strangers = Math.min(60, strangers + (lastTick == 0 ? 0 : (now - lastTick) / 200.0));
		lastTick = now;
		if (now - lastSave > 5000) {
			lastSave = now;
			store.save();
		}
		if (bus.online()) {
			if (now - askedAt > 60_000) {
				// просьбы повторяются, пока человек не появится в сети; через неделю забываются
				askedAt = now;
				if (store.data.asks.removeIf(a -> now - a.time > 7L * 86_400_000)) people();
				store.data.asks.forEach(this::hello);
			}
			if (now - hereAt > 60_000 && !rooms.isEmpty()) here();
			for (String id : List.copyOf(store.data.contacts.keySet())) {
				Live v = live(id);
				if (!v.online && !store.data.contacts.get(id).saved || now - v.sent <= BEAT) continue;
				presence(id, false, !v.online);
				if (v.online) resend(id);
			}
		}
		if (now - lastLook > 1000) {
			lastLook = now;
			for (Map.Entry<String, Waiting> e : List.copyOf(waiting.entrySet())) {
				if (nearby.test(e.getValue().name)) {
					waiting.remove(e.getKey());
					send(e.getKey(), card(on(true)));
				} else if (now - e.getValue().at > 90_000) waiting.remove(e.getKey());
			}
			for (String id : List.copyOf(store.data.contacts.keySet())) look(id);
			// разошлись по разным серверам и не сохранены друг у друга: на переход между мирами есть время
			if (call != null && !call.peer.equals(HELPER)) {
				if (reach(call.peer)) call.apart = 0;
				else if (call.apart == 0) call.apart = now;
				else if (now - call.apart > 12_000) finish("away", true);
			}
		}
		Call c = call;
		if (c == null) return;
		if (c.peer.equals(HELPER)) {
			if (c.started == 0 && now - c.at > 2500) {
				c.peerIn = helperLine = true;
				c.peerVideo = c.myVideo == 0 ? 0 : 1;
				linked(1);
			}
			if (c.started != 0 && (c.peerVideo != 0) != (c.myVideo != 0)) {
				c.peerVideo = c.myVideo == 0 ? 0 : 1;
				show();
			}
			while (true) {
				Echo e;
				synchronized (echo) {
					e = echo.peek();
					if (e == null || e.at > now) break;
					echo.poll();
				}
				media.voice(e.seq, e.data);
			}
			return;
		}
		// записки могли потеряться — повторить, пока не соединимся напрямую
		if (c.answered != 0 && c.mode != 1 && now - c.answered < 30_000 && now - c.again > 2000) {
			c.again = now;
			if (!c.out && c.started == 0) to(c.peer, "accept", "call", c.id, "video", c.myVideo != 0, "key", b64(c.eph.pub), "direct", trust(c.peer));
			sendAddr(c);
		}
		if (c.answered == 0) {
			if (now - c.at > RING + (c.out ? 0 : 5000)) finish("noanswer", true);
			// записка о звонке могла потеряться
			else if (c.out && !c.ringing && (now - c.at) / 4000 != (now - 50 - c.at) / 4000) to(c.peer, "call", "call", c.id, "video", c.video, "key", b64(c.eph.pub), "direct", trust(c.peer));
		} else if (c.started == 0 && now - c.answered > 25_000) finish("nolink", true);
		else if (c.lostAt != 0 && c.started != 0 && now - c.lostAt > 20_000) finish("nolink", true);
	}

	public void close() {
		if (closed) return;
		if (call != null) hangup();
		for (String id : store.data.contacts.keySet()) if (live(id).online) to(id, "off");
		closed = true;
		store.dirty = true;
		store.save();
		bus.close();
	}
}
