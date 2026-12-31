package kz.alish.craftofon.client;

import kz.alish.craftofon.render.Icon;
import kz.alish.craftofon.render.Mc;
import kz.alish.craftofon.voice.Voice;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Картинка разговора: один собеседник во весь экран или группа сеткой, поверх — своё окошко. */
final class CallView {
	private CallView() {
	}

	static boolean hasVideo() {
		return PhoneState.call != null && PhoneState.call.members.stream().anyMatch(m -> m.video != 0);
	}

	static void tile(GuiGraphicsExtractor g, PhoneState.Member m, int x, int y, int w, int h, boolean label) {
		if (m.video != 0 && m.in) {
			g.fill(x, y, x + w, y + h, 0xFF000000);
			Cam.Tex t = Cam.get("frame" + m.id);
			if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, y, w, h);
			else Mc.white(g, w > 90 ? "Включаю камеру…" : "…", x + w / 2, y + h / 2 - 4, 1);
		} else {
			PhoneScreen.wall(g, x, y, x + w, y + h);
			int s = Math.max(8, Math.min(w, h) / 2 / 8 * 8);
			Face.head(g, m.id, x + (w - s) / 2, y + (h - s) / 2 - (label ? 5 : 0), s, !m.in);
		}
		if (Voice.talking(m.id)) Mc.frame(g, x, y, x + w, y + h, 0xFF55FF55);
		if (label) {
			g.nextStratum();
			g.fill(x, y + h - 11, x + w, y + h, 0x90000000);
			Mc.text(g, Mc.fit(m.in ? PhoneState.nameOf(m.id) : "звоню…", w - (m.muted ? 16 : 4)), x + 3, y + h - 9, m.in ? 0xFFFFFFFF : 0xFFFFFF55, 0, true);
			if (m.muted) Icon.off(g, "mic", x + w - 8, y + h - 6, 0xFFFFFFFF);
		} else if (m.muted && w > 60) Icon.off(g, "mic", x + 10, y + h - 10, 0xFFFFFFFF);
	}

	static void stage(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		List<PhoneState.Member> o = PhoneState.others();
		int n = o.size(), cols = n < 3 ? 1 : 2, rows = (n + cols - 1) / cols;
		for (int i = 0; i < n; i++) {
			boolean wide = i == n - 1 && n % cols == 1;
			int x1 = x + i % cols * w / cols, x2 = wide ? x + w : x + (i % cols + 1) * w / cols, y1 = y + i / cols * h / rows, y2 = y + (i / cols + 1) * h / rows;
			tile(g, o.get(i), x1, y1, x2 - x1, y2 - y1, n > 1);
		}
		PhoneState.Member m = PhoneState.mine();
		if (m.video == 0) return;
		g.nextStratum();
		int sw = w * 2 / 7, sh = sw * 4 / 3, sx = x + w - sw - 4, sy = y + 4;
		Mc.rr(g, sx - 2, sy - 2, sx + sw + 2, sy + sh + 2, 3, 0xFFFFFFFF);
		tile(g, m, sx, sy, sw, sh, false);
		g.nextStratum();
	}
}
