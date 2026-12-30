package kz.alish.craftofon.client;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.craftofon.net.Clip;
import kz.alish.craftofon.render.Mc;
import kz.alish.craftofon.voice.Memo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Запись кружка: телефон можно убрать с экрана и снимать на ходу. */
public final class ClipRec {
	private static String peer;
	private static boolean enter, back;

	private ClipRec() {
	}

	/** Кому снимаем. */
	static String peer() {
		return peer;
	}

	/** Начать запись и освободить руки: ходить, смотреть и бить можно как обычно. */
	public static void start(String to) {
		if (to == null || PhoneState.call != null) return;
		peer = to;
		// Enter, которым открывали чат, не должен сразу отправить кружок
		enter = back = true;
		Memo.start();
		Cam.clipStart();
		Minecraft.getInstance().gui.setScreen(null);
	}

	public static void cancel() {
		if (!Cam.clipping()) return;
		Memo.cancel();
		Cam.clipStop();
	}

	public static void send() {
		if (!Cam.clipping()) return;
		int ms = Math.min(Cam.clipTime(), Clip.SECONDS * 1000);
		List<Clip.Frame> f = Cam.clipStop();
		byte[] s = Memo.finish();
		Memo.cancel();
		if (f.size() < 5 || ms < 700) return;
		PhoneState.net().clip(peer, new Clip(s == null ? new byte[0] : s, f).write(), Math.max(1, Math.round(ms / 1000f)));
		Snd.play("sent", 0.6f);
	}

	private static boolean down(Minecraft mc, int key) {
		return com.mojang.blaze3d.platform.InputConstants.isKeyDown(key);
	}

	static void tick() {
		if (!Cam.clipping()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || PhoneState.call != null) {
			cancel();
			return;
		}
		if (Cam.clipTime() >= Clip.SECONDS * 1000) {
			send();
			return;
		}
	}

	/** Клавиши проверяются каждый кадр: быстрое нажатие короче игрового такта. Пока открыт чат или меню, не слушаются. */
	private static void keys() {
		Minecraft mc = Minecraft.getInstance();
		boolean e = down(mc, InputConstants.KEY_RETURN) || down(mc, InputConstants.KEY_NUMPADENTER), b = down(mc, InputConstants.KEY_BACKSPACE);
		if (mc.gui.screen() == null) {
			if (e && !enter) send();
			else if (b && !back) cancel();
		}
		enter = e;
		back = b;
	}

	/** Дуга вокруг кружка: какая часть прошла. */
	static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, float part, int color) {
		int n = Math.round(r * 2.6f);
		for (int i = 0; i < n * part; i++) {
			double a = i * 2 * Math.PI / n - Math.PI / 2;
			int x = (int) Math.round(cx + Math.cos(a) * r), y = (int) Math.round(cy + Math.sin(a) * r);
			g.fill(x - 1, y - 1, x + 1, y + 1, color);
		}
	}

	/** Поверх игры: что сейчас видит камера, время и подсказки. */
	static void hud(GuiGraphicsExtractor g) {
		if (Cam.clipping()) keys();
		if (!Cam.clipping()) return;
		int ms = Cam.clipTime(), s = Math.max(64, Math.min(110, g.guiHeight() / 4)), x = 12, y = 12;
		Cam.Tex t = Cam.get("clipme");
		if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, y, s, s);
		ring(g, x + s / 2f, y + s / 2f, s / 2f + 2, 1, 0x60FFFFFF);
		ring(g, x + s / 2f, y + s / 2f, s / 2f + 2, ms / (Clip.SECONDS * 1000f), 0xFFFF5050);
		int tx = x + s + 10, ty = y + 6;
		if (System.currentTimeMillis() / 400 % 2 == 0) g.fill(tx, ty + 1, tx + 6, ty + 7, 0xFFFF4040);
		Mc.white(g, String.format("%d,%d из %d с", ms / 1000, ms / 100 % 10, Clip.SECONDS) + (Memo.error != null ? ", без звука" : ""), tx + 10, ty, 0);
		String key = PhoneClient.open.getTranslatedKeyMessage().getString();
		String[] l = {"Enter — отправить", "Backspace — не отправлять", key + " — маски и камера"};
		for (int i = 0; i < l.length; i++) Mc.text(g, l[i], tx, ty + 14 + i * 11, 0xFFE0E0E0, 0, true);
	}
}
