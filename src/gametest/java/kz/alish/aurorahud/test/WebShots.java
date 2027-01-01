package kz.alish.aurorahud.test;

import com.sun.net.httpserver.HttpServer;
import kz.alish.aurorahud.gui.MapScreen;
import kz.alish.aurorahud.map.MapScanner;
import kz.alish.aurorahud.map.MapWorlds;
import kz.alish.aurorahud.map.WebMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

/** Карта с сайта Webcraft: вместо сайта — свой сервер, который отвечает так же. */
public class WebShots implements FabricClientGameTest {
	private int failed;
	private static final String CITY = "{\"id\":1,\"title\":\"%s\",\"note\":\"Основана 30.12.2026\",\"color\":\"%s\",\"residents_count\":4,\"area\":53193,\"players\":[{\"nick\":\"Felmiko\",\"is_leader\":1},{\"nick\":\"Zario\",\"is_leader\":0}],\"coords\":\"{\\\"type\\\":\\\"FeatureCollection\\\",\\\"features\\\":[{\\\"type\\\":\\\"Feature\\\",\\\"properties\\\":{\\\"type\\\":\\\"zone\\\"},\\\"geometry\\\":{\\\"type\\\":\\\"Polygon\\\",\\\"coordinates\\\":[%s]}}]}\"}";

	private void check(String n, boolean ok) {
		System.out.println("WEBTEST " + (ok ? "ок    " : "ПЛОХО ") + n);
		if (!ok) failed++;
	}

	/** Клетка 64 блока, подписан номер: видно, что куски встали на свои места. */
	private static byte[] png(int z, int x, int y) throws Exception {
		BufferedImage i = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = i.createGraphics();
		int b = 1 << (3 - z), c = 64 / b;
		for (int q = 0; q < 512; q += c) for (int w = 0; w < 512; w += c) {
			g.setColor(new Color((q / c + w / c) % 2 == 0 ? 0x5E8F3C : 0x6FA04A));
			g.fillRect(q, w, c, c);
		}
		// океан к востоку от x = 700
		int sea = (int) ((700.0 / b) - x * 512.0);
		g.setColor(new Color(0x2B4FB0));
		if (sea < 512) g.fillRect(Math.max(0, sea), 0, 512, 512);
		g.setColor(Color.WHITE);
		g.drawRect(0, 0, 511, 511);
		g.setFont(g.getFont().deriveFont(40f));
		g.drawString(z + ": " + x + " " + y, 20, 60);
		g.dispose();
		ByteArrayOutputStream o = new ByteArrayOutputStream();
		javax.imageio.ImageIO.write(i, "png", o);
		return o.toByteArray();
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getenv("AURORA_CLEAN") != null) return;
		AtomicInteger tiles = new AtomicInteger(), same = new AtomicInteger(), on = new AtomicInteger(), data = new AtomicInteger();
		HttpServer s;
		try {
			s = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
		s.createContext("/", x -> {
			String p = x.getRequestURI().getPath();
			byte[] b = new byte[0];
			int code = 200;
			try {
				if (p.startsWith("/tiles/")) {
					String[] q = p.substring(p.indexOf("overworld/") + 10).replace(".png", "").split("[/_]");
					int z = Integer.parseInt(q[0]), tx = Integer.parseInt(q[1]), ty = Integer.parseInt(q[2]), lim = 8 >> (3 - z);
					if ("\"e1\"".equals(x.getRequestHeaders().getFirst("If-None-Match"))) {
						same.incrementAndGet();
						code = 304;
					} else if (tx >= -Math.max(1, lim) && tx < Math.max(1, lim) && ty >= -Math.max(1, lim) && ty < Math.max(1, lim)) {
						tiles.incrementAndGet();
						b = png(z, tx, ty);
						x.getResponseHeaders().add("ETag", "\"e1\"");
					}
				} else if (p.endsWith("/online")) {
					on.incrementAndGet();
					x.getResponseHeaders().add("X-WebCraft-Map-Rev", "7");
					b = "[{\"name\":\"Felmiko\",\"x\":120,\"z\":-90,\"spectator\":false,\"world\":\"normal\"},{\"name\":\"Zario\",\"x\":-700,\"z\":300,\"spectator\":false,\"world\":\"normal\"},{\"name\":\"Nether1\",\"x\":0,\"z\":60,\"spectator\":false,\"world\":\"nether\"},{\"name\":\"Hidden\",\"x\":10,\"z\":10,\"spectator\":true,\"world\":\"normal\"}]".getBytes(StandardCharsets.UTF_8);
				} else if (p.endsWith("admin-ajax.php") && new String(x.getRequestBody().readAllBytes()).equals("action=wms_get_fresh_map_data")) {
					data.incrementAndGet();
					b = ("{\"success\":true,\"data\":{\"map_rev\":7,\"cities\":{\"1\":" + CITY.formatted("Грибоморская Республика", "#06b6d4", "[[40,-200],[260,-160],[300,40],[180,20],[120,90],[30,60],[40,-200]]") + ",\"2\":"
							+ CITY.formatted("Помпея", "#f59e0b", "[[-900,200],[-500,180],[-560,520],[-880,480],[-900,200]]") + "},\"places\":[{\"title\":\"Центр столицы\",\"category_label\":\"Объект\",\"category_color\":\"#94a3b8\",\"org_title\":\"Грибоморская Республика\",\"approval_status\":\"published\",\"world\":\"overworld\",\"x\":-60,\"z\":70}]}}").getBytes(StandardCharsets.UTF_8);
				} else code = 404;
			} catch (Exception e) {
				e.printStackTrace();
				code = 500;
			}
			x.sendResponseHeaders(code, b.length == 0 ? -1 : b.length);
			if (b.length > 0) x.getResponseBody().write(b);
			x.close();
		});
		s.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
		s.start();
		WebMap.debugBase = "http://127.0.0.1:" + s.getAddress().getPort();
		c.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(2);
		});
		try (TestSingleplayerContext w = c.worldBuilder().setUseConsistentSettings(true).create()) {
			c.getInput().resizeWindow(1366, 768);
			c.runOnClient(mc -> mc.resizeGui());
			w.getServer().runCommand("tp @a 0.5 -60 0.5");
			c.setScreen(MapScreen::new);
			c.waitTicks(40);
			check("на чужом мире сайт не трогаем", tiles.get() + on.get() + data.get() == 0);
			c.setScreen(() -> null);
			c.runOnClient(mc -> {
				MapWorlds.debugServer = "play.mc-webcraft.ru";
				MapWorlds.debugSeed = 9;
				MapWorlds.reenter();
			});
			c.waitTicks(100);
			c.takeScreenshot("w0_mini");
			check("миникарта: куски есть, игроков не спрашивает", tiles.get() > 0 && on.get() == 0);
			c.setScreen(MapScreen::new);
			c.waitTicks(80);
			c.getInput().setCursorPos(900, 330);
			c.waitTicks(10);
			c.takeScreenshot("w1_site");
			check("кусков в памяти: " + c.computeOnClient(mc -> WebMap.loadedTiles()), c.computeOnClient(mc -> WebMap.loadedTiles()) > 1);
			check("государств 2, игроков 3 (наблюдатель скрыт)", WebMap.cities().size() == 2 && WebMap.online().size() == 3);
			check("граница: внутри и снаружи", WebMap.cityAt(100, -50) != null && WebMap.cityAt(-60, 70) == null);
			check("онлайн государства", WebMap.onlineOf(WebMap.cities().getFirst()) == 2);
			for (int i = 0; i < 9; i++) c.runOnClient(mc -> mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, -1));
			c.waitTicks(80);
			c.takeScreenshot("w2_far");
			c.runOnClient(mc -> MapScanner.settings.web.set(WebMap.Mode.MIX));
			for (int i = 0; i < 9; i++) c.runOnClient(mc -> mc.gui.screen().mouseScrolled(mc.gui.screen().width / 2.0, mc.gui.screen().height / 2.0, 0, 1));
			c.waitTicks(60);
			c.takeScreenshot("w3_mix");
			c.runOnClient(mc -> MapScanner.settings.web.set(WebMap.Mode.SITE));
			int was = tiles.get();
			c.waitTicks(60);
			check("одно и то же не качаем снова: " + was + " → " + tiles.get(), tiles.get() <= was + 1);
			check("ошибок связи нет", !WebMap.failed());
			check("данные взяты один раз: " + data.get(), data.get() <= 2);
			s.stop(0);
			c.waitTicks(340);
			check("сайт упал — так и сказано", WebMap.failed());
			c.takeScreenshot("w4_off");
			c.setScreen(() -> null);
			c.runOnClient(mc -> {
				MapWorlds.debugServer = null;
				MapWorlds.reenter();
			});
			c.waitTicks(20);
		}
		WebMap.debugBase = null;
		System.out.println("WEBTEST ИТОГ, ошибок: " + failed);
		if (failed > 0) throw new AssertionError("карта сайта: " + failed);
	}
}
