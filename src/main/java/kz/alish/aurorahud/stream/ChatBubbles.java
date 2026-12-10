package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Сообщения из чата Twitch — карточками рядом с игроком в мире (и/или на экране). */
public final class ChatBubbles {
	private record Bubble(TwitchChat.Msg msg, List<String> lines, long born) {
	}

	private static final List<Bubble> BUBBLES = new ArrayList<>();
	private static final int MAX_W = 170;

	private ChatBubbles() {
	}

	static void onMessage(Minecraft mc, TwitchChat.Msg m) {
		var s = TwitchChat.settings;
		if (s == null || !s.chat.on()) return;
		BUBBLES.add(new Bubble(m, wrap(m.text(), MAX_W), System.currentTimeMillis()));
		while (BUBBLES.size() > 12) BUBBLES.remove(0);
		if (s.sound.on() && mc.getSoundManager() != null) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.9f, 0.25f));
		}
	}

	private static List<String> wrap(String text, int maxW) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			while (Draw.width(word) > maxW && word.length() > 1) {
				// очень длинное слово — режем
				int cut = word.length();
				while (cut > 1 && Draw.width(word.substring(0, cut)) > maxW) cut--;
				if (!line.isEmpty()) {
					out.add(line.toString());
					line.setLength(0);
				}
				out.add(word.substring(0, cut));
				word = word.substring(cut);
			}
			String test = line.isEmpty() ? word : line + " " + word;
			if (Draw.width(test) > maxW && !line.isEmpty()) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else line = new StringBuilder(test);
			if (out.size() >= 4) break;
		}
		if (!line.isEmpty() && out.size() < 5) out.add(line.toString());
		if (out.size() > 5) out = out.subList(0, 5);
		return out;
	}

	public static void renderHud(GuiGraphics g, Projector proj, Minecraft mc) {
		var s = TwitchChat.settings;
		if (s == null || !s.chat.on() || mc.player == null) return;
		long now = System.currentTimeMillis();
		long life = s.seconds.i() * 1000L;
		BUBBLES.removeIf(b -> now - b.born > life);
		if (BUBBLES.isEmpty()) return;
		int n = Math.min(s.count.i(), BUBBLES.size());
		List<Bubble> show = BUBBLES.subList(BUBBLES.size() - n, BUBBLES.size());
		var place = s.place.e();
		if (place != StreamSettings.Place.SCREEN) drawWorld(g, proj, mc, show, now, life);
		if (place != StreamSettings.Place.WORLD) drawStack(g, show, 6, (int) (g.guiHeight() * 0.32f), s.scale.f() * 0.85f, now, life, false);
	}

	private static void drawWorld(GuiGraphics g, Projector proj, Minecraft mc, List<Bubble> show, long now, long life) {
		var s = TwitchChat.settings;
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		var p = mc.player;
		Vec3 pos = p.getPosition(pt);
		boolean first = mc.options.getCameraType().isFirstPerson();
		float yaw = first ? p.getViewYRot(pt) : Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
		double yr = Math.toRadians(yaw);
		// вперёд и вправо в мировых осях
		double fx = -Math.sin(yr), fz = Math.cos(yr);
		double rx = -fz, rz = fx;
		double side = s.side.e() == StreamSettings.Side.RIGHT ? 1 : -1;
		double sc = Math.max(0.3, p.getScale());
		double ahead = first ? 1.6 : 0.2, out = first ? 1.05 : 1.0;
		double ax = pos.x + rx * side * out * sc + fx * ahead * sc;
		double ay = pos.y + (first ? p.getEyeHeight() + 0.1 : p.getBbHeight() + 0.25);
		double az = pos.z + rz * side * out * sc + fz * ahead * sc;
		double[] sp = proj.project(ax, ay, az);
		if (sp[2] < 0.15) return;
		float k = (float) Mth.clamp(3.2 / sp[2], 0.5, 1.35) * s.scale.f();
		drawStack(g, show, (int) sp[0], (int) sp[1], k, now, life, true);
	}

	/** Стопка карточек: новые снизу. world=true — якорь внизу по центру карточки, иначе слева вверху. */
	private static void drawStack(GuiGraphics g, List<Bubble> show, int ax, int ay, float k, long now, long life, boolean world) {
		g.pose().pushMatrix();
		g.pose().translate(ax, ay);
		g.pose().scale(k, k);
		int y = 0;
		int[] heights = new int[show.size()];
		for (int i = 0; i < show.size(); i++) heights[i] = 14 + show.get(i).lines.size() * 10;
		if (!world) {
			// на экране — сверху вниз, новые внизу
			for (int i = 0; i < show.size(); i++) {
				card(g, show.get(i), 0, y, now, life, false);
				y += heights[i] + 4;
			}
		} else {
			// в мире — снизу вверх от якоря, новые ближе к якорю
			for (int i = show.size() - 1; i >= 0; i--) {
				y -= heights[i];
				card(g, show.get(i), 0, y, now, life, true);
				y -= 4;
			}
		}
		g.pose().popMatrix();
		Draw.alpha = 1f;
	}

	private static void card(GuiGraphics g, Bubble b, int x, int y, long now, long life, boolean centered) {
		long age = now - b.born;
		float a = Math.min(1f, age / 180f) * Math.min(1f, (life - age) / 700f);
		if (a <= 0.02f) return;
		float slide = (1f - Math.min(1f, age / 220f)) * 10f;
		String nick = b.msg.nick();
		int tw = Draw.width(nick);
		for (String l : b.lines) tw = Math.max(tw, Draw.width(l));
		int w = tw + 14, h = 14 + b.lines.size() * 10;
		int x0 = centered ? x - w / 2 : x;
		int y0 = (int) (y + slide);
		Draw.alpha = a;
		Draw.round(g, x0, y0, x0 + w, y0 + h, 5, 0xD8120A1E);
		Draw.round(g, x0, y0, x0 + 3, y0 + h, 2, b.msg.color());
		Draw.outline(g, x0, y0, x0 + w, y0 + h, 5, Colors.withAlpha(b.msg.color(), 110));
		String prefix = b.msg.broadcaster() ? "★ " : b.msg.mod() ? "⚔ " : "";
		Draw.text(g, prefix + nick, x0 + 8, y0 + 3, b.msg.color());
		int ly = y0 + 14;
		for (String l : b.lines) {
			Draw.text(g, l, x0 + 8, ly, 0xFFF2ECFF);
			ly += 10;
		}
		if (centered) {
			// хвостик к игроку
			int cx = x0 + w / 2;
			Draw.rect(g, cx - 2, y0 + h, cx + 2, y0 + h + 2, 0xD8120A1E);
			Draw.rect(g, cx - 1, y0 + h + 2, cx + 1, y0 + h + 3, 0xD8120A1E);
		}
	}
}
