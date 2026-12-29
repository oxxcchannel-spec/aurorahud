package kz.alish.auroraphone.client;

import kz.alish.auroraphone.render.Colors;
import kz.alish.auroraphone.render.Draw;
import kz.alish.auroraphone.render.Shapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Поверх игры: входящий звонок, маленькое окно разговора и уведомления о сообщениях. */
final class PhoneHud {
	private static float ring, note;
	private static long last;

	private PhoneHud() {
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
			int bw = 178, bh = 40, x = (w - bw) / 2, y = Math.round(-bh + (bh + 8) * ring);
			float p = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 180.0);
			Shapes.glow(g, x, y, x + bw, y + bh, 8, Colors.withAlpha(0x8A3DFF, 60 + (int) (90 * p)));
			Draw.round(g, x, y, x + bw, y + bh, 12, 0xF21A1030);
			Draw.outline(g, x, y, x + bw, y + bh, 12, 0xFF7B3BEA);
			Face.head(g, PhoneState.call.from, x + 21, y + 20, 13, false);
			Draw.bold(g, Draw.fit(PhoneState.title(), 128, 1f), x + 41, y + 7, 1f, 0xFFFFFFFF, 0);
			Draw.text(g, PhoneState.status(), x + 41, y + 18, 0.78f, 0xFFCBB6F2, 0);
			Draw.text(g, "[" + key + "] — ответить", x + 41, y + 28, 0.72f, 0xFF7AF0B0, 0);
		} else if (PhoneState.call != null) mini(g, w, g.guiHeight(), key);
		if (tn && note > 0.02f) {
			int bw = 170, bh = 34, x = w - bw - 6, y = Math.round(-bh + (bh + 6) * note);
			Draw.round(g, x, y, x + bw, y + bh, 10, 0xF21A1030);
			Draw.outline(g, x, y, x + bw, y + bh, 10, 0x80A06AFF);
			if (t.peer() != null) Face.head(g, t.peer(), x + 18, y + 17, 11, false);
			else Draw.icon(g, "phone", x + 18, y + 17, 14, 0xFFD9B8FF);
			Draw.bold(g, Draw.fit(t.title(), 128, 0.85f), x + 35, y + 6, 0.85f, 0xFFFFFFFF, 0);
			Draw.text(g, Draw.fit(t.text(), 128, 0.8f), x + 35, y + 17, 0.8f, 0xFFCBB6F2, 0);
		}
		if (PhoneState.call == null && System.currentTimeMillis() - PhoneState.endAt < 2500) {
			int bw = 150, x = w - bw - 6, y = 6 + Math.round(38 * note);
			Draw.round(g, x, y, x + bw, y + 26, 10, 0xE01A1030);
			Draw.bold(g, Draw.fit(PhoneState.endName, 138, 0.8f), x + bw / 2f, y + 4, 0.8f, 0xFFFFFFFF, 1);
			Draw.text(g, PhoneState.endText, x + bw / 2f, y + 14, 0.75f, 0xFFFF9AA6, 1);
		}
	}

	/** Разговор во время игры: маленький телефон в левой руке. Управлять — открыв его. */
	private static void mini(GuiGraphics g, int w, int h, String key) {
		if (!Cfg.get().overlay) return;
		boolean v = CallView.hasVideo() && PhoneState.talking();
		int bw = Math.max(66, Math.min(100, h * 2 / 7)), bh = bw * 17 / 10, x = 14 + bw / 5, y = h - bh - 34;
		Hand.hold((x + bw * 0.5f) / w, (y + bh * 0.8f) / h, bw / (float) w);
		Shapes.glow(g, x + 2, y + 3, x + bw - 2, y + bh, 9, 0x90000000);
		Draw.round(g, x, y, x + bw, y + bh, 9, 0xFF0A0712);
		Draw.outline(g, x, y, x + bw, y + bh, 9, 0xFF4A3A6E);
		int foot = 24;
		if (v) CallView.stage(g, x + 3, y + 6, bw - 6, bh - foot - 6);
		else {
			Draw.gradient(g, x + 3, y + 6, x + bw - 3, y + bh - foot, 0xFF2A1160, 0xFF0B0520);
			float r = bw * 0.24f;
			String o = PhoneState.other().id;
			if (kz.alish.auroraphone.voice.Voice.talking(o)) Draw.disc(g, x + bw / 2f, y + bh * 0.4f, r + 4, 0x60B46CFF);
			Face.head(g, o, x + bw / 2f, y + bh * 0.4f, r, false);
		}
		g.nextStratum();
		Draw.bold(g, Draw.fit(PhoneState.title(), bw - 12, 0.72f), x + bw / 2f, y + bh - 21, 0.72f, 0xFFFFFFFF, 1);
		Draw.text(g, Draw.fit(PhoneState.status() + "  [" + key + "]", bw - 8, 0.66f), x + bw / 2f, y + bh - 11.5f, 0.66f, 0xFF7AF0B0, 1);
		if (PhoneState.mine().muted) Draw.icon(g, "mic_off", x + bw - 11, y + 14, 9, 0xFFFF7A8A);
		String warn = PhoneState.warning();
		if (warn != null) Draw.text(g, warn, x, y - 10, 0.75f, 0xFFFFC36B, 0);
	}
}
