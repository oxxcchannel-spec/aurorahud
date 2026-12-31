package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Чат и вопросы: показать в мире, ответить, убрать. */
public class StreamChatScreen extends UiScreen {
	private static boolean chat;
	private final Screen parent;
	private float scroll, scrollTo;
	private int contentH, wx, wy, ww, wh, top, bottom;
	private boolean follow = true;
	private long sureUntil;

	public StreamChatScreen(Screen parent) {
		super(Component.literal("Чат и вопросы"));
		this.parent = parent;
	}

	/** Для проверок. */
	public static void tab(boolean all) {
		chat = all;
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

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		glassBackground(g, mx, my, partial);
	}

	private int tabChip(GuiGraphicsExtractor g, int x, int y, String t, boolean on, boolean toChat) {
		int w = Draw.width(t) + 16;
		float hv = anim("tab" + toChat, hovered(x, y, x + w, y + 17), 14);
		Draw.round(g, x, y, x + w, y + 17, 8, on ? Colors.shade(accent(), -0.3f) : Colors.lerp(0x14FFFFFF, 0x30FFFFFF, hv));
		Draw.textCentered(g, t, x + w / 2, y + 5, on ? 0xFFFFFFFF : UI_TEXT);
		region(x, y, x + w, y + 17, () -> {
			chat = toChat;
			follow = true;
			scroll = scrollTo = 0;
		}, null);
		return x + w + 6;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		ww = Math.min(width - 16, 500);
		wh = Math.min(height - 14, 340);
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
		window(g, wx, wy, wx + ww, wy + wh, accent());
		Draw.bold(g, "Чат и вопросы", wx + 14, wy + 11, 1.35f, 0xFFFFFFFF, false);
		String st = "TikTok: " + TikTokChat.status() + " · Twitch: " + TwitchChat.status();
		Draw.textScaled(g, Draw.fit(st, Math.round((ww - 60) / 0.78f)), wx + 14, wy + 27, 0.78f, UI_DIM, false);
		iconButton(g, "close", wx + ww - 20, wy + 20, 9, false, UI_TEXT, "Закрыть (Esc)", this::onClose);
		button(g, wx + ww - 100, wy + 11, 62, 18, Polls.view() == null ? "Опрос" : "Опрос идёт", true, () -> minecraft.gui.setScreen(new PollScreen(this)));
		int x = tabChip(g, wx + 12, wy + 42, "Вопросы · " + Questions.LIST.size(), !chat, false);
		tabChip(g, x, wy + 42, "Весь чат · " + StreamFeed.LOG.size(), chat, true);
		if (!chat) {
			int bx = wx + ww - 12;
			boolean sure = System.currentTimeMillis() < sureUntil;
			if (!Questions.LIST.isEmpty()) {
				String t = sure ? "Точно убрать все?" : "Убрать все";
				int w = Draw.width(t) + 14;
				button(g, bx - w, wy + 42, w, 17, t, false, () -> {
					if (System.currentTimeMillis() < sureUntil) {
						Questions.clear();
						sureUntil = 0;
					} else sureUntil = System.currentTimeMillis() + 2500;
				});
				bx -= w + 6;
			}
			if (Questions.canUndo()) button(g, bx - 76, wy + 42, 76, 17, "Вернуть", false, Questions::undo);
		}
		top = wy + 66;
		bottom = wy + wh - 10;
		int view = bottom - top, maxS = Math.max(0, contentH - view);
		if (chat && follow) scrollTo = maxS;
		scrollTo = Math.max(0, Math.min(scrollTo, maxS));
		scroll = Anim.approach(scroll, scrollTo, 18, dt);
		g.enableScissor(wx + 6, top, wx + ww - 6, bottom);
		if (chat) log(g);
		else questions(g);
		g.disableScissor();
		if (contentH > view) {
			int th = Math.max(22, view * view / contentH), ty = top + Math.round((view - th) * Math.min(1f, scroll / Math.max(1f, contentH - view)));
			Draw.round(g, wx + ww - 9, ty, wx + ww - 6, ty + th, 1, 0x50FFFFFF);
		}
	}

	private void empty(GuiGraphicsExtractor g, String a, String b) {
		contentH = 0;
		Draw.textCentered(g, a, wx + ww / 2, top + 54, UI_TEXT);
		Draw.textScaled(g, b, wx + ww / 2f, top + 68, 0.85f, UI_DIM, true);
	}

	/** Кнопка внутри списка: работает только в видимой части. */
	private void small(GuiGraphicsExtractor g, int x, int y, int w, String t, boolean primary, Runnable r) {
		if (y < top - 2 || y + 16 > bottom + 2) return;
		button(g, x, y, w, 16, t, primary, r);
	}

	private void questions(GuiGraphicsExtractor g) {
		if (Questions.LIST.isEmpty()) {
			empty(g, "Вопросов пока нет", "Любое сообщение можно сделать вопросом: вкладка «Весь чат»");
			return;
		}
		int y = top - Math.round(scroll), y0 = y;
		for (Questions.Question q : List.copyOf(Questions.LIST)) {
			List<FormattedCharSequence> l = font.split(ChatText.comp(q.msg.text(), 0xFFFFFF), ww - 48);
			int h = 40 + l.size() * 10 + (q.answer == null ? 0 : 12);
			boolean cur = WorldPanels.of(q) != null;
			if (y + h > top && y < bottom) {
				Draw.round(g, wx + 12, y, wx + ww - 14, y + h - 5, 8, cur ? Colors.withAlpha(0xFFC94D, 0x24) : UI_CARD);
				Draw.outline(g, wx + 12, y, wx + ww - 14, y + h - 5, 8, cur ? 0xB0FFC94D : UI_LINE);
				ChatText.draw(g, ChatText.one(q.msg.nick(), q.msg.color(), ww - 180), wx + 22, y + 5);
				String sub = q.msg.src().label + " · " + ago(q.msg.time()) + (cur ? " · висит в мире" : "");
				Draw.textScaled(g, sub, wx + ww - 24 - Draw.width(sub) * 0.8f, y + 6, 0.8f, cur ? 0xFFFFD98A : UI_DIM, false);
				int ly = y + 17;
				for (FormattedCharSequence s : l) {
					g.text(font, s, wx + 22, ly, 0xFFFFFFFF, false);
					ly += 10;
				}
				if (q.answer != null) Draw.text(g, Draw.fit("Ответ: " + q.answer, ww - 50), wx + 22, ly + 1, 0xFF8DF5A6);
				int by = y + h - 24, bx = wx + ww - 20;
				small(g, bx - 54, by, 54, "Убрать", false, () -> Questions.remove(q));
				small(g, bx - 124, by, 66, "Ответить", cur, () -> Questions.ask(minecraft, q, this));
				small(g, bx - 208, by, 80, cur ? "Ко мне" : "Показать", false, () -> Questions.show(q));
			}
			y += h;
		}
		contentH = y - y0;
	}

	private void log(GuiGraphicsExtractor g) {
		if (StreamFeed.LOG.isEmpty()) {
			empty(g, "Сообщений пока нет", "Чат TikTok приходит, когда открыт OBS со сценами TikTok и идёт эфир");
			return;
		}
		int y = top - Math.round(scroll), y0 = y;
		for (TwitchChat.Msg m : List.copyOf(StreamFeed.LOG)) {
			List<FormattedCharSequence> l = font.split(StreamChatModule.line(m), ww - 60);
			int h = l.size() * 10 + 5;
			if (y + h > top && y < bottom) {
				boolean hov = !m.event() && mouseY >= top && mouseY < bottom && hovered(wx + 12, y, wx + ww - 14, y + h);
				if (hov) {
					Draw.round(g, wx + 12, y, wx + ww - 14, y + h, 4, UI_HOVER);
					region(wx + 12, Math.max(y, top), wx + ww - 14, Math.min(y + h, bottom), () -> {
						Questions.add(m, true);
						chat = false;
						scroll = scrollTo = 0;
					}, null);
					tooltipRegion(wx + 12, y, wx + ww - 14, y + h, "Показать в мире как вопрос");
				}
				Draw.rect(g, wx + 16, y + 2, wx + 18, y + h - 2, m.src().color);
				int ly = y + 3;
				for (FormattedCharSequence s : l) {
					g.text(font, s, wx + 24, ly, 0xFFFFFFFF, false);
					ly += 10;
				}
			}
			y += h;
		}
		contentH = y - y0;
	}

	private static String ago(long t) {
		long s = Math.max(0, (System.currentTimeMillis() - t) / 1000);
		return s < 60 ? "только что" : s < 3600 ? s / 60 + " мин назад" : s / 3600 + " ч назад";
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scrollTo -= (float) v * 40;
		follow = scrollTo >= contentH - (bottom - top) - 5;
		return true;
	}
}
