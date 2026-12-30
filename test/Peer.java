import com.google.gson.*;
import io.github.jaredmdobson.concentus.*;
import kz.alish.craftofon.Pkt;
import kz.alish.craftofon.net.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

/** «Игрок с модом» для проверки: тот же код связи, что в моде, через настоящие открытые серверы. Команды приходят строками. */
public class Peer {
	static final List<Pkt> got = new CopyOnWriteArrayList<>();
	static volatile int voice, frames;
	static volatile boolean mic;
	static PhoneNet n;

	static Pkt last(String op) {
		Pkt r = null;
		for (Pkt p : got) if (p.op().equals(op)) r = p;
		return r;
	}

	public static void main(String[] a) throws Exception {
		ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor();
		PhoneNet.Media m = new PhoneNet.Media() {
			public void start() { mic = true; }
			public void add(String p) { }
			public void remove(String p) { }
			public void slow(String p, boolean s) { }
			public void voice(String p, int s, byte[] o) { if (o.length > 1) voice++; }
			public void sound(String p, String w) { }
			public void stop() { mic = false; }
		};
		Mqtt bus = new Mqtt(Mqtt.PUBLIC);
		ex.submit(() -> {
			n = new PhoneNet(Files.createTempDirectory("peer"), bus, r -> ex.execute(() -> { try { r.run(); } catch (Throwable t) { t.printStackTrace(); } }), p -> { if (p.op().equals("frame")) { frames++; if (frames == 20) try { Files.write(Path.of("/tmp/out/from_phone.jpg"), p.data()); } catch (IOException ignored) { } } else got.add(p); }, m);
			n.about(new PhoneNet.Me(a[0], "", "", ""), true);
			n.where(List.of("test server " + a[0]), x -> false);
			return null;
		}).get();
		ex.scheduleAtFixedRate(() -> { try { n.tick(); } catch (Throwable t) { t.printStackTrace(); } }, 50, 50, TimeUnit.MILLISECONDS);
		OpusEncoder enc = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_VOIP);
		enc.setBitrate(40000);
		Thread t = new Thread(() -> {
			short[] s = new short[960];
			byte[] b = new byte[1000];
			long k = 0, at = System.nanoTime();
			while (true) try {
				for (int i = 0; i < 960; i++, k++) s[i] = (short) (9000 * Math.sin(k * 2 * Math.PI * (300 + 200 * Math.sin(k / 9000.0)) / 48000));
				int l = enc.encode(s, 0, 960, b, 0, 1000);
				if (mic) n.voice(Arrays.copyOf(b, l));
				if (mic && k / 960 % 4 == 0) {
					BufferedImage im = new BufferedImage(150, 200, BufferedImage.TYPE_INT_RGB);
					Graphics2D g = im.createGraphics();
					g.setPaint(new GradientPaint(0, 0, new Color(90, 150, 230), 0, 200, new Color(70, 140, 60)));
					g.fillRect(0, 0, 150, 200);
					g.setColor(Color.ORANGE);
					g.fillRect((int) (k / 960 % 110), 90, 40, 40);
					ByteArrayOutputStream o = new ByteArrayOutputStream();
					javax.imageio.ImageIO.write(im, "jpg", o);
					byte[] j = o.toByteArray();
					ex.execute(() -> n.frame(j, j));
				}
				at += 20_000_000;
				long w = (at - System.nanoTime()) / 1_000_000;
				if (w > 0) Thread.sleep(w);
			} catch (Exception e) { e.printStackTrace(); }
		});
		t.setDaemon(true);
		t.start();
		BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
		for (String l; (l = in.readLine()) != null; ) {
			String[] c = l.split(" ", 2);
			String id = other();
			ex.submit(() -> {
				switch (c[0]) {
					case "add" -> n.add(c[1]);
					case "dial" -> n.dial(id, c[1].equals("video"));
					case "accept" -> n.accept(c[1].equals("video"));
					case "video" -> n.state(1, false);
					case "hangup" -> n.hangup();
					case "text" -> n.text(id, c[1]);
					case "allow" -> { for (JsonElement e : last("people").o().getAsJsonArray("requests")) n.allow(e.getAsJsonObject().get("pub").getAsString(), true); }
					default -> { }
				}
			}).get();
			if (c[0].equals("zero")) voice = frames = 0;
			Pkt cs = last("callstate"), ms = last("msg"), pe = last("people");
			JsonObject o = Pkt.j("online", n.online(), "me", n.me, "mic", mic, "voice", voice, "frames", frames, "friend", id == null ? "" : id);
			if (cs != null) o.add("call", cs.o());
			if (ms != null) o.add("msg", ms.o());
			if (pe != null) o.add("requests", pe.o().get("requests"));
			Pkt en = last("ended");
			if (en != null) o.add("ended", en.o());
			o.addProperty("online2", got.stream().anyMatch(p -> p.op().equals("contact") && p.o().toString().contains("\"online\":true")));
			System.out.println("@" + o);
			System.out.flush();
		}
		System.exit(0);
	}

	static String other() {
		Pkt p = last("people");
		String r = null;
		if (p != null) for (JsonElement e : p.o().getAsJsonArray("contacts")) if (!e.getAsJsonObject().get("id").getAsString().equals("helper")) r = e.getAsJsonObject().get("id").getAsString();
		return r;
	}
}
