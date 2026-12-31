package kz.alish.aurorahud.stream;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

/**
 * Отдаёт аватару в OBS нажатия клавиш и движение мыши (Server-Sent Events на 127.0.0.1:4457).
 * Только локально: наружу порт не открывается.
 */
public final class AvatarBridge {
	public static final int PORT = 4457;
	private static final List<OutputStream> CLIENTS = new CopyOnWriteArrayList<>();
	private static final ArrayBlockingQueue<String> OUT = new ArrayBlockingQueue<>(64);
	private static volatile ServerSocket server;
	private static volatile boolean running;
	private static long retryAt;

	/** клавиши «левой руки» и «правой руки» — для анимации тыков */
	private static final int[] LEFT = {InputConstants.KEY_Q, InputConstants.KEY_W, InputConstants.KEY_E, InputConstants.KEY_R, InputConstants.KEY_T, InputConstants.KEY_A, InputConstants.KEY_S,
			InputConstants.KEY_D, InputConstants.KEY_F, InputConstants.KEY_G, InputConstants.KEY_Z, InputConstants.KEY_X, InputConstants.KEY_C, InputConstants.KEY_V, InputConstants.KEY_B,
			InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3, InputConstants.KEY_4, InputConstants.KEY_5, InputConstants.KEY_6, InputConstants.KEY_TAB,
			InputConstants.KEY_CAPSLOCK, InputConstants.KEY_LSHIFT, InputConstants.KEY_LCONTROL, InputConstants.KEY_SPACE, InputConstants.KEY_ESCAPE, InputConstants.KEY_GRAVE};
	private static final int[] RIGHT = {InputConstants.KEY_Y, InputConstants.KEY_U, InputConstants.KEY_I, InputConstants.KEY_O, InputConstants.KEY_P, InputConstants.KEY_H, InputConstants.KEY_J,
			InputConstants.KEY_K, InputConstants.KEY_L, InputConstants.KEY_N, InputConstants.KEY_M, InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9, InputConstants.KEY_0,
			InputConstants.KEY_RETURN, InputConstants.KEY_BACKSPACE, InputConstants.KEY_SLASH, InputConstants.KEY_PERIOD, InputConstants.KEY_COMMA, InputConstants.KEY_SEMICOLON,
			InputConstants.KEY_APOSTROPHE, InputConstants.KEY_LBRACKET, InputConstants.KEY_RBRACKET, InputConstants.KEY_MINUS, InputConstants.KEY_EQUALS,
			InputConstants.KEY_UP, InputConstants.KEY_DOWN, InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT, InputConstants.KEY_F1, InputConstants.KEY_F2, InputConstants.KEY_F3, InputConstants.KEY_F5};
	private static final boolean[] PREV = new boolean[1024];
	private static float lastYaw, lastPitch;
	private static boolean hasRot;
	private static double lastMx = Double.NaN, lastMy;
	private static int idleTicks;

	private AvatarBridge() {
	}

	public static void tick(Minecraft mc) {
		boolean on = TwitchChat.settings != null && TwitchChat.settings.avatarInput.on();
		if (!on) {
			if (running) stop();
			return;
		}
		if (!running && System.currentTimeMillis() >= retryAt) start();
		if (CLIENTS.isEmpty() || mc.getWindow() == null) {
			hasRot = false;
			lastMx = Double.NaN;
			return;
		}
		long win = mc.getWindow().handle();
		boolean focused = mc.isWindowActive();
		int tl = 0, tr = 0;
		if (focused) {
			tl = taps(win, LEFT);
			tr = taps(win, RIGHT);
		}
		boolean w = false, a = false, s = false, d = false, sp = false, sh = false;
		if (focused && mc.gui.screen() == null && mc.options != null) {
			w = mc.options.keyUp.isDown();
			a = mc.options.keyLeft.isDown();
			s = mc.options.keyDown.isDown();
			d = mc.options.keyRight.isDown();
			sp = mc.options.keyJump.isDown();
			sh = mc.options.keyShift.isDown();
		}
		boolean l = focused && mc.mouseHandler.isLeftPressed();
		boolean r = focused && mc.mouseHandler.isRightPressed();

		double dx = 0, dy = 0, pitch = 0;
		if (mc.player != null && mc.gui.screen() == null) {
			float yaw = mc.player.getYRot(), p = mc.player.getXRot();
			if (hasRot) {
				dx = Mth.wrapDegrees(yaw - lastYaw);
				dy = p - lastPitch;
			}
			lastYaw = yaw;
			lastPitch = p;
			hasRot = true;
			pitch = p;
			lastMx = Double.NaN;
		} else {
			hasRot = false;
			double[] x = {mc.mouseHandler.xpos()}, y = {mc.mouseHandler.ypos()};
			if (!Double.isNaN(lastMx)) {
				dx = (x[0] - lastMx) * 0.25;
				dy = (y[0] - lastMy) * 0.25;
			}
			lastMx = x[0];
			lastMy = y[0];
		}
		boolean any = tl + tr > 0 || dx != 0 || dy != 0 || w || a || s || d || sp || sh || l || r;
		// без действий шлём редко, чтобы не грузить
		if (!any && ++idleTicks % 10 != 0) return;
		if (any) idleTicks = 0;
		String json = String.format(Locale.ROOT,
				"{\"w\":%d,\"a\":%d,\"s\":%d,\"d\":%d,\"sp\":%d,\"sh\":%d,\"l\":%d,\"r\":%d,\"dx\":%.2f,\"dy\":%.2f,\"pitch\":%.1f,\"tl\":%d,\"tr\":%d,\"focus\":%d}",
				b(w), b(a), b(s), b(d), b(sp), b(sh), b(l), b(r), dx, dy, pitch, tl, tr, b(focused));
		OUT.offer(json);
	}

	private static int b(boolean v) {
		return v ? 1 : 0;
	}

	private static int taps(long win, int[] keys) {
		int n = 0;
		for (int k : keys) {
			boolean down = com.mojang.blaze3d.platform.InputConstants.isKeyDown(k);
			if (down && !PREV[k]) n++;
			PREV[k] = down;
		}
		return n;
	}

	private static synchronized void start() {
		if (running) return;
		try {
			ServerSocket ss = new ServerSocket(PORT, 8, InetAddress.getLoopbackAddress());
			server = ss;
			running = true;
			OUT.clear();
			Thread acc = new Thread(AvatarBridge::acceptLoop, "Aurora-AvatarBridge-accept");
			acc.setDaemon(true);
			acc.start();
			Thread snd = new Thread(AvatarBridge::sendLoop, "Aurora-AvatarBridge-send");
			snd.setDaemon(true);
			snd.start();
		} catch (Exception e) {
			retryAt = System.currentTimeMillis() + 10_000;
		}
	}

	public static synchronized void stop() {
		running = false;
		try {
			if (server != null) server.close();
		} catch (Exception ignored) {
		}
		server = null;
		for (OutputStream o : CLIENTS) {
			try {
				o.close();
			} catch (Exception ignored) {
			}
		}
		CLIENTS.clear();
	}

	private static void acceptLoop() {
		ServerSocket ss = server;
		while (running && ss != null && !ss.isClosed()) {
			try {
				Socket sock = ss.accept();
				sock.setTcpNoDelay(true);
				sock.setSoTimeout(3000);
				Thread t = new Thread(() -> handshake(sock), "Aurora-AvatarBridge-client");
				t.setDaemon(true);
				t.start();
			} catch (Exception e) {
				if (!running) return;
			}
		}
	}

	/** Свои страницы: файл с диска, OBS (http://absolute) и этот компьютер. Сайты из браузера не слушают. */
	private static boolean local(String origin) {
		return origin.isEmpty() || origin.equals("null") || origin.startsWith("file:") || origin.equals("http://absolute") || origin.matches("https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?");
	}

	private static void handshake(Socket sock) {
		try {
			BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), StandardCharsets.ISO_8859_1));
			String first = in.readLine();
			String line;
			String origin = "";
			while ((line = in.readLine()) != null && !line.isEmpty()) {
				if (line.regionMatches(true, 0, "origin:", 0, 7)) origin = line.substring(7).trim().toLowerCase(Locale.ROOT);
			}
			OutputStream out = sock.getOutputStream();
			if (!local(origin)) {
				out.write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
				out.flush();
				sock.close();
				return;
			}
			String cors = "Access-Control-Allow-Origin: *\r\nAccess-Control-Allow-Private-Network: true\r\nAccess-Control-Allow-Headers: *\r\n";
			if (first != null && first.startsWith("OPTIONS")) {
				out.write(("HTTP/1.1 204 No Content\r\n" + cors + "Content-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
				out.flush();
				sock.close();
				return;
			}
			out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nCache-Control: no-cache\r\n" + cors
					+ "Connection: keep-alive\r\n\r\nretry: 2000\n\n").getBytes(StandardCharsets.ISO_8859_1));
			out.flush();
			sock.setSoTimeout(0);
			CLIENTS.add(out);
		} catch (Exception e) {
			try {
				sock.close();
			} catch (Exception ignored) {
			}
		}
	}

	private static void sendLoop() {
		long lastPing = System.currentTimeMillis();
		while (running) {
			String msg;
			try {
				msg = OUT.poll(1, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				return;
			}
			byte[] data;
			if (msg != null) data = ("data: " + msg + "\n\n").getBytes(StandardCharsets.UTF_8);
			else if (System.currentTimeMillis() - lastPing > 5000) data = ": ping\n\n".getBytes(StandardCharsets.UTF_8);
			else continue;
			lastPing = System.currentTimeMillis();
			for (OutputStream o : CLIENTS) {
				try {
					o.write(data);
					o.flush();
				} catch (Exception e) {
					CLIENTS.remove(o);
					try {
						o.close();
					} catch (Exception ignored) {
					}
				}
			}
		}
	}
}
