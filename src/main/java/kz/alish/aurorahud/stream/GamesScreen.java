package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Все игры с чатом: те же кнопки, что во вкладке «Игры» пульта. Сами игры живут в накладке OBS. */
public class GamesScreen extends UiScreen {
	/** Играют все вместе. */
	public static final String[][] TOGETHER = {
			{"close", "Ближе всех"},
			{"rather", "Что выберешь?"},
			{"hang", "Виселица"},
			{"rps", "КНБ с Моисеем"},
			{"royale", "Королевская битва"},
			{"duel", "Дуэль"},
			{"mines", "Минное поле"},
			{"race", "Гонка мобов"},
			{"boss", "Битва с боссом"},
			{"tap", "Тап-рывок"},
			{"chest", "Сундуки"},
			{"fish", "Рыбалка"},
			{"ttt", "Крестики-нолики"},
			{"together", "Считаем вместе"},
			{"chain", "Цепочка слов"},
			{"ball", "Шар Моисея"},
			{"who", "Кто из чата?"},
			{"pair", "Дружба"},
			{"dare", "Правда или действие"},
			{"top", "Топ игроков"}};
	/** Вопросы и загадки. */
	public static final String[][] QUIZ = {
			{"quiz", "Викторина"},
			{"tf", "Правда или ложь"},
			{"odd", "Что лишнее?"},
			{"hp", "У кого больше?"},
			{"item", "Угадай предмет"},
			{"shade", "Чья тень?"},
			{"craft", "Что скрафтим?"},
			{"emoji", "Эмодзи-загадка"},
			{"riddle", "Загадка"},
			{"anagram", "Анаграмма"},
			{"miss", "Пропали буквы"},
			{"back", "Задом наперёд"},
			{"math", "Быстрый пример"},
			{"type", "Быстрые пальцы"},
			{"color", "Какого цвета?"},
			{"capital", "Столицы"},
			{"eyes", "Сколько их?"},
			{"memory", "Что пропало?"}};
	private static boolean quiz;
	private final Screen parent;

	public GamesScreen(Screen parent) {
		super(Component.literal("Игры с чатом"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		glassBackground(g, mx, my, partial);
	}

	private void play(String id) {
		Polls.remote("play", "x", id);
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		int ww = Math.min(width - 16, 470), wh = Math.min(height - 12, 262), wx = (width - ww) / 2, wy = (height - wh) / 2, x = wx + 14, w = ww - 28;
		window(g, wx, wy, wx + ww, wy + wh, accent());
		Draw.bold(g, "Игры с чатом", wx + 14, wy + 11, 1.35f, 0xFFFFFFFF, false);
		String now = Polls.game();
		String st = !Polls.onStream() ? "Открой OBS со сценами TikTok, игры идут там" : now != null ? "Сейчас: " + now : "Нажми на игру, она появится на экране стрима";
		Draw.textScaled(g, Draw.fit(st, Math.round((ww - 60) / 0.8f)), wx + 14, wy + 27, 0.8f, !Polls.onStream() ? 0xFFFFD98A : now != null ? 0xFFFFD98A : 0xFF8DF5A6, false);
		iconButton(g, "close", wx + ww - 20, wy + 20, 9, false, UI_TEXT, "Назад (Esc)", this::onClose);
		int y = wy + 42, tw = (w - 12) / 3;
		tab(g, "Все вместе", x, y, tw, !quiz, () -> quiz = false);
		tab(g, "Вопросы и загадки", x + tw + 6, y, tw, quiz, () -> quiz = true);
		button(g, x + 2 * (tw + 6), y, tw, 18, "Случайная", true, () -> play("rnd"));
		y += 25;
		String[][] l = quiz ? QUIZ : TOGETHER;
		int by = wy + wh - 30, rows = Math.ceilDiv(l.length, 3), step = Math.min(21, (by - 6 - y) / Math.max(1, rows)), bh = Math.min(18, step - 2);
		for (int i = 0; i < l.length; i++) {
			String[] s = l[i];
			button(g, x + i % 3 * (tw + 6), y + i / 3 * step, tw, bh, s[1], false, () -> play(s[0]));
		}
		int bw = (w - 16) / 5;
		String[][] b = {{"gameend", "Закончить", "Закончить раунд и показать ответ"}, {"hide", "Убрать", "Убрать игру с экрана"}, {"rules", "Правила", "Показать правила стрима"}, {"menu", "Меню", "Что ест Моисей за монеты"}, {"feed", "Угостить", "Угостить Моисея"}};
		for (int i = 0; i < b.length; i++) {
			String[] s = b[i];
			int bx = x + i * (bw + 4);
			button(g, bx, by, bw, 20, s[1], i == 0 && now != null, () -> Polls.remote(s[0]));
			tooltipRegion(bx, by, bx + bw, by + 20, s[2]);
		}
	}

	private void tab(GuiGraphicsExtractor g, String s, int x, int y, int w, boolean on, Runnable r) {
		float hv = anim("t" + s, hovered(x, y, x + w, y + 18), 14);
		Draw.round(g, x, y, x + w, y + 18, 6, on ? Colors.shade(accent(), -0.3f) : Colors.lerp(0x14FFFFFF, 0x30FFFFFF, hv));
		Draw.textCentered(g, Draw.fit(s, w - 6), x + w / 2, y + 5, on ? 0xFFFFFFFF : UI_TEXT);
		region(x, y, x + w, y + 18, r, null);
	}
}
