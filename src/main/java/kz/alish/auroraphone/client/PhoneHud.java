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
			Face.head(g, PhoneState.call.from.toString(), x + 21, y + 20, 13, false);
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

	/** Разговор во время игры: справа сверху, управлять — открыв телефон. */
	private static void mini(GuiGraphics g, int w, int h, String key) {
		if (!Cfg.get().overlay) return;
		boolean v = CallView.hasVideo() && PhoneState.talking();
		int bw = v ? 92 : 128, bh = v ? 128 : 30, x = w - bw - 6, y = 6 + (note > 0.02f ? Math.round(38 * note) : 0);
		Draw.round(g, x, y, x + bw, y + bh, 9, 0xEE1A1030);
		PhoneState.Member m = PhoneState.mine();
		if (v) {
			CallView.stage(g, x + 3, y + 3, bw - 6, bh - 18, 1, 0, 0, false);
			Draw.text(g, PhoneState.status(), x + 7, y + bh - 11.5f, 0.75f, 0xFF7AF0B0, 0);
			Draw.text(g, "[" + key + "]", x + bw - 6, y + bh - 11.5f, 0.7f, 0xFFB9A9DC, 2);
		} else {
			Face.head(g, PhoneState.others().isEmpty() ? PhoneState.HELPER : PhoneState.others().getFirst().id.toString(), x + 15, y + 15, 10, false);
			Draw.bold(g, Draw.fit(PhoneState.title(), 90, 0.8f), x + 30, y + 5, 0.8f, 0xFFFFFFFF, 0);
			Draw.text(g, PhoneState.status(), x + 30, y + 16, 0.75f, 0xFF7AF0B0, 0);
			Draw.text(g, "[" + key + "]", x + bw - 6, y + 16, 0.7f, 0xFFB9A9DC, 2);
		}
		if (m != null && m.muted) Draw.icon(g, "mic_off", x + bw - 10, y + (v ? 10 : 9), 8, 0xFFFF7A8A);
		String warn = PhoneState.talking() ? PhoneState.voiceWarning() : null;
		if (warn != null) Draw.text(g, warn, w - 6, y + bh + 3, 0.8f, 0xFFFFC36B, 2);
		Draw.outline(g, x, y, x + bw, y + bh, 9, 0x907B3BEA);
	}
}
