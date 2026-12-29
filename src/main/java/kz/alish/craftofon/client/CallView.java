package kz.alish.craftofon.client;

import kz.alish.craftofon.render.Mc;
import kz.alish.craftofon.voice.Voice;
import net.minecraft.client.gui.GuiGraphics;

/** Картинка разговора: собеседник и своё окошко. Общая для большого телефона и маленького в руке. */
final class CallView {
	private CallView() {
	}

	static boolean hasVideo() {
		return PhoneState.call != null && (PhoneState.mine().video != 0 || PhoneState.other().video != 0);
	}

	private static void tile(GuiGraphics g, PhoneState.Member m, int x, int y, int w, int h) {
		if (m.video != 0) {
			g.fill(x, y, x + w, y + h, 0xFF000000);
			Cam.Tex t = Cam.get("frame" + m.id);
			if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, y, w, h);
			else Mc.white(g, w > 90 ? "Включаю камеру…" : "…", x + w / 2, y + h / 2 - 4, 1);
		} else {
			PhoneScreen.wall(g, x, y, x + w, y + h);
			int s = Math.max(8, Math.min(w, h) * 2 / 5 / 8 * 8);
			Face.head(g, m.id, x + (w - s) / 2, y + (h - s) / 2, s, !m.in);
		}
		if (Voice.talking(m.id)) Mc.frame(g, x, y, x + w, y + h, 0xFF55FF55);
	}

	static void stage(GuiGraphics g, int x, int y, int w, int h) {
		tile(g, PhoneState.other(), x, y, w, h);
		PhoneState.Member m = PhoneState.mine();
		if (m.video == 0) return;
		g.nextStratum();
		int sw = w * 2 / 7, sh = sw * 4 / 3, sx = x + w - sw - 4, sy = y + h - sh - 4;
		g.fill(sx - 1, sy - 1, sx + sw + 1, sy + sh + 1, 0xFFFFFFFF);
		tile(g, m, sx, sy, sw, sh);
		g.nextStratum();
	}
}
