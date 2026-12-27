package kz.alish.auroraphone.server;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import kz.alish.auroraphone.AuroraPhone;
import kz.alish.auroraphone.Look;
import kz.alish.auroraphone.Pkt;
import kz.alish.auroraphone.voice.VoiceBridge;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static kz.alish.auroraphone.Pkt.j;
import static kz.alish.auroraphone.Pkt.l;
import static kz.alish.auroraphone.Pkt.s;
import static kz.alish.auroraphone.Pkt.z;

/** «Телефонная станция» мира: абоненты, переписка, звонки. Всё выполняется в потоке сервера. */
public final class PhoneServer {
	/** Тестовый абонент: сам берёт трубку, повторяет голос и видео — проверить телефон можно в одиночку. */
	public static final UUID HELPER = UUID.nameUUIDFromBytes("auroraphone:helper".getBytes(java.nio.charset.StandardCharsets.UTF_8));
	private static final String HELPER_NAME = "Проверка связи";
	/** Общий чат всех игроков мира. */
	public static final String ALL = "all";
	private static final int RING_TICKS = 40 * 20, NEAR = 16;
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

	/** Для проверок: «второй игрок» без настоящего подключения. */
	public static final Map<UUID, java.util.function.Consumer<Pkt>> TAPS = new java.util.concurrent.ConcurrentHashMap<>();
	private static PhoneServer current;
	private final MinecraftServer srv;
	private final Store store;
	private final Map<UUID, Call> calls = new HashMap<>();
	private final Set<UUID> silent = new HashSet<>();
	private final Map<UUID, List<ItemStack>> sentItems = new HashMap<>();
	private final Map<UUID, Limit> limits = new HashMap<>();
	private int tick;

	private static final class Limit {
		double msg = 8, frame = 15;
		long at = System.nanoTime();

		boolean take(boolean f) {
			long n = System.nanoTime();
			double dt = (n - at) / 1e9;
			at = n;
			msg = Math.min(8, msg + dt * 2);
			frame = Math.min(15, frame + dt * 15);
			if (f) {
				if (frame < 1) return false;
				frame--;
			} else {
				if (msg < 1) return false;
				msg--;
			}
			return true;
		}
	}

	private PhoneServer(MinecraftServer srv) {
		this.srv = srv;
		this.store = new Store(srv.getWorldPath(LevelResource.ROOT).resolve("auroraphone"));
	}

	public static void start(MinecraftServer s) {
		current = new PhoneServer(s);
	}

	public static void stop(MinecraftServer s) {
		if (current == null) return;
		for (Call c : new HashSet<>(current.calls.values())) current.end(c, "end");
		current.store.save();
		VoiceBridge.ROUTES.clear();
		current = null;
	}

	public static PhoneServer of(MinecraftServer s) {
		return current != null && current.srv == s ? current : null;
	}

	// ---------- отправка ----------

	private ServerPlayer player(UUID u) {
		return srv.getPlayerList().getPlayer(u);
	}

	private void send(UUID to, Pkt p) {
		var tap = TAPS.get(to);
		if (tap != null) {
			tap.accept(p);
			return;
		}
		ServerPlayer pl = player(to);
		if (pl != null && ServerPlayNetworking.canSend(pl, Pkt.TYPE)) ServerPlayNetworking.send(pl, p);
	}

	private boolean hasPhone(UUID u) {
		if (u.equals(HELPER) || TAPS.containsKey(u)) return true;
		ServerPlayer p = player(u);
		return p != null && ServerPlayNetworking.canSend(p, Pkt.TYPE);
	}

	private String name(UUID u) {
		return u.equals(HELPER) ? HELPER_NAME : store.data.names.getOrDefault(u.toString(), "?");
	}

	// ---------- вход и выход ----------

	public void joined(ServerPlayer p) {
		String id = p.getUUID().toString(), n = p.getGameProfile().name();
		if (!n.equals(store.data.names.put(id, n))) store.dirty = true;
		if (hasPhone(p.getUUID())) sync(p.getUUID());
		for (ServerPlayer o : srv.getPlayerList().getPlayers())
			if (o != p) send(o.getUUID(), new Pkt("contact", contact(p.getUUID(), true)));
	}

	public void left(UUID u) {
		Call c = calls.get(u);
		if (c != null) leave(c, u, "end");
		silent.remove(u);
		limits.remove(u);
		sentItems.remove(u);
		VoiceBridge.ROUTES.remove(u);
		for (ServerPlayer o : srv.getPlayerList().getPlayers())
			if (!o.getUUID().equals(u)) send(o.getUUID(), new Pkt("contact", contact(u, false)));
	}

	private JsonObject contact(UUID u, boolean online) {
		return j("id", u, "name", name(u), "online", online);
	}

	private static String chatKey(UUID me, String peer) {
		if (peer.equals(ALL)) return ALL;
		String a = me.toString(), b = UUID.fromString(peer).toString();
		return a.compareTo(b) < 0 ? a + "_" + b : b + "_" + a;
	}

	private void sync(UUID me) {
		JsonArray cs = new JsonArray();
		cs.add(contact(HELPER, true));
		for (String k : store.data.names.keySet()) {
			UUID u = UUID.fromString(k);
			if (!u.equals(me)) cs.add(contact(u, player(u) != null));
		}
		send(me, new Pkt("sync", j("contacts", cs, "voice", VoiceBridge.status != null)));
		for (Map.Entry<String, Store.Chat> e : store.data.chats.entrySet()) {
			String peer = peerOf(e.getKey(), me);
			if (peer == null) continue;
			// по частям, чтобы большая история не упёрлась в размер пакета
			List<Store.Msg> ms = e.getValue().msgs;
			ms = ms.subList(Math.max(0, ms.size() - 100), ms.size());
			for (int i = 0; i < ms.size() || i == 0; i += 50) {
				JsonArray a = new JsonArray();
				for (Store.Msg m : ms.subList(i, Math.min(ms.size(), i + 50))) a.add(msg(m));
				send(me, new Pkt("chat", j("peer", peer, "msgs", a, "first", i == 0, "myRead", read(e.getValue(), me.toString()), "peerRead", peerRead(e.getValue(), me))));
			}
		}
	}

	private static String peerOf(String key, UUID me) {
		if (key.equals(ALL)) return ALL;
		String m = me.toString();
		if (key.startsWith(m + "_")) return key.substring(m.length() + 1);
		if (key.endsWith("_" + m)) return key.substring(0, key.length() - m.length() - 1);
		return null;
	}

	private static long read(Store.Chat c, String who) {
		return c.read.getOrDefault(who, 0L);
	}

	private static long peerRead(Store.Chat c, UUID me) {
		long r = 0;
		for (Map.Entry<String, Long> e : c.read.entrySet()) if (!e.getKey().equals(me.toString())) r = Math.max(r, e.getValue());
		return r;
	}

	private static JsonObject msg(Store.Msg m) {
		return j("id", m.id, "from", m.from, "time", m.time, "type", m.type, "text", m.text);
	}

	// ---------- действия игрока ----------

	public void handle(ServerPlayer p, Pkt k) {
		UUID me = p.getUUID();
		Limit lim = limits.computeIfAbsent(me, u -> new Limit());
		try {
			if (k.op().equals("frame")) {
				if (lim.take(true)) frame(me, k.data());
				return;
			}
			JsonObject o = k.o();
			switch (k.op()) {
				case "msg", "photo", "place" -> {
					if (!lim.take(false)) {
						send(me, new Pkt("note", j("text", "Слишком часто, подожди немного")));
						return;
					}
					message(p, k, o);
				}
				case "hello" -> sync(me);
				case "read" -> markRead(me, s(o, "peer"), l(o, "id"));
				case "getphoto" -> photo(me, l(o, "id"));
				case "call" -> dial(me, UUID.fromString(s(o, "to")), z(o, "video"));
				case "accept" -> accept(me, z(o, "video"));
				case "hangup" -> {
					Call c = calls.get(me);
					if (c != null) leave(c, me, c.members.get(me).in ? "end" : "declined");
				}
				case "state" -> {
					Call c = calls.get(me);
					if (c == null) return;
					Call.Member m = c.members.get(me);
					m.video = Math.max(0, Math.min(2, (int) l(o, "video")));
					m.muted = z(o, "muted");
					m.speaker = z(o, "speaker");
					sentItems.remove(me);
					update(c);
				}
				case "silent" -> {
					if (z(o, "on")) silent.add(me);
					else silent.remove(me);
				}
				default -> {
				}
			}
		} catch (RuntimeException e) {
			AuroraPhone.LOG.warn("Непонятный пакет «{}» от {}: {}", k.op(), p.getGameProfile().name(), e.toString());
		}
	}

	private static boolean jpeg(byte[] d) {
		return d.length > 100 && d.length <= Pkt.MAX_DATA && (d[0] & 255) == 0xFF && (d[1] & 255) == 0xD8;
	}

	private boolean known(String peer) {
		return peer.equals(ALL) || peer.equals(HELPER.toString()) || store.data.names.containsKey(peer);
	}

	private void message(ServerPlayer p, Pkt k, JsonObject o) {
		UUID me = p.getUUID();
		String peer = s(o, "peer");
		if (!known(peer) || peer.equals(me.toString())) return;
		String type = "text", text;
		if (k.op().equals("photo")) {
			if (!jpeg(k.data())) return;
			type = "photo";
			text = "Фото";
		} else if (k.op().equals("place")) {
			type = "place";
			BlockPos b = p.blockPosition();
			text = b.getX() + " " + b.getY() + " " + b.getZ() + " " + p.level().dimension().identifier();
		} else {
			text = s(o, "text").replaceAll("[\\p{Cntrl}§]", " ").strip();
			if (text.length() > 256) text = text.substring(0, 256);
			if (text.isEmpty()) return;
		}
		Store.Msg m = post(me, peer, type, text, k.data());
		if (peer.equals(HELPER.toString())) {
			String key = chatKey(me, peer);
			store.chat(key).read.put(peer, m.id);
			send(me, new Pkt("read", j("peer", peer, "id", m.id)));
			post(HELPER, me.toString(), "text", switch (type) {
				case "photo" -> "Фото дошло, выглядит хорошо!";
				case "place" -> "Вижу тебя на карте: " + text.substring(0, text.lastIndexOf(' '));
				default -> "Получил: «" + text + "». Позвони мне, проверим звук и видео.";
			}, null);
		}
	}

	/** Сохранить и разослать сообщение. */
	private Store.Msg post(UUID from, String peer, String type, String text, byte[] data) {
		String key = chatKey(from, peer);
		Store.Msg m = store.add(key, from.toString(), type, text);
		if (type.equals("photo")) {
			try {
				Files.write(store.photo(m.id), data);
			} catch (Exception e) {
				AuroraPhone.LOG.error("Не сохранил фото", e);
			}
		}
		store.chat(key).read.put(from.toString(), m.id);
		JsonObject o = msg(m);
		if (peer.equals(ALL)) {
			o.addProperty("peer", ALL);
			for (ServerPlayer x : srv.getPlayerList().getPlayers()) send(x.getUUID(), new Pkt("msg", o));
		} else {
			JsonObject mine = o.deepCopy();
			mine.addProperty("peer", peer);
			send(from, new Pkt("msg", mine));
			o.addProperty("peer", from.toString());
			send(UUID.fromString(peer), new Pkt("msg", o));
		}
		return m;
	}

	private void markRead(UUID me, String peer, long id) {
		if (!known(peer)) return;
		Store.Chat c = store.chat(chatKey(me, peer));
		if (c.msgs.isEmpty()) return;
		id = Math.min(id, c.msgs.getLast().id);
		if (id <= read(c, me.toString())) return;
		c.read.put(me.toString(), id);
		store.dirty = true;
		if (!peer.equals(ALL)) send(UUID.fromString(peer), new Pkt("read", j("peer", me, "id", id)));
	}

	private void photo(UUID me, long id) {
		for (Map.Entry<String, Store.Chat> e : store.data.chats.entrySet()) {
			if (peerOf(e.getKey(), me) == null) continue;
			for (Store.Msg m : e.getValue().msgs)
				if (m.id == id && m.type.equals("photo")) {
					try {
						send(me, new Pkt("photo", j("id", id), Files.readAllBytes(store.photo(id))));
					} catch (Exception x) {
						send(me, new Pkt("photo", j("id", id)));
					}
					return;
				}
		}
	}

	// ---------- звонки ----------

	private void fail(UUID me, UUID to, String why) {
		send(me, new Pkt("ended", j("why", why, "who", to)));
	}

	private void dial(UUID me, UUID to, boolean video) {
		if (to.equals(me) || !known(to.toString()) || to.toString().equals(ALL)) return;
		Call c = calls.get(me);
		if (c != null && !c.members.get(me).in) return;
		if (c != null && (c.members.size() >= Call.MAX || c.members.containsKey(to))) return;
		boolean add = c != null;
		String why = !hasPhone(to) ? (player(to) == null ? "offline" : "nophone") : !to.equals(HELPER) && calls.containsKey(to) ? "busy" : null;
		if (why != null) {
			if (!to.equals(HELPER)) missed(me, to, video);
			if (add) send(me, new Pkt("note", j("text", name(to) + (why.equals("busy") ? ": занято" : why.equals("offline") ? ": не в сети" : ": нет мода"))));
			else fail(me, to, why);
			return;
		}
		if (!add) {
			c = new Call(me, video);
			Call.Member m = new Call.Member();
			m.in = true;
			m.video = video ? 1 : 0;
			c.members.put(me, m);
			calls.put(me, c);
		}
		c.members.put(to, new Call.Member());
		if (!to.equals(HELPER)) calls.put(to, c);
		update(c);
	}

	private void missed(UUID from, UUID to, boolean video) {
		post(from, to.toString(), "call", "missed" + (video ? " video" : ""), null);
	}

	private void accept(UUID me, boolean video) {
		Call c = calls.get(me);
		if (c == null) return;
		Call.Member m = c.members.get(me);
		if (m.in) return;
		m.in = true;
		m.video = video ? 1 : 0;
		if (c.started == 0) c.started = System.currentTimeMillis();
		sentItems.clear();
		update(c);
	}

	private void leave(Call c, UUID u, String why) {
		Call.Member m = c.members.remove(u);
		calls.remove(u);
		if (m != null && !m.in && !u.equals(HELPER) && !why.equals("declined")) missed(c.from, u, c.videoCall);
		if (m != null && why.equals("declined")) post(c.from, u.toString(), "call", "declined" + (c.videoCall ? " video" : ""), null);
		if (m != null) send(u, new Pkt("ended", j("why", why, "who", c.from)));
		boolean onlyHelper = c.members.keySet().stream().allMatch(HELPER::equals);
		if (c.inCount() == 0 || onlyHelper || c.members.size() < 2) {
			if (c.started != 0 && m != null) {
				// итог разговора — в переписку тем, кто остался последними
				for (UUID o : new ArrayList<>(c.members.keySet()))
					post(c.from.equals(o) ? o : u, (c.from.equals(o) ? u : o).toString(), "call", (System.currentTimeMillis() - c.started) / 1000 + (c.videoCall ? " video" : ""), null);
			}
			end(c, why);
		} else update(c);
	}

	private void end(Call c, String why) {
		for (Map.Entry<UUID, Call.Member> e : new ArrayList<>(c.members.entrySet())) {
			calls.remove(e.getKey());
			if (!e.getValue().in && !e.getKey().equals(HELPER) && !why.equals("declined")) missed(c.from, e.getKey(), c.videoCall);
			send(e.getKey(), new Pkt("ended", j("why", why, "who", c.from)));
		}
		c.members.clear();
		routes();
	}

	private void update(Call c) {
		JsonArray a = new JsonArray();
		for (Map.Entry<UUID, Call.Member> e : c.members.entrySet()) {
			Call.Member m = e.getValue();
			int mic = e.getKey().equals(HELPER) ? 0 : VoiceBridge.status == null ? 3 : VoiceBridge.status.of(e.getKey());
			a.add(j("id", e.getKey(), "name", name(e.getKey()), "in", m.in, "video", m.video, "muted", m.muted, "speaker", m.speaker, "mic", mic));
		}
		JsonObject o = j("id", c.id, "from", c.from, "video", c.videoCall, "secs", c.started == 0 ? -1 : (System.currentTimeMillis() - c.started) / 1000, "members", a);
		for (UUID u : c.members.keySet()) send(u, new Pkt("callstate", o));
		routes();
	}

	private void frame(UUID me, byte[] d) {
		Call c = calls.get(me);
		if (c == null || !jpeg(d) || !c.members.get(me).in || c.members.get(me).video != 2) return;
		Pkt p = new Pkt("frame", j("from", me), d);
		for (Map.Entry<UUID, Call.Member> e : c.members.entrySet()) {
			if (e.getKey().equals(HELPER)) send(me, new Pkt("frame", j("from", HELPER), d));
			else if (!e.getKey().equals(me) && e.getValue().in) send(e.getKey(), p);
		}
	}

	/** Кто кого слышит. Рядом стоящих по телефону не дублируем: они и так слышат друг друга. */
	private void routes() {
		Map<UUID, VoiceBridge.Route> fresh = new HashMap<>();
		for (Call c : new HashSet<>(calls.values())) {
			for (Map.Entry<UUID, Call.Member> e : c.members.entrySet()) {
				UUID from = e.getKey();
				if (!e.getValue().in || e.getValue().muted || from.equals(HELPER)) continue;
				ServerPlayer a = player(from);
				List<UUID> to = new ArrayList<>();
				List<VoiceBridge.Speaker> sp = new ArrayList<>();
				boolean echo = false;
				for (Map.Entry<UUID, Call.Member> t : c.members.entrySet()) {
					if (t.getKey().equals(from) || !t.getValue().in) continue;
					if (t.getKey().equals(HELPER)) {
						echo = true;
						continue;
					}
					ServerPlayer b = player(t.getKey());
					if (a == null || b == null) continue;
					if (a.level() != b.level() || a.distanceToSqr(b) > NEAR * NEAR) to.add(t.getKey());
					if (!t.getValue().speaker) continue;
					List<UUID> near = new ArrayList<>();
					for (ServerPlayer x : srv.getPlayerList().getPlayers())
						if (x != b && x != a && !c.members.containsKey(x.getUUID()) && x.level() == b.level() && x.distanceToSqr(b) < 144) near.add(x.getUUID());
					if (!near.isEmpty()) sp.add(new VoiceBridge.Speaker(b.getX(), b.getEyeY(), b.getZ(), near));
				}
				fresh.put(from, new VoiceBridge.Route(to, sp, echo));
			}
		}
		VoiceBridge.ROUTES.keySet().retainAll(fresh.keySet());
		VoiceBridge.ROUTES.putAll(fresh);
	}

	// ---------- такт ----------

	public void tick() {
		tick++;
		if (tick % 200 == 0) store.save();
		if (calls.isEmpty()) return;
		if (tick % 5 == 0) routes();
		for (Call c : new HashSet<>(calls.values())) {
			for (Map.Entry<UUID, Call.Member> e : new ArrayList<>(c.members.entrySet())) {
				UUID u = e.getKey();
				Call.Member m = e.getValue();
				if (m.in) continue;
				m.ringTicks++;
				if (u.equals(HELPER)) {
					if (m.ringTicks < 50) continue;
					m.in = true;
					m.video = c.videoCall ? 1 : 0;
					if (c.started == 0) c.started = System.currentTimeMillis();
					update(c);
				} else if (m.ringTicks > RING_TICKS) {
					leave(c, u, "noanswer");
					break;
				} else if (m.ringTicks % 60 == 1 && !silent.contains(u)) {
					// звонок слышно и тем, кто рядом
					ServerPlayer p = player(u);
					if (p != null) p.level().playSound(p, p.getX(), p.getY(), p.getZ(), AuroraPhone.RING_NEAR, SoundSource.PLAYERS, 0.5f, 1f);
				}
			}
		}
		if (tick % 2 == 0) for (Call c : new HashSet<>(calls.values())) looks(c);
	}

	/** Внешность собеседников для фронтальной камеры: 10 раз в секунду, вещи — только когда поменялись. */
	private void looks(Call c) {
		for (Map.Entry<UUID, Call.Member> e : c.members.entrySet()) {
			if (!e.getValue().in || e.getValue().video != 1) continue;
			UUID u = e.getKey();
			Look lk;
			if (u.equals(HELPER)) {
				float t = tick / 20f;
				lk = new Look(u, (float) Math.sin(t * 0.9) * 24, (float) Math.sin(t * 1.7) * 9, 0, List.of());
			} else {
				ServerPlayer p = player(u);
				if (p == null) continue;
				List<ItemStack> items = new ArrayList<>();
				for (EquipmentSlot s : SLOTS) items.add(p.getItemBySlot(s).copy());
				List<ItemStack> old = sentItems.get(u);
				boolean same = old != null && tick % 100 > 1;
				if (same) for (int i = 0; i < items.size(); i++) same &= ItemStack.matches(items.get(i), old.get(i));
				if (!same) sentItems.put(u, items);
				lk = new Look(u, wrap(p.getYHeadRot() - p.yBodyRot), p.getXRot(), place(p) | (p.isCrouching() ? Look.CROUCH : 0) | (p.swinging ? Look.SWING : 0) | (same ? 0 : Look.ITEMS), items);
			}
			for (Map.Entry<UUID, Call.Member> t : c.members.entrySet()) {
				if (!t.getValue().in || t.getKey().equals(HELPER)) continue;
				ServerPlayer x = player(t.getKey());
				if (x != null && ServerPlayNetworking.canSend(x, Look.TYPE)) ServerPlayNetworking.send(x, lk);
			}
		}
	}

	private static float wrap(float a) {
		a %= 360;
		return a > 180 ? a - 360 : a < -180 ? a + 360 : a;
	}

	private static int place(ServerPlayer p) {
		ServerLevel w = p.level();
		if (w.dimension() == Level.NETHER) return Look.NETHER;
		if (w.dimension() == Level.END) return Look.END;
		int f = p.isUnderWater() ? Look.WATER : 0;
		if (!w.canSeeSky(p.blockPosition().above()) && p.getY() < 50) return f | Look.CAVE;
		if (!w.isBrightOutside()) f |= Look.NIGHT;
		if (w.isRaining()) f |= Look.RAIN;
		return f;
	}

	/** Для проверок: идёт ли у игрока разговор и сколько человек на линии. */
	public int lineSize(UUID u) {
		Call c = calls.get(u);
		return c == null ? 0 : c.inCount();
	}
}
