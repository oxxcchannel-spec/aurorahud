package kz.alish.craftofon.net;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Простой клиент MQTT поверх WebSocket. Подключается сразу ко всем адресам: если один не работает, выручает другой. */
public final class Mqtt implements Bus {
	public static final List<String> PUBLIC = List.of("wss://broker.emqx.io:8084/mqtt", "wss://broker.hivemq.com:8884/mqtt");

	private final List<Conn> conns = new ArrayList<>();
	private final Set<String> topics = ConcurrentHashMap.newKeySet();
	private final ScheduledExecutorService io = Executors.newSingleThreadScheduledExecutor(r -> {
		Thread t = new Thread(r, "craftofon-mail");
		t.setDaemon(true);
		return t;
	});
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private Handler handler;
	private Runnable changed;
	private volatile boolean closed;

	public Mqtt(List<String> urls) {
		for (String u : urls) conns.add(new Conn(u));
	}

	private final class Conn implements WebSocket.Listener {
		final String url;
		volatile WebSocket ws;
		volatile boolean ready;
		private byte[] buf = new byte[0];
		private long heard, wait = 2;
		private int gen;

		Conn(String url) {
			this.url = url;
		}

		void open() {
			if (closed) return;
			int g = ++gen;
			buf = new byte[0];
			heard = System.nanoTime();
			http.newWebSocketBuilder().subprotocols("mqtt").connectTimeout(Duration.ofSeconds(12)).buildAsync(URI.create(url), this).whenComplete((w, e) -> run(() -> {
				if (g != gen || closed) {
					if (w != null) w.abort();
					return;
				}
				if (e != null) {
					retry();
					return;
				}
				ws = w;
				ByteArrayOutputStream b = new ByteArrayOutputStream();
				str(b, "MQTT");
				b.write(4);
				b.write(2);
				b.write(0);
				b.write(60);
				str(b, "ap" + Keys.hex(Keys.random(9), 9));
				send(0x10, b.toByteArray());
			}));
		}

		void retry() {
			WebSocket w = ws;
			ws = null;
			gen++;
			if (w != null) w.abort();
			if (ready) {
				ready = false;
				changed.run();
			}
			if (closed) return;
			io.schedule(() -> safe(this::open), wait, TimeUnit.SECONDS);
			wait = Math.min(60, wait * 2);
		}

		void send(int head, byte[] body) {
			WebSocket w = ws;
			if (w == null) return;
			ByteArrayOutputStream b = new ByteArrayOutputStream(body.length + 5);
			b.write(head);
			int n = body.length;
			do {
				int d = n & 127;
				n >>= 7;
				b.write(n > 0 ? d | 128 : d);
			} while (n > 0);
			b.writeBytes(body);
			try {
				w.sendBinary(ByteBuffer.wrap(b.toByteArray()), true).get(10, TimeUnit.SECONDS);
			} catch (Exception e) {
				if (ws == w) retry();
			}
		}

		void sub(String t) {
			ByteArrayOutputStream b = new ByteArrayOutputStream();
			b.write(0);
			b.write(1);
			str(b, t);
			b.write(0);
			send(0x82, b.toByteArray());
		}

		void beat() {
			if (ws == null) return;
			if (System.nanoTime() - heard > 75_000_000_000L) retry();
			else send(0xC0, new byte[0]);
		}

		@Override
		public CompletionStage<?> onBinary(WebSocket w, ByteBuffer d, boolean last) {
			byte[] a = new byte[d.remaining()];
			d.get(a);
			run(() -> {
				if (w == ws) feed(a);
			});
			w.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket w, int code, String why) {
			run(() -> {
				if (w == ws) retry();
			});
			return null;
		}

		@Override
		public void onError(WebSocket w, Throwable e) {
			run(() -> {
				if (w == ws) retry();
			});
		}

		private void feed(byte[] a) {
			heard = System.nanoTime();
			byte[] n = Arrays.copyOf(buf, buf.length + a.length);
			System.arraycopy(a, 0, n, buf.length, a.length);
			int p = 0;
			while (true) {
				int q = p + 1, len = 0, sh = 0;
				boolean full = false;
				while (q < n.length && sh <= 21) {
					int c = n[q++] & 255;
					len |= (c & 127) << sh;
					sh += 7;
					if (c < 128) {
						full = true;
						break;
					}
				}
				if (!full) {
					if (sh > 21) {
						retry();
						return;
					}
					break;
				}
				if (len > 200_000) {
					retry();
					return;
				}
				if (q + len > n.length) break;
				packet(n[p] & 255, n, q, len);
				p = q + len;
			}
			buf = Arrays.copyOfRange(n, p, n.length);
		}

		private void packet(int head, byte[] n, int at, int len) {
			switch (head >> 4) {
				case 2 -> {
					if (len < 2 || n[at + 1] != 0) {
						retry();
						return;
					}
					wait = 2;
					ready = true;
					for (String t : topics) sub(t);
					changed.run();
				}
				case 3 -> {
					if (len < 2) return;
					int tl = (n[at] & 255) << 8 | n[at + 1] & 255, from = at + 2 + tl + ((head & 6) != 0 ? 2 : 0);
					if (from > at + len) return;
					handler.on(new String(n, at + 2, tl, java.nio.charset.StandardCharsets.UTF_8), Arrays.copyOfRange(n, from, at + len));
				}
				default -> {
				}
			}
		}
	}

	private static void str(ByteArrayOutputStream b, String s) {
		byte[] a = Keys.utf(s);
		b.write(a.length >> 8);
		b.write(a.length);
		b.writeBytes(a);
	}

	private static void safe(Runnable r) {
		try {
			r.run();
		} catch (RuntimeException ignored) {
		}
	}

	private void run(Runnable r) {
		if (!closed) try {
			io.execute(() -> safe(r));
		} catch (java.util.concurrent.RejectedExecutionException ignored) {
		}
	}

	@Override
	public void start(Handler h, Runnable changed) {
		handler = h;
		this.changed = changed;
		run(() -> conns.forEach(Conn::open));
		io.scheduleAtFixedRate(() -> safe(() -> conns.forEach(Conn::beat)), 30, 30, TimeUnit.SECONDS);
	}

	@Override
	public void subscribe(String t) {
		if (topics.add(t)) run(() -> conns.forEach(c -> {
			if (c.ready) c.sub(t);
		}));
	}

	@Override
	public void unsubscribe(String t) {
		if (!topics.remove(t)) return;
		run(() -> {
			ByteArrayOutputStream b = new ByteArrayOutputStream();
			b.write(0);
			b.write(2);
			str(b, t);
			for (Conn c : conns) if (c.ready) c.send(0xA2, b.toByteArray());
		});
	}

	@Override
	public void publish(String t, byte[] d) {
		waiting.incrementAndGet();
		run(() -> {
			waiting.decrementAndGet();
			ByteArrayOutputStream b = new ByteArrayOutputStream(d.length + 80);
			str(b, t);
			b.writeBytes(d);
			byte[] a = b.toByteArray();
			for (Conn c : conns) if (c.ready) c.send(0x30, a);
		});
	}

	private final java.util.concurrent.atomic.AtomicInteger waiting = new java.util.concurrent.atomic.AtomicInteger();

	@Override
	public boolean busy() {
		return waiting.get() > 5;
	}

	@Override
	public boolean online() {
		for (Conn c : conns) if (c.ready) return true;
		return false;
	}

	@Override
	public void close() {
		// уже поставленные в очередь прощальные сообщения успевают уйти
		try {
			io.execute(() -> {
				closed = true;
				for (Conn c : conns) if (c.ws != null) {
					c.send(0xE0, new byte[0]);
					WebSocket w = c.ws;
					if (w != null) w.abort();
				}
			});
		} catch (java.util.concurrent.RejectedExecutionException ignored) {
		}
		io.shutdown();
		try {
			io.awaitTermination(2, TimeUnit.SECONDS);
		} catch (InterruptedException ignored) {
		}
	}
}
