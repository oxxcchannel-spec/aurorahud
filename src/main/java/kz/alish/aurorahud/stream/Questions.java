package kz.alish.aurorahud.stream;

import com.google.gson.JsonObject;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Очередь вопросов зрителей. Показывает их {@link WorldPanels}. */
public final class Questions {
	public static final class Question {
		public final TwitchChat.Msg msg;
		/** Написанный ответ (null — ещё нет). */
		public String answer;
		long answeredAt;

		Question(TwitchChat.Msg msg) {
			this.msg = msg;
		}
	}

	private static final int MAX = 100;
	public static final List<Question> LIST = new ArrayList<>();
	/** Последний убранный — чтобы вернуть. */
	private static Question removed;
	private static int removedAt;
	public static KeyMapping doneKey, recallKey, undoKey, answerKey, listKey, followKey;

	private Questions() {
	}

	/** Станет ли сообщение вопросом (по настройкам). */
	public static boolean is(TwitchChat.Msg m) {
		if (m.event() || m.broadcaster()) return false;
		return m.ask() || (WorldPanels.settings.onlyMark.on() ? m.text().contains("?") && m.text().codePoints().anyMatch(Character::isLetterOrDigit) : StreamFeed.isAsk(m.text()));
	}

	/** @return true, если это вопрос (попал в очередь или уже был там). */
	static boolean onMessage(Minecraft mc, TwitchChat.Msg m) {
		var s = TwitchChat.settings;
		if (!s.chat.on() || !WorldPanels.settings.questions.on() || !is(m)) return false;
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
		if (LIST.size() > MAX) LIST.remove(0);
		if (now) show(q);
		return q;
	}

	/** Поставить панель перед собой. */
	public static void show(Question q) {
		if (!LIST.contains(q)) return;
		WorldPanels.show(q);
		mirror(q);
	}

	public static void answer(Question q, String text) {
		if (!LIST.contains(q) || text.isBlank()) return;
		q.answer = text.strip();
		q.answeredAt = System.currentTimeMillis();
		mirror(q);
	}

	public static void remove(Question q) {
		int i = LIST.indexOf(q);
		if (i < 0) return;
		LIST.remove(i);
		removed = q;
		removedAt = i;
		unmirror(q);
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
		if (!WorldPanels.settings.obs.on() || st == null || !st.has("scene") || !st.get("scene").getAsString().contains("Разговоры")) return;
		JsonObject d = new JsonObject();
		d.addProperty("a", "pin");
		d.addProperty("name", q.msg.nick());
		d.addProperty("text", q.msg.text());
		if (q.answer != null) d.addProperty("z", q.answer);
		TikTokChat.ui(d);
	}

	private static void unmirror(Question q) {
		JsonObject st = TikTokChat.state();
		if (!WorldPanels.settings.obs.on() || st == null) return;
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
		// ответ повисел — вопрос закрыт
		for (Question q : List.copyOf(LIST)) if (q.answer != null && System.currentTimeMillis() - q.answeredAt > WorldPanels.settings.answerSeconds.i() * 1000L && mc.gui.screen() == null && (WorldPanels.held() == null || WorldPanels.held().question != q)) remove(q);
		WorldPanels.tick(mc);
		boolean free = mc.gui.screen() == null && mc.player != null;
		while (doneKey.consumeClick()) if (free && WorldPanels.focus() != null) {
			remove(WorldPanels.focus());
			mc.gui.hud.setOverlayMessage(Component.literal(LIST.isEmpty() ? "✔ Вопросов больше нет" : "✔ Убрал. Осталось вопросов: " + LIST.size()), false);
		}
		while (recallKey.consumeClick()) if (free) WorldPanels.recall(mc);
		while (followKey.consumeClick()) if (free) WorldPanels.nextFollow(mc);
		while (undoKey.consumeClick()) if (free) undo();
		while (answerKey.consumeClick()) if (free && WorldPanels.focus() != null) ask(mc, WorldPanels.focus(), null);
		while (listKey.consumeClick()) if (free) mc.gui.setScreen(new StreamChatScreen(null));
	}

	/** Окно ввода ответа. */
	public static void ask(Minecraft mc, Question q, net.minecraft.client.gui.screens.Screen parent) {
		mc.gui.setScreen(new kz.alish.aurorahud.gui.TextInputScreen(parent, "Ответ для " + q.msg.nick() + ": " + Draw.fit(q.msg.text(), 260), q.answer == null ? "" : q.answer, 160, t -> answer(q, t)));
	}
}
