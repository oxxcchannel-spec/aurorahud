package kz.alish.auroraphone.client;

import kz.alish.auroraphone.render.Colors;
import kz.alish.auroraphone.render.Draw;
import kz.alish.auroraphone.voice.VoiceBridge;
import net.minecraft.client.gui.GuiGraphics;

import java.util.List;

/** Картинка разговора: плитки участников. Общая для большого телефона и маленького окошка в углу. */
final class CallView {
	private CallView() {
	}

	static boolean hasVideo() {
		if (PhoneState.call == null) return false;
		for (PhoneState.Member m : PhoneState.call.members) if (m.in && m.video != 0) return true;
		return false;
	}

	/** Плитка одного участника. */
	static void tile(GuiGraphics g, PhoneState.Member m, int x, int y, int w, int h, float k, float ox, float oy, boolean label) {
		boolean me = m.id.equals(PhoneState.me());
		boolean talk = VoiceBridge.talking(m.id);
		if (m.video == 2 && !me) {
			Draw.rect(g, x, y, x + w, y + h, 0xFF0B0714);
			Cam.Tex t = Cam.get("frame" + m.id);
			if (t != null) Draw.cover(g, t.id(), t.w(), t.h(), x, y, w, h);
			else Draw.text(g, "Включаю камеру…", x + w / 2f, y + h / 2f - 4, 0.8f, 0xFFB9A9DC, 1);
		} else if (m.video == 2) {
			Draw.gradient(g, x, y, x + w, y + h, 0xFF2B1B55, 0xFF140A2C);
			Draw.icon(g, "camera", x + w / 2f, y + h / 2f - (h > 50 ? 5 : 0), Math.min(w, h) * 0.3f, 0xFFD9B8FF);
			if (h > 50) Draw.text(g, "видят твой экран", x + w / 2f, y + h / 2f + 9, 0.62f, 0xFFB9A9DC, 1);
		} else if (m.video == 1) Face.camera(g, m, x, y, w, h, k, ox, oy);
		else {
			Draw.gradient(g, x, y, x + w, y + h, 0xFF2A1A52, 0xFF120925);
			float r = Math.min(w, h) * 0.27f;
			if (talk) {
				float p = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 90.0);
				Draw.disc(g, x + w / 2f, y + h / 2f - 4, r + 4 + p * 3, 0x50B46CFF);
			}
			Face.head(g, m.id.toString(), x + w / 2f, y + h / 2f - 4, r, !m.in);
		}
		if (label) {
			// подпись поверх модели — в следующем слое
			g.nextStratum();
			String n = Draw.fit(me ? "Ты" : m.name, w - (m.muted ? 20 : 10), 0.68f);
			float nw = Draw.width(n, 0.68f) + (m.muted ? 8 : 0);
			Draw.round(g, x + 3, y + h - 12, (int) (x + 9 + nw), y + h - 3, 4, 0x99000000);
			Draw.text(g, n, x + 6, y + h - 10.5f, 0.68f, m.in ? 0xFFFFFFFF : 0xFFB9A9DC, 0);
			if (m.muted) Draw.icon(g, "mic_off", x + 3 + nw, y + h - 7.6f, 6, 0xFFFF7A8A);
			if (!m.in) Draw.text(g, "звоню…", x + w / 2f, y + 6, 0.6f, 0xFFB9A9DC, 1);
		}
		if (talk && m.video != 0) Draw.outline(g, x, y, x + w, y + h, 3, 0xFFB46CFF);
	}

	/** Все собеседники сеткой, поверх — своё окошко. */
	static void stage(GuiGraphics g, int x, int y, int w, int h, float k, float ox, float oy, boolean self) {
		List<PhoneState.Member> o = PhoneState.others();
		int n = o.size();
		if (n == 0) return;
		int cols = n <= 2 ? 1 : 2, rows = (n + cols - 1) / cols;
		for (int i = 0; i < n; i++) {
			int c = i % cols, r = i / cols;
			boolean last = i == n - 1 && cols == 2 && n % 2 == 1;
			int x1 = x + c * w / cols, x2 = last ? x + w : x + (c + 1) * w / cols, y1 = y + r * h / rows, y2 = y + (r + 1) * h / rows;
			tile(g, o.get(i), x1, y1, x2 - x1 - (c + 1 < cols && !last ? 1 : 0), y2 - y1 - (r + 1 < rows ? 1 : 0), k, ox, oy, n > 1);
		}
		PhoneState.Member m = PhoneState.mine();
		if (self && m != null && m.in && m.video != 0) {
			g.nextStratum();
			int sw = 40, sh = 54, sx = x + w - sw - 6, sy = y + h - sh - 6;
			Draw.round(g, sx - 1, sy - 1, sx + sw + 1, sy + sh + 1, 3, Colors.withAlpha(0xFFFFFF, 120));
			tile(g, m, sx, sy, sw, sh, k, ox, oy, false);
		}
		g.nextStratum();
	}
}
