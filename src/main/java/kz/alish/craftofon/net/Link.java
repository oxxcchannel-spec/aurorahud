package kz.alish.craftofon.net;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Прямая связь двух компьютеров во время звонка по UDP. Каждый узнаёт свой внешний адрес, оба одновременно
 * стучатся друг к другу и так открывают дорогу через роутеры. Если дороги нет, голос идёт запасным путём.
 */
public final class Link {
	public interface Sink {
		/** Появились мои адреса: передать собеседнику. */
		void addresses(List<String> a);

		/** 1 — напрямую, 2 — запасной путь, 0 — связи нет. */
		void mode(int m);

		void voice(int seq, byte[] opus);

		void frame(byte[] jpeg);

		/** Звук игры рядом с собеседником. */
		void sound(String s);
	}

	private static final int PING = 1, PONG = 2, VOICE = 3, FRAME = 4, SOUND = 5, CHUNK = 1100;
	private static final byte[] AAD = {1};

	/** Для проверок: не пускать прямую связь и не спрашивать внешний адрес. */
	public static boolean blockDirect, loopback;
	public static List<String> stun = List.of("stun.l.google.com:19302", "stun.cloudflare.com:3478");

	private final byte[] out, in;
	private final Consumer<byte[]> relay;
	private final Sink sink;
	private final DatagramSocket sock;
	private final Set<InetSocketAddress> peers = Collections.synchronizedSet(new LinkedHashSet<>());
	private final List<InetSocketAddress> stunAt = Collections.synchronizedList(new ArrayList<>());
	private final Set<String> mine = new LinkedHashSet<>();
	private final byte[] stunId = Keys.random(12);
	private volatile InetSocketAddress best;
	private volatile boolean closed, direct;
	private volatile int mode;
	private volatile long lastRelay;
	private long lastDirect;
	private long counter, relayAt, lastRelayFrame;
	private final ByteBuffer bundle = ByteBuffer.allocate(20000);
	private int seq, frameId;
	private long top = -1;
	private final long[] window = new long[64];

	private static final class Parts {
		final byte[][] p;
		int got;

		Parts(int n) {
			p = new byte[n][];
		}
	}

	private final Map<Integer, Parts> parts = new LinkedHashMap<>();
	private int lastFrame = -1;

	public Link(byte[] out, byte[] in, Consumer<byte[]> relay, Sink sink) throws java.io.IOException {
		this.out = out;
		this.in = in;
		this.relay = relay;
		this.sink = sink;
		sock = new DatagramSocket(0);
		sock.setSoTimeout(40);
		try {
			sock.setReceiveBufferSize(1 << 19);
			sock.setSendBufferSize(1 << 19);
		} catch (java.net.SocketException ignored) {
		}
		start("craftofon-link", this::loop);
	}

	/** Разрешить прямую связь. До этого мои адреса никому не отправляются. */
	public synchronized void direct() {
		if (direct || blockDirect) return;
		direct = true;
		if (!loopback) start("craftofon-stun", () -> {
			for (String s : stun) {
				String[] a = s.split(":");
				InetSocketAddress i = new InetSocketAddress(a[0], Integer.parseInt(a[1]));
				if (!i.isUnresolved()) stunAt.add(i);
			}
		});
	}

	private static void start(String n, Runnable r) {
		Thread t = new Thread(r, n);
		t.setDaemon(true);
		t.start();
	}

	public int mode() {
		return mode;
	}

	/** Адреса собеседника, пришедшие по зашифрованной почте. */
	public void peer(List<String> a) {
		for (String s : a) {
			if (peers.size() > 11) return;
			int i = s.lastIndexOf(':');
			// только числовые адреса: имена не ищем
			if (i < 7 || !s.substring(0, i).matches("\\d{1,3}(\\.\\d{1,3}){3}")) continue;
			try {
				int port = Integer.parseInt(s.substring(i + 1));
				InetAddress ip = InetAddress.getByName(s.substring(0, i));
				if (port < 1024 || port > 65535 || ip.isMulticastAddress() || ip.isAnyLocalAddress() || ip.isLoopbackAddress() && !loopback || (ip.getAddress()[3] & 255) == 255) continue;
				peers.add(new InetSocketAddress(ip, port));
			} catch (Exception ignored) {
			}
		}
	}

	public void close() {
		closed = true;
		sock.close();
	}

	// ---------- отправка ----------

	private synchronized byte[] pack(byte[] plain) {
		long c = counter++;
		try {
			byte[] s = Keys.seal(out, nonce(c), AAD, plain);
			return ByteBuffer.allocate(8 + s.length).putLong(c).put(s).array();
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	private static byte[] nonce(long c) {
		return ByteBuffer.allocate(12).putInt(0).putLong(c).array();
	}

	private void raw(byte[] d, InetSocketAddress to) {
		if (closed) return;
		try {
			sock.send(new DatagramPacket(d, d.length, to));
		} catch (Exception ignored) {
		}
	}

	public void voice(byte[] opus) {
		if (mode == 0 || opus.length > 1000) return;
		byte[] p;
		synchronized (this) {
			p = ByteBuffer.allocate(5 + opus.length).put((byte) VOICE).putInt(seq++).put(opus).array();
		}
		InetSocketAddress b = best;
		if (b != null) raw(pack(p), b);
		else bundle(pack(p));
	}

	public void sound(String s) {
		byte[] a = Keys.utf(s);
		if (mode == 0 || a.length > 200) return;
		byte[] p = pack(ByteBuffer.allocate(1 + a.length).put((byte) SOUND).put(a).array());
		InetSocketAddress b = best;
		if (b != null) raw(p, b);
		else bundle(p);
	}

	/** Запасной путь узкий: туда идут маленькие кадры, не чаще девяти в секунду. */
	public static final int SMALL = 4500;

	public boolean relayed() {
		return best == null;
	}

	/** Кадр видео. Возвращает false, если сейчас его отправить нельзя. */
	public boolean frame(byte[] jpeg) {
		int n = (jpeg.length + CHUNK - 1) / CHUNK;
		if (mode == 0 || n == 0 || n > 60) return false;
		InetSocketAddress b = best;
		if (b == null) {
			long now = System.currentTimeMillis();
			if (now - lastRelayFrame < 105 || jpeg.length > SMALL) return false;
			lastRelayFrame = now;
		}
		int id = frameId++;
		for (int i = 0; i < n; i++) {
			int at = i * CHUNK, len = Math.min(CHUNK, jpeg.length - at);
			byte[] d = pack(ByteBuffer.allocate(7 + len).put((byte) FRAME).putInt(id).put((byte) i).put((byte) n).put(jpeg, at, len).array());
			if (b != null) raw(d, b);
			else bundle(d);
		}
		return true;
	}

	private void bundle(byte[] d) {
		synchronized (bundle) {
			if (bundle.remaining() < d.length + 2) flush();
			bundle.putShort((short) d.length).put(d);
		}
	}

	private void flush() {
		byte[] a = null;
		synchronized (bundle) {
			if (bundle.position() > 0) {
				a = new byte[bundle.position()];
				bundle.flip();
				bundle.get(a);
				bundle.clear();
			}
		}
		if (a != null) relay.accept(a);
	}

	/** Пачка, пришедшая запасным путём. */
	public void relayed(byte[] d) {
		ByteBuffer b = ByteBuffer.wrap(d);
		while (b.remaining() > 2) {
			int n = b.getShort() & 0xFFFF;
			if (n > b.remaining()) return;
			byte[] p = new byte[n];
			b.get(p);
			if (take(p, n, null)) lastRelay = System.currentTimeMillis();
		}
	}

	// ---------- приём ----------

	private boolean fresh(long c) {
		if (c < 0) return false;
		int size = window.length * 64;
		if (c > top) {
			for (long k = Math.max(top + 1, c - size + 1); k <= c; k++) window[(int) (k / 64 % window.length)] &= ~(1L << (k % 64));
			top = c;
		} else if (top - c >= size) return false;
		int i = (int) (c / 64 % window.length);
		long bit = 1L << (c % 64);
		if ((window[i] & bit) != 0) return false;
		window[i] |= bit;
		return true;
	}

	private synchronized byte[] unpack(byte[] d, int len) {
		if (len < 8 + 16 + 1) return null;
		long c = ByteBuffer.wrap(d).getLong();
		try {
			byte[] p = Keys.open(in, nonce(c), AAD, d, 8, len - 8);
			return fresh(c) ? p : null;
		} catch (GeneralSecurityException e) {
			return null;
		}
	}

	private boolean take(byte[] d, int len, InetSocketAddress from) {
		byte[] p = unpack(d, len);
		if (p == null) return false;
		ByteBuffer b = ByteBuffer.wrap(p);
		switch (b.get()) {
			case PING -> {
				if (from == null) return true;
				if (peers.size() < 14) peers.add(from);
				raw(pack(new byte[]{PONG}), from);
			}
			case PONG -> {
				if (from != null && best == null) best = from;
			}
			case VOICE -> {
				if (b.remaining() < 5) return false;
				int s = b.getInt();
				byte[] o = new byte[b.remaining()];
				b.get(o);
				sink.voice(s, o);
			}
			case SOUND -> {
				if (b.remaining() <= 200) sink.sound(new String(p, 1, p.length - 1, java.nio.charset.StandardCharsets.UTF_8));
			}
			case FRAME -> {
				if (b.remaining() < 7) return false;
				part(b);
			}
			default -> {
			}
		}
		return true;
	}

	private void part(ByteBuffer b) {
		int id = b.getInt(), i = b.get(), n = b.get();
		if (n < 1 || n > 60 || i < 0 || i >= n || id - lastFrame <= 0) return;
		byte[] whole = null;
		synchronized (parts) {
			Parts q = parts.computeIfAbsent(id, k -> new Parts(n));
			if (q.p.length != n || q.p[i] != null) return;
			q.p[i] = new byte[b.remaining()];
			b.get(q.p[i]);
			if (++q.got == n) {
				int size = 0;
				for (byte[] x : q.p) size += x.length;
				ByteBuffer w = ByteBuffer.allocate(size);
				for (byte[] x : q.p) w.put(x);
				whole = w.array();
				lastFrame = id;
				parts.keySet().removeIf(k -> k - id <= 0);
			}
			while (parts.size() > 4) parts.remove(parts.keySet().iterator().next());
		}
		if (whole != null) sink.frame(whole);
	}

	private void loop() {
		long began = System.currentTimeMillis(), ping = 0, ask = 0, relayPing = 0;
		int asked = 0;
		mine.addAll(local());
		boolean told = false;
		byte[] buf = new byte[2048];
		while (!closed) {
			long now = System.currentTimeMillis();
			if (direct) {
				if (!told) {
					told = true;
					sink.addresses(List.copyOf(mine));
				}
				if (asked < 6 && now - ask > 400 && !stunAt.isEmpty()) {
					ask = now;
					asked++;
					byte[] q = ByteBuffer.allocate(20).putShort((short) 1).putShort((short) 0).putInt(0x2112A442).put(stunId).array();
					for (InetSocketAddress s : List.copyOf(stunAt)) raw(q, s);
				}
				InetSocketAddress b = best;
				if (b != null && now - lastDirect > 5000) best = b = null;
				if (now - ping > (b == null ? 200 : 1000)) {
					ping = now;
					if (b != null) raw(pack(new byte[]{PING}), b);
					else for (InetSocketAddress p : snapshot()) raw(pack(new byte[]{PING}), p);
				}
			}
			if (now - relayAt > 55) {
				relayAt = now;
				flush();
				// поддерживает запасной путь живым и сообщает собеседнику, что он работает
				if (best == null && (!direct || now - began > 3000) && now - relayPing > 1000) {
					relayPing = now;
					bundle(pack(new byte[]{PING}));
				}
			}
			int m = best != null ? 1 : now - lastRelay < 6000 ? 2 : 0;
			if (m != mode) {
				mode = m;
				sink.mode(m);
			}
			DatagramPacket p = new DatagramPacket(buf, buf.length);
			try {
				sock.receive(p);
			} catch (SocketTimeoutException e) {
				continue;
			} catch (Exception e) {
				// Windows сообщает сюда о закрытых портах собеседника — это нормально
				try {
					Thread.sleep(5);
				} catch (InterruptedException x) {
					return;
				}
				continue;
			}
			if (!direct) continue;
			InetSocketAddress from = (InetSocketAddress) p.getSocketAddress();
			if (stunAt.contains(from)) {
				String a = mapped(buf, p.getLength());
				if (a != null && mine.add(a)) sink.addresses(List.copyOf(mine));
			} else if (take(buf, p.getLength(), from)) lastDirect = System.currentTimeMillis();
		}
	}

	private List<InetSocketAddress> snapshot() {
		synchronized (peers) {
			return new ArrayList<>(peers);
		}
	}

	private List<String> local() {
		List<String> r = new ArrayList<>();
		if (loopback) return List.of("127.0.0.1:" + sock.getLocalPort());
		try {
			for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
				if (!n.isUp() || n.isLoopback()) continue;
				for (InetAddress a : Collections.list(n.getInetAddresses()))
					if (a instanceof Inet4Address && !a.isLinkLocalAddress() && !a.isLoopbackAddress() && r.size() < 5) r.add(a.getHostAddress() + ":" + sock.getLocalPort());
			}
		} catch (Exception ignored) {
		}
		return r;
	}

	/** Внешний адрес из ответа STUN. */
	private String mapped(byte[] d, int len) {
		ByteBuffer b = ByteBuffer.wrap(d, 0, len);
		if (len < 20 || b.getShort() != 0x0101) return null;
		int size = b.getShort() & 0xFFFF;
		if (b.getInt() != 0x2112A442 || size > len - 20) return null;
		for (byte x : stunId) if (b.get() != x) return null;
		while (b.remaining() >= 4) {
			int t = b.getShort() & 0xFFFF, n = b.getShort() & 0xFFFF, pad = (n + 3) / 4 * 4;
			if (pad > b.remaining()) return null;
			int at = b.position();
			if ((t == 0x20 || t == 1) && n >= 8 && d[at + 1] == 1) {
				int port = b.getShort(at + 2) & 0xFFFF, ip = b.getInt(at + 4);
				if (t == 0x20) {
					port ^= 0x2112;
					ip ^= 0x2112A442;
				}
				return (ip >>> 24) + "." + (ip >> 16 & 255) + "." + (ip >> 8 & 255) + "." + (ip & 255) + ":" + port;
			}
			b.position(at + pad);
		}
		return null;
	}
}
