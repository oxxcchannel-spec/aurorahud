package kz.alish.craftofon.client;

import kz.alish.craftofon.net.Keys;
import kz.alish.craftofon.render.Mc;
import kz.alish.craftofon.voice.Voice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/** Экран телефона. Всё рисуется пиксель в пиксель, как родное меню игры: 176 точек в ширину. */
public class PhoneScreen extends Screen {
	private static final int W = 176, X1 = 8, X2 = 168, Y1 = 8, MID = 88;
	private static final int INK = 0xFF3A2A1A, FADE = 0xFF8A7A64, GREEN = 0xFF55FF55, RED = 0xFFFF5555, GRAY = 0xFFAAAAAA, YELLOW = 0xFFFFFF55;
	private static final String[] WALLS = {"deepslate_tiles", "spruce_planks", "cherry_planks", "amethyst_block"}, WALL_NAMES = {"сланец", "ель", "вишня", "аметист"};
	private static final String[] TUNES = {"колокольчик", "арфа", "8 бит", "хрусталь"};
	private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm"), DM = DateTimeFormatter.ofPattern("dd.MM HH:mm");

	enum Page {BOOK, CHATS, CHAT, CAMERA, ALBUM, PHOTO, PICK, GAME, SETTINGS, PERSON}

	private record Region(int x1, int y1, int x2, int y2, Runnable click, DoubleConsumer drag, Runnable right) {
	}

	private static Page page = Page.BOOK;
	/** С кем открыт чат или чья карточка. */
	private static String peer;
	private static String draft = "";
	/** Второе нажатие подтверждает удаление. */
	private static String sure = "";
	/** Открытый снимок: имя в альбоме или номер сообщения. */
	private static String shot;
	private static long shotMsg;
	private static final Set<String> sentTo = new HashSet<>();
	private static boolean selfie = true;
	private static long previewUntil, flash;

	private final List<Region> regions = new ArrayList<>();
	private DoubleConsumer dragging;
	private boolean turning, browse;
	private float k = 1, open;
	private int ox, oy, mx, my, H = 240, scroll, maxScroll, clip1, clip2 = 9999;
	private long last;
	private String tip = "";
	private List<String> micList;

	// игра
	private static Blocks game;
	private int held = -1;
	private final List<float[]> gone = new ArrayList<>();
	private String praise = "";
	private long praiseAt;

	public PhoneScreen() {
		super(Component.literal("Крафтофон"));
		PhoneState.toast = null;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Открыт ли сейчас этот чат на экране. */
	boolean watching(String p) {
		return page == Page.CHAT && p.equals(peer) && (PhoneState.call == null || browse);
	}

	static boolean previewing() {
		return System.currentTimeMillis() < previewUntil;
	}

	/** Для проверок: открыть нужную страницу. */
	public static void go(String p, String who) {
		page = Page.valueOf(p);
		peer = who;
	}

	/** Для проверок: точка телефона в пикселях окна. */
	public double[] at(int x, int y) {
		double s = Minecraft.getInstance().getWindow().getGuiScale();
		return new double[]{(ox + x * k) * s, (oy + y * k) * s};
	}

	private void to(Page p) {
		if (page == Page.ALBUM && p != Page.PHOTO) Cam.drop("album");
		page = p;
		sure = "";
		scroll = 0;
		held = -1;
	}

	private void chat(String p) {
		if (!p.equals(peer)) draft = "";
		peer = p;
		to(Page.CHAT);
	}

	// ---------- примитивы ----------

	static void wall(GuiGraphics g, int x1, int y1, int x2, int y2) {
		Mc.tile(g, WALLS[Cfg.get().wallpaper], x1, y1, x2, y2, 0xFF8E8E8E);
	}

	private int bottom() {
		return H - 28;
	}

	private boolean over(int x1, int y1, int x2, int y2) {
		return mx >= x1 && mx < x2 && my >= y1 && my < y2 && my >= clip1 && my < clip2;
	}

	private void hit(int x1, int y1, int x2, int y2, Runnable r) {
		hit(x1, y1, x2, y2, r, null);
	}

	private void hit(int x1, int y1, int x2, int y2, Runnable r, Runnable right) {
		regions.add(new Region(x1, Math.max(clip1, y1), x2, Math.min(clip2, y2), r, null, right));
	}

	private void button(GuiGraphics g, String s, int x1, int y, int x2, boolean on, Runnable r) {
		Mc.button(g, x1, y, x2, y + 18, on && over(x1, y, x2, y + 18), on);
		Mc.text(g, Mc.fit(s, x2 - x1 - 8), (x1 + x2) / 2, y + 5, on ? 0xFFFFFFFF : 0xFFA0A0A0, 1, true);
		if (on) hit(x1, y, x2, y + 18, r);
	}

	/** Кнопка с предметом. */
	private void icon(GuiGraphics g, String item, int x, int y, boolean off, String name, Runnable r) {
		boolean h = over(x, y, x + 20, y + 20);
		Mc.button(g, x, y, x + 20, y + 20, h, true);
		Mc.item(g, item, x + 2, y + 2);
		if (off) {
			g.nextStratum();
			Mc.item(g, "barrier", x + 2, y + 2);
		}
		if (h) tip = name;
		hit(x, y, x + 20, y + 20, r);
	}

	private void clip(GuiGraphics g, int y1, int y2) {
		g.enableScissor(X1, y1, X2, y2);
		clip1 = y1;
		clip2 = y2;
	}

	private void unclip(GuiGraphics g) {
		g.disableScissor();
		clip1 = 0;
		clip2 = 9999;
	}

	private void header(GuiGraphics g, String title, Runnable back) {
		g.fill(X1, Y1, X2, Y1 + 16, 0xA0000000);
		if (back != null) {
			boolean h = over(X1, Y1, X1 + 16, Y1 + 16);
			Mc.text(g, "<", X1 + 6, Y1 + 4, h ? YELLOW : 0xFFFFFFFF, 0, true);
			hit(X1, Y1, X1 + 18, Y1 + 16, back);
		}
		Mc.white(g, Mc.fit(title, 124), MID, Y1 + 4, 1);
	}

	private static String when(long t) {
		LocalDateTime d = LocalDateTime.ofInstant(Instant.ofEpochMilli(t), ZoneId.systemDefault());
		return d.format(d.toLocalDate().equals(LocalDate.now()) ? HM : DM);
	}

	// ---------- кадр ----------

	@Override
	public void renderBackground(GuiGraphics g, int x, int y, float p) {
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		open += (1 - open) * Math.min(1, dt * 14);
		H = Math.max(230, Math.min(256, height - 6));
		k = Math.min(1, (height - 2) / (float) H);
		ox = Math.max(Math.round(26 * k), Math.round(width * 0.27f - W * k / 2));
		oy = Math.round((height - H * k) * 0.4f + (1 - open) * 90);
		mx = Math.round((mouseX - ox) / k - 0.5f);
		my = Math.round((mouseY - oy) / k - 0.5f);
		Hand.hold((ox + W * k * 0.5f) / width, (oy + H * k * 0.8f) / height, W * k / width * 0.9f);
		regions.clear();
		tip = "";
		boolean calling = PhoneState.call != null && !browse, done = PhoneState.call == null && System.currentTimeMillis() - PhoneState.endAt < 2200;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(k, k);
		Mc.panel(g, 0, 0, W, H);
		int b = calling || done ? H - 8 : bottom();
		Mc.inset(g, X1, Y1, X2, b, 0xFF000000);
		if (page != Page.CAMERA || calling || done) wall(g, X1, Y1, X2, b);
		if (PhoneState.net() == null) {
			Mc.white(g, "Телефон не запустился", MID, 100, 1);
			Mc.text(g, "Смотри logs/latest.log", MID, 114, GRAY, 1, true);
		} else if (calling) call(g);
		else if (done) ended(g);
		else {
			browse &= PhoneState.call != null;
			switch (page) {
				case BOOK -> book(g);
				case CHATS -> chats(g);
				case CHAT -> chatPage(g);
				case CAMERA -> camera(g);
				case ALBUM -> album(g);
				case PHOTO -> photo(g);
				case PICK -> pick(g);
				case GAME -> blocks(g);
				case SETTINGS -> settings(g);
				case PERSON -> person(g);
			}
			nav(g);
			if (PhoneState.call != null) {
				g.nextStratum();
				g.fill(X1, Y1, X2, Y1 + 16, 0xFF1E7A1E);
				Mc.white(g, "Вернуться в звонок", MID, Y1 + 4, 1);
				hit(X1, Y1, X2, Y1 + 16, () -> browse = false);
			}
		}
		g.pose().popMatrix();
		if (!tip.isEmpty() && held < 0) g.setTooltipForNextFrame(font, Component.literal(tip), mouseX, mouseY);
		if (page == Page.CAMERA && !calling && !done) {
			int x = ox + Math.round(W * k) + 10, y = height - 60;
			Mc.white(g, "Потяни мышкой мир — повернёшься", x, y, 0);
			if (selfie) Mc.white(g, "Колесо — рука ближе или дальше", x, y + 11, 0);
		}
	}

	/** Нижний ряд: разделы, как ячейки быстрого доступа. */
	private void nav(GuiGraphics g) {
		tab(g, 0, "writable_book", "Книжка", page == Page.BOOK || page == Page.PERSON, 0, Page.BOOK);
		tab(g, 1, "oak_sign", "Сообщения", page == Page.CHATS || page == Page.CHAT, PhoneState.unreadAll(), Page.CHATS);
		tab(g, 2, "spyglass", "Камера", page == Page.CAMERA || page == Page.ALBUM || page == Page.PHOTO || page == Page.PICK, 0, Page.CAMERA);
		tab(g, 3, "grass_block", "Блоки", page == Page.GAME, 0, Page.GAME);
		tab(g, 4, "comparator", "Настройки", page == Page.SETTINGS, 0, Page.SETTINGS);
	}

	private void tab(GuiGraphics g, int i, String item, String name, boolean sel, int badge, Page p) {
		int x = 26 + i * 27, y = H - 23;
		boolean h = over(x, y, x + 16, y + 16);
		Mc.inset(g, x, y, x + 16, y + 16, sel ? 0xFFE0E0E0 : 0xFF8B8B8B);
		Mc.item(g, item, x, y);
		if (h) g.fill(x, y, x + 16, y + 16, 0x60FFFFFF);
		if (sel) Mc.frame(g, x - 2, y - 2, x + 18, y + 18, 0xFFFFFFFF);
		if (badge > 0) {
			g.nextStratum();
			Mc.text(g, badge > 9 ? "9+" : "" + badge, x + 18, y + 9, RED, 2, true);
		}
		if (h) tip = name;
		hit(x - 2, y - 2, x + 18, y + 18, () -> {
			Snd.click();
			to(p);
		});
	}

	// ---------- книжка ----------

	private void book(GuiGraphics g) {
		int h = Math.min(180, bottom() - Y1 - 16), bx = 15, by = Y1 + 15 + Math.max(0, bottom() - Y1 - 16 - h) / 2;
		Mc.text(g, PhoneState.online ? "Крафтофон" : "Нет интернета", X1 + 5, Y1 + 4, PhoneState.online ? 0xFFFFFFFF : RED, 0, true);
		Mc.white(g, LocalDateTime.now().format(HM), X2 - 5, Y1 + 4, 2);
		Mc.book(g, bx, by, h);
		List<PhoneState.Contact> l = PhoneState.contacts();
		int n = l.size() - 1, x = bx + 15, top = by + 26, low = by + h - 14, y = top - scroll;
		Mc.text(g, "На сервере: " + n, bx + 72, by + 11, INK, 1, false);
		clip(g, top, low);
		if (n == 0) {
			int ty = y;
			for (FormattedCharSequence q : Mc.wrap("Пока никого. Зайдёт кто-то с этим же модом — появится сам.", 114)) {
				g.drawString(font, q, x, ty, FADE, false);
				ty += 9;
			}
			y = ty + 6;
		}
		for (PhoneState.Contact c : l) {
			boolean helper = c.id.equals(PhoneState.HELPER);
			if (over(x - 3, y, x + 117, y + 20)) {
				g.fill(x - 3, y, x + 117, y + 20, 0x28603A10);
				tip = helper ? "Проверить микрофон и камеру" : "Позвонить: " + c.name;
			}
			Face.head(g, c.id, x, y + 3, 14, false);
			Mc.text(g, Mc.fit(helper ? "Проверка" : c.name, 60), x + 19, y + 6, c.twin ? 0xFFB03010 : INK, 0, false);
			hit(x - 3, y, x + 82, y + 20, () -> dial(c.id, false), () -> {
				peer = c.id;
				to(Page.PERSON);
			});
			mark(g, "spyglass", x + 82, y + 2, "Видеозвонок", () -> dial(c.id, true));
			mark(g, "paper", x + 100, y + 2, "Написать", () -> chat(c.id));
			y += 21;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - top - (low - top));
	}

	private void mark(GuiGraphics g, String item, int x, int y, String name, Runnable r) {
		Mc.item(g, item, x, y);
		if (over(x, y, x + 16, y + 16)) {
			g.fill(x, y, x + 16, y + 16, 0x50FFFFFF);
			tip = name;
		}
		hit(x, y - 2, x + 17, y + 18, r);
	}

	private void dial(String id, boolean video) {
		Snd.click();
		browse = false;
		PhoneState.dial(id, video);
	}

	/** Карточка человека. */
	private void person(GuiGraphics g) {
		PhoneState.Contact c = PhoneState.CONTACTS.get(peer);
		if (c == null) {
			page = Page.BOOK;
			return;
		}
		String id = c.id;
		boolean helper = id.equals(PhoneState.HELPER);
		header(g, helper ? "Проверка связи" : c.name, () -> to(Page.BOOK));
		Face.head(g, id, MID - 20, 32, 40, !c.online);
		Mc.text(g, helper ? "повторит твой голос и видео" : c.online ? "на этом сервере" : "не на этом сервере", MID, 79, c.online ? GREEN : GRAY, 1, true);
		if (c.twin) {
			Mc.text(g, "Осторожно: под этим ником", MID, 90, YELLOW, 1, true);
			Mc.text(g, "был и другой телефон", MID, 100, YELLOW, 1, true);
		} else if (!helper) Mc.text(g, "№ " + Keys.pretty(id), MID, 91, GRAY, 1, true);
		button(g, "Голос", 14, 112, 62, c.online, () -> dial(id, false));
		button(g, "Видео", 64, 112, 112, c.online, () -> dial(id, true));
		button(g, "Чат", 114, 112, 162, true, () -> chat(id));
		if (helper) return;
		button(g, "Прямая связь: " + (c.direct ? "да" : "нет"), 14, 136, 162, true, () -> PhoneState.net().direct(id, !c.direct));
		int y = 157;
		for (FormattedCharSequence q : Mc.wrap("Быстрее голос и чётче видео, но он сможет узнать твой IP. Включай тем, кому доверяешь.", 150)) {
			g.drawString(font, q, 13, y, GRAY, true);
			y += 9;
		}
		button(g, sure.equals("del") ? "Точно?" : "Удалить", 14, bottom() - 20, 87, true, () -> gone(id, "del"));
		button(g, sure.equals("block") ? "Точно?" : "Блок", 89, bottom() - 20, 162, true, () -> gone(id, "block"));
	}

	private void gone(String id, String how) {
		if (!sure.equals(how)) {
			sure = how;
			return;
		}
		PhoneState.net().remove(id, how.equals("block"));
		to(Page.BOOK);
	}

	// ---------- переписка ----------

	private void chats(GuiGraphics g) {
		header(g, "Сообщения", null);
		int top = Y1 + 18, y = top - scroll, low = bottom();
		List<String> l = PhoneState.chats();
		if (l.isEmpty()) {
			Mc.white(g, "Переписки пока нет", MID, 90, 1);
			Mc.text(g, "Открой книжку и нажми", MID, 104, GRAY, 1, true);
			Mc.text(g, "на листок у имени", MID, 114, GRAY, 1, true);
		}
		clip(g, top, low);
		for (String c : l) {
			PhoneState.Msg m = PhoneState.CHATS.get(c).msgs.getLast();
			int n = PhoneState.unread(c);
			g.fill(X1 + 2, y, X2 - 2, y + 24, over(X1 + 2, y, X2 - 2, y + 24) ? 0xB0505050 : 0x90000000);
			Face.head(g, c, X1 + 6, y + 4, 16, !PhoneState.CONTACTS.get(c).online);
			Mc.white(g, Mc.fit(PhoneState.nameOf(c), 90), X1 + 28, y + 3, 0);
			Mc.text(g, Mc.fit((m.from().equals(PhoneState.me()) && !m.type().equals("call") ? "Ты: " : "") + PhoneState.preview(m), n > 0 ? 108 : 124), X1 + 28, y + 13, GRAY, 0, true);
			if (n > 0) Mc.text(g, "" + n, X2 - 7, y + 13, GREEN, 2, true);
			hit(X1 + 2, y, X2 - 2, y + 24, () -> chat(c));
			y += 26;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - low);
	}

	private void chatPage(GuiGraphics g) {
		PhoneState.Contact c = PhoneState.CONTACTS.get(peer);
		if (c == null) {
			page = Page.CHATS;
			return;
		}
		header(g, "", () -> to(Page.CHATS));
		Face.head(g, peer, X1 + 20, Y1 + 3, 10, !c.online);
		Mc.text(g, Mc.fit(c.id.equals(PhoneState.HELPER) ? "Проверка" : c.name, 84), X1 + 35, Y1 + 4, c.online ? 0xFFFFFFFF : GRAY, 0, true);
		hit(X1 + 18, Y1, X2 - 36, Y1 + 16, () -> to(Page.PERSON));
		if (c.online) {
			mark(g, "goat_horn", X2 - 36, Y1, "Позвонить", () -> dial(c.id, false));
			mark(g, "spyglass", X2 - 18, Y1, "Видеозвонок", () -> dial(c.id, true));
		} else if (over(X1 + 18, Y1, X2, Y1 + 16)) tip = "Не на этом сервере. Сообщение дойдёт, когда встретитесь";
		PhoneState.markRead(peer);
		int y = bottom() - 20;
		messages(g, Y1 + 17, y - 2);
		mark(g, "painting", X1 + 1, y + 1, "Фото из альбома", () -> to(Page.ALBUM));
		mark(g, "compass", X1 + 18, y + 1, "Отправить координаты", () -> {
			var pl = Minecraft.getInstance().player;
			if (pl == null) return;
			PhoneState.net().place(peer, pl.getBlockX() + " " + pl.getBlockY() + " " + pl.getBlockZ() + " " + pl.level().dimension().identifier());
			Snd.play("sent", 0.6f);
		});
		Mc.sprite(g, "widget/text_field_highlighted", X1 + 36, y, 106, 18);
		String t = draft;
		while (Mc.width(t) > 92 && t.length() > 1) t = t.substring(1);
		if (t.isEmpty()) Mc.text(g, "Сообщение", X1 + 41, y + 5, 0xFF707070, 0, true);
		Mc.white(g, t + (System.currentTimeMillis() / 400 % 2 == 0 ? "_" : ""), X1 + 41, y + 5, 0);
		button(g, ">", X2 - 17, y, X2 - 1, !draft.isBlank(), this::sendDraft);
	}

	private void sendDraft() {
		if (draft.isBlank() || peer == null) return;
		PhoneState.net().text(peer, draft);
		Snd.play("sent", 0.6f);
		draft = "";
		scroll = 0;
	}

	/** Сообщения снизу вверх; прокрутка считается от последнего. */
	private void messages(GuiGraphics g, int top, int low) {
		PhoneState.Chat c = PhoneState.CHATS.get(peer);
		if (c == null || c.msgs.isEmpty()) {
			Mc.text(g, "Напиши первым", MID, (top + low) / 2, GRAY, 1, true);
			maxScroll = 0;
			return;
		}
		clip(g, top, low);
		int y = low - 2 + scroll, start = y;
		for (int i = c.msgs.size() - 1; i >= 0; i--) {
			PhoneState.Msg m = c.msgs.get(i);
			boolean mine = m.from().equals(PhoneState.me());
			if (m.type().equals("call")) {
				y -= 13;
				if (y < low && y > top - 13) {
					Mc.text(g, Mc.fit(PhoneState.callText(m), 150), MID, y + 2, !mine && m.text().startsWith("missed") ? RED : GRAY, 1, true);
					if (over(X1, y, X2, y + 12)) tip = when(m.time());
				}
				continue;
			}
			boolean photo = m.type().equals("photo"), place = m.type().equals("place");
			List<FormattedCharSequence> lines = photo ? List.of() : Mc.wrap(place ? placeText(m.text()) : m.text(), 112);
			int w = photo ? 60 : 8, h = photo ? 80 : lines.size() * 9;
			for (FormattedCharSequence q : lines) w = Math.max(w, font.width(q));
			if (place) w += 18;
			int bw = w + 8, bh = Math.max(h + 7, place ? 22 : 0);
			y -= bh + 3;
			if (y >= low || y + bh <= top) continue;
			int x = mine ? X2 - 4 - bw : X1 + 4;
			g.fill(x, y, x + bw, y + bh, 0xFF000000);
			g.fill(x + 1, y + 1, x + bw - 1, y + bh - 1, mine ? 0xFF2F5D2A : 0xFF3F3F46);
			g.fill(x + 1, y + 1, x + bw - 1, y + 2, mine ? 0xFF4E8A47 : 0xFF62626C);
			if (photo) {
				Cam.Tex t = PhoneState.photo(m.id());
				if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x + 4, y + 4, 60, 80);
				hit(x, y, x + bw, y + bh, () -> {
					shot = null;
					shotMsg = m.id();
					to(Page.PHOTO);
				});
			} else {
				if (place) Mc.item(g, "compass", x + 3, y + 3);
				int ly = y + 4;
				for (FormattedCharSequence q : lines) {
					g.drawString(font, q, x + 4 + (place ? 18 : 0), ly, 0xFFFFFFFF, true);
					ly += 9;
				}
			}
			// «…» — ещё не дошло, серая галочка — дошло, зелёная — прочитано
			boolean read = c.peerRead >= m.id(), ok = read || c.ok.contains(m.id());
			if (mine) Mc.text(g, ok ? "✔" : "…", x - 3, y + bh - 9, read ? GREEN : GRAY, 2, true);
			if (over(x, y, x + bw, y + bh)) tip = when(m.time()) + (!mine ? "" : read ? ", прочитано" : ok ? ", доставлено" : ", ждёт встречи на сервере");
		}
		unclip(g);
		maxScroll = Math.max(0, start - y - (low - top - 4));
	}

	private static String placeText(String t) {
		String[] a = t.split(" ");
		if (a.length < 4) return t;
		return a[0] + " " + a[1] + " " + a[2] + "\n" + (a[3].contains("nether") ? "Нижний мир" : a[3].contains("the_end") ? "Край" : "Верхний мир");
	}

	// ---------- камера и альбом ----------

	private void camera(GuiGraphics g) {
		Cam.finder(selfie ? 1 : 2);
		int h = Math.min(184, bottom() - Y1 - 26), w = h * 3 / 4, x = MID - w / 2;
		Cam.Tex t = Cam.get("frame" + PhoneState.me());
		if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, Y1, w, h);
		Mc.frame(g, x, Y1, x + w, Y1 + h, 0x80FFFFFF);
		if (System.currentTimeMillis() - flash < 120) g.fill(x, Y1, x + w, Y1 + h, 0xE0FFFFFF);
		int y = bottom() - 23;
		icon(g, "painting", X1 + 2, y, false, "Альбом", () -> {
			shot = null;
			peer = null;
			to(Page.ALBUM);
		});
		icon(g, "ender_pearl", X1 + 24, y, false, selfie ? "Обычная камера" : "Селфи", () -> selfie = !selfie);
		button(g, "Снять", MID - 32, y + 1, selfie ? MID + 34 : X2 - 4, true, this::snap);
		if (selfie) icon(g, "armor_stand", X2 - 22, y, false, "Поза: " + new String[]{"обычная", "привет", "руки вверх"}[Cam.pose], () -> Cam.pose = (Cam.pose + 1) % 3);
	}

	private void snap() {
		Snd.play("shutter", 0.9f);
		flash = System.currentTimeMillis();
		Cam.photo(selfie ? 1 : 2, b -> {
			shot = Album.save(b);
			if (shot != null && page == Page.CAMERA) to(Page.PHOTO);
		});
	}

	private void album(GuiGraphics g) {
		// из переписки альбом открывается, чтобы сразу отправить снимок собеседнику
		String who = peer != null && PhoneState.CONTACTS.containsKey(peer) ? peer : null;
		header(g, who == null ? "Альбом" : "Выбери фото", () -> to(who == null ? Page.CAMERA : Page.CHAT));
		int top = Y1 + 17, low = bottom(), i = 0;
		List<String> l = List.copyOf(Album.list());
		if (l.isEmpty()) Mc.white(g, "Снимков пока нет", MID, 100, 1);
		clip(g, top, low);
		for (String n : l) {
			int x = X1 + 5 + i % 3 * 51, y = top + 3 + i / 3 * 67 - scroll;
			i++;
			if (y > low || y + 64 < top) continue;
			g.fill(x - 1, y - 1, x + 49, y + 65, over(x, y, x + 48, y + 64) ? 0xFFFFFFFF : 0xFF000000);
			Cam.Tex t = Album.picture(n);
			if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, y, 48, 64);
			hit(x, y, x + 48, y + 64, () -> {
				Snd.click();
				shot = n;
				if (who == null) to(Page.PHOTO);
				else {
					send(who);
					chat(who);
				}
			});
		}
		unclip(g);
		maxScroll = Math.max(0, (l.size() + 2) / 3 * 67 + 4 - (low - top));
	}

	private byte[] bytes() {
		return shot != null ? Album.read(shot) : PhoneState.net().photoBytes(shotMsg);
	}

	private void send(String id) {
		byte[] b = bytes();
		if (b == null) return;
		PhoneState.net().photo(id, b);
		Snd.play("sent", 0.6f);
	}

	private void photo(GuiGraphics g) {
		boolean mine = shot != null;
		header(g, "Фото", () -> to(!mine ? Page.CHAT : Page.ALBUM));
		Cam.Tex t = mine ? Album.picture(shot) : PhoneState.photo(shotMsg);
		int h = bottom() - Y1 - 42, w = h * 3 / 4, y = bottom() - 21;
		if (t != null) {
			if (t.w() > t.h()) {
				w = 156;
				h = w * t.h() / t.w();
			}
			g.fill(MID - w / 2 - 1, Y1 + 18, MID + w / 2 + 1, Y1 + 20 + h, 0xFF000000);
			Mc.cover(g, t.id(), t.w(), t.h(), MID - w / 2, Y1 + 19, w, h);
		}
		button(g, "Отправить", X1 + 2, y, MID - 1, true, () -> {
			sentTo.clear();
			to(Page.PICK);
		});
		if (mine) button(g, sure.equals("photo") ? "Точно?" : "Удалить", MID + 1, y, X2 - 2, true, () -> {
			if (!sure.equals("photo")) {
				sure = "photo";
				return;
			}
			Album.delete(shot);
			to(Page.ALBUM);
		});
		else button(g, sure.equals("saved") ? "Сохранено" : "В альбом", MID + 1, y, X2 - 2, !sure.equals("saved"), () -> {
			byte[] b = bytes();
			if (b != null && Album.save(b) != null) sure = "saved";
		});
	}

	/** Кому отправить снимок: можно сразу нескольким. */
	private void pick(GuiGraphics g) {
		header(g, "Кому отправить", () -> to(Page.PHOTO));
		int top = Y1 + 18, low = bottom(), y = top - scroll;
		clip(g, top, low);
		for (PhoneState.Contact c : PhoneState.contacts()) {
			boolean sent = sentTo.contains(c.id);
			g.fill(X1 + 2, y, X2 - 2, y + 22, over(X1 + 2, y, X2 - 2, y + 22) ? 0xB0505050 : 0x90000000);
			Face.head(g, c.id, X1 + 6, y + 4, 14, false);
			Mc.white(g, Mc.fit(c.name, sent ? 70 : 124), X1 + 26, y + 7, 0);
			if (sent) Mc.text(g, "отправлено", X2 - 6, y + 7, GREEN, 2, true);
			else hit(X1 + 2, y, X2 - 2, y + 22, () -> {
				sentTo.add(c.id);
				send(c.id);
			});
			y += 24;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - low);
	}

	// ---------- игра «Блоки» ----------

	public static int score() {
		return game().score;
	}

	private static final int BX = 24, BY = 27;

	private static Blocks game() {
		if (game == null) game = Blocks.load(Cfg.get().blocks, new Random());
		return game;
	}

	private void blocks(GuiGraphics g) {
		Blocks b = game();
		Mc.white(g, "Счёт " + b.score, X1 + 4, Y1 + 5, 0);
		Mc.text(g, "Рекорд " + Math.max(b.score, Cfg.get().best), X2 - 4, Y1 + 5, YELLOW, 2, true);
		Mc.inset(g, BX, BY, BX + 128, BY + 128, 0xFF16161A);
		for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
			int px = BX + x * 16, py = BY + y * 16, c = b.cells[y * 8 + x];
			if (c > 0) Mc.block(g, Blocks.TEX[c - 1], px, py, 16, 0xFFFFFFFF);
			else g.fill(px + 1, py + 1, px + 15, py + 15, (x + y) % 2 == 0 ? 0xFF2A2A31 : 0xFF25252B);
		}
		// фигуры внизу
		int ty = BY + 132, th = bottom() - ty - 2;
		for (int i = 0; i < 3; i++) {
			int sx = X1 + 4 + i * 52;
			g.fill(sx, ty, sx + 48, ty + th, 0x90000000);
			Blocks.Piece p = b.hand[i];
			if (p == null || i == held) continue;
			int s = Math.min(8, th / 5);
			draw(g, p, sx + 24 - p.w() * s / 2, ty + th / 2 - p.h() * s / 2, s, b.anywhere(p) ? 0xFFFFFFFF : 0xFF606060);
			int id = i;
			if (!b.over) hit(sx, ty, sx + 48, ty + th, () -> {
				held = id;
				Snd.raw("item.armor.equip_generic", 0.4f, 1.2f);
			});
		}
		// исчезающие блоки
		long now = System.currentTimeMillis();
		gone.removeIf(a -> now - (long) a[3] * 10 - base > 320);
		for (float[] a : gone) {
			float t = (now - base - (long) a[3] * 10) / 320f;
			int s = Math.max(0, Math.round(16 * (1 - t))), o = (16 - s) / 2;
			if (t < 0.25f) g.fill(BX + (int) a[0] * 16, BY + (int) a[1] * 16, BX + (int) a[0] * 16 + 16, BY + (int) a[1] * 16 + 16, 0xC0FFFFFF);
			else if (s > 0) Mc.block(g, Blocks.TEX[(int) a[2]], BX + (int) a[0] * 16 + o, BY + (int) a[1] * 16 + o, s, 0xFFFFFFFF);
		}
		if (held >= 0 && b.hand[held] != null) {
			Blocks.Piece p = b.hand[held];
			int[] at = cell(p);
			if (b.fits(p, at[0], at[1])) for (int y = 0; y < p.h(); y++) for (int x = 0; x < p.w(); x++)
				if (p.at(x, y)) g.fill(BX + (at[0] + x) * 16, BY + (at[1] + y) * 16, BX + (at[0] + x) * 16 + 16, BY + (at[1] + y) * 16 + 16, 0x70FFFFFF);
			g.nextStratum();
			draw(g, p, mx - p.w() * 8, my - p.h() * 16 - 4, 16, 0xFFFFFFFF);
		}
		if (now - praiseAt < 900) {
			g.nextStratum();
			Mc.big(g, praise, MID, BY + 52 - (int) ((now - praiseAt) / 60), 2, YELLOW);
		}
		if (b.over) {
			g.nextStratum();
			g.fill(BX, BY + 28, BX + 128, BY + 100, 0xE0000000);
			Mc.big(g, "Конец", MID, BY + 36, 2, 0xFFFFFFFF);
			Mc.text(g, b.score >= Cfg.get().best && b.score > 0 ? "Новый рекорд: " + b.score : "Счёт: " + b.score, MID, BY + 58, YELLOW, 1, true);
			button(g, "Ещё раз", BX + 24, BY + 74, BX + 104, true, () -> {
				game = new Blocks(new Random());
				keep();
				Snd.click();
			});
		}
	}

	private static final long base = System.currentTimeMillis();

	private static void draw(GuiGraphics g, Blocks.Piece p, int x, int y, int s, int tint) {
		for (int j = 0; j < p.h(); j++) for (int i = 0; i < p.w(); i++) if (p.at(i, j)) Mc.block(g, Blocks.TEX[p.color()], x + i * s, y + j * s, s, tint);
	}

	/** Клетка поля под фигурой, которую держит мышь: фигура висит над курсором, чтобы её было видно. */
	private int[] cell(Blocks.Piece p) {
		return new int[]{Math.round((mx - p.w() * 8 - BX) / 16f), Math.round((my - p.h() * 16 - 4 - BY) / 16f)};
	}

	private void drop() {
		Blocks b = game();
		int i = held;
		held = -1;
		if (i < 0 || b.hand[i] == null) return;
		int[] at = cell(b.hand[i]);
		int before = b.score;
		List<int[]> l = b.put(i, at[0], at[1]);
		if (l == null) {
			Snd.raw("item.armor.equip_generic", 0.3f, 0.8f);
			return;
		}
		Snd.raw("block.stone.place", 0.7f, 1f);
		if (!l.isEmpty()) {
			long t = (System.currentTimeMillis() - base) / 10;
			for (int[] a : l) gone.add(new float[]{a[0], a[1], a[2], t + a[0] + a[1]});
			praise = (b.combo > 1 ? "x" + b.combo + " " : "") + "+" + (b.score - before);
			praiseAt = System.currentTimeMillis();
			Snd.raw("block.amethyst_block.break", 0.9f, 1f);
			Snd.raw("block.note_block.bell", 0.5f, Math.min(2, 0.9f + 0.12f * b.combo));
		}
		if (b.over) Snd.play("busy", 0.5f);
		keep();
	}

	private static void keep() {
		Cfg c = Cfg.get();
		c.best = Math.max(c.best, game.score);
		c.blocks = game.over ? "" : game.save();
		c.save();
	}

	// ---------- настройки ----------

	private int row;

	private void settings(GuiGraphics g) {
		header(g, "Настройки", null);
		Cfg c = Cfg.get();
		int top = Y1 + 17, low = bottom();
		clip(g, top, low);
		row = top + 2 - scroll;
		option(g, "Мелодия: " + TUNES[c.ringtone], () -> {
			c.ringtone = (c.ringtone + 1) % 4;
			Snd.loop(null, 0);
			Snd.loop("ring" + (c.ringtone + 1), c.ringVolume);
			previewUntil = System.currentTimeMillis() + 3000;
		});
		slider(g, "Звонок", c.ringVolume, 1f, v -> c.ringVolume = v);
		slider(g, "Голос", c.voiceVolume, 2f, v -> c.voiceVolume = v);
		if (micList == null) micList = Voice.mics();
		List<String> mics = new ArrayList<>(List.of(""));
		mics.addAll(micList);
		option(g, "Микрофон: " + (c.mic.isEmpty() ? "системный" : c.mic.replaceFirst("(?i)^openal soft on ", "")), () -> c.mic = mics.get((Math.max(0, mics.indexOf(c.mic)) + 1) % mics.size()));
		slider(g, "Громкость микрофона", c.micGain, 3f, v -> c.micGain = v);
		option(g, "Без звука: " + yes(c.silent), () -> c.silent = !c.silent);
		option(g, "Голос как в трубке: " + yes(c.phoneEffect), () -> c.phoneEffect = !c.phoneEffect);
		option(g, "В руке при звонке: " + yes(c.overlay), () -> c.overlay = !c.overlay);
		option(g, "Видео: " + new String[]{"экономно", "среднее", "чёткое"}[c.video], () -> c.video = (c.video + 1) % 3);
		option(g, "Фон: " + WALL_NAMES[c.wallpaper], () -> c.wallpaper = (c.wallpaper + 1) % 4);
		if (PhoneState.blocked > 0) option(g, "Разблокировать всех: " + PhoneState.blocked, () -> PhoneState.net().unblockAll());
		int end = row;
		unclip(g);
		maxScroll = Math.max(0, end + scroll - low);
	}

	private static String yes(boolean b) {
		return b ? "да" : "нет";
	}

	private void option(GuiGraphics g, String s, Runnable r) {
		button(g, s, X1 + 3, row, X2 - 3, true, () -> {
			Snd.click();
			r.run();
			Cfg.get().save();
		});
		row += 20;
	}

	private void slider(GuiGraphics g, String name, float v, float max, Consumer<Float> set) {
		int x1 = X1 + 3, x2 = X2 - 3, y = row, w = x2 - x1 - 8;
		boolean h = over(x1, y, x2, y + 18);
		Mc.sprite(g, "widget/slider", x1, y, x2 - x1, 18);
		Mc.sprite(g, h ? "widget/slider_handle_highlighted" : "widget/slider_handle", x1 + Math.round(w * v / max), y, 8, 18);
		Mc.white(g, name + ": " + Math.round(v * 100) + "%", MID, y + 5, 1);
		regions.add(new Region(x1, Math.max(clip1, y), x2, Math.min(clip2, y + 18), null, m -> {
			set.accept((float) Math.max(0, Math.min(1, (m - x1 - 4) / w)) * max);
			Cfg.get().apply();
		}, null));
		row += 20;
	}

	// ---------- звонок ----------

	private void ended(GuiGraphics g) {
		Mc.white(g, Mc.fit(PhoneState.endName, 150), MID, H / 2 - 14, 1);
		Mc.text(g, PhoneState.endText, MID, H / 2, GRAY, 1, true);
	}

	private void call(GuiGraphics g) {
		PhoneState.Member me = PhoneState.mine(), o = PhoneState.other();
		int low = H - 8;
		boolean video = CallView.hasVideo() && PhoneState.talking();
		if (video) CallView.stage(g, X1, Y1 + 24, X2 - X1, low - 50 - Y1 - 24);
		g.fill(X1, Y1, X2, Y1 + 24, 0xA0000000);
		Mc.white(g, Mc.fit(PhoneState.title(), 150), MID, Y1 + 3, 1);
		Mc.text(g, PhoneState.status(), MID, Y1 + 13, PhoneState.talking() ? GREEN : YELLOW, 1, true);
		if (!video) {
			int s = 56, x = MID - s / 2, y = 52;
			boolean beat = PhoneState.ringing() ? System.currentTimeMillis() / 300 % 2 == 0 : Voice.talking(o.id);
			if (beat) g.fill(x - 4, y - 4, x + s + 4, y + s + 4, GREEN);
			Face.head(g, o.id, x, y, s, false);
			if (o.muted) Mc.text(g, "выключил микрофон", MID, y + s + 8, GRAY, 1, true);
		}
		if (PhoneState.ringing()) {
			int y = low - 66;
			answer(g, "container/beacon/confirm", "Ответить", y, () -> PhoneState.accept(false));
			answer(g, null, "Ответить с видео", y + 21, () -> PhoneState.accept(true));
			answer(g, "container/beacon/cancel", "Сбросить", y + 42, PhoneState::hangup);
			return;
		}
		String warn = PhoneState.warning();
		if (warn != null) {
			g.nextStratum();
			Mc.text(g, Mc.fit(warn, 150), MID, low - 58, RED, 1, true);
		}
		if (PhoneState.slow()) {
			PhoneState.Contact c = PhoneState.CONTACTS.get(o.id);
			int y = Y1 + 26;
			g.nextStratum();
			if (c.direct) {
				g.fill(X1, y + 3, X2, y + 16, 0xA0000000);
				Mc.text(g, "Ждём согласия собеседника", MID, y + 6, YELLOW, 1, true);
			} else {
				if (over(X1 + 14, y, X2 - 14, y + 18)) tip = "Голос быстрее, видео плавное. Вы оба сможете узнать IP друг друга";
				button(g, c.peerDirect ? "Включить быструю связь?" : "Быстрая связь", X1 + 6, y, X2 - 6, true, () -> PhoneState.net().direct(c.id, true));
			}
		}
		int y = low - 46;
		if (PhoneState.talking() && !me.muted) g.fill(X1 + 13, y + 20 - Math.round(18 * Voice.level), X1 + 16, y + 20, GREEN);
		icon(g, "goat_horn", X1 + 18, y, me.muted, me.muted ? "Включить микрофон" : "Выключить микрофон", () -> PhoneState.state(me.video, !me.muted));
		icon(g, "spyglass", X1 + 44, y, me.video == 0, me.video == 0 ? "Включить камеру" : "Выключить камеру", () -> PhoneState.state(me.video == 0 ? 1 : 0, me.muted));
		icon(g, "ender_pearl", X1 + 70, y, false, me.video == 2 ? "Показать лицо" : "Показать, что я вижу", () -> PhoneState.state(me.video == 1 ? 2 : 1, me.muted));
		icon(g, "paper", X1 + 96, y, false, "Сообщения и игра", () -> {
			browse = true;
			if (PhoneState.CONTACTS.containsKey(o.id)) chat(o.id);
		});
		icon(g, "feather", X1 + 122, y, false, "Свернуть в руку", this::onClose);
		answer(g, "container/beacon/cancel", "Завершить", low - 22, PhoneState::hangup);
	}

	private void answer(GuiGraphics g, String sprite, String s, int y, Runnable r) {
		button(g, "   " + s, X1 + 12, y, X2 - 12, true, r);
		if (sprite != null) Mc.sprite(g, sprite, X1 + 14, y, 18, 18);
		else Mc.item(g, "spyglass", X1 + 15, y + 1);
	}

	// ---------- ввод ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		int x = (int) Math.floor((e.x() - ox) / k), y = (int) Math.floor((e.y() - oy) / k);
		boolean right = e.button() == 1;
		if (e.button() > 1) return super.mouseClicked(e, dbl);
		for (int i = regions.size() - 1; i >= 0; i--) {
			Region r = regions.get(i);
			if (x < r.x1 || x >= r.x2 || y < r.y1 || y >= r.y2) continue;
			if (right) {
				if (r.right != null) r.right.run();
			} else if (r.drag != null) {
				dragging = r.drag;
				dragging.accept(x);
			} else r.click.run();
			return true;
		}
		if (x < 0 || y < 0 || x > W || y > H) {
			if (page == Page.CAMERA && (PhoneState.call == null || browse)) turning = true;
			else onClose();
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging != null) dragging.accept((e.x() - ox) / k);
		var p = Minecraft.getInstance().player;
		if (turning && p != null) p.turn(dx * 4, dy * (selfie ? -4 : 4));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		turning = false;
		if (held >= 0) {
			mx = (int) Math.floor((e.x() - ox) / k);
			my = (int) Math.floor((e.y() - oy) / k);
			drop();
		}
		if (dragging != null) {
			dragging = null;
			Cfg.get().save();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		if (page == Page.CAMERA && (PhoneState.call == null || browse)) {
			Cam.dist = (float) Math.max(1, Math.min(3.5, Cam.dist - sy * 0.15));
			return true;
		}
		// в переписке колесо вверх листает к старым сообщениям
		scroll = Math.max(0, Math.min(maxScroll, scroll + (int) Math.round(sy * 18 * (page == Page.CHAT ? 1 : -1))));
		return true;
	}

	private boolean typing() {
		return page == Page.CHAT && (PhoneState.call == null || browse) && PhoneState.net() != null;
	}

	private static void input(String s) {
		draft = s.length() > 256 ? s.substring(0, 256) : s;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!typing() || !e.isAllowedChatCharacter()) return false;
		input(draft + e.codepointAsString());
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int c = e.key();
		if (typing()) {
			if (c == GLFW.GLFW_KEY_ENTER || c == GLFW.GLFW_KEY_KP_ENTER) {
				sendDraft();
				return true;
			}
			if (c == GLFW.GLFW_KEY_BACKSPACE) {
				if (!draft.isEmpty()) {
					int n = draft.offsetByCodePoints(draft.length(), -1);
					if ((e.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) n = Math.max(0, draft.stripTrailing().lastIndexOf(' ') + 1);
					draft = draft.substring(0, n);
				}
				return true;
			}
			if (e.isPaste()) {
				input(draft + Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\\p{Cntrl}§]", " "));
				return true;
			}
		} else if (PhoneClient.open.matches(e)) {
			onClose();
			return true;
		} else if (page == Page.CAMERA && (c == GLFW.GLFW_KEY_ENTER || c == GLFW.GLFW_KEY_SPACE)) {
			snap();
			return true;
		}
		if (c == GLFW.GLFW_KEY_ESCAPE && (PhoneState.call == null || browse)) {
			Page back = switch (page) {
				case CHAT -> Page.CHATS;
				case PERSON -> Page.BOOK;
				case ALBUM -> Page.CAMERA;
				case PHOTO -> shot == null ? Page.CHAT : Page.ALBUM;
				case PICK -> Page.PHOTO;
				default -> null;
			};
			if (back != null) {
				to(back);
				return true;
			}
		}
		return super.keyPressed(e);
	}

	@Override
	public void removed() {
		if (previewing()) {
			previewUntil = 0;
			Snd.loop(null, 0);
		}
		Cfg.get().save();
		super.removed();
	}
}
