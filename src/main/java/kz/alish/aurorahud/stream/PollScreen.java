package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Опрос и игры с чатом: то же, что в пульте OBS, но из игры. */
public class PollScreen extends UiScreen {
	private static final int[] SEC = {30, 60, 120, 300, 600};
	private static final String[] SEC_T = {"30 с", "1 мин", "2 мин", "5 мин", "10 мин"};
	static final int[] COLORS = {0xFFFFC94D, 0xFF62B6FF, 0xFF7BE495, 0xFFFF7AB8};
	// черновик переживает закрытие окна
	private static String question = "";
	private static final String[] OPT = {"", "", "", ""};
	private static int sec = 60;

	private final Screen parent;
	private EditBox qBox;
	private final EditBox[] oBox = new EditBox[4];
	private String note = "";
	private long noteUntil;

	public PollScreen(Screen parent) {
		super(Component.literal("Опрос"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		HudManager.get().save();
		minecraft.gui.setScreen(parent);
	}

	private EditBox box(String hint, int max, String v, java.util.function.Consumer<String> r) {
		EditBox b = new EditBox(font, 0, 0, 100, 12, Component.literal(hint));
		b.setBordered(false);
		b.setHint(Draw.ui(hint));
		b.setMaxLength(max);
		b.setValue(v);
		b.setResponder(r);
		return addRenderableWidget(b);
	}

	@Override
	protected void init() {
		super.init();
		minecraft.textInputManager().onTextInputFocusChange(this, true);
		qBox = box("Во что играем?", 80, question, v -> question = v);
		for (int i = 0; i < 4; i++) {
			int k = i;
			oBox[i] = box("Вариант " + (i + 1) + (i > 1 ? ", если нужен" : ""), 34, OPT[i], v -> OPT[k] = v);
		}
		if (Polls.view() == null) setInitialFocus(qBox);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		glassBackground(g, mx, my, partial);
	}

	private void say(String s) {
		note = s;
		noteUntil = System.currentTimeMillis() + 3000;
	}

	private void launch() {
		String bad = Polls.start(question, List.of(OPT), sec);
		if (bad != null) say(bad);
		else setFocused(null);
	}

	private void field(GuiGraphicsExtractor g, EditBox b, int x, int y, int w, int mark) {
		b.setVisible(true);
		boolean f = b.isFocused();
		Draw.round(g, x, y, x + w, y + 20, 6, 0x50000000);
		Draw.outline(g, x, y, x + w, y + 20, 6, f ? accent() : UI_LINE);
		if (mark != 0) Draw.round(g, x + 4, y + 5, x + 7, y + 15, 1, mark);
		b.setX(x + (mark != 0 ? 13 : 8));
		b.setY(y + 6);
		b.setWidth(w - (mark != 0 ? 19 : 14));
		region(x, y, x + w, y + 20, () -> setFocused(b), null);
	}

	private void label(GuiGraphicsExtractor g, String s, int x, int y) {
		Draw.textScaled(g, s, x, y, 0.85f, UI_DIM, false);
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		int ww = Math.min(width - 16, 470), wh = Math.min(height - 12, 262), wx = (width - ww) / 2, wy = (height - wh) / 2;
		window(g, wx, wy, wx + ww, wy + wh, accent());
		Draw.bold(g, "Опрос", wx + 14, wy + 11, 1.35f, 0xFFFFFFFF, false);
		boolean obs = Polls.onStream();
		String st = obs ? "Зрители увидят его на экране стрима" : "OBS со сценами TikTok не открыт: опрос виден только тебе, голоса считаю по чату";
		Draw.textScaled(g, Draw.fit(st, Math.round((ww - 60) / 0.8f)), wx + 14, wy + 27, 0.8f, obs ? 0xFF8DF5A6 : 0xFFFFD98A, false);
		iconButton(g, "close", wx + ww - 20, wy + 20, 9, false, UI_TEXT, "Закрыть (Esc)", this::onClose);
		int side = 140, x = wx + 14, y = wy + 44, w = ww - 28 - side - 12;
		qBox.setVisible(false);
		for (EditBox b : oBox) b.setVisible(false);
		Polls.View v = Polls.view();
		if (v != null) running(g, v, x, y, w, wy + wh - 32);
		else form(g, x, y, w, wy + wh - 32);
		side(g, wx + ww - 14 - side, y, side, wy + wh - 10);
		if (System.currentTimeMillis() < noteUntil) {
			int nw = Draw.width(note) + 20;
			Draw.round(g, x, wy + wh - 58, x + nw, wy + wh - 40, 7, 0xF0401A22);
			Draw.text(g, note, x + 10, wy + wh - 53, 0xFFFFB3B3);
		}
	}

	private void form(GuiGraphicsExtractor g, int x, int y, int w, int by) {
		label(g, "Вопрос", x, y);
		field(g, qBox, x, y + 10, w, 0);
		y += 38;
		label(g, "Варианты: в чате пишут цифру", x, y);
		y += 10;
		int hw = (w - 6) / 2;
		for (int i = 0; i < 4; i++) field(g, oBox[i], x + i % 2 * (hw + 6), y + i / 2 * 25, hw, COLORS[i]);
		y += 55;
		label(g, "Сколько идёт", x, y);
		y += 10;
		int cw = (w - 4 * 4) / 5;
		for (int i = 0; i < 5; i++) {
			int s = SEC[i], cx = x + i * (cw + 4);
			boolean on = sec == s;
			float hv = anim("s" + i, hovered(cx, y, cx + cw, y + 17), 14);
			Draw.round(g, cx, y, cx + cw, y + 17, 6, on ? Colors.shade(accent(), -0.3f) : Colors.lerp(0x14FFFFFF, 0x30FFFFFF, hv));
			Draw.textCentered(g, Draw.fit(SEC_T[i], cw - 2), cx + cw / 2, y + 5, on ? 0xFFFFFFFF : UI_TEXT);
			region(cx, y, cx + cw, y + 17, () -> sec = s, null);
		}
		button(g, x, by, w - 84, 22, Polls.waiting() ? "Запускаю…" : "Запустить", true, this::launch);
		button(g, x + w - 78, by, 78, 22, "Очистить", false, () -> {
			qBox.setValue("");
			for (EditBox b : oBox) b.setValue("");
			setFocused(qBox);
		});
	}

	private void running(GuiGraphicsExtractor g, Polls.View v, int x, int y, int w, int by) {
		String t = v.end() ? "Итог" : time(v.left());
		int tw = Draw.width(t);
		Draw.text(g, t, x + w - tw, y + 2, !v.end() && v.left() <= 10 ? 0xFFFF6B6B : 0xFFFFD98A);
		int h = wrappedText(g, v.q(), x, y + 2, w - tw - 12, 0xFFFFFFFF);
		bars(g, v, x, y + h + 8, w, 24, this);
		int s = v.votes(), ty = y + h + 12 + v.o().size() * 28;
		String sum = v.end() ? s == 0 ? "Никто не проголосовал" : v.best().size() > 1 ? "Ничья!" : "Победило: " + v.best().getFirst() : "Голосов: " + s;
		Draw.text(g, Draw.fit(sum, w), x, ty, v.end() ? 0xFFFFD98A : UI_DIM);
		if (v.end()) {
			button(g, x, by, w, 22, "Убрать и сделать новый", true, () -> {
				Polls.hide();
				setFocused(qBox);
			});
			return;
		}
		int bw = (w - 12) / 3;
		button(g, x, by, bw, 22, "+30 секунд", false, Polls::more);
		button(g, x + bw + 6, by, bw, 22, "Завершить", true, Polls::end);
		button(g, x + 2 * (bw + 6), by, bw, 22, "Убрать", false, Polls::hide);
	}

	static String time(int s) {
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	/** Полоски с голосами; screen == null — без плавности (для угла экрана). */
	static void bars(GuiGraphicsExtractor g, Polls.View v, int x, int y, int w, int h, PollScreen screen) {
		int s = v.votes();
		List<String> best = v.end() && s > 0 ? v.best() : List.of();
		for (int i = 0; i < v.o().size(); i++) {
			float k = s == 0 ? 0 : v.n()[i] / (float) s;
			if (screen != null) k = screen.glide("bar" + i, k, 8);
			int c = COLORS[i % 4], by = y + i * (h + 4), r = Math.min(6, h / 3);
			boolean win = best.contains(v.o().get(i));
			Draw.round(g, x, by, x + w, by + h, r, 0x50000000);
			int bw = Math.round(w * k);
			if (bw > 2 * r) Draw.round(g, x, by, x + bw, by + h, r, Colors.withAlpha(Colors.shade(c, -0.35f), 0xD8));
			else if (bw > 0) Draw.rect(g, x + 1, by + r, x + Math.max(2, bw), by + h - r, Colors.withAlpha(Colors.shade(c, -0.35f), 0xD8));
			Draw.outline(g, x, by, x + w, by + h, r, win ? 0xFFFFD98A : Colors.withAlpha(c, 0x50));
			String p = Math.round((s == 0 ? 0 : v.n()[i] / (float) s) * 100) + "%";
			int ty = by + (h - 8) / 2;
			Draw.text(g, p, x + w - 6 - Draw.width(p), ty, 0xFFFFFFFF);
			Draw.text(g, Draw.fit(i + 1 + ". " + v.o().get(i), w - 18 - Draw.width("100%")), x + 6, ty, 0xFFFFFFFF);
		}
	}

	private void side(GuiGraphicsExtractor g, int x, int y, int w, int bottom) {
		label(g, "Повторить", x, y);
		y += 10;
		List<Polls.Saved> l = new ArrayList<>(Polls.recent());
		boolean games = Polls.onStream();
		int room = (bottom - y - (games ? 117 : 0)) / 21;
		for (Polls.Saved s : l.subList(0, Math.min(l.size(), Math.min(5, Math.max(1, room))))) {
			button(g, x, y, w, 18, s.q(), false, () -> {
				sec = s.sec();
				question = s.q();
				for (int i = 0; i < 4; i++) OPT[i] = i < s.o().size() ? s.o().get(i) : "";
				qBox.setValue(question);
				for (int i = 0; i < 4; i++) oBox[i].setValue(OPT[i]);
			});
			tooltipRegion(x, y, x + w, y + 18, s.q() + "\n" + String.join(" · ", s.o()));
			y += 21;
		}
		if (!games) return;
		y = bottom - 111;
		String now = Polls.game();
		Draw.textScaled(g, Draw.fit(now == null ? "Игры с чатом" : now, Math.round(w / 0.85f)), x, y, 0.85f, now == null ? UI_DIM : 0xFFFFD98A, false);
		y += 11;
		int hw = (w - 4) / 2;
		button(g, x, y, w, 18, "Все игры с чатом", true, () -> minecraft.gui.setScreen(new GamesScreen(this)));
		y += 21;
		boolean raf = Polls.raffle();
		button(g, x, y, w, 18, raf ? "Выбрать победителя" : "Розыгрыш", raf, () -> Polls.remote(raf ? "raffleend" : "raffle"));
		button(g, x, y + 21, hw, 18, "Число", false, () -> Polls.remote("guess", "x", "100"));
		tooltipRegion(x, y + 21, x + hw, y + 39, "Чат угадывает число от 1 до 100");
		button(g, x + hw + 4, y + 21, hw, 18, "Монетка", false, () -> Polls.remote("coin"));
		button(g, x, y + 42, hw, 18, "Вопрос", false, () -> Polls.remote("next"));
		tooltipRegion(x, y + 42, x + hw, y + 60, "Показать на стриме следующий вопрос из очереди");
		button(g, x + hw + 4, y + 42, hw, 18, "Салют", false, () -> Polls.remote("party"));
		if (now != null) button(g, x, y + 63, w, 16, "Убрать с экрана", false, () -> Polls.remote("hide"));
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		boolean enter = e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || e.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER;
		if (enter && Polls.view() == null) {   // Enter — к следующему пустому полю, а когда всё заполнено — запуск
			if (question.isBlank()) setFocused(qBox);
			else if (OPT[0].isBlank()) setFocused(oBox[0]);
			else if (OPT[1].isBlank()) setFocused(oBox[1]);
			else launch();
			return true;
		}
		return super.keyPressed(e);
	}
}
