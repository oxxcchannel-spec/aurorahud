package kz.alish.craftofon.net;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.Base64;

/** Маленький клиент WebSocket (только двоичные сообщения). Сертификат и имя сервера проверяются. */
final class Ws {
	interface Events {
		void open(Ws w);

		void data(Ws w, byte[] d);

		/** Вызывается один раз, если соединение не удалось или закончилось. */
		void gone(Ws w);
	}

	private volatile Socket sock;
	private volatile OutputStream out;
	private volatile boolean dead;

	Ws(String url, Events ev) {
		Thread t = new Thread(() -> {
			try {
				read(connect(URI.create(url)), ev);
			} catch (Exception ignored) {
			}
			abort();
			ev.gone(this);
		}, "craftofon-ws");
		t.setDaemon(true);
		t.start();
	}

	private DataInputStream connect(URI u) throws IOException {
		boolean tls = u.getScheme().equals("wss");
		int port = u.getPort() > 0 ? u.getPort() : tls ? 443 : 80;
		Socket s = new Socket();
		sock = s;
		s.connect(new InetSocketAddress(u.getHost(), port), 12000);
		s.setTcpNoDelay(true);
		s.setSoTimeout(15000);
		if (tls) {
			SSLSocket t = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault()).createSocket(s, u.getHost(), port, true);
			SSLParameters p = t.getSSLParameters();
			p.setEndpointIdentificationAlgorithm("HTTPS");
			t.setSSLParameters(p);
			t.startHandshake();
			sock = s = t;
		}
		if (dead) throw new IOException("закрыто");
		String key = Base64.getEncoder().encodeToString(Keys.random(16));
		OutputStream o = s.getOutputStream();
		o.write(Keys.utf("GET " + u.getRawPath() + " HTTP/1.1\r\nHost: " + u.getHost() + ":" + port + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: " + key
				+ "\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Protocol: mqtt\r\n\r\n"));
		o.flush();
		DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 16384));
		StringBuilder h = new StringBuilder();
		while (h.length() < 8192 && h.indexOf("\r\n\r\n") < 0) h.append((char) in.readUnsignedByte());
		if (!h.toString().startsWith("HTTP/1.1 101")) throw new IOException("нет WebSocket");
		s.setSoTimeout(0);
		out = o;
		return in;
	}

	private void read(DataInputStream in, Events ev) throws IOException {
		ev.open(this);
		ByteArrayOutputStream whole = new ByteArrayOutputStream();
		while (!dead) {
			int a = in.readUnsignedByte(), b = in.readUnsignedByte(), op = a & 15;
			long n = b & 127;
			if (n == 126) n = in.readUnsignedShort();
			else if (n == 127) n = in.readLong();
			if (n < 0 || n + whole.size() > 400_000 || (b & 128) != 0) throw new IOException("размер");
			byte[] d = new byte[(int) n];
			in.readFully(d);
			if (op == 8) return;
			if (op == 9) frame(10, d);
			if (op > 7) continue;
			whole.write(d, 0, d.length);
			if ((a & 128) == 0) continue;
			ev.data(this, whole.toByteArray());
			whole.reset();
		}
	}

	private synchronized void frame(int op, byte[] d) throws IOException {
		OutputStream o = out;
		if (o == null || dead) throw new IOException("нет связи");
		ByteBuffer b = ByteBuffer.allocate(d.length + 14);
		b.put((byte) (128 | op));
		if (d.length < 126) b.put((byte) (128 | d.length));
		else if (d.length < 65536) b.put((byte) (128 | 126)).putShort((short) d.length);
		else b.put((byte) (128 | 127)).putLong(d.length);
		byte[] m = Keys.random(4);
		b.put(m);
		for (int i = 0; i < d.length; i++) b.put((byte) (d[i] ^ m[i & 3]));
		o.write(b.array(), 0, b.position());
		o.flush();
	}

	void send(byte[] d) throws IOException {
		frame(2, d);
	}

	void abort() {
		dead = true;
		Socket s = sock;
		if (s != null) try {
			s.close();
		} catch (IOException ignored) {
		}
	}
}
