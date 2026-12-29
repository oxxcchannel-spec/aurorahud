package kz.alish.auroraphone.client;

import kz.alish.auroraphone.render.Colors;
import kz.alish.auroraphone.render.Draw;
import kz.alish.auroraphone.voice.Voice;
import net.minecraft.client.gui.GuiGraphics;

/** Картинка разговора: собеседник и своё окошко. Общая для большого телефона и маленького в руке. */
final class CallView {
	private CallView() {
	}

	static boolean hasVideo() {
		return PhoneState.call != null && (PhoneState.mine().video != 0 || PhoneState.other().video != 0);
	}

	private static void tile(GuiGraphics g, PhoneState.Member m, int x, int y, int w, int h) {
		boolean talk = Voice.talking(m.id);
		if (m.video != 0) {
			Draw.rect(g, x, y, x + w, y + h, 0xFF0B0714);
			Cam.Tex t = Cam.get("frame" + m.id);
			if (t != null) Draw.cover(g, t.id(), t.w(), t.h(), x, y, w, h);
			else Draw.text(g, w > 60 ? "Включаю камеру…" : "…", x + w / 2f, y + h / 2f - 4, 0.8f, 0xFFB9A9DC, 1);
			if (talk) Draw.outline(g, x, y, x + w, y + h, 3, 0xFFB46CFF);
			return;
		}
		Draw.gradient(g, x, y, x + w, y + h, 0xFF2A1A52, 0xFF120925);
		float r = Math.min(w, h) * 0.27f;
		if (talk) Draw.disc(g, x + w / 2f, y + h / 2f - 4, r + 5.5f + 1.5f * (float) Math.sin(System.currentTimeMillis() / 90.0), 0x50B46CFF);
		Face.head(g, m.id, x + w / 2f, y + h / 2f - 4, r, !m.in);
	}

	static void stage(GuiGraphics g, int x, int y, int w, int h) {
		tile(g, PhoneState.other(), x, y, w, h);
		PhoneState.Member m = PhoneState.mine();
		if (m.video == 0) return;
		g.nextStratum();
		int sw = w * 2 / 7, sh = sw * 4 / 3, sx = x + w - sw - 5, sy = y + h - sh - 5;
		Draw.round(g, sx - 1, sy - 1, sx + sw + 1, sy + sh + 1, 3, Colors.withAlpha(0xFFFFFF, 120));
		tile(g, m, sx, sy, sw, sh);
		g.nextStratum();
	}
}
