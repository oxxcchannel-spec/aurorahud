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
	private static final String ROOT = "craftofon/4/";
	private static final long RING = 45_000, BEAT = 45_000, GONE = 110_000, SKEW = 15 * 60_000;
	private static final int MAX_CONTACTS = 200;
	/** Сколько человек в группе и в одном звонке. */
	public static final int MAX_GROUP = 12, MAX_CALL = 6;

	/** Что рассказать о себе знакомым: имя и скин. */
	public record Me(String name, String uuid, String tex, String sig) {
	}

	/** Звук: получает голоса собеседников и узнаёт, когда включать микрофон. */
	public interface Media {
		void start();

		void add(String peer);

		void remove(String peer);

		/** Запасной путь: голос приходит пачками. */
		void slow(String peer, boolean slow);

		void voice(String peer, int seq, byte[] opus);

		void sound(String peer, String what);

		void stop();
	}

	private static final class Live {
		long seen, sent;
		boolean online, here;
		int hold, said, best;
		/** Метки серверов, на которых он сейчас. */
		List<String> rooms = List.of();
		boolean peerDirect;
		double budget = 30;
		long at = System.currentTimeMillis();
	}

	/** Собеседник в звонке: у каждой пары своя связь и свой ключ. */
	private static final class Peer {
		final String id;
		/** mine — позвал его я; ok — связь с ним уже была. */
		boolean in, muted, ringing, mine, ok;
		int video, mode;
		byte[] eph;
		String box;
		Link link;
		long at = System.currentTimeMillis(), since, again, lostAt;
		List<String> here = List.of(), there = new ArrayList<>();

		Peer(String id) {
			this.id = id;
		}
	}

	private static final class Call {
		/** main — чат, к которому относится звонок: человек или группа. */
		String id, main, from, group = "";
		boolean out, video, meIn, muted;
		int myVideo;
		long at = System.currentTimeMillis(), started, apart;
		Keys eph;
		final Map<String, Peer> peers = new java.util.LinkedHashMap<>();
	}

	private record Request(String pub, String id, Me who, String token) {
	}

	private record Waiting(String name, long at) {
	}

	private record Echo(long at, int seq, byte[] data) {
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
	private volatile List<Link> links = List.of();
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
		for (Store.Contact c : store.data.contacts.values()) if (live(c.id).online || near(c)) presence(c.id, true, false);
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
		List<String> t = places.stream().map(p -> topic("server", p)).distinct().sorted().collect(java.util.stream.Collectors.toList());
		if (t.equals(rooms) && was == playing) return;
		for (String x : rooms) if (!t.contains(x)) bus.unsubscribe(x);
		for (String x : t) if (!rooms.contains(x)) bus.subscribe(x);
		rooms = t;
		waiting.clear();
		for (Store.Contact c : store.data.contacts.values()) if (live(c.id).online || near(c)) presence(c.id, !was, !was);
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
		live(c.id).said = v > 0 && v < 32 ? (int) v : 0;
		held(c);
	}

	/** Показать телефон у него в руке, если мы на одном сервере. Кто ещё не рядом — появится, когда окажется рядом. */
	private void held(Store.Contact c) {
		Live l = live(c.id);
		int n = l.here ? l.said : 0;
		if (l.hold == n) return;
		l.hold = n;
		emit("hold", "name", c.name, "v", n);
	}

	/** Можно ли позвонить: мы на одном сервере или сохранили друг друга. */
	private boolean reach(String id) {
		Store.Contact c = store.data.contacts.get(id);
		return c != null && (together(id) || (c.saved && c.theirs || grouped(id)) && System.currentTimeMillis() - live(id).seen < GONE);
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
		s = s.replaceAll("[\\p{Cntrl}§]", " ").trim();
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
		if (k != null) for (Peer p : k.peers.values()) if (topic.equals(p.box)) {
			if (p.link != null) p.link.relayed(d);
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
		String w = who.trim(), digits = w.replaceAll("[\\s-]", "");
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
		if (store.data.asks.size() >= 20) store.data.asks.remove(0);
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
			all.values().removeIf(c -> !c.direct && !near(c) && !live(c.id).online && !store.data.chats.containsKey(c.id));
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

	/** Удалить из телефона совсем. */
	public void remove(String id) {
		Store.Contact c = gone(id);
		if (c == null) return;
		for (Store.Group g : store.data.groups.values()) g.members.remove(id);
		store.forget(id);
		store.save();
		sync();
	}

	/** Попрощаться с человеком: звонок закончен, для него меня нет в сети. */
	private Store.Contact gone(String id) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) return null;
		if (call != null && call.peers.containsKey(id)) hangup();
		to(id, "off");
		emit("hold", "name", c.name, "v", 0);
		live.remove(id);
		return c;
	}

	/** Заблокировать: он не видит меня и не может писать и звонить. Переписка прячется и вернётся вместе с ним. */
	public void block(String id) {
		Store.Contact c = gone(id);
		if (c == null) return;
		Store.Banned b = new Store.Banned();
		b.contact = c;
		b.chat = store.data.chats.remove(id);
		for (Store.Group g : store.data.groups.values()) if (g.members.remove(id)) b.groups.add(g.id);
		store.data.contacts.remove(id);
		store.data.blocked.add(c.pub);
		store.data.banned.put(c.pub, b);
		store.dirty = true;
		store.save();
		sync();
	}

	/** Разблокировать: человек возвращается в книжку с перепиской и группами. */
	public void unblock(String pub) {
		if (!store.data.blocked.remove(pub)) return;
		Store.Banned b = store.data.banned.remove(pub);
		if (b != null && b.contact != null) {
			String id = b.contact.id;
			store.data.contacts.putIfAbsent(id, b.contact);
			if (b.chat != null) store.data.chats.putIfAbsent(id, b.chat);
			for (String g : b.groups) if (store.data.groups.containsKey(g)) store.data.groups.get(g).members.add(id);
		}
		store.dirty = true;
		store.save();
		sync();
		if (b != null && b.contact != null) presence(b.contact.id, true, true);
		here();
	}

	/** Прямая связь с этим человеком: быстро, но он сможет узнать мой IP. */
	public void direct(String id, boolean on) {
		Store.Contact c = store.data.contacts.get(id);
		if (c == null) return;
		c.direct = store.dirty = true;
		c.direct = on;
		if (call != null && call.peers.containsKey(id)) {
			if (on && call.peers.get(id).link != null) call.peers.get(id).link.direct();
			state(call.myVideo, call.muted);
		}
		emit("contact", "c", contactJson(c));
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
		JsonArray bs = new JsonArray();
		for (String p : store.data.blocked) {
			Store.Banned b = store.data.banned.get(p);
			Store.Contact c = b == null ? null : b.contact;
			bs.add(j("pub", p, "id", Keys.number(un64(p)), "name", c == null ? "Без имени" : c.name, "uuid", c == null ? "" : c.uuid, "tex", c == null ? "" : c.tex, "sig", c == null ? "" : c.sig));
		}
		cs.add(j("id", HELPER, "name", "Проверка связи", "uuid", "", "tex", "", "sig", "", "online", true, "here", true));
		for (Store.Contact c : store.data.contacts.values()) cs.add(contactJson(c));
		emit("people", "contacts", cs, "requests", rs, "asks", as, "blocked", bs);
	}

	private static JsonObject msg(Store.Msg m) {
		return j("id", m.id, "from", m.from, "time", m.time, "type", m.type, "text", m.text, "ok", m.ok);
	}

	/** Полное состояние: при открытии мира и после крупных перемен. */
	public void sync() {
		emit("reset");
		people();
		groups();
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
		for (String c : store.data.contacts.keySet()) if (live(c).online || near(store.data.contacts.get(c))) presence(c, true, true);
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
			if (store.data.contacts.containsKey(id)) held(store.data.contacts.get(id));
			live(id).online = !now;
		}
		online(id, now);
		if (now && !was) resend(id);
	}

	// ---------- записки от знакомых ----------

	private void read(Store.Contact c, JsonObject o) throws Exception {
		String t = s(o, "t"), id = c.id;
		Live v = live(id);
		v.seen = System.currentTimeMillis();
		if (t.equals("off")) {
			v.seen = 0;
			v.rooms = List.of();
			look(id);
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
			case "want" -> want(c, o);
			case "part" -> {
				Incoming in = incoming.get(id + s(o, "id"));
				int i = (int) l(o, "i");
				if (in == null || i < 0 || i >= in.p.length) return;
				byte[] b = un64(s(o, "data"));
				if (b.length > PIECE) return;
				in.p[i] = b;
				in.asked = System.currentTimeMillis();
			}
			case "play" -> {
				if (s(o, "m").matches("[0-6]{0,42}") && s(o, "id").matches("[0-9a-f]{1,24}")) emit("play", "from", id, "a", s(o, "a"), "id", s(o, "id"), "m", s(o, "m"));
			}
			case "ack" -> {
				String key = chatOf(c, o);
				Store.Msg m = key == null ? null : store.find(key, s(o, "id"));
				if (m == null || m.ok || !m.from.equals(me)) return;
				if (m.wait != null) m.wait.remove(id);
				if (m.wait == null || m.wait.isEmpty()) {
					m.ok = true;
					emit("ack", "peer", key, "id", m.id);
				}
				store.dirty = true;
			}
			case "group" -> group(c, o);
			case "gleave" -> {
				Store.Group g = store.data.groups.get(s(o, "g"));
				if (g != null && g.members.remove(id)) {
					store.dirty = true;
					groups();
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
					call.peers.get(id).ringing = true;
					show();
				}
			}
			case "accept" -> {
				if (call != null && call.id.equals(s(o, "call"))) accepted(c, o);
			}
			case "join" -> {
				if (!mine(id, o) || call.peers.size() >= MAX_CALL - 1) return;
				Store.Contact n = ensure(o.getAsJsonObject("who"));
				if (n != null) call.peers.computeIfAbsent(n.id, Peer::new);
				show();
			}
			case "addr" -> {
				if (mine(id, o)) {
					Peer p = call.peers.get(id);
					p.there.clear();
					for (var x : o.getAsJsonArray("a")) if (p.there.size() < 8) p.there.add(x.getAsString());
					if (p.link != null) p.link.peer(p.there);
				}
			}
			case "state" -> {
				if (mine(id, o)) {
					Peer p = call.peers.get(id);
					p.video = (int) Math.max(0, Math.min(2, l(o, "video")));
					p.muted = z(o, "muted");
					peerDirect(c, z(o, "direct"));
					show();
				}
			}
			case "end" -> {
				if (mine(id, o)) drop(call.peers.get(id), s(o, "why"), false);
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
		return call != null && call.peers.containsKey(id) && call.id.equals(s(o, "call"));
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

	/** Кружок: короткое видео со звуком. */
	public void clip(String peer, byte[] d, int seconds) {
		if (Clip.read(d) != null) post(peer, "clip", "" + Math.max(1, seconds), d);
	}

	/** Позвать на сервер: адрес и название. */
	public void server(String peer, String address, String name) {
		String t = address + "|" + cut(name.replace('|', ' '), 60);
		if (t.matches(SERVER)) post(peer, "server", t, null);
	}

	private static final String SERVER = "[A-Za-z0-9._:\\[\\]-]{3,120}\\|.{0,60}";

	/** Похоже ли на голосовое: кадры по порядку и не длиннее тридцати секунд. */
	static boolean memo(byte[] d) {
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
		Store.Group g = store.data.groups.get(peer);
		if (!helper && g == null && !store.data.contacts.containsKey(peer)) return;
		Store.Msg m = store.add(peer, Keys.hex(Keys.random(12), 12), me, System.currentTimeMillis(), type, text);
		if (d != null) save(m, d);
		store.chat(peer).myRead = m.id;
		m.ok = helper;
		if (g != null) {
			m.wait = new java.util.HashSet<>(g.members);
			m.wait.remove(me);
		}
		show(peer, m);
		if (!helper) {
			if (g == null) deliver(peer, "", m);
			else for (String i : g.members) deliver(i, g.id, m);
			return;
		}
		store.chat(peer).peerRead = m.id;
		emit("read", "peer", peer, "id", m.id);
		if (type.equals("voice") || type.equals("clip")) {
			Store.Msg v = store.add(peer, "", HELPER, System.currentTimeMillis(), type, text);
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

	private void deliver(String peer, String group, Store.Msg m) {
		deliver(peer, group, m, false);
	}

	/** fin — все части уже отправлены. */
	private void deliver(String peer, String group, Store.Msg m, boolean fin) {
		String b = "";
		if (m.type.equals("photo") || m.type.equals("voice")) try {
			b = b64(Files.readAllBytes(store.photo(m.id)));
		} catch (Exception e) {
			return;
		}
		// большой файл едет частями, и только когда получатель сам их попросит
		if (m.type.equals("clip")) try {
			to(peer, "msg", "id", m.rid, "time", m.time, "type", m.type, "text", m.text, "g", group, "fin", fin, "n", pieces(Files.size(store.photo(m.id))));
			return;
		} catch (Exception e) {
			return;
		}
		to(peer, "msg", "id", m.rid, "time", m.time, "type", m.type, "text", m.text, "data", b, "g", group);
	}

	private static final int PIECE = 40_000;

	private static int pieces(long size) {
		return (int) ((size + PIECE - 1) / PIECE);
	}

	/** Файл, который мне присылают: сначала прошу недостающие части, потом собираю. */
	private static final class Incoming {
		byte[][] p;
		long asked;
	}

	private final Map<String, Incoming> incoming = new java.util.LinkedHashMap<>();

	/** Часть файла в очереди на отправку: по одной, чтобы не мешать голосу. */
	private record Piece(String to, String group, Store.Msg m, int i, int n) {
	}

	private final ArrayDeque<Piece> outgoing = new ArrayDeque<>();
	private long pieceAt;

	/** Собран ли файл; если нет — просит недостающее. */
	private byte[] gather(Store.Contact c, String rid, String g, int n, boolean fin) {
		if (n < 1 || n > pieces(Clip.MAX)) return null;
		String k = c.id + rid;
		Incoming in = incoming.get(k);
		if (in == null || in.p.length != n) {
			while (incoming.size() >= 4) incoming.remove(incoming.keySet().iterator().next());
			incoming.put(k, in = new Incoming());
			in.p = new byte[n][];
		}
		JsonArray a = new JsonArray();
		int size = 0;
		for (int i = 0; i < n; i++) {
			if (in.p[i] == null) a.add(i);
			else size += in.p[i].length;
		}
		if (!a.isEmpty()) {
			long now = System.currentTimeMillis();
			if (fin || now - in.asked > 3000) {
				in.asked = now;
				to(c.id, "want", "id", rid, "g", g, "parts", a);
			}
			return null;
		}
		incoming.remove(k);
		ByteBuffer b = ByteBuffer.allocate(size);
		for (byte[] x : in.p) b.put(x);
		return b.array();
	}

	private void want(Store.Contact c, JsonObject o) {
		String key = chatOf(c, o);
		Store.Msg m = key == null ? null : store.find(key, s(o, "id"));
		if (m == null || !m.from.equals(me) || !m.type.equals("clip") || outgoing.stream().anyMatch(p -> p.m == m && p.to.equals(c.id))) return;
		int n;
		try {
			n = pieces(Files.size(store.photo(m.id)));
		} catch (Exception e) {
			return;
		}
		for (var x : o.getAsJsonArray("parts")) {
			int i = x.getAsInt();
			if (i >= 0 && i < n && outgoing.size() < 200) outgoing.add(new Piece(c.id, s(o, "g"), m, i, n));
		}
		// в конце — снова само сообщение: по нему получатель проверит, всё ли дошло
		outgoing.add(new Piece(c.id, s(o, "g"), m, -1, n));
	}

	private void piece(long now) {
		if (outgoing.isEmpty() || now - pieceAt < 150 || bus.busy()) return;
		pieceAt = now;
		Piece p = outgoing.poll();
		if (p.i < 0) {
			deliver(p.to, p.group, p.m, true);
			return;
		}
		try (var f = new java.io.RandomAccessFile(store.photo(p.m.id).toFile(), "r")) {
			f.seek((long) p.i * PIECE);
			byte[] b = new byte[(int) Math.min(PIECE, f.length() - f.getFilePointer())];
			f.readFully(b);
			to(p.to, "part", "id", p.m.rid, "i", p.i, "data", b64(b));
		} catch (Exception ignored) {
		}
	}

	// ---------- игра вдвоём ----------

	/** Ход, приглашение или отказ: что внутри, решает сама игра. */
	public void play(String id, String what, String game, String moves) {
		to(id, "play", "a", what, "id", game, "m", moves);
	}

	/** Не дошло в прошлый раз — отправить снова: собеседник снова в сети. */
	private void resend(String peer) {
		int n = 0;
		Store.Chat c = store.data.chats.get(peer);
		if (c != null) for (Store.Msg m : c.msgs) if (!m.ok && m.from.equals(me) && !m.type.equals("call") && n++ < 15) deliver(peer, "", m);
		for (Store.Group g : store.data.groups.values()) {
			if (!g.members.contains(peer)) continue;
			boolean told = false;
			Store.Chat h = store.data.chats.get(g.id);
			if (h != null) for (Store.Msg m : h.msgs) if (!m.ok && m.wait != null && m.wait.contains(peer) && n++ < 15) {
				// мог пропустить приглашение в группу
				if (!told) tell(g, peer);
				told = true;
				deliver(peer, g.id, m);
			}
		}
	}

	/** Чат, к которому относится записка: личный или группы, где мы оба. */
	private String chatOf(Store.Contact c, JsonObject o) {
		String g = s(o, "g");
		if (g.isEmpty()) return c.id;
		Store.Group k = store.data.groups.get(g);
		return k != null && k.members.contains(c.id) ? g : null;
	}

	private void message(Store.Contact c, JsonObject o) {
		String rid = s(o, "id"), type = s(o, "type"), text = cut(s(o, "text"), 256);
		String key = chatOf(c, o);
		if (rid.isEmpty() || rid.length() > 40 || key == null) return;
		if (store.find(key, rid) == null) {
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
				case "clip" -> {
					if (!text.matches("\\d{1,2}")) return;
					d = gather(c, rid, s(o, "g"), (int) l(o, "n"), o.has("fin") && z(o, "fin"));
					if (d == null || Clip.read(d) == null) return;
				}
				case "server" -> {
					if (!text.matches(SERVER)) return;
				}
				default -> {
					return;
				}
			}
			Store.Msg m = store.add(key, rid, c.id, Math.min(System.currentTimeMillis(), l(o, "time")), type, text);
			if (d != null) save(m, d);
			show(key, m);
		}
		to(c.id, "ack", "id", rid, "g", s(o, "g"));
	}

	public void markRead(String peer, long id) {
		Store.Chat c = store.data.chats.get(peer);
		if (c == null || id <= c.myRead) return;
		c.myRead = id;
		store.dirty = true;
		if (store.data.groups.containsKey(peer)) return;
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
		Store.Msg m = store.add(peer, "", out || store.data.groups.containsKey(peer) ? me : peer, System.currentTimeMillis(), "call", what + (video ? " video" : ""));
		m.ok = true;
		show(peer, m);
	}

	// ---------- группы ----------

	private boolean grouped(String id) {
		for (Store.Group g : store.data.groups.values()) if (g.members.contains(id)) return true;
		return false;
	}

	/** Кого стоит держать в курсе, что я в сети: сохранённые и участники моих групп. */
	private boolean near(Store.Contact c) {
		return c.saved || grouped(c.id);
	}

	/** Знакомство через третьего: участник группы или общего звонка. */
	private Store.Contact ensure(JsonObject o) throws Exception {
		byte[] raw = un64(s(o, "pub"));
		if (raw.length != 32 || Arrays.equals(raw, myPub) || store.data.blocked.contains(s(o, "pub"))) return null;
		for (Store.Contact c : store.data.contacts.values()) if (c.pub.equals(s(o, "pub"))) return c;
		if (store.data.contacts.size() >= MAX_CONTACTS * 2) return null;
		Me w = readCard(o);
		if (w.name.isEmpty()) return null;
		Store.Contact c = new Store.Contact();
		c.id = Keys.number(raw);
		c.pub = s(o, "pub");
		if (store.data.contacts.containsKey(c.id)) return null;
		card(c, w);
		store.data.contacts.put(c.id, c);
		emit("contact", "c", contactJson(c));
		return c;
	}

	private JsonObject introduce(Store.Contact c, boolean skin) {
		return j("pub", c.pub, "name", c.name, "uuid", c.uuid, "tex", skin ? c.tex : "", "sig", skin ? c.sig : "");
	}

	public String makeGroup(String name, List<String> ids) {
		name = cut(name, 24);
		List<String> l = ids.stream().filter(store.data.contacts::containsKey).distinct().limit(MAX_GROUP - 1).collect(java.util.stream.Collectors.toList());
		if (l.isEmpty() || store.data.groups.size() >= 30) return null;
		Store.Group g = new Store.Group();
		g.id = "g" + Keys.hex(Keys.random(10), 10);
		g.name = name.isEmpty() ? "Группа" : name;
		g.members.add(me);
		g.members.addAll(l);
		store.data.groups.put(g.id, g);
		changed(g);
		return g.id;
	}

	public void addToGroup(String gid, List<String> ids) {
		Store.Group g = store.data.groups.get(gid);
		if (g == null) return;
		for (String i : ids) if (store.data.contacts.containsKey(i) && g.members.size() < MAX_GROUP) g.members.add(i);
		changed(g);
	}

	public void leaveGroup(String gid) {
		Store.Group g = store.data.groups.remove(gid);
		if (g == null) return;
		if (call != null && call.main.equals(gid)) hangup();
		for (String i : g.members) to(i, "gleave", "g", gid);
		store.forget(gid);
		store.save();
		sync();
	}

	private void changed(Store.Group g) {
		store.dirty = true;
		store.save();
		for (String i : g.members) tell(g, i);
		groups();
	}

	private void tell(Store.Group g, String to) {
		JsonArray a = new JsonArray();
		for (String i : g.members) if (!i.equals(to) && store.data.contacts.containsKey(i)) a.add(introduce(store.data.contacts.get(i), false));
		to(to, "group", "g", g.id, "name", g.name, "people", a);
	}

	private void groups() {
		JsonArray l = new JsonArray();
		for (Store.Group g : store.data.groups.values()) {
			JsonArray m = new JsonArray();
			g.members.forEach(m::add);
			l.add(j("id", g.id, "name", g.name, "members", m));
		}
		emit("groups", "l", l);
	}

	/** Меня добавили в группу или в ней кто-то новый. */
	private void group(Store.Contact c, JsonObject o) throws Exception {
		String gid = s(o, "g");
		if (!gid.matches("g[0-9a-f]{20}")) return;
		Store.Group g = store.data.groups.get(gid);
		boolean fresh = g == null;
		if (fresh) {
			if (!reach(c.id) && !c.saved || store.data.groups.size() >= 30) return;
			g = new Store.Group();
			g.id = gid;
			g.name = cut(s(o, "name"), 24);
			g.members.add(me);
			g.members.add(c.id);
			store.data.groups.put(gid, g);
		} else if (!g.members.contains(c.id)) return;
		int was = g.members.size();
		for (var x : o.getAsJsonArray("people")) {
			if (g.members.size() >= MAX_GROUP) break;
			Store.Contact n = ensure(x.getAsJsonObject());
			if (n == null || !g.members.add(n.id)) continue;
			presence(n.id, true, true);
		}
		if (!fresh && g.members.size() == was) return;
		store.dirty = true;
		groups();
		if (fresh) emit("toast", "title", g.name, "text", c.name + " добавил тебя в группу", "peer", gid);
	}

	// ---------- звонки ----------

	private boolean trust(String id) {
		Store.Contact c = store.data.contacts.get(id);
		return c != null && c.direct;
	}

	private void failed(String peer, String why) {
		emit("ended", "why", why, "who", peer, "mine", true);
	}

	/** Позвонить человеку или всей группе. */
	public void dial(String who, boolean video) {
		if (call != null) return;
		boolean helper = who.equals(HELPER);
		Store.Group g = store.data.groups.get(who);
		if (!helper && g == null && !store.data.contacts.containsKey(who)) return;
		if (!helper && !bus.online()) {
			failed(who, "nonet");
			return;
		}
		List<String> to = g == null ? List.of(who) : g.members.stream().filter(i -> !i.equals(me) && reach(i)).limit(MAX_CALL - 1).collect(java.util.stream.Collectors.toList());
		if (!playing || to.isEmpty() || !helper && g == null && !reach(who)) {
			failed(who, "away");
			return;
		}
		Call c = new Call();
		c.id = Keys.hex(Keys.random(12), 12);
		c.main = who;
		c.from = me;
		c.group = g == null ? "" : g.id;
		c.out = c.meIn = true;
		c.video = video;
		c.myVideo = video ? 1 : 0;
		c.eph = Keys.fresh();
		call = c;
		for (String i : to) {
			Peer p = c.peers.computeIfAbsent(i, Peer::new);
			p.mine = true;
		}
		if (!helper) c.peers.values().forEach(this::invite);
		show();
	}

	/** Позвать ещё одного человека в идущий разговор. */
	public void join(String id) {
		Call c = call;
		if (c == null || !c.meIn || c.peers.size() >= MAX_CALL - 1 || c.peers.containsKey(id) || c.peers.containsKey(HELPER) || !reach(id)) return;
		Peer p = new Peer(id);
		p.mine = true;
		JsonObject card = introduce(store.data.contacts.get(id), true);
		for (Peer o : c.peers.values()) to(o.id, "join", "call", c.id, "who", card);
		c.peers.put(id, p);
		invite(p);
		show();
	}

	private void invite(Peer p) {
		Call c = call;
		JsonArray a = new JsonArray();
		for (Peer o : c.peers.values()) if (o != p) a.add(introduce(store.data.contacts.get(o.id), true));
		p.again = System.currentTimeMillis();
		to(p.id, "call", "call", c.id, "video", c.video, "key", b64(c.eph.pub), "direct", trust(p.id), "g", c.group, "people", a);
	}

	private void ring(Store.Contact p, JsonObject o) throws Exception {
		String id = s(o, "call");
		if (!playing || !reach(p.id)) {
			to(p.id, "end", "call", id, "why", "away");
			return;
		}
		if (id.isEmpty() || id.length() > 40 || un64(s(o, "key")).length != 32) return;
		if (call != null) {
			if (call.id.equals(id)) return;
			// позвонили друг другу одновременно: остаётся звонок с меньшим номером
			boolean cross = call.main.equals(p.id) && call.out && call.started == 0 && !call.peers.get(p.id).in && s(o, "g").isEmpty();
			if (cross && id.compareTo(call.id) < 0) call = null;
			else {
				if (cross) return;
				to(p.id, "end", "call", id, "why", "busy");
				log(p.id, false, "missed", z(o, "video"));
				return;
			}
		}
		Call c = new Call();
		c.id = id;
		c.from = p.id;
		c.group = store.data.groups.containsKey(s(o, "g")) ? s(o, "g") : "";
		c.main = c.group.isEmpty() ? p.id : c.group;
		c.video = z(o, "video");
		Peer q = new Peer(p.id);
		q.in = true;
		q.video = c.video ? 1 : 0;
		q.eph = un64(s(o, "key"));
		c.peers.put(p.id, q);
		peerDirect(p, z(o, "direct"));
		for (var x : o.getAsJsonArray("people")) {
			if (c.peers.size() >= MAX_CALL - 1) break;
			Store.Contact n = ensure(x.getAsJsonObject());
			if (n != null) c.peers.computeIfAbsent(n.id, Peer::new);
		}
		call = c;
		to(p.id, "ring", "call", id);
		show();
	}

	public void accept(boolean video) {
		Call c = call;
		if (c == null || c.meIn) return;
		c.meIn = true;
		c.myVideo = video ? 1 : 0;
		c.eph = Keys.fresh();
		for (Peer p : List.copyOf(c.peers.values())) {
			agree(p, false);
			if (p.in && p.eph != null) connect(p);
		}
		show();
	}

	/** «Я на линии, вот мой ключ». */
	private void agree(Peer p, boolean reply) {
		Call c = call;
		p.again = System.currentTimeMillis();
		to(p.id, "accept", "call", c.id, "video", c.myVideo != 0, "muted", c.muted, "key", b64(c.eph.pub), "direct", trust(p.id), "re", reply);
	}

	private void accepted(Store.Contact who, JsonObject o) {
		Call c = call;
		byte[] key = un64(s(o, "key"));
		if (key.length != 32) return;
		Peer p = c.peers.get(who.id);
		if (p == null) {
			if (c.peers.size() >= MAX_CALL - 1) return;
			c.peers.put(who.id, p = new Peer(who.id));
		}
		boolean fresh = !p.in || p.eph == null;
		p.in = true;
		if (p.eph == null) p.eph = key;
		if (fresh) {
			p.video = z(o, "video") ? 1 : 0;
			p.muted = z(o, "muted");
			peerDirect(who, z(o, "direct"));
		}
		if (c.meIn) {
			if (p.link == null) connect(p);
			if (!z(o, "re")) agree(p, true);
		}
		show();
	}

	/** Оба согласились: общий ключ на этот звонок и поиск дороги. */
	private void connect(Peer p) {
		Call c = call;
		if (p.link != null) return;
		p.since = p.again = System.currentTimeMillis();
		try {
			byte[] fixed = store.keys.agree(un64(store.data.contacts.get(p.id).pub));
			byte[] k = Keys.sha(c.eph.agree(p.eph), fixed, Keys.utf(c.id));
			boolean first = me.compareTo(p.id) < 0;
			String a = first ? "one" : "two", b = first ? "two" : "one";
			p.box = ROOT + Keys.hex(Keys.derive(k, "box " + a), 16);
			String far = ROOT + Keys.hex(Keys.derive(k, "box " + b), 16);
			bus.subscribe(p.box);
			media.add(p.id);
			p.link = new Link(Keys.derive(k, a), Keys.derive(k, b), d -> bus.publish(far, d), new Link.Sink() {
				private void run(Runnable r) {
					exec.execute(() -> {
						if (call == c && c.peers.get(p.id) == p) r.run();
					});
				}

				@Override
				public void addresses(List<String> l) {
					run(() -> {
						p.here = l;
						sendAddr(p);
					});
				}

				@Override
				public void mode(int m) {
					run(() -> linked(p, m));
				}

				@Override
				public void voice(int seq, byte[] opus) {
					media.voice(p.id, seq, opus);
				}

				@Override
				public void sound(String s) {
					run(() -> media.sound(p.id, s));
				}

				@Override
				public void frame(byte[] jpeg) {
					run(() -> {
						if (p.video != 0) ui.accept(new Pkt("frame", j("from", p.id), jpeg));
					});
				}
			});
		} catch (Exception e) {
			drop(p, "nolink", true);
			return;
		}
		p.link.peer(p.there);
		if (trust(p.id)) p.link.direct();
		lines();
	}

	private void lines() {
		List<Link> l = new ArrayList<>();
		if (call != null) for (Peer p : call.peers.values()) if (p.link != null) l.add(p.link);
		links = List.copyOf(l);
	}

	private void sendAddr(Peer p) {
		if (p.here.isEmpty()) return;
		JsonArray x = new JsonArray();
		p.here.forEach(x::add);
		to(p.id, "addr", "call", call.id, "a", x);
	}

	private void linked(Peer p, int m) {
		Call c = call;
		p.mode = m;
		p.lostAt = m == 0 ? System.currentTimeMillis() : 0;
		media.slow(p.id, m == 2);
		if (m != 0) p.ok = true;
		if (m != 0 && c.started == 0) {
			c.started = System.currentTimeMillis();
			micOpen = !c.muted;
			media.start();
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
		for (Peer p : c.peers.values()) to(p.id, "state", "call", c.id, "video", video, "muted", muted, "direct", trust(p.id));
		show();
	}

	/** Один человек ушёл из разговора. Когда никого не осталось, звонок заканчивается. */
	private void drop(Peer p, String why, boolean tell) {
		Call c = call;
		if (c.peers.size() == 1) {
			finish(why, tell);
			return;
		}
		if (tell) to(p.id, "end", "call", c.id, "why", why);
		c.peers.remove(p.id);
		free(p);
		lines();
		boolean any = c.peers.values().stream().anyMatch(q -> q.in || c.meIn && q.mine);
		if (!any) finish(c.started != 0 ? "end" : why, true);
		else show();
	}

	private void free(Peer p) {
		if (p.link != null) p.link.close();
		if (p.box != null) bus.unsubscribe(p.box);
		media.remove(p.id);
	}

	private void finish(String why, boolean tell) {
		Call c = call;
		if (c == null) return;
		if (!List.of("end", "declined", "busy", "noanswer", "nolink", "away").contains(why)) why = "end";
		for (Peer p : c.peers.values()) {
			if (tell) to(p.id, "end", "call", c.id, "why", why);
			free(p);
		}
		call = null;
		links = List.of();
		helperLine = micOpen = false;
		synchronized (echo) {
			echo.clear();
		}
		if (c.started != 0) {
			media.stop();
			log(c.main, c.out, "" + (System.currentTimeMillis() - c.started) / 1000, c.video);
		} else if (!c.main.equals(HELPER)) log(c.main, c.out, why.equals("declined") ? "declined" : "missed", c.video);
		emit("ended", "why", why, "who", c.main, "mine", c.out);
		show();
	}

	private void show() {
		Call c = call;
		if (c == null) {
			emit("nocall");
			return;
		}
		JsonArray a = new JsonArray();
		a.add(j("id", me, "name", about.name, "in", c.meIn, "video", c.myVideo, "muted", c.muted, "mode", 1));
		int mode = 3;
		boolean ringing = false, linking = false;
		for (Peer p : c.peers.values()) {
			Store.Contact k = store.data.contacts.get(p.id);
			a.add(j("id", p.id, "name", k == null ? "Проверка связи" : k.name, "in", p.in, "video", p.video, "muted", p.muted, "mode", p.mode, "ok", p.ok));
			if (p.in) mode = Math.min(mode, p.mode);
			ringing |= p.ringing;
			linking |= p.in;
		}
		emit("callstate", "id", c.id, "from", c.from, "main", c.main, "group", c.group, "video", c.video, "started", c.started, "linking", c.meIn && linking && c.started == 0, "ringing", ringing, "mode", mode == 3 ? 0 : mode, "members", a);
	}

	/** Голос с микрофона; один нулевой байт — договорил. Вызывается из потока звука. */
	public void voice(byte[] opus) {
		if (!micOpen) return;
		if (helperLine) synchronized (echo) {
			if (echo.size() < 300) echo.add(new Echo(System.currentTimeMillis() + 1200, echoSeq++, opus));
		}
		else for (Link l : links) l.voice(opus);
	}

	/** Звук игры вокруг меня: собеседник слышит, что происходит. */
	public void sound(String s) {
		if (micOpen && !helperLine) for (Link l : links) l.sound(s);
	}

	/** Кадр с камеры. */
	/** Куда сейчас уходит видео: 1 — есть быстрая связь, 2 — есть медленная, 3 — и та и другая. */
	public int ways() {
		if (helperLine) return 1;
		int r = 0;
		for (Link l : links) r |= l.relayed() ? 2 : 1;
		return r;
	}

	/** big — для быстрой связи, small — для запасного пути; чего-то может не быть. */
	public boolean frame(byte[] big, byte[] small) {
		if (call == null || call.started == 0 || call.myVideo == 0) return false;
		if (helperLine) return big != null && frame(big);
		boolean any = false, busy = bus.busy();
		for (Link l : links) {
			byte[] b = l.relayed() ? busy ? null : small : big;
			if (b != null) any |= l.frame(b);
		}
		return any;
	}

	public boolean frame(byte[] jpeg) {
		if (call == null || call.started == 0 || call.myVideo == 0) return false;
		if (helperLine) {
			ui.accept(new Pkt("frame", j("from", HELPER), jpeg));
			return true;
		}
		boolean any = false;
		for (Link l : links) any |= l.frame(jpeg);
		return any;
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
				if (!v.online && !near(store.data.contacts.get(id)) || now - v.sent <= BEAT) continue;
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
			// вдвоём, разошлись по разным серверам и не сохранены друг у друга: на переход между мирами есть время
			if (call != null && call.peers.size() == 1 && call.group.isEmpty() && !call.main.equals(HELPER)) {
				if (reach(call.peers.keySet().iterator().next())) call.apart = 0;
				else if (call.apart == 0) call.apart = now;
				else if (now - call.apart > 12_000) finish("away", true);
			}
		}
		piece(now);
		Call c = call;
		if (c == null) return;
		if (c.main.equals(HELPER)) {
			Peer h = c.peers.get(HELPER);
			if (c.started == 0 && now - c.at > 2500) {
				h.in = helperLine = true;
				h.video = c.myVideo == 0 ? 0 : 1;
				media.add(HELPER);
				linked(h, 1);
			}
			if (c.started != 0 && (h.video != 0) != (c.myVideo != 0)) {
				h.video = c.myVideo == 0 ? 0 : 1;
				show();
			}
			while (true) {
				Echo e;
				synchronized (echo) {
					e = echo.peek();
					if (e == null || e.at > now) break;
					echo.poll();
				}
				media.voice(HELPER, e.seq, e.data);
			}
			return;
		}
		if (!c.meIn) {
			if (now - c.at > RING + 5000) finish("noanswer", true);
			return;
		}
		for (Peer p : List.copyOf(c.peers.values())) {
			if (call != c) return;
			if (!p.in) {
				// записка о звонке могла потеряться
				if (p.mine && now - p.at > RING) drop(p, "noanswer", true);
				else if (!p.mine && now - p.at > RING + 15_000) drop(p, "noanswer", false);
				else if (p.mine && !p.ringing && now - p.again > 4000) invite(p);
				else if (!p.mine && now - p.again > 4000) agree(p, false);
				continue;
			}
			// повторять ключ и адреса, пока не соединимся напрямую
			if (p.mode != 1 && now - p.since < 30_000 && now - p.again > 2000) {
				if (!p.ok) agree(p, false);
				p.again = now;
				sendAddr(p);
			}
			if (!p.ok && now - p.since > 25_000 || p.lostAt != 0 && p.ok && now - p.lostAt > 20_000) drop(p, "nolink", true);
		}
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
