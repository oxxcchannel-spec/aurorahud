package kz.alish.aurorahud.gui;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Поиск «по-человечески»: понимает другие слова, опечатки и забытую раскладку. */
public final class Finder {
	/** Какими ещё словами люди называют раздел. */
	private static final Map<String, String> WORDS = new HashMap<>();
	private static final String EN = "qwertyuiop[]asdfghjkl;'zxcvbnm,.`", RU = "йцукенгшщзхъфывапролджэячсмитьбюё";

	private static void w(String id, String words) {
		WORDS.put(id, words);
	}

	static {
		w("health", "хп сердца сердечки жизни жизнь hp");
		w("food", "еда сытость насыщение голод");
		w("armor", "броня защита прочность");
		w("air", "воздух пузырьки вода дышать");
		w("xp", "опыт уровень лвл");
		w("mount", "лошадь верблюд конь свинья прыжок");
		w("hotbar", "слоты панель предметы внизу быстрый доступ");
		w("effects", "зелья эффекты таймер баффы");
		w("equipment", "броня инструмент прочность снаряжение");
		w("consumables", "стрелы тотемы жемчуг эндер яблоки фейерверки расходники");
		w("info", "координаты xyz фпс fps пинг время инфо");
		w("clock", "часы время день ночь луна спать");
		w("session", "статистика убийства смерти кд время игры");
		w("keystrokes", "wasd cps кпс кнопки клавиши на экране нажатия");
		w("server", "пинг tps тпс онлайн сервер");
		w("block_info", "блок что за блок джейд jade waila ломать");
		w("flight", "элитры полет крылья высота скорость");
		w("compass", "компас стороны север юг");
		w("minimap", "миникарта мини карта xaero");
		w("map", "карта мира xaero");
		w("markers", "метки вейпоинты waypoint точки маркер луч");
		w("route", "путь дорога маршрут идти навигатор");
		w("nearby", "игроки мобы рядом радар таб tab");
		w("biome_title", "биом название");
		w("pickup_feed", "подобрал лут предметы лента");
		w("target", "цель моб игрок здоровье врага имя");
		w("crosshair", "прицел курсор крестик точка хитмаркер");
		w("combat", "хитбокс хитбоксы урон цифры дистанция реч reach частицы бой пвп pvp");
		w("combat_hud", "cps кпс дистанция тотемы кулдаун пвп pvp бой");
		w("combo", "комбо удары подряд");
		w("damage_dir", "откуда бьют урон направление");
		w("zoom", "приблизить приближение бинокль подзорная труба зум");
		w("freelook", "осмотреться обзор камера 360 фрилук");
		w("hands", "рука меч удар анимация руки взмах предмет");
		w("camera", "тряска наклон камера укачивает качание");
		w("screen_fx", "вспышка красный экран иней жар эффекты экрана");
		w("ambient", "сияние небо светлячки листья снег красиво мир частицы");
		w("world", "обводка блока подсветка лут свечение контур");
		w("extras", "погода день ночь дождь время суток ходить в инвентаре авто инструмент скриншот");
		w("alerts", "предупреждения пищит сигнал мало здоровья ломается");
		w("voice", "голос микрофон мемы звуки саундборд робот бурундук шум voice chat войс майинстантс");
		w("voice_hud", "кто говорит голос микрофон");
		w("music", "музыка спотифай spotify песня текст караоке слова");
		w("music_hud", "музыка трек обложка сейчас играет плеер");
		w("beat", "такт бит ритм музыка мигает");
		w("cosmetics", "плащ крылья ушки хвост питомец пет частицы скин кейп cape");
		w("theme", "цвет цвета тема палитра фиолетовый оформление");
		w("general", "шрифт буквы размер масштаб скругление панели тень размытие радуга спрятать hud");
		w("ui_style", "кнопки меню стиль оформление окна");
		w("inventory", "инвентарь сундук печка подсказки ценность шалкер");
		w("menu", "главное меню пауза последний сервер фон");
		w("vanilla_ui", "скорборд таблица боссбар таб титры субтитры чат убрать спрятать");
		w("build", "схема литематика голограмма постройка строить litematica");
		w("build_hud", "схема прогресс материалы");
		w("chest_sort", "сундуки склад сортировка разложить поиск предмета");
		w("autotrade", "житель торговля изумруды трейд");
		w("perf", "фпс fps лаги лагает тормозит оптимизация ускорить производительность");
		w("performance", "фпс fps график память лаги");
		w("stream_panels", "вопросы ответить панель парит летает левитация следовать лодка элитры подарки перетащить убрать");
		w("stream_chat", "лайки счетчик подписчики зрители подарки чат стрима угол тикток твич сообщения зрители комментарии");
		w("stream_poll", "опрос голосование голоса варианты розыгрыш пульт");
		w("stream", "твич twitch тикток tiktok чат озвучка донат стрим голос чата");
		w("moments", "клипы нарезки хайлайты стрим");
		w("filming", "спрятать координаты съемка запись стрим");
	}

	private Finder() {
	}

	static String words(String group) {
		return WORDS.getOrDefault(group, "");
	}

	private static String norm(String s) {
		return s == null ? "" : s.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
	}

	/** «ghbwtk» → «прицел» и наоборот. */
	private static String layout(String s) {
		StringBuilder b = new StringBuilder();
		boolean latin = s.chars().anyMatch(c -> c >= 'a' && c <= 'z');
		String a = latin ? EN : RU, z = latin ? RU : EN;
		for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
			int i = a.indexOf(c);
			b.append(i < 0 ? c : z.charAt(i));
		}
		return b.toString();
	}

	/** «zvuk» → «звук». */
	private static String russian(String s) {
		s = s.toLowerCase(Locale.ROOT);
		String[][] m = {{"shch", "щ"}, {"sch", "щ"}, {"zh", "ж"}, {"kh", "х"}, {"ch", "ч"}, {"sh", "ш"}, {"ts", "ц"}, {"yu", "ю"}, {"ya", "я"}, {"yo", "е"}, {"ju", "ю"}, {"ja", "я"}, {"iy", "ий"}};
		for (String[] p : m) s = s.replace(p[0], p[1]);
		String a = "abvgdezijklmnoprstufhcyxwq", z = "абвгдезийклмнопрстуфхцыхвк";
		StringBuilder b = new StringBuilder();
		for (char c : s.toCharArray()) {
			int i = a.indexOf(c);
			b.append(i < 0 ? c : z.charAt(i));
		}
		return b.toString();
	}

	/** Насколько строка подходит: 0 — никак. title важнее, чем extra. */
	public static int score(String query, String title, String extra) {
		int s = one(norm(query), norm(title), norm(extra));
		if (s == 0) s = one(norm(layout(query)), norm(title), norm(extra)) * 9 / 10;
		return s > 0 ? s : one(norm(russian(query)), norm(title), norm(extra)) * 8 / 10;
	}

	private static int one(String q, String title, String extra) {
		if (q.isEmpty()) return 0;
		int sum = 0;
		for (String w : q.split(" ")) {
			int s = Math.max(word(w, title) * 2, word(w, extra));
			if (s == 0) return 0;
			sum += s;
		}
		return title.startsWith(q) ? sum + 60 : sum;
	}

	private static int word(String w, String text) {
		int best = 0;
		for (String t : text.split(" ")) {
			if (t.isEmpty()) continue;
			if (t.equals(w)) return 100;
			if (t.startsWith(w)) best = Math.max(best, 80);
			else if (w.length() > 2 && t.contains(w)) best = Math.max(best, 45);
			// другое окончание: «координат» и «координаты», «звуков» и «звуки»
			else if (w.length() > 4 && t.length() > 3 && common(w, t) >= Math.max(4, Math.min(w.length(), t.length()) - 2)) best = Math.max(best, 55);
			else if (w.length() > 3 && best < 30 && close(w, t)) best = 30;
		}
		return best;
	}

	private static int common(String a, String b) {
		int i = 0;
		while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) i++;
		return i;
	}

	/** Одна опечатка: лишняя, пропущенная, другая или переставленная буква. Конец слова может быть не дописан. */
	private static boolean close(String w, String t) {
		if (t.length() < w.length() - 1) return false;
		for (int len = Math.max(1, w.length() - 1); len <= Math.min(t.length(), w.length() + 1); len++) if (distance(w, t.substring(0, len)) <= 1) return true;
		return false;
	}

	private static int distance(String a, String b) {
		int[][] d = new int[a.length() + 1][b.length() + 1];
		for (int i = 0; i <= a.length(); i++) d[i][0] = i;
		for (int j = 0; j <= b.length(); j++) d[0][j] = j;
		for (int i = 1; i <= a.length(); i++) for (int j = 1; j <= b.length(); j++) {
			d[i][j] = Math.min(Math.min(d[i - 1][j], d[i][j - 1]) + 1, d[i - 1][j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
			if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
		}
		return d[a.length()][b.length()];
	}
}
