package kz.alish.craftofon.client;

import kz.alish.craftofon.render.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Поверх игры: входящий звонок, маленький телефон в руке и уведомления — как родные уведомления игры. */
final class PhoneHud {
	private static float ring, note;
	private static long last;

	private PhoneHud() {
	}

	private static void toast(GuiGraphicsExtractor g, int x, int y, int w) {
		Mc.sprite(g, "toast/advancement", x, y, w, 32);
	}

	static void render(GuiGraphicsExtractor g) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.gui.screen() instanceof PhoneScreen) {
			ring = note = 0;
			return;
		}
		way(g, mc);
		ClipRec.hud(g);
		boolean rg = PhoneState.ringing();
		ring += ((rg ? 1 : 0) - ring) * Math.min(1, dt * 10);
		PhoneState.Toast t = PhoneState.toast;
		boolean tn = t != null && System.currentTimeMillis() - t.at() < 5000 && !rg;
		note += ((tn ? 1 : 0) - note) * Math.min(1, dt * 10);
		int w = g.guiWidth();
		String key = PhoneClient.open.getTranslatedKeyMessage().getString();
		if (rg) {
			int bw = 180, x = (w - bw) / 2, y = Math.round(-32 + 38 * ring);
			toast(g, x, y, bw);
			if (System.currentTimeMillis() / 300 % 2 == 0) g.fill(x + 6, y + 6, x + 26, y + 26, 0xFF55FF55);
			Face.head(g, PhoneState.call.main, x + 8, y + 8, 16, false);
			Mc.text(g, Mc.fit(PhoneState.title(), 144), x + 31, y + 7, 0xFFFFFF55, 0, false);
			Mc.text(g, Mc.fit((PhoneState.call.video ? "Видеозвонок" : "Звонок") + ", ответить: " + key, 146), x + 31, y + 18, 0xFFFFFFFF, 0, false);
		} else if (PhoneState.call != null) mini(g, w, g.guiHeight(), key);
		if (tn && note > 0.02f) {
			int bw = 160, x = w - bw, y = Math.round(-32 + 32 * note);
			toast(g, x, y, bw);
			if (t.peer() != null) Face.head(g, t.peer(), x + 8, y + 8, 16, false);
			else Mc.item(g, "writable_book", x + 8, y + 8);
			Mc.text(g, Mc.fit(t.title(), 124), x + 30, y + 7, 0xFFFFFF55, 0, false);
			Mc.text(g, Mc.fit(t.text(), 124), x + 30, y + 18, 0xFFFFFFFF, 0, false);
		}
		if (PhoneState.call == null && System.currentTimeMillis() - PhoneState.endAt < 2500) {
			int bw = 160, x = w - bw, y = Math.round(32 * note);
			toast(g, x, y, bw);
			Mc.item(g, "goat_horn", x + 8, y + 8);
			Mc.text(g, Mc.fit(PhoneState.endName, 124), x + 30, y + 7, 0xFFFFFF55, 0, false);
			Mc.text(g, PhoneState.endText, x + 30, y + 18, 0xFFFFFFFF, 0, false);
		}
	}

	/** Метка: стрелка, куда идти, и сколько осталось. */
	private static void way(GuiGraphicsExtractor g, Minecraft mc) {
		PhoneState.Mark m = PhoneState.mark;
		if (m == null || mc.gui.hud.isHidden()) return;
		int cx = g.guiWidth() / 2, y = 42;
		String s;
		if (!mc.player.level().dimension().identifier().toString().equals(m.world())) s = m.who() + ": в другом мире";
		else {
			double dx = m.x() + 0.5 - mc.player.getX(), dy = m.y() - mc.player.getY(), dz = m.z() + 0.5 - mc.player.getZ(), d = Math.sqrt(dx * dx + dz * dz);
			if (d < 4 && Math.abs(dy) < 6) {
				PhoneState.mark = null;
				Snd.play("connect", 0.6f);
				return;
			}
			double turn = Math.toDegrees(Math.atan2(dz, dx)) - 90 - mc.player.getYRot();
			s = "↑↗→↘↓↙←↖".charAt(Math.floorMod(Math.round((float) turn / 45), 8)) + " " + m.who() + ": " + Math.round(d) + " м";
		}
		int w = Mc.width(s) + 24;
		Mc.rr(g, cx - w / 2 - 2, y, cx + w / 2 + 2, y + 18, 6, 0xA0101018);
		Mc.item(g, "compass", cx - w / 2 + 1, y + 1);
		Mc.white(g, s, cx - w / 2 + 20, y + 5, 0);
	}

	/** Разговор во время игры: маленький телефон в левой руке. Управлять — открыв его. */
	private static void mini(GuiGraphicsExtractor g, int w, int h, String key) {
		if (!Cfg.get().overlay) return;
		if (Minecraft.getInstance().options.getCameraType().isFirstPerson() && Hand.drawn()) {
			String w1 = PhoneState.warning();
			if (w1 != null) Mc.text(g, w1, 6, h / 3, 0xFFFF5555, 0, true);
			return;
		}
		int bw = Math.max(60, Math.min(72, h / 5)), bh = bw * 17 / 10, x = 14 + bw / 5, y = h - bh - 34, foot = 26;
		Mc.grad(g, x, y, x + bw, y + bh, 8, Mc.shade(Look.body(), 0.1f), Mc.shade(Look.body(), -0.12f));
		Mc.ring(g, x, y, x + bw, y + bh, 8, Mc.shade(Look.body(), 0.4f));
		g.fill(x + 5, y + 5, x + bw - 5, y + bh - foot + 1, 0xFF08080B);
		if (PhoneState.talking()) CallView.stage(g, x + 6, y + 6, bw - 12, bh - foot - 6);
		else {
			PhoneScreen.wall(g, x + 6, y + 6, x + bw - 6, y + bh - foot);
			Face.head(g, PhoneState.other().id, x + bw / 2 - 16, y + (bh - foot) / 2 - 12, 32, false);
		}
		g.nextStratum();
		Mc.text(g, Mc.fit(PhoneState.title(), bw - 10), x + bw / 2, y + bh - 22, Look.ink(), 1, false);
		Mc.text(g, Mc.fit(PhoneState.status() + " [" + key + "]", bw - 8), x + bw / 2, y + bh - 12, Look.ink() == 0xFFFFFFFF ? 0xFF7DF59A : 0xFF1E7A1E, 1, false);
		if (PhoneState.mine().muted) {
			Mc.item(g, "goat_horn", x + 7, y + 7);
			g.nextStratum();
			Mc.item(g, "barrier", x + 7, y + 7);
		}
		String warn = PhoneState.warning();
		if (warn != null) Mc.text(g, warn, x, y - 11, 0xFFFF5555, 0, true);
	}
}
