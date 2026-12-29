package kz.alish.craftofon.client;

import kz.alish.craftofon.render.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Поверх игры: входящий звонок, маленький телефон в руке и уведомления — как родные уведомления игры. */
final class PhoneHud {
	private static float ring, note;
	private static long last;

	private PhoneHud() {
	}

	private static void toast(GuiGraphics g, int x, int y, int w) {
		Mc.sprite(g, "toast/advancement", x, y, w, 32);
	}

	static void render(GuiGraphics g) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.screen instanceof PhoneScreen) {
			ring = note = 0;
			return;
		}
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
			Face.head(g, PhoneState.call.from, x + 8, y + 8, 16, false);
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

	/** Разговор во время игры: маленький телефон в левой руке. Управлять — открыв его. */
	private static void mini(GuiGraphics g, int w, int h, String key) {
		if (!Cfg.get().overlay) return;
		if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			String w1 = PhoneState.warning();
			if (w1 != null) Mc.text(g, w1, 6, h / 3, 0xFFFF5555, 0, true);
			return;
		}
		int bw = Math.max(72, Math.min(104, h * 2 / 7)), bh = bw * 17 / 10, x = 14 + bw / 5, y = h - bh - 34, foot = 26;
		Mc.panel(g, x, y, x + bw, y + bh);
		Mc.inset(g, x + 6, y + 6, x + bw - 6, y + bh - foot, 0xFF000000);
		if (PhoneState.talking()) CallView.stage(g, x + 6, y + 6, bw - 12, bh - foot - 6);
		else {
			PhoneScreen.wall(g, x + 6, y + 6, x + bw - 6, y + bh - foot);
			Face.head(g, PhoneState.other().id, x + bw / 2 - 16, y + (bh - foot) / 2 - 12, 32, false);
		}
		g.nextStratum();
		Mc.text(g, Mc.fit(PhoneState.title(), bw - 10), x + bw / 2, y + bh - 22, 0xFF404040, 1, false);
		Mc.text(g, Mc.fit(PhoneState.status() + " [" + key + "]", bw - 8), x + bw / 2, y + bh - 12, 0xFF1E7A1E, 1, false);
		if (PhoneState.mine().muted) {
			Mc.item(g, "goat_horn", x + 7, y + 7);
			g.nextStratum();
			Mc.item(g, "barrier", x + 7, y + 7);
		}
		String warn = PhoneState.warning();
		if (warn != null) Mc.text(g, warn, x, y - 11, 0xFFFF5555, 0, true);
	}
}
