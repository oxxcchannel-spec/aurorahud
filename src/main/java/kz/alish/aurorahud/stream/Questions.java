package kz.alish.aurorahud.stream;

import com.google.gson.JsonObject;
import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Shapes;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Очередь вопросов зрителей. Текущий висит в мире рядом с игроком, пока на него не ответят или не уберут. */
public final class Questions {
	public static final class Question {
		public final TwitchChat.Msg msg;
		/** Написанный ответ (null — ещё нет). */
		public String answer;
		long answeredAt, born = System.currentTimeMillis();

		Question(TwitchChat.Msg msg) {
			this.msg = msg;
		}
	}

	private static final int MAX = 100;
	public static final List<Question> LIST = new ArrayList<>();
	private static int cur;
	/** Последний убранный — чтобы вернуть. */
	private static Question removed;
	private static int removedAt;
	public static KeyMapping doneKey, nextKey, prevKey, answerKey, listKey;

	private Questions() {
	}

	public static Question current() {
		if (LIST.isEmpty()) return null;
		cur = Math.floorMod(cur, LIST.size());
		return LIST.get(cur);
	}

	public static int index() {
		return cur;
	}

	/** @return true, если это вопрос (попал в очередь или уже был там). */
	static boolean onMessage(Minecraft mc, TwitchChat.Msg m) {
		var s = TwitchChat.settings;
		if (m.broadcaster() || !s.chat.on() || !s.questions.on() || !(m.ask() || StreamFeed.isAsk(m.text()))) return false;
		for (Question q : LIST) if (q.msg.user().equals(m.user()) && q.msg.text().equalsIgnoreCase(m.text())) return true;
		add(m, false);
		if (!m.past() && s.sound.on()) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f, 0.4f));
		return true;
	}

	/** Поставить в очередь; now — сразу показать. */
	public static Question add(TwitchChat.Msg m, boolean now) {
		for (Question q : LIST) if (q.msg == m) {
			if (now) show(q);
			return q;
		}
		Question q = new Question(m);
		LIST.add(q);
		if (LIST.size() > MAX) {   // выкидываем самый старый, но не тот, что на экране
			int i = cur == 0 ? 1 : 0;
			LIST.remove(i);
			if (i < cur) cur--;
		}
		if (now) show(q);
		return q;
	}

	public static void show(Question q) {
		int i = LIST.indexOf(q);
		if (i < 0) return;
		cur = i;
		q.born = System.currentTimeMillis();
		mirror(q);
	}

	public static void step(int d) {
		if (LIST.isEmpty()) return;
		cur = Math.floorMod(cur + d, LIST.size());
		show(LIST.get(cur));
	}

	public static void answer(Question q, String text) {
		if (!LIST.contains(q) || text.isBlank()) return;
		q.answer = text.strip();
		q.answeredAt = System.currentTimeMillis();
		show(q);
	}

	public static void remove(Question q) {
		int i = LIST.indexOf(q);
		if (i < 0) return;
		LIST.remove(i);
		if (i < cur) cur--;
		removed = q;
		removedAt = i;
		unmirror(q);
		Question c = current();
		if (c != null && i == cur) c.born = System.currentTimeMillis();
	}

	public static boolean canUndo() {
		return removed != null;
	}

	public static void undo() {
		if (removed == null) return;
		Question q = removed;
		removed = null;
		q.answer = null;
		LIST.add(Math.min(removedAt, LIST.size()), q);
		show(q);
	}

	public static void clear() {
		LIST.forEach(Questions::unmirror);
		LIST.clear();
		removed = null;
		cur = 0;
	}

	static void erase(Predicate<TwitchChat.Msg> bad) {
		for (Question q : List.copyOf(LIST)) if (bad.test(q.msg)) {
			remove(q);
			removed = null;
		}
	}

	// ---- накладка в OBS ----

	/** На сцене «Разговоры» игры не видно — там вопрос показывает накладка. На игровой сцене его и так видно в мире. */
	private static void mirror(Question q) {
		JsonObject st = TikTokChat.state();
		if (!TwitchChat.settings.obs.on() || st == null || !st.has("scene") || !st.get("scene").getAsString().contains("Разговоры")) return;
		JsonObject d = new JsonObject();
		d.addProperty("a", "pin");
		d.addProperty("name", q.msg.nick());
		d.addProperty("text", q.msg.text());
		if (q.answer != null) d.addProperty("z", q.answer);
		TikTokChat.ui(d);
	}

	private static void unmirror(Question q) {
		JsonObject st = TikTokChat.state();
		if (!TwitchChat.settings.obs.on() || st == null) return;
		try {
			JsonObject d = new JsonObject();
			if (st.get("cur") instanceof JsonObject c && c.get("t").getAsString().equals(q.msg.text()) && st.get("kind").getAsString().equals("ask")) {
				d.addProperty("a", "hide");
				TikTokChat.ui(d);
				return;
			}
			for (var e : st.getAsJsonArray("q")) if (e.getAsJsonObject().get("t").getAsString().equals(q.msg.text())) {
				d.addProperty("a", "drop");
				d.add("i", e.getAsJsonObject().get("i"));
				TikTokChat.ui(d);
				return;
			}
		} catch (RuntimeException ignored) {
			// накладка другой версии
		}
	}

	// ---- клавиши ----

	public static void tick(Minecraft mc) {
		var s = TwitchChat.settings;
		// ответ повисел — вопрос закрыт
		for (Question q : List.copyOf(LIST)) if (q.answer != null && System.currentTimeMillis() - q.answeredAt > s.answerSeconds.i() * 1000L && !(mc.screen instanceof StreamChatScreen)) remove(q);
		boolean free = mc.screen == null && mc.player != null;
		while (doneKey.consumeClick()) if (free && current() != null) {
			remove(current());
			mc.gui.setOverlayMessage(Component.literal(LIST.isEmpty() ? "✔ Вопросов больше нет" : "✔ Убрал. Осталось вопросов: " + LIST.size()), false);
		}
		while (nextKey.consumeClick()) if (free) step(1);
		while (prevKey.consumeClick()) if (free) step(-1);
		while (answerKey.consumeClick()) if (free && current() != null) ask(mc, current(), null);
		while (listKey.consumeClick()) if (free) mc.setScreen(new StreamChatScreen(null));
	}

	/** Окно ввода ответа. */
	public static void ask(Minecraft mc, Question q, net.minecraft.client.gui.screens.Screen parent) {
		mc.setScreen(new kz.alish.aurorahud.gui.TextInputScreen(parent, "Ответ для " + q.msg.nick() + ": " + Draw.fit(q.msg.text(), 260), q.answer == null ? "" : q.answer, 160, t -> answer(q, t)));
	}

	static String key(KeyMapping k) {
		if (k == null || k.isUnbound()) return "";
		return switch (KeyBindingHelper.getBoundKeyOf(k).getName()) {
			case "key.keyboard.up" -> "↑";
			case "key.keyboard.down" -> "↓";
			case "key.keyboard.left" -> "←";
			case "key.keyboard.right" -> "→";
			default -> k.getTranslatedKeyMessage().getString();
		};
	}

	// ---- карточка в мире ----

	static void render(GuiGraphics g, Projector proj, Minecraft mc, boolean otherSide) {
		var s = TwitchChat.settings;
		Question q = current();
		if (!s.questions.on() || q == null) return;
		float[] a = ChatBubbles.anchor(proj, mc, otherSide);
		if (a == null) return;
		int max = 190;
		List<String> lines = ChatBubbles.wrap(q.msg.text(), max, 11), ans = q.answer == null ? List.of() : ChatBubbles.wrap(q.answer, max - 10, 6);
		String head = q.msg.nick(), count = LIST.size() > 1 ? cur + 1 + " из " + LIST.size() : "";
		List<String> hint = new ArrayList<>();
		if (s.hints.on()) {
			String[][] h = {{key(doneKey), "убрать"}, {key(answerKey), "ответить"}, {LIST.size() > 1 ? key(nextKey) : "", "дальше"}};
			for (String[] x : h) if (!x[0].isEmpty()) hint.add(x[0] + " " + x[1]);
		}
		String hints = String.join("   ", hint);
		int w = Math.max(90, Draw.width(head) + 24 + (count.isEmpty() ? 0 : Draw.width(count) + 10));
		for (String l : lines) w = Math.max(w, Draw.width(l) + 16);
		for (String l : ans) w = Math.max(w, Draw.width(l) + 26);
		w = Math.max(w, Math.round(Draw.width(hints) * 0.75f) + 16);
		int h = 20 + lines.size() * 10 + (ans.isEmpty() ? 0 : ans.size() * 10 + 9) + 4;
		int full = h + (hints.isEmpty() ? 0 : 13);
		float k = Math.min(a[2], g.guiWidth() * 0.36f / w);
		// карточка не уезжает за край экрана, даже если смотришь вниз или вверх
		float x = Math.max(4, Math.min(g.guiWidth() - w * k - 4, a[0] - w * k / 2)), y = Math.max(30, Math.min(g.guiHeight() - 52 - full * k, a[1] - h * k));
		float in = Math.min(1f, (System.currentTimeMillis() - q.born) / 220f);
		g.pose().pushMatrix();
		g.pose().translate(x, y + (1 - in) * 10);
		g.pose().scale(k, k);
		Draw.alpha = in;
		// следующие вопросы — края карточек сзади
		int behind = Math.min(2, LIST.size() - 1);
		for (int i = behind; i > 0; i--) {
			Draw.round(g, i * 5, -i * 4, w - i * 5, 12, 6, Colors.withAlpha(0x1D1230, 0xD0 - i * 40));
			Draw.outline(g, i * 5, -i * 4, w - i * 5, 12, 6, Colors.withAlpha(q.msg.src().color, 70));
		}
		int c = q.answer != null ? 0xFF6DF08C : 0xFFFFC94D;
		Shapes.glow(g, 6, 6, w - 6, h - 4, 10, Colors.withAlpha(c, 46));
		Draw.round(g, 0, 0, w, h, 7, 0xF0140C22);
		Draw.outline(g, 0, 0, w, h, 7, Colors.withAlpha(c, 0xD0));
		Draw.disc(g, 11, 10, 4.5f, c);
		Draw.textCentered(g, "?", 11, 6, 0xFF140C22);
		Draw.text(g, head, 19, 6, q.msg.color());
		if (!count.isEmpty()) Draw.textScaled(g, count, w - 7 - Draw.width(count) * 0.8f, 7, 0.8f, 0xFFB9AECB, false);
		int ly = 19;
		for (String l : lines) {
			Draw.text(g, l, 8, ly, 0xFFFFFFFF);
			ly += 10;
		}
		if (!ans.isEmpty()) {
			Draw.rect(g, 8, ly + 2, w - 8, ly + 3, 0x30FFFFFF);
			ly += 6;
			Draw.round(g, 8, ly, 10, ly + ans.size() * 10 - 1, 1, 0xFF6DF08C);
			for (String l : ans) {
				Draw.text(g, l, 16, ly, 0xFFB6FFC8);
				ly += 10;
			}
		}
		if (!hints.isEmpty()) {
			int hw = Math.round(Draw.width(hints) * 0.75f / 2) + 6;
			Draw.round(g, w / 2 - hw, h + 2, w / 2 + hw, h + 12, 5, 0xB0140C22);
			Draw.textScaled(g, hints, w / 2f, h + 4, 0.75f, 0xFFE4DBF5, true);
		}
		g.pose().popMatrix();
		Draw.alpha = 1f;
	}
}
