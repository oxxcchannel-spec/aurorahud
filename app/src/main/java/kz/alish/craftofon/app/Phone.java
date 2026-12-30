package kz.alish.craftofon.app;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import kz.alish.craftofon.Pkt;
import kz.alish.craftofon.net.Mqtt;
import kz.alish.craftofon.net.PhoneNet;

import static kz.alish.craftofon.Pkt.l;
import static kz.alish.craftofon.Pkt.s;
import static kz.alish.craftofon.Pkt.z;

/** Телефон целиком: связь работает в своём потоке, состояние для экрана живёт в главном. */
public final class Phone {
	static final String TAG = "Craftofon";

	static final class Contact {
		String id, name, tex;
		boolean online, saved, theirs, direct, peerDirect, twin;
	}

	static final class Msg {
		long id, time;
		String from, type, text;
		boolean ok;
	}

	static final class Chat {
		final List<Msg> msgs = new ArrayList<>();
		long myRead, peerRead;

		int unread(String me) {
			int n = 0;
			for (Msg m : msgs) if (m.id > myRead && !m.from.equals(me) && (!m.type.equals("call") || m.text.startsWith("missed"))) n++;
			return n;
		}
	}

	record Group(String id, String name, List<String> members) {
	}

	record Request(String pub, String id, String name) {
	}

	static final class Member {
		String id, name;
		boolean in, muted, ok;
		int video, mode;
	}

	static final class Call {
		String id, from, main;
		boolean video, ringing, linking;
		long started;
		int mode;
		final List<Member> members = new ArrayList<>();
	}

	/** Экран и служба узнают обо всём отсюда. */
	interface Watcher {
		void changed(String op, JsonObject o, byte[] data);
	}

	private static Phone inst;
	final Context app;
	final SharedPreferences prefs;
	final Handler main = new Handler(Looper.getMainLooper());
	private final ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "craftofon-net"));
	private PhoneNet net;
	private Mqtt mail;
	final Audio audio;
	private volatile boolean fast;
	volatile String me = "";
	final Map<String, Contact> contacts = new LinkedHashMap<>();
	final Map<String, Group> groups = new LinkedHashMap<>();
	final Map<String, Chat> chats = new LinkedHashMap<>();
	final List<Request> requests = new ArrayList<>();
	final List<String> asks = new ArrayList<>();
	final List<Request> blocked = new ArrayList<>();
	boolean online;
	Call call;
	private final Set<Watcher> watchers = new HashSet<>();
	/** Открытая на экране переписка: о ней не напоминать. */
	String watching;

	static synchronized Phone get(Context c) {
		if (inst == null) inst = new Phone(c.getApplicationContext());
		return inst;
	}

	private Phone(Context c) {
		app = c;
		prefs = c.getSharedPreferences("phone", Context.MODE_PRIVATE);
		audio = new Audio(c, b -> {
			PhoneNet n = net;
			if (n != null) n.voice(b);
		});
	}

	String name() {
		return prefs.getString("name", "");
	}

	boolean findable() {
		return prefs.getBoolean("findable", true);
	}

	boolean background() {
		return prefs.getBoolean("background", true);
	}

	/** Запустить связь; повторный вызов ничего не делает. */
	void start() {
		if (name().isEmpty() || mail != null) return;
		Mqtt m = mail = new Mqtt(Mqtt.PUBLIC);
		run(() -> {
			net = new PhoneNet(app.getFilesDir().toPath().resolve("craftofon"), m, this::run, this::event, audio);
			me = net.me;
			about();
			// для мода я «в игре»: своя комната, в которой больше никого нет
			net.where(List.of("android " + net.me), n -> false);
			net.sync();
		});
		loop();
		try {
			app.getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
				private Network was;

				@Override
				public void onAvailable(Network n) {
					if (was != null && !was.equals(n)) m.kick();
					was = n;
				}
			});
		} catch (RuntimeException e) {
			Log.w(TAG, "сеть", e);
		}
	}

	private void loop() {
		exec.schedule(() -> {
			try {
				if (net != null) net.tick();
			} catch (Throwable t) {
				Log.w(TAG, "tick", t);
			}
			loop();
		}, fast ? 50 : 500, TimeUnit.MILLISECONDS);
	}

	private void run(Runnable r) {
		try {
			exec.execute(() -> {
				try {
					r.run();
				} catch (Throwable t) {
					Log.w(TAG, "связь", t);
				}
			});
		} catch (RejectedExecutionException ignored) {
		}
	}

	/** Поручить что-то связи. */
	void tell(Consumer<PhoneNet> c) {
		run(() -> {
			if (net != null) c.accept(net);
		});
	}

	private void about() {
		net.about(new PhoneNet.Me(name(), "", "", ""), findable());
	}

	void renamed() {
		run(() -> {
			if (net != null) about();
		});
		start();
	}

	void watch(Watcher w) {
		watchers.add(w);
	}

	void unwatch(Watcher w) {
		watchers.remove(w);
	}

	// ---------- события связи ----------

	private volatile int frames;

	private void event(Pkt p) {
		if (p.op().equals("callstate")) fast = true;
		if (p.op().equals("nocall")) fast = false;
		if (p.op().equals("frame")) {
			// показываем только свежие кадры
			if (frames > 2) return;
			frames++;
			main.post(() -> {
				frames--;
				fire(p);
			});
			return;
		}
		main.post(() -> {
			try {
				apply(p.op(), p.o());
			} catch (RuntimeException e) {
				Log.w(TAG, p.op(), e);
			}
			fire(p);
		});
	}

	private void fire(Pkt p) {
		for (Watcher w : List.copyOf(watchers)) w.changed(p.op(), p.o(), p.data());
	}

	private static Contact contact(JsonObject o) {
		Contact c = new Contact();
		c.id = s(o, "id");
		c.name = s(o, "name");
		c.tex = s(o, "tex");
		c.online = z(o, "online");
		c.saved = z(o, "saved");
		c.theirs = z(o, "theirs");
		c.direct = z(o, "direct");
		c.peerDirect = z(o, "peerDirect");
		c.twin = z(o, "twin");
		return c;
	}

	private static Msg msg(JsonObject o) {
		Msg m = new Msg();
		m.id = l(o, "id");
		m.time = l(o, "time");
		m.from = s(o, "from");
		m.type = s(o, "type");
		m.text = s(o, "text");
		m.ok = z(o, "ok");
		return m;
	}

	private void apply(String op, JsonObject o) {
		switch (op) {
			case "reset" -> {
				contacts.clear();
				groups.clear();
				chats.clear();
				requests.clear();
				asks.clear();
				blocked.clear();
			}
			case "people" -> {
				contacts.clear();
				requests.clear();
				asks.clear();
				blocked.clear();
				for (JsonElement e : o.getAsJsonArray("contacts")) {
					Contact c = contact(e.getAsJsonObject());
					contacts.put(c.id, c);
				}
				for (JsonElement e : o.getAsJsonArray("requests")) requests.add(new Request(s(e.getAsJsonObject(), "pub"), s(e.getAsJsonObject(), "id"), s(e.getAsJsonObject(), "name")));
				for (JsonElement e : o.getAsJsonArray("asks")) asks.add(s(e.getAsJsonObject(), "to"));
				for (JsonElement e : o.getAsJsonArray("blocked")) blocked.add(new Request(s(e.getAsJsonObject(), "pub"), s(e.getAsJsonObject(), "id"), s(e.getAsJsonObject(), "name")));
			}
			case "contact" -> {
				Contact c = contact(o.getAsJsonObject("c"));
				contacts.put(c.id, c);
			}
			case "groups" -> {
				groups.clear();
				for (JsonElement e : o.getAsJsonArray("l")) {
					JsonObject g = e.getAsJsonObject();
					List<String> m = new ArrayList<>();
					for (JsonElement x : g.getAsJsonArray("members")) m.add(x.getAsString());
					groups.put(s(g, "id"), new Group(s(g, "id"), s(g, "name"), m));
				}
			}
			case "chat" -> {
				Chat c = new Chat();
				for (JsonElement e : o.getAsJsonArray("msgs")) c.msgs.add(msg(e.getAsJsonObject()));
				c.myRead = l(o, "myRead");
				c.peerRead = l(o, "peerRead");
				chats.put(s(o, "peer"), c);
			}
			case "msg" -> {
				Chat c = chats.computeIfAbsent(s(o, "peer"), k -> new Chat());
				Msg m = msg(o);
				c.msgs.add(m);
				if (m.from.equals(me)) c.myRead = m.id;
				else if (s(o, "peer").equals(watching)) read(watching);
			}
			case "ack" -> {
				Chat c = chats.get(s(o, "peer"));
				if (c != null) for (Msg m : c.msgs) if (m.id == l(o, "id")) m.ok = true;
			}
			case "read" -> {
				Chat c = chats.get(s(o, "peer"));
				if (c != null) c.peerRead = Math.max(c.peerRead, l(o, "id"));
			}
			case "net" -> online = z(o, "online");
			case "callstate" -> {
				Call c = new Call();
				c.id = s(o, "id");
				c.from = s(o, "from");
				c.main = s(o, "main");
				c.video = z(o, "video");
				c.ringing = z(o, "ringing");
				c.linking = z(o, "linking");
				c.started = l(o, "started");
				c.mode = (int) l(o, "mode");
				for (JsonElement e : o.getAsJsonArray("members")) {
					JsonObject x = e.getAsJsonObject();
					Member m = new Member();
					m.id = s(x, "id");
					m.name = s(x, "name");
					m.in = z(x, "in");
					m.muted = z(x, "muted");
					m.ok = z(x, "ok");
					m.video = (int) l(x, "video");
					m.mode = (int) l(x, "mode");
					c.members.add(m);
				}
				call = c;
				PhoneService.start(app);
			}
			case "nocall" -> call = null;
			default -> {
			}
		}
	}

	// ---------- удобства ----------

	String nameOf(String id) {
		Group g = groups.get(id);
		if (g != null) return g.name();
		Contact c = contacts.get(id);
		if (c != null) return c.name;
		if (id.equals(me)) return name();
		return call != null ? call.members.stream().filter(m -> m.id.equals(id)).map(m -> m.name).findFirst().orElse("?") : "?";
	}

	Member mine() {
		if (call != null) for (Member m : call.members) if (m.id.equals(me)) return m;
		return null;
	}

	/** Мне звонят, а я ещё не ответил. */
	boolean incoming() {
		Member m = mine();
		return m != null && !m.in;
	}

	boolean talking() {
		return call != null && call.started != 0;
	}

	void read(String peer) {
		Chat c = chats.get(peer);
		if (c == null || c.msgs.isEmpty()) return;
		long id = c.msgs.get(c.msgs.size() - 1).id;
		if (id <= c.myRead) return;
		c.myRead = id;
		tell(n -> n.markRead(peer, id));
	}

	static void openApp(Context c, String peer) {
		c.startActivity(new Intent(c, MainActivity.class).putExtra("peer", peer).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
	}
}
