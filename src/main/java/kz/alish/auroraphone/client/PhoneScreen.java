package kz.alish.auroraphone.client;

import kz.alish.auroraphone.AuroraPhone;
import kz.alish.auroraphone.render.Colors;
import kz.alish.auroraphone.render.Draw;
import kz.alish.auroraphone.render.Shapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.DoubleConsumer;

/** Экран телефона. Рисуется в своих координатах 150×290 и растягивается под размер окна. */
public class PhoneScreen extends Screen {
	private static final int W = 150, H = 290, B = 5;
	private static final int L = B, R = W - B, T = B, BOT = H - B, MID = W / 2;
	private static final int TEXT = 0xFFF1EAFF, DIM = 0xFFA99BC9, ACC = 0xFF8E4DFF, CARD = 0x1EFFFFFF, GREEN = 0xFF2FC46B, RED = 0xFFE5405A;
	private static final int[][] WALL = {{0xFF2A1160, 0xFF0B0520}, {0xFF0F3B52, 0xFF08111F}, {0xFF5A1B4A, 0xFF140A22}, {0xFF1C1C22, 0xFF09090C}};
	private static final String[] TUNES = {"Капель", "Классика", "Космос", "8 бит"};
	private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm"), DM = DateTimeFormatter.ofPattern("dd.MM");

	enum Page {HOME, CONTACTS, CHATS, CHAT, CAMERA, SETTINGS, PICK, VIEW}

	private record Region(float x1, float y1, float x2, float y2, Runnable click, DoubleConsumer drag) {
	}

	private static Page page = Page.HOME;
	/** Открытый чат. */
	private static String peer;
	private static String draft = "";
	private static byte[] shot;
	private static long viewPhoto;
	private static long previewUntil;
	/** Кого выбираем: "photo" — кому отправить снимок, "invite" — кого добавить в звонок. */
	private static String pick = "";
	private final List<Region> regions = new ArrayList<>();
	private final HashMap<String, Float> anims = new HashMap<>();
	private DoubleConsumer dragging;
	private float k = 1, ox, oy, mx, my, dt, scroll, maxScroll, open;
	private long last;
	private boolean browse;

	public PhoneScreen() {
		super(Component.literal("Телефон"));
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

	public static void type(String s) {
		draft = s;
	}

	private void to(Page p) {
		page = p;
		scroll = 0;
		Snd.click();
	}

	private void chat(String p) {
		peer = p;
		draft = "";
		to(Page.CHAT);
	}

	// ---------- примитивы ----------

	private boolean over(float x1, float y1, float x2, float y2) {
		return mx >= x1 && mx < x2 && my >= y1 && my < y2;
	}

	private void hit(float x1, float y1, float x2, float y2, Runnable r) {
		regions.add(new Region(x1, y1, x2, y2, r, null));
	}

	private float anim(String key, boolean on) {
		float v = anims.getOrDefault(key, on ? 1f : 0f);
		v += ((on ? 1 : 0) - v) * Math.min(1, dt * 14);
		anims.put(key, v);
		return v;
	}

	private void round(GuiGraphics g, String icon, float cx, float cy, float r, int c, int ic, Runnable run) {
		float h = anim(icon + (int) cx, over(cx - r, cy - r, cx + r, cy + r));
		Draw.disc(g, cx, cy, r + h, c);
		Draw.icon(g, icon, cx, cy, r * 1.05f, ic);
		hit(cx - r, cy - r, cx + r, cy + r, run);
	}

	private void small(GuiGraphics g, String icon, float cx, float cy, Runnable run) {
		float h = anim("s" + icon + (int) cx, over(cx - 9, cy - 9, cx + 9, cy + 9));
		Draw.disc(g, cx, cy, 9, Colors.withAlpha(0xFFFFFF, (int) (40 * h)));
		Draw.icon(g, icon, cx, cy, 12, Colors.lerp(0xFFD9C8FF, 0xFFFFFFFF, h));
		hit(cx - 9, cy - 9, cx + 9, cy + 9, run);
	}

	private void toggle(GuiGraphics g, String key, float x, float y, boolean on, Runnable r) {
		float t = anim(key, on);
		Draw.round(g, (int) x, (int) y, (int) x + 20, (int) y + 11, 5, Colors.lerp(0x40FFFFFF, ACC, t));
		Draw.disc(g, x + 5.5f + 9 * t, y + 5.5f, 4, 0xFFFFFFFF);
	}

	private void clip(GuiGraphics g, int y1, int y2) {
		g.enableScissor(L, y1, R, y2);
	}

	private void header(GuiGraphics g, String title, Runnable back) {
		small(g, "back", L + 11, T + 27, back);
		Draw.bold(g, Draw.fit(title, 96, 1f), L + 24, T + 22, 1f, TEXT, 0);
	}

	// ---------- кадр ----------

	@Override
	public void renderBackground(GuiGraphics g, int x, int y, float p) {
		g.fillGradient(0, 0, width, height, 0x30080512, 0x60080512);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
		long now = System.nanoTime();
		dt = Math.min(0.1f, (now - last) / 1e9f);
		last = now;
		open += (1 - open) * Math.min(1, dt * 12);
		k = Math.min(1.35f, (height - 10) / (float) H);
		ox = (width - W * k) / 2f;
		oy = (height - H * k) / 2f + (1 - open) * 60;
		mx = (mouseX - ox) / k;
		my = (mouseY - oy) / k;
		regions.clear();
		Draw.alpha = 1;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(k, k);
		Shapes.glow(g, 4, 6, W - 4, H, 16, 0xA0000000);
		Draw.round(g, 0, 0, W, H, 18, 0xFF0A0712);
		Draw.outline(g, 0, 0, W, H, 18, 0xFF4A3A6E);
		boolean onCall = PhoneState.call != null && !browse;
		int[] w = WALL[Cfg.get().wallpaper];
		// обои рисуются полосой между скруглёнными краями корпуса
		Draw.round(g, L, T, R, BOT, 14, w[1]);
		Draw.gradient(g, L, T + 14, R, BOT - 14, w[0], w[1]);
		Draw.round(g, L, T, R, T + 28, 14, w[0]);
		Draw.rect(g, L, T + 14, R, T + 28, w[0]);
		Draw.gradient(g, L, T + 14, R, BOT - 14, w[0], w[1]);
		if (!PhoneState.serverHas) noServer(g);
		else if (onCall) call(g);
		else if (System.currentTimeMillis() - PhoneState.endAt < 2200) ended(g);
		else {
			browse &= PhoneState.call != null;
			switch (page) {
				case HOME -> home(g);
				case CONTACTS -> contacts(g);
				case CHATS -> chats(g);
				case CHAT -> chatPage(g);
				case CAMERA -> camera(g);
				case SETTINGS -> settings(g);
				case PICK -> picker(g);
				case VIEW -> viewer(g);
			}
			if (PhoneState.call != null) {
				g.nextStratum();
				Draw.round(g, L + 6, T + 1, R - 6, T + 15, 7, GREEN);
				Draw.text(g, "Вернуться в звонок · " + PhoneState.status(), MID, T + 4.5f, 0.72f, 0xFFFFFFFF, 1);
				hit(L + 6, T + 1, R - 6, T + 15, () -> browse = false);
			}
		}
		g.nextStratum();
		if (PhoneState.call == null || browse) status(g);
		if (page != Page.HOME && (PhoneState.call == null || browse)) {
			Draw.round(g, MID - 18, BOT - 6, MID + 18, BOT - 4, 1, over(MID - 25, BOT - 9, MID + 25, BOT) ? 0xFFFFFFFF : 0x90FFFFFF);
			hit(MID - 25, BOT - 9, MID + 25, BOT, () -> to(Page.HOME));
		}
		g.pose().popMatrix();
	}

	private void status(GuiGraphics g) {
		if (PhoneState.call != null) return;
		Draw.bold(g, LocalDateTime.now().format(HM), L + 12, T + 5, 0.8f, TEXT, 0);
		if (Cfg.get().silent) Draw.icon(g, "bell_off", R - 34, T + 8.5f, 8, TEXT);
		if (!PhoneState.serverVoice) Draw.icon(g, "mic_off", R - 45, T + 8.5f, 8, 0xFFFFC36B);
		Draw.icon(g, "signal", R - 24, T + 8, 9, TEXT);
		Draw.icon(g, "battery", R - 12, T + 8.5f, 11, TEXT);
	}

	private void noServer(GuiGraphics g) {
		Draw.icon(g, "signal", MID, 110, 34, 0xFF8A7BB0);
		Draw.bold(g, "Нет сети", MID, 140, 1.2f, TEXT, 1);
		float y = 158;
		for (FormattedCharSequence q : Draw.wrap("В этом мире нет Aurora Phone. Мод нужен и тому, кто открыл мир, и каждому игроку.", 116, 0.85f)) {
			Draw.seq(g, q, 17, y, 0.85f, DIM);
			y += 10;
		}
	}

	// ---------- домашний экран ----------

	private void home(GuiGraphics g) {
		LocalDateTime d = LocalDateTime.now();
		Draw.bold(g, d.format(HM), MID, 44, 3f, 0xFFFFFFFF, 1);
		String[] days = {"понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье"}, ms = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"};
		Draw.text(g, days[d.getDayOfWeek().getValue() - 1] + ", " + d.getDayOfMonth() + " " + ms[d.getMonthValue() - 1], MID, 74, 0.85f, 0xFFD9C8FF, 1);
		int y = 100, shown = 0;
		for (String c : PhoneState.chats()) {
			int n = PhoneState.unread(c);
			if (n == 0 || shown == 2) continue;
			PhoneState.Msg m = PhoneState.CHATS.get(c).msgs.getLast();
			boolean hv = over(L + 8, y, R - 8, y + 30);
			Draw.round(g, L + 8, y, R - 8, y + 30, 9, hv ? 0x38FFFFFF : 0x24FFFFFF);
			Face.head(g, c, L + 22, y + 15, 9, false);
			Draw.bold(g, Draw.fit(PhoneState.nameOf(c), 78, 0.82f), L + 36, y + 6, 0.82f, TEXT, 0);
			Draw.text(g, Draw.fit(PhoneState.preview(m), 90, 0.75f), L + 36, y + 17, 0.75f, 0xFFD0C2EE, 0);
			hit(L + 8, y, R - 8, y + 30, () -> chat(c));
			y += 34;
			shown++;
		}
		if (shown == 0) {
			Draw.text(g, "Новых сообщений нет", MID, 116, 0.8f, 0x90FFFFFF, 1);
		}
		int iy = 224;
		Draw.round(g, L + 7, iy - 22, R - 7, iy + 36, 14, 0x22FFFFFF);
		app(g, "phone", "Звонки", L + 26, iy, 0xFF2FC46B, 0, () -> to(Page.CONTACTS));
		app(g, "chat", "Чаты", L + 56, iy, 0xFF8E4DFF, PhoneState.unreadAll(), () -> to(Page.CHATS));
		app(g, "camera", "Камера", L + 85, iy, 0xFF3C8DF0, 0, () -> to(Page.CAMERA));
		app(g, "gear", "Ещё", L + 114, iy, 0xFF6D6780, 0, () -> to(Page.SETTINGS));
	}

	private void app(GuiGraphics g, String icon, String name, int cx, int cy, int c, int badge, Runnable r) {
		float h = anim("app" + icon, over(cx - 13, cy - 13, cx + 13, cy + 24));
		int s = 12 + Math.round(h);
		Draw.round(g, cx - s, cy - s, cx + s, cy + s, 8, c);
		Draw.icon(g, icon, cx, cy, 14, 0xFFFFFFFF);
		Draw.text(g, name, cx, cy + 17, 0.7f, TEXT, 1);
		if (badge > 0) {
			Draw.disc(g, cx + 11, cy - 11, 5.5f, RED);
			Draw.bold(g, badge > 9 ? "9+" : "" + badge, cx + 11, cy - 14, 0.65f, 0xFFFFFFFF, 1);
		}
		hit(cx - 14, cy - 14, cx + 14, cy + 25, r);
	}

	// ---------- звонки и контакты ----------

	private void contacts(GuiGraphics g) {
		header(g, "Звонки", () -> to(Page.HOME));
		int top = T + 42, y = top - Math.round(scroll), h = 34;
		clip(g, top, BOT - 10);
		List<PhoneState.Contact> l = PhoneState.contacts();
		for (PhoneState.Contact c : l) {
			if (y > top - h && y < BOT) {
				boolean hv = over(L, y, R, y + h) && my > top && my < BOT - 10;
				if (hv) Draw.round(g, L + 4, y, R - 4, y + h - 2, 9, CARD);
				Face.head(g, c.id, L + 20, y + 16, 11, !c.online);
				if (c.online) Draw.disc(g, L + 28, y + 24, 3, GREEN);
				Draw.bold(g, Draw.fit(c.name, 56, 0.85f), L + 35, y + 7, 0.85f, c.online ? TEXT : DIM, 0);
				Draw.text(g, c.id.equals(PhoneState.HELPER) ? "для теста" : c.online ? "в сети" : "не в сети", L + 35, y + 18, 0.7f, DIM, 0);
				if (y > top - 10 && y + 20 < BOT - 10) {
					hit(L + 4, y, R - 50, y + h - 2, () -> chat(c.id));
					small(g, "phone", R - 38, y + 16, () -> dial(c.id, false));
					small(g, "video", R - 16, y + 16, () -> dial(c.id, true));
				}
			}
			y += h;
		}
		g.disableScissor();
		maxScroll = Math.max(0, l.size() * h - (BOT - 10 - top));
		if (l.size() <= 1) Draw.text(g, "Друзья появятся здесь, когда зайдут", MID, BOT - 24, 0.68f, DIM, 1);
	}

	private void dial(String id, boolean video) {
		Snd.click();
		browse = false;
		PhoneState.dial(id, video);
	}

	// ---------- переписка ----------

	private static String when(long t) {
		LocalDateTime d = LocalDateTime.ofInstant(Instant.ofEpochMilli(t), ZoneId.systemDefault());
		return d.toLocalDate().equals(LocalDate.now()) ? d.format(HM) : d.format(DM);
	}

	private void chats(GuiGraphics g) {
		header(g, "Чаты", () -> to(Page.HOME));
		small(g, "plus", R - 14, T + 27, () -> {
			pick = "chat";
			to(Page.PICK);
		});
		int top = T + 42, y = top - Math.round(scroll), h = 36;
		clip(g, top, BOT - 10);
		List<String> l = PhoneState.chats();
		for (String c : l) {
			PhoneState.Chat ch = PhoneState.CHATS.get(c);
			PhoneState.Msg m = ch == null || ch.msgs.isEmpty() ? null : ch.msgs.getLast();
			int n = PhoneState.unread(c);
			if (y > top - h && y < BOT) {
				if (over(L, y, R, y + h)) Draw.round(g, L + 4, y, R - 4, y + h - 2, 9, CARD);
				Face.head(g, c, L + 20, y + 17, 11.5f, false);
				Draw.bold(g, Draw.fit(PhoneState.nameOf(c), 72, 0.85f), L + 36, y + 7, 0.85f, TEXT, 0);
				if (m != null) Draw.text(g, when(m.time()), R - 9, y + 8, 0.65f, DIM, 2);
				String pre = m == null ? "Напиши первым" : (m.from().equals(PhoneState.me().toString()) && !m.type().equals("call") ? "Ты: " : "") + PhoneState.preview(m);
				Draw.text(g, Draw.fit(pre, n > 0 ? 84 : 96, 0.75f), L + 36, y + 19, 0.75f, n > 0 ? TEXT : DIM, 0);
				if (n > 0) {
					Draw.disc(g, R - 14, y + 23, 5.5f, ACC);
					Draw.bold(g, n > 9 ? "9+" : "" + n, R - 14, y + 20, 0.65f, 0xFFFFFFFF, 1);
				}
				hit(L + 4, Math.max(top, y), R - 4, y + h - 2, () -> chat(c));
			}
			y += h;
		}
		g.disableScissor();
		maxScroll = Math.max(0, l.size() * h - (BOT - 10 - top));
	}

	private void chatPage(GuiGraphics g) {
		if (peer == null) {
			page = Page.CHATS;
			return;
		}
		boolean all = peer.equals(PhoneState.ALL);
		small(g, "back", L + 11, T + 27, () -> to(Page.CHATS));
		Face.head(g, peer, L + 29, T + 27, 8, false);
		Draw.bold(g, Draw.fit(PhoneState.nameOf(peer), 52, 0.85f), L + 41, T + 20, 0.85f, TEXT, 0);
		PhoneState.Contact ct = PhoneState.CONTACTS.get(peer);
		Draw.text(g, all ? "все игроки" : ct != null && ct.online ? "в сети" : "не в сети", L + 41, T + 30, 0.65f, DIM, 0);
		if (!all) {
			String p = peer;
			small(g, "phone", R - 32, T + 27, () -> dial(p, false));
			small(g, "video", R - 13, T + 27, () -> dial(p, true));
		}
		Draw.rect(g, L, T + 41, R, T + 42, 0x18FFFFFF);
		PhoneState.markRead(peer);
		messages(g, T + 43, BOT - 32);
		// строка ввода
		int y = BOT - 29;
		Draw.round(g, L + 40, y, R - 23, y + 18, 9, 0x2AFFFFFF);
		small(g, "camera", L + 13, y + 9, () -> to(Page.CAMERA));
		small(g, "pin", L + 30, y + 9, () -> {
			PhoneState.act("place", "peer", peer);
			Snd.play("sent", 0.6f);
		});
		boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
		if (draft.isEmpty()) Draw.text(g, "Сообщение", L + 47, y + 5.5f, 0.78f, 0x70FFFFFF, 0);
		String tail = draft;
		while (Draw.width(tail, 0.78f) > 62 && tail.length() > 1) tail = tail.substring(1);
		Draw.text(g, tail + (blink ? "|" : ""), L + 47, y + 5.5f, 0.78f, TEXT, 0);
		round(g, "send", R - 12, y + 9, 8, draft.isBlank() ? 0xFF4A3A6E : ACC, 0xFFFFFFFF, this::sendDraft);
	}

	private void sendDraft() {
		if (draft.isBlank() || peer == null) return;
		PhoneState.act("msg", "peer", peer, "text", draft.strip());
		Snd.play("sent", 0.6f);
		draft = "";
		scroll = 0;
	}

	/** Сообщения снизу вверх; прокрутка считается от последнего. */
	private void messages(GuiGraphics g, int top, int bottom) {
		PhoneState.Chat c = PhoneState.CHATS.get(peer);
		clip(g, top, bottom);
		float y = bottom - 3 + scroll, start = y;
		String me = PhoneState.me().toString();
		if (c == null || c.msgs.isEmpty()) {
			g.disableScissor();
			Draw.text(g, "Здесь пока пусто", MID, (top + bottom) / 2f, 0.85f, DIM, 1);
			maxScroll = 0;
			return;
		}
		for (int i = c.msgs.size() - 1; i >= 0; i--) {
			PhoneState.Msg m = c.msgs.get(i);
			boolean mine = m.from().equals(me), group = peer.equals(PhoneState.ALL) && !mine;
			if (m.type().equals("call")) {
				y -= 16;
				if (y < bottom && y > top - 20) {
					String t = PhoneState.callText(m) + " · " + when(m.time());
					boolean bad = !mine && m.text().startsWith("missed");
					float w = Draw.width(t, 0.7f);
					Draw.icon(g, bad ? "missed" : mine ? "out" : "in", MID - w / 2 - 6, y + 6, 8, bad ? 0xFFFF7A8A : DIM);
					Draw.text(g, t, MID + 2, y + 2.5f, 0.7f, bad ? 0xFFFF9AA6 : DIM, 1);
				}
				continue;
			}
			float w, h;
			List<FormattedCharSequence> lines = List.of();
			boolean photo = m.type().equals("photo"), place = m.type().equals("place");
			if (photo) {
				w = 92;
				h = 52;
			} else {
				String t = place ? placeText(m.text()) : m.text();
				lines = Draw.wrap(t, 92, 0.8f);
				float mw = 0;
				for (FormattedCharSequence q : lines) mw = Math.max(mw, Draw.width(q) * 0.8f);
				w = Math.max(mw + (place ? 12 : 0), 30);
				h = lines.size() * 9;
			}
			float bw = w + 12, bh = h + 15 + (group ? 8 : 0);
			y -= bh + 3;
			if (y < bottom && y + bh > top) {
				int x1 = Math.round(mine ? R - 5 - bw : L + 5), y1 = Math.round(y), x2 = Math.round(x1 + bw), y2 = Math.round(y + bh);
				Draw.round(g, x1, y1, x2, y2, 7, mine ? 0xFF6A35D0 : 0xFF2C2342);
				float ty = y1 + 5;
				if (group) {
					Draw.bold(g, Draw.fit(PhoneState.nameOf(m.from()), bw - 12, 0.7f), x1 + 6, ty - 1, 0.7f, 0xFFC79BFF, 0);
					ty += 8;
				}
				if (photo) {
					Cam.Tex t = PhoneState.photo(m.id());
					Draw.rect(g, x1 + 6, (int) ty, x1 + 98, (int) ty + 52, 0x60000000);
					if (t != null) Draw.cover(g, t.id(), t.w(), t.h(), x1 + 6, (int) ty, 92, 52);
					else Draw.text(g, "Загружаю…", x1 + 52, ty + 22, 0.7f, DIM, 1);
					int hy = (int) ty;
					hit(x1 + 6, Math.max(top, hy), x1 + 98, Math.min(bottom, hy + 52), () -> {
						viewPhoto = m.id();
						to(Page.VIEW);
					});
				} else {
					if (place) Draw.icon(g, "pin", x1 + 10, ty + 5, 9, 0xFFFFD36E);
					float ly = ty;
					for (FormattedCharSequence q : lines) {
						Draw.seq(g, q, x1 + 6 + (place ? 12 : 0), ly, 0.8f, TEXT);
						ly += 9;
					}
				}
				String tm = when(m.time());
				Draw.text(g, tm, x2 - (mine ? 14 : 6), y2 - 8.5f, 0.58f, 0xA0FFFFFF, 2);
				if (mine) Draw.icon(g, c.peerRead >= m.id() ? "check2" : "check", x2 - 8, y2 - 5.5f, 7, c.peerRead >= m.id() ? 0xFF7AF0D0 : 0xA0FFFFFF);
			}
		}
		g.disableScissor();
		maxScroll = Math.max(0, start - y - (bottom - top - 6));
	}

	private static String placeText(String t) {
		String[] a = t.split(" ");
		if (a.length < 4) return t;
		String w = a[3].contains("nether") ? "Ад" : a[3].contains("end") ? "Край" : "Обычный мир";
		return a[0] + " " + a[1] + " " + a[2] + "\n" + w;
	}

	private void viewer(GuiGraphics g) {
		header(g, "Фото", () -> to(Page.CHAT));
		Cam.Tex t = PhoneState.photo(viewPhoto);
		int w = R - L - 4, h = t == null ? 78 : w * t.h() / t.w(), y = 145 - h / 2;
		Draw.rect(g, L + 2, y, R - 2, y + h, 0x80000000);
		if (t != null) Draw.cover(g, t.id(), t.w(), t.h(), L + 2, y, w, h);
	}

	private void picker(GuiGraphics g) {
		header(g, pick.equals("invite") ? "Добавить в звонок" : pick.equals("photo") ? "Отправить фото" : "Кому написать", () -> {
			if (pick.equals("invite")) browse = false;
			to(pick.equals("photo") ? Page.CAMERA : pick.equals("chat") ? Page.CHATS : Page.HOME);
		});
		int top = T + 42, y = top - Math.round(scroll), h = 30;
		clip(g, top, BOT - 10);
		List<String> ids = new ArrayList<>();
		if (!pick.equals("invite")) ids.add(PhoneState.ALL);
		for (PhoneState.Contact c : PhoneState.contacts()) if (!pick.equals("invite") || c.online) ids.add(c.id);
		for (String id : ids) {
			if (y > top - h && y < BOT) {
				if (over(L, y, R, y + h)) Draw.round(g, L + 4, y, R - 4, y + h - 2, 9, CARD);
				Face.head(g, id, L + 20, y + 14, 10, false);
				Draw.bold(g, Draw.fit(PhoneState.nameOf(id), 92, 0.85f), L + 36, y + 10, 0.85f, TEXT, 0);
				hit(L + 4, Math.max(top, y), R - 4, y + h - 2, () -> picked(id));
			}
			y += h;
		}
		g.disableScissor();
		maxScroll = Math.max(0, ids.size() * h - (BOT - 10 - top));
	}

	private void picked(String id) {
		switch (pick) {
			case "invite" -> {
				PhoneState.act("call", "to", id, "video", false);
				page = Page.HOME;
				browse = false;
			}
			case "photo" -> {
				if (shot != null) PhoneState.sendPhoto(id, shot);
				shot = null;
				chat(id);
			}
			default -> chat(id);
		}
	}

	// ---------- камера ----------

	private void camera(GuiGraphics g) {
		header(g, shot == null ? "Камера" : "Снимок", () -> {
			shot = null;
			to(peer != null && draft.isEmpty() ? Page.CHATS : Page.HOME);
		});
		int w = R - L - 4, h = w * 9 / 16, y = 92;
		if (shot == null) {
			Draw.outline(g, L + 2, y, R - 2, y + h, 4, 0x80FFFFFF);
			Draw.icon(g, "camera", MID, y + h / 2f, 24, 0x90FFFFFF);
			Draw.text(g, "Снимет то, куда ты смотришь", MID, y + h + 8, 0.75f, DIM, 1);
			Draw.text(g, "Интерфейс в кадр не попадёт", MID, y + h + 18, 0.75f, DIM, 1);
			Draw.disc(g, MID, 232, 18, 0x60FFFFFF);
			round(g, "camera", MID, 232, 14, 0xFFFFFFFF, 0xFF2A1160, () -> {
				Snd.play("shutter", 0.8f);
				Cam.photo(b -> {
					shot = b;
					Cam.show("shot", b);
				});
			});
		} else {
			Cam.Tex t = Cam.get("shot");
			Draw.rect(g, L + 2, y, R - 2, y + h, 0x80000000);
			if (t != null) Draw.cover(g, t.id(), t.w(), t.h(), L + 2, y, w, h);
			round(g, "x", MID - 40, 232, 13, 0xFF4A3A6E, 0xFFFFFFFF, () -> shot = null);
			Draw.text(g, "Заново", MID - 40, 250, 0.7f, DIM, 1);
			round(g, "image", MID, 232, 13, 0xFF3C8DF0, 0xFFFFFFFF, this::savePhoto);
			Draw.text(g, "На диск", MID, 250, 0.7f, DIM, 1);
			round(g, "send", MID + 40, 232, 13, ACC, 0xFFFFFFFF, () -> {
				pick = "photo";
				to(Page.PICK);
			});
			Draw.text(g, "Отправить", MID + 40, 250, 0.7f, DIM, 1);
		}
	}

	private void savePhoto() {
		try {
			var d = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
			Files.createDirectories(d);
			Files.write(d.resolve("phone_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".jpg"), shot);
			Snd.play("sent", 0.6f);
			shot = null;
		} catch (Exception e) {
			AuroraPhone.LOG.warn("Не сохранил снимок: {}", e.toString());
		}
	}

	// ---------- настройки ----------

	private void settings(GuiGraphics g) {
		header(g, "Настройки", () -> to(Page.HOME));
		Cfg c = Cfg.get();
		int y = T + 44;
		y = option(g, y, "Мелодия", TUNES[c.ringtone], () -> {
			c.ringtone = (c.ringtone + 1) % 4;
			c.save();
			Snd.loop(null, 0);
			Snd.loop("ring" + (c.ringtone + 1), c.ringVolume);
			previewUntil = System.currentTimeMillis() + 2600;
		});
		y = slider(g, y, "Громкость звонка", c.ringVolume, 1f, v -> c.ringVolume = v);
		y = slider(g, y, "Громкость голоса", c.voiceVolume, 2f, v -> c.voiceVolume = v);
		y = check(g, y, "Без звука", c.silent, () -> {
			c.silent = !c.silent;
			c.save();
			PhoneState.act("silent", "on", c.silent);
		});
		y = check(g, y, "Звук как в трубке", c.phoneEffect, () -> {
			c.phoneEffect = !c.phoneEffect;
			c.save();
		});
		y = check(g, y, "Окошко звонка в игре", c.overlay, () -> {
			c.overlay = !c.overlay;
			c.save();
		});
		y = option(g, y, "Качество видео", new String[]{"экономно", "среднее", "чёткое"}[c.video], () -> {
			c.video = (c.video + 1) % 3;
			c.save();
		});
		y = option(g, y, "Обои", new String[]{"Аврора", "Океан", "Закат", "Тёмные"}[c.wallpaper], () -> {
			c.wallpaper = (c.wallpaper + 1) % 4;
			c.save();
		});
		Draw.text(g, PhoneState.serverVoice ? "Голос: Simple Voice Chat работает" : "Голоса нет: поставь Simple Voice Chat", MID, y + 6, 0.66f, PhoneState.serverVoice ? 0xFF7AF0B0 : 0xFFFFC36B, 1);
	}

	private void row(GuiGraphics g, int y, String name) {
		Draw.round(g, L + 6, y, R - 6, y + 20, 7, over(L + 6, y, R - 6, y + 20) ? 0x2EFFFFFF : CARD);
		Draw.text(g, name, L + 13, y + 6.5f, 0.78f, TEXT, 0);
	}

	private int option(GuiGraphics g, int y, String name, String val, Runnable r) {
		row(g, y, name);
		Draw.text(g, val, R - 13, y + 6.5f, 0.78f, 0xFFC79BFF, 2);
		hit(L + 6, y, R - 6, y + 20, () -> {
			Snd.click();
			r.run();
		});
		return y + 23;
	}

	private int check(GuiGraphics g, int y, String name, boolean on, Runnable r) {
		row(g, y, name);
		toggle(g, name, R - 33, y + 4.5f, on, r);
		hit(L + 6, y, R - 6, y + 20, () -> {
			Snd.click();
			r.run();
		});
		return y + 23;
	}

	private int slider(GuiGraphics g, int y, String name, float v, float max, java.util.function.Consumer<Float> set) {
		row(g, y, "");
		Draw.text(g, name, L + 13, y + 3, 0.7f, TEXT, 0);
		Draw.text(g, Math.round(v * 100) + "%", R - 13, y + 3, 0.7f, 0xFFC79BFF, 2);
		int x1 = L + 13, x2 = R - 13;
		Draw.round(g, x1, y + 13, x2, y + 15, 1, 0x40FFFFFF);
		float kx = x1 + (x2 - x1) * v / max;
		Draw.round(g, x1, y + 13, Math.round(kx), y + 15, 1, ACC);
		Draw.disc(g, kx, y + 14, 3.5f, 0xFFFFFFFF);
		regions.add(new Region(L + 6, y, R - 6, y + 20, null, m -> set.accept((float) Math.max(0, Math.min(1, (m - x1) / (x2 - x1))) * max)));
		return y + 23;
	}

	// ---------- звонок ----------

	private void ended(GuiGraphics g) {
		Draw.icon(g, "phone", MID, 118, 30, 0xFFFF7A8A);
		Draw.bold(g, Draw.fit(PhoneState.endName, 125, 1.2f), MID, 148, 1.2f, TEXT, 1);
		Draw.text(g, PhoneState.endText, MID, 166, 0.9f, DIM, 1);
	}

	private void call(GuiGraphics g) {
		boolean video = CallView.hasVideo() && PhoneState.talking() || PhoneState.others().size() > 1;
		PhoneState.Member me = PhoneState.mine();
		if (me == null) return;
		if (video) {
			Draw.round(g, L, T, R, BOT, 14, 0xFF0B0714);
			CallView.stage(g, L, T + 14, R - L, 184, k, ox, oy, true);
			Draw.rect(g, L, T + 14, R, T + 16, 0xFF0B0714);
			Draw.gradient(g, L, T + 14, R, T + 40, 0xFF0B0714, 0x000B0714);
			Draw.bold(g, Draw.fit(PhoneState.title(), 96, 0.9f), MID, T + 8, 0.9f, 0xFFFFFFFF, 1);
			Draw.text(g, PhoneState.status(), MID, T + 19, 0.78f, 0xFF7AF0B0, 1);
		} else {
			String who = PhoneState.ringing() ? PhoneState.call.from.toString() : PhoneState.others().isEmpty() ? PhoneState.HELPER : PhoneState.others().getFirst().id.toString();
			float p = (System.currentTimeMillis() % 1600) / 1600f;
			boolean talk = PhoneState.talking();
			if (!talk) for (int i = 0; i < 2; i++) {
				float q = (p + i * 0.5f) % 1;
				Draw.disc(g, MID, 104, 26 + q * 26, Colors.withAlpha(0xA06AFF, Math.round(70 * (1 - q))));
			} else if (kz.alish.auroraphone.voice.VoiceBridge.talking(java.util.UUID.fromString(who))) Draw.disc(g, MID, 104, 32 + 3 * (float) Math.sin(System.currentTimeMillis() / 90.0), 0x60B46CFF);
			Face.head(g, who, MID, 104, 28, false);
			Draw.bold(g, Draw.fit(PhoneState.title(), 128, 1.25f), MID, 146, 1.25f, TEXT, 1);
			Draw.text(g, PhoneState.status(), MID, 163, 0.95f, talk ? 0xFF7AF0B0 : 0xFFCBB6F2, 1);
			PhoneState.Member o = PhoneState.others().isEmpty() ? null : PhoneState.others().getFirst();
			if (talk && o != null && o.muted) Draw.text(g, "микрофон собеседника выключен", MID, 176, 0.68f, DIM, 1);
		}
		String warn = PhoneState.voiceWarning();
		if (warn != null && !PhoneState.ringing()) Draw.text(g, Draw.fit(warn, 134, 0.68f), MID, 206, 0.68f, 0xFFFFC36B, 1);

		if (PhoneState.ringing()) {
			round(g, "x", MID - 42, 236, 16, RED, 0xFFFFFFFF, PhoneState::hangup);
			Draw.text(g, "Сбросить", MID - 42, 257, 0.72f, DIM, 1);
			round(g, "phone", MID + (PhoneState.call.video ? 0 : 42), 236, 16, GREEN, 0xFFFFFFFF, () -> PhoneState.accept(false));
			Draw.text(g, PhoneState.call.video ? "Голосом" : "Ответить", MID + (PhoneState.call.video ? 0 : 42), 257, 0.72f, DIM, 1);
			if (PhoneState.call.video) {
				round(g, "video", MID + 42, 236, 16, GREEN, 0xFFFFFFFF, () -> PhoneState.accept(true));
				Draw.text(g, "С видео", MID + 42, 257, 0.72f, DIM, 1);
			}
			return;
		}
		int off = 0xFF3A2D58, on = 0xFFFFFFFF, dark = 0xFF2A1160, y = 226;
		round(g, me.muted ? "mic_off" : "mic", MID - 52, y, 11, me.muted ? on : off, me.muted ? dark : on, () -> PhoneState.state(me.video, !me.muted, me.speaker));
		round(g, "speaker", MID - 26, y, 11, me.speaker ? on : off, me.speaker ? dark : on, () -> PhoneState.state(me.video, me.muted, !me.speaker));
		round(g, me.video != 0 ? "video" : "video_off", MID, y, 11, me.video != 0 ? on : off, me.video != 0 ? dark : on, () -> PhoneState.state(me.video != 0 ? 0 : 1, me.muted, me.speaker));
		round(g, "flip", MID + 26, y, 11, me.video == 2 ? on : off, me.video == 2 ? dark : me.video == 0 ? 0x60FFFFFF : on, () -> {
			if (me.video != 0) PhoneState.state(me.video == 1 ? 2 : 1, me.muted, me.speaker);
		});
		round(g, "plus", MID + 52, y, 11, off, on, () -> {
			pick = "invite";
			browse = true;
			to(Page.PICK);
		});
		String tip = over(MID - 63, y - 11, MID - 41, y + 11) ? me.muted ? "Включить микрофон" : "Выключить микрофон" : over(MID - 37, y - 11, MID - 15, y + 11) ? "Громкая связь: слышно всем рядом"
				: over(MID - 11, y - 11, MID + 11, y + 11) ? me.video != 0 ? "Выключить камеру" : "Включить камеру" : over(MID + 15, y - 11, MID + 37, y + 11) ? "Лицо / то, что ты видишь" : over(MID + 41, y - 11, MID + 63, y + 11) ? "Добавить в звонок" : "";
		if (!tip.isEmpty()) Draw.text(g, tip, MID, y - 21, 0.68f, TEXT, 1);
		round(g, "x", MID, 258, 14, RED, 0xFFFFFFFF, PhoneState::hangup);
		small(g, "chat", MID + 42, 258, () -> {
			browse = true;
			to(Page.CHATS);
		});
		small(g, "minimize", MID - 42, 258, this::onClose);
	}

	// ---------- ввод ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		if (e.button() != 0) return super.mouseClicked(e, dbl);
		float x = (float) ((e.x() - ox) / k), y = (float) ((e.y() - oy) / k);
		for (int i = regions.size() - 1; i >= 0; i--) {
			Region r = regions.get(i);
			if (x < r.x1 || x >= r.x2 || y < r.y1 || y >= r.y2) continue;
			if (r.drag != null) {
				dragging = r.drag;
				dragging.accept(x);
			} else r.click.run();
			return true;
		}
		if (x < 0 || y < 0 || x > W || y > H) onClose();
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging != null) dragging.accept((e.x() - ox) / k);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (dragging != null) {
			dragging = null;
			Cfg.get().save();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sx, double sy) {
		// в переписке колесо вверх листает к старым сообщениям
		float d = (float) sy * 18 * (page == Page.CHAT ? 1 : -1);
		scroll = Math.max(0, Math.min(maxScroll, scroll + d));
		return true;
	}

	private boolean typing() {
		return page == Page.CHAT && (PhoneState.call == null || browse) && PhoneState.serverHas;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!typing() || !e.isAllowedChatCharacter() || draft.length() >= 256) return false;
		draft += e.codepointAsString();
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
				String t = draft + Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\\p{Cntrl}§]", " ");
				draft = t.length() > 256 ? t.substring(0, 256) : t;
				return true;
			}
		} else if (PhoneClient.open.matches(e)) {
			onClose();
			return true;
		}
		if (c == GLFW.GLFW_KEY_ESCAPE && page != Page.HOME && (PhoneState.call == null || browse)) {
			to(page == Page.CHAT ? Page.CHATS : page == Page.VIEW ? Page.CHAT : Page.HOME);
			return true;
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
