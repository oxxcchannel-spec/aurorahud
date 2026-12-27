package kz.alish.auroraphone.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import kz.alish.auroraphone.Look;
import kz.alish.auroraphone.Pkt;
import kz.alish.auroraphone.server.PhoneServer;
import kz.alish.auroraphone.voice.VoiceBridge;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static kz.alish.auroraphone.Pkt.j;
import static kz.alish.auroraphone.Pkt.l;
import static kz.alish.auroraphone.Pkt.s;
import static kz.alish.auroraphone.Pkt.z;

/** Всё, что телефон знает: контакты, переписка, текущий звонок. */
public final class PhoneState {
	public static final String ALL = PhoneServer.ALL, HELPER = PhoneServer.HELPER.toString();

	public record Msg(long id, String from, long time, String type, String text) {
	}

	public static final class Chat {
		public final List<Msg> msgs = new ArrayList<>();
		public long myRead, peerRead;
	}

	public static final class Contact {
		public String id, name;
		public boolean online;
	}

	public static final class Member {
		public UUID id;
		public String name;
		public boolean in, muted, speaker;
		public int video, mic;
	}

	public static final class Call {
		public String id;
		public UUID from;
		public boolean video;
		/** Когда начался разговор по часам этого компьютера, 0 — ещё звонит. */
		public long started;
		public final List<Member> members = new ArrayList<>();
	}

	/** Полученная внешность собеседника со сглаживанием. */
	public static final class Seen {
		public Look last;
		public List<net.minecraft.world.item.ItemStack> items = List.of();
		public float yaw, pitch;
		public long swing;
	}

	public static final Map<String, Contact> CONTACTS = new LinkedHashMap<>();
	public static final Map<String, Chat> CHATS = new HashMap<>();
	public static final Map<UUID, Seen> LOOKS = new HashMap<>();
	private static final Set<Long> ASKED = new HashSet<>();
	public static Call call;
	/** Чем закончился последний звонок и когда. */
	public static String endText = "", endName = "";
	public static long endAt;
	public static boolean serverHas, serverVoice;
	public static int frames;

	public record Toast(String peer, String title, String text, long at) {
	}

	public static Toast toast;

	private PhoneState() {
	}

	public static UUID me() {
		return Minecraft.getInstance().player == null ? new UUID(0, 0) : Minecraft.getInstance().player.getUUID();
	}

	public static void reset() {
		CONTACTS.clear();
		CHATS.clear();
		LOOKS.clear();
		ASKED.clear();
		call = null;
		toast = null;
		endAt = 0;
		serverHas = false;
		Cam.drop("");
		VoiceBridge.phoneChannels = Set.of();
	}

	public static boolean canSend() {
		return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(Pkt.TYPE);
	}

	private static void send(Pkt p) {
		if (canSend()) ClientPlayNetworking.send(p);
	}

	public static void act(String op, Object... kv) {
		send(new Pkt(op, j(kv)));
	}

	public static void sendFrame(byte[] b) {
		if (streaming()) send(new Pkt("frame", new JsonObject(), b));
	}

	public static void sendPhoto(String peer, byte[] b) {
		send(new Pkt("photo", j("peer", peer), b));
		Snd.play("sent", 0.6f);
	}

	public static void applyVoice() {
		Cfg c = Cfg.get();
		VoiceBridge.phoneEffect = c.phoneEffect;
		VoiceBridge.phoneVolume = c.voiceVolume;
	}

	// ---------- звонок ----------

	public static Member mine() {
		if (call == null) return null;
		UUID me = me();
		for (Member m : call.members) if (m.id.equals(me)) return m;
		return null;
	}

	public static boolean ringing() {
		Member m = mine();
		return m != null && !m.in;
	}

	public static boolean dialing() {
		Member m = mine();
		return m != null && m.in && call.started == 0;
	}

	public static boolean talking() {
		return call != null && call.started != 0 && mine() != null && mine().in;
	}

	/** Нужно ли сейчас отправлять картинку с основной камеры. */
	public static boolean streaming() {
		return talking() && mine().video == 2;
	}

	public static List<Member> others() {
		List<Member> r = new ArrayList<>();
		if (call == null) return r;
		UUID me = me();
		for (Member m : call.members) if (!m.id.equals(me)) r.add(m);
		return r;
	}

	public static void dial(String to, boolean video) {
		endAt = 0;
		act("call", "to", to, "video", video);
	}

	public static void accept(boolean video) {
		if (ringing()) act("accept", "video", video);
	}

	public static void hangup() {
		if (call != null) act("hangup");
	}

	public static void state(int video, boolean muted, boolean speaker) {
		Member m = mine();
		if (m == null) return;
		m.video = video;
		m.muted = muted;
		m.speaker = speaker;
		act("state", "video", video, "muted", muted, "speaker", speaker);
	}

	public static String title() {
		List<Member> o = others();
		if (o.isEmpty()) return "";
		if (ringing()) return nameOf(call.from.toString());
		return o.size() == 1 ? o.getFirst().name : o.getFirst().name + " и ещё " + (o.size() - 1);
	}

	public static String status() {
		if (call == null) return "";
		if (ringing()) return call.video ? "Входящий видеозвонок" : "Входящий звонок";
		if (call.started == 0) return "Звоню…";
		long s = (System.currentTimeMillis() - call.started) / 1000;
		return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
	}

	/** Предупреждение про голос, если собеседников не будет слышно. */
	public static String voiceWarning() {
		if (call == null) return null;
		if (!serverVoice) return "Нет Simple Voice Chat — без голоса";
		Member m = mine();
		if (m != null && m.mic == 1) return "Твой голосовой чат не подключён";
		if (m != null && m.mic == 2) return "Твой голосовой чат выключен";
		for (Member o : others()) if (o.in && o.mic == 1) return o.name + ": нет голосового чата";
		return null;
	}

	// ---------- переписка ----------

	public static String nameOf(String id) {
		if (id.equals(ALL)) return "Общий чат";
		if (id.equals(me().toString())) return "Ты";
		Contact c = CONTACTS.get(id);
		return c == null ? "?" : c.name;
	}

	public static int unread(String peer) {
		Chat c = CHATS.get(peer);
		if (c == null) return 0;
		String me = me().toString();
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
		act("read", "peer", peer, "id", c.myRead);
	}

	/** Контакты: сначала с кем говорили недавно, потом кто в сети, потом остальные. */
	public static List<Contact> contacts() {
		List<Contact> l = new ArrayList<>(CONTACTS.values());
		l.sort(Comparator.comparing((Contact c) -> !c.online).thenComparing(c -> c.id.equals(HELPER)).thenComparing(c -> c.name.toLowerCase()));
		return l;
	}

	public static List<String> chats() {
		List<String> l = new ArrayList<>(CHATS.keySet());
		if (!l.contains(ALL)) l.add(ALL);
		l.removeIf(k -> !k.equals(ALL) && !CONTACTS.containsKey(k));
		l.sort(Comparator.comparingLong(k -> CHATS.get(k) == null || CHATS.get(k).msgs.isEmpty() ? 0 : -CHATS.get(k).msgs.getLast().time));
		return l;
	}

	public static Cam.Tex photo(long id) {
		Cam.Tex t = Cam.get("photo" + id);
		if (t == null && ASKED.add(id)) act("getphoto", "id", id);
		return t;
	}

	/** Строка о звонке: «Пропущенный звонок», «Видеозвонок, 2:15». */
	public static String callText(Msg m) {
		boolean v = m.text.endsWith(" video"), out = m.from.equals(me().toString());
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
			case "place" -> "Местоположение";
			case "call" -> callText(m);
			default -> m.text;
		};
	}

	// ---------- пакеты с сервера ----------

	private static Msg msg(JsonObject o) {
		return new Msg(l(o, "id"), s(o, "from"), l(o, "time"), s(o, "type"), s(o, "text"));
	}

	private static void contact(JsonObject o) {
		Contact c = CONTACTS.computeIfAbsent(s(o, "id"), k -> new Contact());
		c.id = s(o, "id");
		c.name = s(o, "name");
		c.online = z(o, "online");
	}

	public static void on(Pkt p) {
		JsonObject o = p.o();
		switch (p.op()) {
			case "sync" -> {
				CONTACTS.clear();
				CHATS.clear();
				for (JsonElement e : o.getAsJsonArray("contacts")) contact(e.getAsJsonObject());
				serverHas = true;
				serverVoice = z(o, "voice");
				act("silent", "on", Cfg.get().silent);
			}
			case "contact" -> contact(o);
			case "chat" -> {
				Chat c = CHATS.computeIfAbsent(s(o, "peer"), k -> new Chat());
				if (z(o, "first")) c.msgs.clear();
				for (JsonElement e : o.getAsJsonArray("msgs")) c.msgs.add(msg(e.getAsJsonObject()));
				c.myRead = l(o, "myRead");
				c.peerRead = l(o, "peerRead");
			}
			case "msg" -> incoming(o);
			case "read" -> {
				Chat c = CHATS.get(s(o, "peer"));
				if (c != null) c.peerRead = Math.max(c.peerRead, l(o, "id"));
			}
			case "photo" -> {
				if (p.data().length > 0) Cam.show("photo" + l(o, "id"), p.data());
			}
			case "note" -> toast = new Toast(null, "Телефон", s(o, "text"), System.currentTimeMillis());
			case "callstate" -> callState(o);
			case "ended" -> ended(s(o, "why"), s(o, "who"));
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
		while (c.msgs.size() > 300) c.msgs.removeFirst();
		if (m.from.equals(me().toString())) {
			c.myRead = m.id;
			return;
		}
		if (Minecraft.getInstance().screen instanceof PhoneScreen ps && ps.watching(peer)) {
			markRead(peer);
			Snd.play("message", 0.35f * Cfg.get().ringVolume);
			return;
		}
		boolean quiet = m.type.equals("call") && !m.text.startsWith("missed");
		if (quiet) {
			markRead(peer);
			return;
		}
		toast = new Toast(peer, peer.equals(ALL) ? nameOf(m.from) + " · общий чат" : nameOf(peer), preview(m), System.currentTimeMillis());
		if (!Cfg.get().silent) Snd.play("message", Cfg.get().ringVolume);
	}

	private static void callState(JsonObject o) {
		boolean wasTalking = talking();
		Call c = new Call();
		c.id = s(o, "id");
		c.from = UUID.fromString(s(o, "from"));
		c.video = z(o, "video");
		long secs = l(o, "secs");
		c.started = secs < 0 ? 0 : call != null && call.id.equals(c.id) && call.started != 0 ? call.started : System.currentTimeMillis() - secs * 1000;
		Set<UUID> ch = new HashSet<>();
		for (JsonElement e : o.getAsJsonArray("members")) {
			JsonObject x = e.getAsJsonObject();
			Member m = new Member();
			m.id = UUID.fromString(s(x, "id"));
			m.name = s(x, "name");
			m.in = z(x, "in");
			m.muted = z(x, "muted");
			m.speaker = z(x, "speaker");
			m.video = (int) l(x, "video");
			m.mic = (int) l(x, "mic");
			if (m.video != 2) Cam.drop("frame" + m.id);
			c.members.add(m);
			ch.add(VoiceBridge.channel(m.id));
		}
		VoiceBridge.phoneChannels = Set.copyOf(ch);
		call = c;
		endAt = 0;
		if (!wasTalking && talking()) Snd.play("connect", 0.7f);
	}

	private static void ended(String why, String who) {
		boolean mineFrom = who.equals(me().toString());
		endName = call != null ? title() : nameOf(who);
		if (call == null) endName = nameOf(who);
		endText = switch (why) {
			case "busy" -> "Занято";
			case "offline" -> "Абонент не в сети";
			case "nophone" -> "У игрока нет этого мода";
			case "noanswer" -> mineFrom ? "Нет ответа" : "Пропущенный звонок";
			case "declined" -> mineFrom ? "Звонок отклонён" : "Звонок отклонён";
			default -> "Звонок завершён";
		};
		endAt = System.currentTimeMillis();
		boolean bad = why.equals("busy") || why.equals("offline") || why.equals("nophone") || why.equals("declined") && mineFrom;
		call = null;
		LOOKS.clear();
		Cam.drop("frame");
		VoiceBridge.phoneChannels = Set.of();
		VoiceBridge.HEARD.clear();
		Snd.loop(null, 0);
		Snd.play(bad ? "busy" : "hangup", 0.7f);
	}

	public static void on(Look k) {
		Seen s = LOOKS.computeIfAbsent(k.who(), u -> new Seen());
		if ((k.flags() & Look.ITEMS) != 0) s.items = k.items();
		if ((k.flags() & Look.SWING) != 0 && System.currentTimeMillis() - s.swing > 280) s.swing = System.currentTimeMillis();
		s.last = k;
	}

	/** Раз в такт: какой звук должен звучать сейчас. */
	public static void tick() {
		Cfg c = Cfg.get();
		if (ringing()) Snd.loop(c.silent ? null : "ring" + (c.ringtone + 1), c.ringVolume);
		else if (dialing()) Snd.loop("dial", 0.6f);
		else if (!PhoneScreen.previewing()) Snd.loop(null, 0);
	}
}
