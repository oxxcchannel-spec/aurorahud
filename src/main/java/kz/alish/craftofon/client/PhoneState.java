package kz.alish.craftofon.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kz.alish.craftofon.Pkt;
import kz.alish.craftofon.net.PhoneNet;
import kz.alish.craftofon.voice.Voice;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static kz.alish.craftofon.Pkt.l;
import static kz.alish.craftofon.Pkt.s;
import static kz.alish.craftofon.Pkt.z;

/** Всё, что телефон показывает: контакты, переписка, текущий звонок. */
public final class PhoneState {
	public static final String HELPER = PhoneNet.HELPER;

	public record Msg(long id, String from, long time, String type, String text) {
	}

	public static final class Chat {
		public final List<Msg> msgs = new ArrayList<>();
		public final Set<Long> ok = new HashSet<>();
		public long myRead, peerRead;
	}

	public static final class Contact {
		public String id, name, uuid, tex, sig;
		public int best;
		/** online — можно позвонить; here — на одном сервере со мной; saved — в моей книжке, theirs — я в его; direct — я разрешил прямую связь; twin — под этим ником есть и другой телефон. */
		public boolean online, here, saved, theirs, direct, peerDirect, twin;
	}

	/** Просьба сохранить в книжку. */
	public record Request(String pub, String id, String name) {
	}

	public static final class Member {
		public String id, name;
		public boolean in, muted;
		/** 1 — напрямую, 2 — запасной путь, 0 — ещё нет связи. */
		public int mode;
		/** 0 — без видео, 1 — лицо, 2 — то, что видит игрок. */
		public int video;
	}

	public static final class Call {
		/** main — чей это звонок: человек или группа. */
		public String id, from, main, group;
		public boolean video, linking, ringing;
		/** Когда начался разговор, 0 — ещё звонит. */
		public long started;
		/** 1 — напрямую, 2 — запасной путь, 0 — связи нет. */
		public int mode;
		public final List<Member> members = new ArrayList<>();
	}

	public static final Map<String, Contact> CONTACTS = new LinkedHashMap<>();
	/** Группа: общий чат и общий звонок. */
	public record Group(String id, String name, List<String> members) {
	}

	public static final Map<String, Group> GROUPS = new LinkedHashMap<>();
	public static final Map<String, Chat> CHATS = new HashMap<>();
	public static final List<Request> REQUESTS = new ArrayList<>();
	public static final List<String> ASKS = new ArrayList<>();
	private static final Set<Long> ASKED = new HashSet<>();
	public static Call call;
	/** Чем закончился последний звонок и когда. */
	public static String endText = "", endName = "", endId = "";
	public static long endAt;
	public static boolean online, clockWrong;
	public static int frames;

	/** Заблокированный человек. */
	public record Blocked(String pub, Contact c) {
	}

	public static final List<Blocked> BLOCKED = new ArrayList<>();

	public record Toast(String peer, String title, String text, long at) {
	}

	public static Toast toast;

	/** Метка на координатах из сообщения. */
	public record Mark(String who, int x, int y, int z, String world) {
	}

	public static Mark mark;

	/** Поставить метку или убрать, если она уже стоит. */
	public static void mark(String who, String text) {
		String[] a = text.split(" ");
		try {
			Mark m = new Mark(who, Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]), a[3]);
			mark = m.equals(mark) ? null : m;
		} catch (RuntimeException e) {
			mark = null;
		}
	}

	private PhoneState() {
	}

	public static String me() {
		return PhoneClient.net == null ? "" : PhoneClient.net.me;
	}

	public static PhoneNet net() {
		return PhoneClient.net;
	}

	// ---------- звонок ----------

	public static Member mine() {
		return call == null ? null : call.members.getFirst();
	}

	public static Member other() {
		if (call == null) return null;
		Member r = null;
		for (Member m : others()) {
			if (r == null || m.in && !r.in) r = m;
			if (Voice.talking(m.id)) return m;
		}
		return r;
	}

	public static List<Member> others() {
		return call == null ? List.of() : call.members.subList(1, call.members.size());
	}

	public static boolean ringing() {
		return call != null && !mine().in;
	}

	public static boolean dialing() {
		return call != null && mine().in && call.started == 0 && !call.linking;
	}

	public static boolean talking() {
		return call != null && call.started != 0;
	}

	/** Какую картинку сейчас отправлять: 0 — никакую, 1 — лицо, 2 — вид из глаз. */
	public static int streaming() {
		return talking() ? mine().video : 0;
	}

	public static void dial(String to, boolean video) {
		endAt = 0;
		net().dial(to, video);
	}

	public static void accept(boolean video) {
		if (ringing()) net().accept(video);
	}

	public static void hangup() {
		if (call != null) net().hangup();
	}

	public static void state(int video, boolean muted) {
		net().state(video, muted);
	}

	/** Есть ли те, с кем связь медленная. */
	public static boolean slow() {
		return talking() && others().stream().anyMatch(m -> m.mode == 2 && CONTACTS.containsKey(m.id));
	}

	/** Согласился ли я на быструю связь со всеми в разговоре. */
	public static boolean agreed() {
		return others().stream().allMatch(m -> !CONTACTS.containsKey(m.id) || CONTACTS.get(m.id).direct);
	}

	public static void fast() {
		for (Member m : List.copyOf(others())) if (CONTACTS.containsKey(m.id) && !CONTACTS.get(m.id).direct) net().direct(m.id, true);
	}

	public static String title() {
		if (call == null) return "";
		if (!call.group.isEmpty()) return nameOf(call.group);
		if (others().size() <= 1) return nameOf(call.main);
		return String.join(", ", others().stream().map(m -> nameOf(m.id)).toList());
	}

	public static String status() {
		if (call == null) return "";
		if (ringing()) return call.video ? "Видеозвонок" : "Звонит тебе";
		if (call.linking) return "Соединяю…";
		if (call.started == 0) return "Звоню…";
		if (call.mode == 0) return "Восстанавливаю связь…";
		long s = (System.currentTimeMillis() - call.started) / 1000;
		return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
	}

	/** Предупреждение, если со звуком или связью что-то не так. */
	public static String warning() {
		if (!talking()) return null;
		if (Voice.micError != null) return Voice.micError;
		if (Voice.outError != null) return Voice.outError;
		return null;
	}

	// ---------- переписка ----------

	public static String nameOf(String id) {
		if (id.equals(me())) return "Ты";
		if (GROUPS.containsKey(id)) return GROUPS.get(id).name;
		Contact c = CONTACTS.get(id);
		return c == null ? "?" : c.name;
	}

	public static int unread(String peer) {
		Chat c = CHATS.get(peer);
		if (c == null) return 0;
		String me = me();
		int n = 0;
		for (int i = c.msgs.size() - 1; i >= 0 && c.msgs.get(i).id > c.myRead; i--) if (!c.msgs.get(i).from.equals(me)) n++;
		return n;
	}

	public static int unreadAll() {
		int n = 0;
		for (String k : CHATS.keySet()) n += unread(k);
		return n;
	}

	public static void markRead(String peer) {
		Chat c = CHATS.get(peer);
		if (c == null || c.msgs.isEmpty() || unread(peer) == 0) return;
		c.myRead = c.msgs.getLast().id;
		net().markRead(peer, c.myRead);
	}

	/** Книжка: сначала все с модом на этом сервере, потом сохранённые с других, тестовый — последним. */
	public static List<Contact> contacts() {
		List<Contact> l = new ArrayList<>(CONTACTS.values());
		l.removeIf(c -> !c.here && !c.saved);
		l.sort(Comparator.comparing((Contact c) -> c.id.equals(HELPER)).thenComparing(c -> !c.here).thenComparing(c -> !c.online).thenComparing(c -> c.name.toLowerCase()));
		return l;
	}

	public static List<String> chats() {
		List<String> l = new ArrayList<>(CHATS.keySet());
		l.removeIf(k -> GROUPS.containsKey(k) || !CONTACTS.containsKey(k) || CHATS.get(k).msgs.isEmpty());
		l.addAll(GROUPS.keySet());
		l.sort(Comparator.comparingLong(k -> CHATS.get(k) == null || CHATS.get(k).msgs.isEmpty() ? 0 : -CHATS.get(k).msgs.getLast().time));
		return l;
	}

	public static Cam.Tex photo(long id) {
		Cam.Tex t = Cam.get("photo" + id);
		if (t == null && ASKED.add(id)) net().loadPhoto(id);
		return t;
	}

	/** Строка о звонке: «Пропущенный звонок», «Видеозвонок, 2:15». */
	public static String callText(Msg m) {
		boolean v = m.text.endsWith(" video"), out = m.from.equals(me());
		String t = v ? m.text.substring(0, m.text.length() - 6) : m.text;
		if (t.equals("missed")) return out ? "Нет ответа" : v ? "Пропущенный видеозвонок" : "Пропущенный звонок";
		if (t.equals("declined")) return out ? "Звонок отклонён" : "Ты отклонил звонок";
		try {
			long s = Long.parseLong(t);
			return (v ? "Видеозвонок, " : "Звонок, ") + s / 60 + ":" + String.format("%02d", s % 60);
		} catch (NumberFormatException e) {
			return "Звонок";
		}
	}

	public static String preview(Msg m) {
		return switch (m.type) {
			case "photo" -> "Фото";
			case "clip" -> "Кружок, 0:" + String.format("%02d", Integer.parseInt(m.text));
			case "voice" -> "Голосовое, 0:" + String.format("%02d", Integer.parseInt(m.text));
			case "server" -> "Зовёт на сервер";
			case "place" -> "Местоположение";
			case "call" -> callText(m);
			default -> m.text;
		};
	}

	// ---------- события связи ----------

	private static Msg msg(JsonObject o) {
		return new Msg(l(o, "id"), s(o, "from"), l(o, "time"), s(o, "type"), s(o, "text"));
	}

	private static void contact(JsonObject o) {
		Contact c = CONTACTS.computeIfAbsent(s(o, "id"), k -> new Contact());
		c.id = s(o, "id");
		c.name = s(o, "name");
		c.uuid = s(o, "uuid");
		c.tex = s(o, "tex");
		c.sig = s(o, "sig");
		c.online = z(o, "online");
		c.here = z(o, "here");
		c.best = (int) l(o, "best");
		c.saved = z(o, "saved");
		c.theirs = z(o, "theirs");
		c.direct = z(o, "direct");
		c.peerDirect = z(o, "peerDirect");
		c.twin = z(o, "twin");
	}

	static void toast(String peer, String title, String text, boolean sound) {
		toast = new Toast(peer, title, text, System.currentTimeMillis());
		if (sound && !Cfg.get().silent) Snd.play("message", Cfg.get().ringVolume);
	}

	public static void on(Pkt p) {
		JsonObject o = p.o();
		switch (p.op()) {
			case "reset" -> {
				CONTACTS.clear();
				CHATS.clear();
				ASKED.clear();
			}
			case "people" -> {
				CONTACTS.clear();
				REQUESTS.clear();
				ASKS.clear();
				for (JsonElement e : o.getAsJsonArray("contacts")) contact(e.getAsJsonObject());
				for (JsonElement e : o.getAsJsonArray("requests")) REQUESTS.add(new Request(s(e.getAsJsonObject(), "pub"), s(e.getAsJsonObject(), "id"), s(e.getAsJsonObject(), "name")));
				for (JsonElement e : o.getAsJsonArray("asks")) ASKS.add(s(e.getAsJsonObject(), "to"));
				BLOCKED.clear();
				for (JsonElement e : o.getAsJsonArray("blocked")) {
					JsonObject x = e.getAsJsonObject();
					Contact c = new Contact();
					c.id = s(x, "id");
					c.name = s(x, "name");
					c.uuid = s(x, "uuid");
					c.tex = s(x, "tex");
					c.sig = s(x, "sig");
					BLOCKED.add(new Blocked(s(x, "pub"), c));
				}
			}
			case "contact" -> contact(o.getAsJsonObject("c"));
			case "groups" -> {
				GROUPS.clear();
				for (JsonElement e : o.getAsJsonArray("l")) {
					JsonObject x = e.getAsJsonObject();
					List<String> m = new ArrayList<>();
					x.getAsJsonArray("members").forEach(i -> m.add(i.getAsString()));
					GROUPS.put(s(x, "id"), new Group(s(x, "id"), s(x, "name"), m));
				}
			}
			case "net" -> online = z(o, "online");
			case "hold" -> Holding.set(s(o, "name"), (int) l(o, "v"));
			case "clock" -> clockWrong = true;
			case "chat" -> {
				Chat c = CHATS.computeIfAbsent(s(o, "peer"), k -> new Chat());
				c.msgs.clear();
				for (JsonElement e : o.getAsJsonArray("msgs")) {
					Msg m = msg(e.getAsJsonObject());
					c.msgs.add(m);
					if (z(e.getAsJsonObject(), "ok")) c.ok.add(m.id);
				}
				c.myRead = l(o, "myRead");
				c.peerRead = l(o, "peerRead");
			}
			case "msg" -> incoming(o);
			case "ack" -> {
				Chat c = CHATS.get(s(o, "peer"));
				if (c != null) c.ok.add(l(o, "id"));
			}
			case "read" -> {
				Chat c = CHATS.get(s(o, "peer"));
				if (c != null) c.peerRead = Math.max(c.peerRead, l(o, "id"));
			}
			case "play" -> Games.on(s(o, "from"), s(o, "a"), s(o, "id"), s(o, "m"));
			case "photo" -> Cam.show("photo" + l(o, "id"), p.data());
			case "note" -> toast(null, "Телефон", s(o, "text"), false);
			case "toast" -> toast(o.has("peer") ? s(o, "peer") : null, s(o, "title"), s(o, "text"), true);
			case "callstate" -> callState(o);
			case "nocall" -> {
				if (call == null) return;
				call = null;
				Snd.loop(null, 0);
			}
			case "ended" -> ended(s(o, "why"), s(o, "who"), z(o, "mine"));
			case "frame" -> {
				frames++;
				if (call != null) Cam.show("frame" + s(o, "from"), p.data());
			}
			default -> {
			}
		}
	}

	private static void incoming(JsonObject o) {
		String peer = s(o, "peer");
		Msg m = msg(o);
		Chat c = CHATS.computeIfAbsent(peer, k -> new Chat());
		c.msgs.add(m);
		if (z(o, "ok")) c.ok.add(m.id);
		while (c.msgs.size() > 300) c.msgs.removeFirst();
		if (m.from.equals(me())) {
			c.myRead = m.id;
			return;
		}
		if (Minecraft.getInstance().gui.screen() instanceof PhoneScreen ps && ps.watching(peer)) {
			markRead(peer);
			Snd.play("message", 0.35f * Cfg.get().ringVolume);
			return;
		}
		if (m.type.equals("call") && !m.text.startsWith("missed")) {
			markRead(peer);
			return;
		}
		toast(peer, nameOf(peer), (GROUPS.containsKey(peer) ? nameOf(m.from) + ": " : "") + preview(m), true);
	}

	private static void callState(JsonObject o) {
		boolean wasTalking = talking();
		Call c = new Call();
		c.id = s(o, "id");
		c.from = s(o, "from");
		c.main = s(o, "main");
		c.group = s(o, "group");
		c.video = z(o, "video");
		c.started = l(o, "started");
		c.linking = z(o, "linking");
		c.ringing = z(o, "ringing");
		c.mode = (int) l(o, "mode");
		for (JsonElement e : o.getAsJsonArray("members")) {
			JsonObject x = e.getAsJsonObject();
			Member m = new Member();
			m.id = s(x, "id");
			m.name = s(x, "name");
			m.in = z(x, "in");
			m.muted = z(x, "muted");
			m.video = (int) l(x, "video");
			m.mode = (int) l(x, "mode");
			if (m.video == 0) Cam.drop("frame" + m.id);
			c.members.add(m);
		}
		call = c;
		endAt = 0;
		if (!wasTalking && talking()) Snd.play("connect", 0.7f);
	}

	private static void ended(String why, String who, boolean mine) {
		endName = nameOf(who);
		endId = who;
		endText = switch (why) {
			case "busy" -> "Занято";
			case "nonet" -> "Нет интернета";
			case "away" -> GROUPS.containsKey(who) ? "Сейчас никого нет в сети" : "Не в сети";
			case "noanswer" -> mine ? "Нет ответа" : "Пропущенный звонок";
			case "nolink" -> "Не получилось соединиться";
			case "declined" -> "Звонок отклонён";
			default -> "Звонок завершён";
		};
		endAt = System.currentTimeMillis();
		boolean bad = why.equals("busy") || why.equals("nonet") || why.equals("away") || why.equals("nolink") || why.equals("declined") && mine;
		call = null;
		Cam.drop("frame");
		Snd.loop(null, 0);
		Snd.play(bad ? "busy" : "hangup", 0.7f);
	}

	/** Раз в такт: какой звук должен звучать сейчас. */
	public static void tick() {
		Cfg c = Cfg.get();
		if (ringing()) Snd.loop(c.silent ? null : "ring" + (c.ringtone + 1), c.ringVolume);
		else if (dialing()) Snd.loop("dial", 0.6f);
		else if (!PhoneScreen.previewing()) Snd.loop(null, 0);
		Snd.tick();
		Holding.tick();
		Games.tick();
		ClipRec.tick();
		Fx.tick(Cam.mode());
	}
}
