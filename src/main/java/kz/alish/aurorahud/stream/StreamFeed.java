package kz.alish.aurorahud.stream;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Общая лента: сюда приходит всё из Twitch и TikTok, отсюда — в угловой чат, вопросы, карточки и озвучку. */
public final class StreamFeed {
	private static final int KEEP = 600;
	/** Все сообщения, старые первыми. Только игровой поток. */
	public static final List<TwitchChat.Msg> LOG = new ArrayList<>();
	private static final LinkedHashSet<String> SEEN = new LinkedHashSet<>();
	/** Растёт при каждом изменении ленты. */
	public static int version;

	private StreamFeed() {
	}

	static void accept(Minecraft mc, TwitchChat.Msg m) {
		if (m.id().length() > 1) {
			if (!SEEN.add(m.src() + m.id())) return;   // то же сообщение после переподключения
			if (SEEN.size() > 1000) SEEN.remove(SEEN.iterator().next());
		} else if (m.past() && LOG.stream().anyMatch(o -> o.nick().equals(m.nick()) && o.text().equals(m.text()))) return;
		var s = TwitchChat.settings;
		if (m.event() && !s.events.on()) return;
		LOG.add(m);
		if (LOG.size() > KEEP) LOG.remove(0);
		version++;
		if (m.event()) {
			if (m.text().startsWith("подарил")) WorldPanels.gift(m);
			return;
		}
		if (m.past()) {   // было до запуска игры: в чат и вопросы — да, звук и эффекты — нет
			if (!m.text().startsWith("!")) Questions.onMessage(mc, m);
			return;
		}
		if (Polls.onMessage(m)) return;   // голос в опросе
		if (ChatEffects.onMessage(mc, m)) return;   // команда зрителя — эффект вместо карточки
		boolean q = Questions.onMessage(mc, m);
		ChatBubbles.onMessage(mc, m, q);
		Tts.onChat(m);
	}

	/** Модератор стёр сообщение (id) или все сообщения зрителя (user). */
	static void erase(String id, String user) {
		java.util.function.Predicate<TwitchChat.Msg> bad = m -> m.src() == Source.TWITCH && (id != null && id.equals(m.id()) || user != null && user.equalsIgnoreCase(m.user()));
		if (LOG.removeIf(bad)) version++;
		Questions.erase(bad);
		ChatBubbles.erase(bad);
	}

	public static void clear() {
		LOG.clear();
		version++;
	}

	// ---- вопрос ли это: люди часто пишут без «?» (то же правило, что на стриме в OBS) ----
	private static final Set<String> ASK = words("как какой какая какое какие какую каким каком чей чья что чо чё че шо где куда откуда когда почему зачем кто кого кому кем чем сколько можно можешь можете будешь будете умеешь знаешь играешь есть ли разве неужели қалай калай қайда кайда неге кім ким қашан кашан қанша канша what how why when where who can");
	private static final Set<String> SKIP = words("во в на с со у до от для за по об ты привет здравствуй здравствуйте хай ку салам салем сәлем финик а и ну о слушай скажи пж пожалуйста брат бро hello hi");

	private static Set<String> words(String s) {
		return new HashSet<>(List.of(s.split(" ")));
	}

	public static boolean isAsk(String t) {
		if (t.codePoints().filter(Character::isLetter).count() < 3) return false;
		if (t.contains("?")) return true;
		String[] w = t.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim().split(" ");
		if (w.length < 2) return false;
		int i = 0;
		while (i < 3 && i < w.length - 1 && SKIP.contains(w[i])) i++;
		return ASK.contains(w[i]) || List.of(w).contains("ли");
	}

	public enum Source {
		TWITCH("Twitch", 0xFFA970FF), TIKTOK("TikTok", 0xFF25F4EE);
		public final String label;
		public final int color;

		Source(String label, int color) {
			this.label = label;
			this.color = color;
		}
	}
}
