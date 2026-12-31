package kz.alish.craftofon.client;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.craftofon.net.Clip;
import kz.alish.craftofon.net.Keys;
import kz.alish.craftofon.net.PhoneNet;
import kz.alish.craftofon.render.Icon;
import kz.alish.craftofon.render.Mc;
import kz.alish.craftofon.voice.Memo;
import kz.alish.craftofon.voice.Voice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

/** Экран телефона: главный экран с приложениями, строка состояния, кнопки «назад» и «домой». */
public class PhoneScreen extends Screen {
	private static final int W = 176, H = 250, X1 = 6, X2 = 170, Y1 = 6, TOP = 18, B = H - 22, MID = 88;
	private static final int INK = 0xFFFFFFFF, FADE = 0xFFA6ACBC, GRAY = 0xFFB8BCC8, YELLOW = 0xFFFFFF55, LIME = 0xFF55FF55, PINK = 0xFFFF6B6B;
	private static final int GREEN = 0xFF3FA03A, RED = 0xFFC83A3A, BLUE = 0xFF3B78C8, DARK = 0xFF4A4A54, PURPLE = 0xFF8A4FD0, ORANGE = 0xFFD88A2A, TEAL = 0xFF2C9C94;
	/** Плашка под строкой списка и она же под мышкой. */
	private static final int CARD = 0x24FFFFFF, CARD_ON = 0x48FFFFFF;
	/** Нижний край самого экрана: под страницей ещё полоса с кнопками. */
	private static final int END = H - 6;
	static final String[] WALLS = {"deepslate_tiles", "spruce_planks", "cherry_planks", "amethyst_block"}, WALL_NAMES = {"Сланец", "Ель", "Вишня", "Аметист"};
	private static final String[] TUNES = {"Колокольчик", "Арфа", "8 бит", "Хрусталь"};
	private static final String[] DAYS = {"понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье"}, MONTHS = {"января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря"};
	private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm"), DM = DateTimeFormatter.ofPattern("dd.MM HH:mm");

	enum Page {HOME, BOOK, RECENT, PERSON, ADD, CHATS, CHAT, GROUP, SELECT, CAMERA, ALBUM, PHOTO, GAMES, GAME, PLAY, SETTINGS, BLOCKED}

	private record Region(int x1, int y1, int x2, int y2, Runnable click, DoubleConsumer drag, Runnable right) {
	}

	private static Page page = Page.HOME;
	/** С кем открыт чат или чья карточка. */
	private static String peer;
	private static String draft = "", query = "", groupName = "";
	/** Второе нажатие подтверждает удаление. */
	private static String sure = "";
	/** Открытый снимок: имя в альбоме или номер сообщения. */
	private static String shot;
	private static long shotMsg;
	/** Что выбираем в списке людей: photo — кому отправить, group — новая группа, members — добавить в группу, join — позвать в звонок. */
	private static String choose = "photo";
	private static final Set<String> CHOSEN = new LinkedHashSet<>(), SENT = new HashSet<>();
	private static boolean selfie = true, tray;
	/** Какая полка открыта: маски, фильтры или позы. */
	private static int tab;
	private int pressX = Integer.MIN_VALUE, pressY;
	private static long previewUntil, flash, closedAt;

	private final List<Region> regions = new ArrayList<>();
	private DoubleConsumer dragging;
	private boolean turning, browse, attach, shown, tops, quick;
	private String joining = "", tip = "", loud = "";
	private long joinAt, loudAt;
	private float k = 1;
	private final long born = System.nanoTime();
	private long shownAt, pageAt = born;
	private int slide, ox, oy, mx, my, scroll, maxScroll, clip1, clip2 = 9999, row;
	private List<String> micList;

	// игра
	private static Blocks game;
	private int held = -1;
	private final List<float[]> gone = new ArrayList<>();
	private String praise = "";
	private long praiseAt;

	public PhoneScreen() {
		super(Component.literal("Крафтофон"));
		PhoneState.Toast t = PhoneState.toast;
		// открыл телефон сразу после уведомления — попал куда надо; давно не открывал — главный экран
		boolean fresh = t != null && t.peer() != null && System.currentTimeMillis() - t.at() < 8000;
		if (fresh && Games.invite != null && Games.invite.from().equals(t.peer())) page = Page.GAMES;
		else if (fresh && Games.row != null && t.peer().equals(Games.row.peer) && (t.text().equals("Твой ход") || t.text().equals("Партия закончена"))) {
			play = Games.row;
			playName = "four";
			page = Page.PLAY;
		} else if (fresh) {
			page = Page.CHAT;
			peer = t.peer();
		} else if (closedAt != 0 && System.currentTimeMillis() - closedAt > 60_000) page = Page.HOME;
		PhoneState.toast = null;
		if (Cam.clipping()) {
			page = Page.CHAT;
			peer = ClipRec.peer();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** Открыт ли сейчас этот чат на экране. */
	boolean watching(String p) {
		return page == Page.CHAT && p.equals(peer) && free() && !Cam.clipping();
	}

	/** Не занят ли экран звонком. */
	private boolean free() {
		return PhoneState.call == null || browse;
	}

	static boolean previewing() {
		return System.currentTimeMillis() < previewUntil;
	}

	/** Для проверок: открыть нужную страницу. */
	public static void go(String p, String who) {
		page = Page.valueOf(p);
		peer = who;
	}

	public static void choose(String how) {
		choose = how;
	}

	/** Для проверок: точка телефона в пикселях окна. */
	public double[] at(int x, int y) {
		double s = Minecraft.getInstance().getWindow().getGuiScale();
		return new double[]{(ox + x * k) * s, (oy + y * k) * s};
	}

	private void to(Page p) {
		if (Cam.clipping()) ClipRec.cancel();
		if (page == Page.CHAT && p != page) clipsOff();
		if (p != page) {
			slide = p.ordinal() >= page.ordinal() ? 1 : -1;
			pageAt = System.nanoTime();
		}
		if (page == Page.ALBUM && p != Page.PHOTO) Cam.drop("album");
		if (Memo.recording) Memo.cancel();
		page = p;
		sure = "";
		attach = quick = false;
		scroll = 0;
		held = -1;
	}

	/** На шаг назад; null — некуда, это главный экран. */
	private Page parent() {
		return switch (page) {
			case HOME -> null;
			case PERSON, ADD -> Page.BOOK;
			case CHAT -> Page.CHATS;
			case GROUP -> Page.CHAT;
			case ALBUM -> peer != null && known(peer) ? Page.CHAT : Page.CAMERA;
			case PHOTO -> shot == null ? Page.CHAT : Page.ALBUM;
			case GAME, PLAY -> Page.GAMES;
			case BLOCKED -> Page.BOOK;
			case SELECT -> switch (choose) {
				case "play" -> Page.GAMES;
				case "photo" -> Page.PHOTO;
				case "members" -> Page.GROUP;
				case "group" -> Page.CHATS;
				default -> Page.HOME;
			};
			default -> Page.HOME;
		};
	}

	private void back() {
		if (Cam.clipping()) {
			ClipRec.cancel();
			return;
		}
		if (page == Page.SELECT && choose.equals("join")) browse = false;
		Page p = parent();
		if (p == null) onClose();
		else to(p);
	}

	/** Открыто ли селфи: по этому другие видят вытянутую руку. */
	boolean selfie() {
		return page == Page.CAMERA && selfie && free();
	}

	static String wall() {
		return WALLS[Cfg.get().wallpaper];
	}

	private static boolean known(String id) {
		return PhoneState.CONTACTS.containsKey(id) || PhoneState.GROUPS.containsKey(id);
	}

	private void chat(String p) {
		if (!p.equals(peer)) draft = "";
		peer = p;
		to(Page.CHAT);
	}

	private void person(String id) {
		peer = id;
		to(Page.PERSON);
	}

	private void dial(String id, boolean video) {
		browse = false;
		PhoneState.dial(id, video);
	}

	// ---------- примитивы ----------

	static void wall(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
		Cam.Tex t = Album.wallpaper();
		if (t == null) {
			if (Look.live()) Look.live(g, x1, y1, x2, y2);
			else Mc.tile(g, WALLS[Cfg.get().wallpaper], x1, y1, x2, y2, 0xFF8E8E8E);
			return;
		}
		Mc.cover(g, t.id(), t.w(), t.h(), x1, y1, x2 - x1, y2 - y1);
		g.fill(x1, y1, x2, y2, 0x50000000);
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

	/** Цветная кнопка с надписью. */
	private void button(GuiGraphicsExtractor g, String s, int x1, int y, int x2, int color, boolean on, Runnable r) {
		Mc.bevel(g, x1, y, x2, y + 20, on ? color : 0xFF3A3A40, on && over(x1, y, x2, y + 20), 7);
		Mc.text(g, Mc.fit(s, x2 - x1 - 6), (x1 + x2) / 2, y + 6, on ? 0xFFFFFFFF : 0xFF8A8A8A, 1, true);
		if (on) hit(x1, y, x2, y + 20, r);
	}

	/** Квадратная кнопка со значком. */
	private void icon(GuiGraphicsExtractor g, String icon, int x, int y, int size, int color, boolean off, String name, Runnable r) {
		boolean h = over(x, y, x + size, y + size);
		Mc.bevel(g, x, y, x + size, y + size, color, h);
		if (off) Icon.off(g, icon, x + size / 2, y + size / 2, 0xFFFFFFFF);
		else Icon.draw(g, icon, x + size / 2, y + size / 2, 1, 0xFFFFFFFF);
		if (h) tip = name;
		hit(x, y, x + size, y + size, r);
	}

	/** Кнопка звонка: значок и подпись под ним. */
	private void round(GuiGraphicsExtractor g, String icon, String name, int cx, int y, int color, boolean off, Runnable r) {
		boolean h = over(cx - 14, y, cx + 14, y + 28);
		Mc.bevel(g, cx - 14, y, cx + 14, y + 28, color, h, 14);
		if (off) Icon.off(g, icon, cx, y + 14, 0xFFFFFFFF);
		else Icon.draw(g, icon, cx, y + 14, 1, 0xFFFFFFFF);
		hit(cx - 14, y, cx + 14, y + 28, r);
		Mc.white(g, name, cx, y + 31, 1);
	}

	private void clip(GuiGraphicsExtractor g, int y1, int y2) {
		g.enableScissor(X1, y1, X2, y2);
		clip1 = y1;
		clip2 = y2;
	}

	private void unclip(GuiGraphicsExtractor g) {
		g.disableScissor();
		clip1 = 0;
		clip2 = 9999;
	}

	private void header(GuiGraphicsExtractor g, String title) {
		Mc.text(g, Mc.fit(title, 126), X1 + 8, TOP + 6, 0xFFFFFFFF, 0, true);
		Mc.rr(g, X1 + 8, TOP + 17, X1 + 22, TOP + 19, 1, Look.accent());
	}

	private boolean line(GuiGraphicsExtractor g, int y, int h) {
		boolean o = over(X1 + 3, y, X2 - 3, y + h);
		Mc.rr(g, X1 + 3, y, X2 - 3, y + h, 5, o ? CARD_ON : CARD);
		return o;
	}

	private static String when(long t) {
		LocalDateTime d = LocalDateTime.ofInstant(Instant.ofEpochMilli(t), ZoneId.systemDefault());
		return d.format(d.toLocalDate().equals(LocalDate.now()) ? HM : DM);
	}

	private static String state(PhoneState.Contact c) {
		return c.id.equals(PhoneState.HELPER) ? "повторит твой голос" : c.here ? "на этом сервере" : c.online ? "в сети" : c.saved && !c.theirs ? "ещё не сохранил тебя" : "не в сети";
	}

	// ---------- кадр ----------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int x, int y, float p) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		long now = System.nanoTime();
		// точка телефона — всегда целое число точек экрана: и шрифт, и картинки чёткие при любом масштабе
		var win = Minecraft.getInstance().getWindow();
		int fit = Math.max(1, (win.getHeight() - 8) / H);
		int px = Math.max(1, Math.min(fit, Math.round(new float[]{0.56f, 0.72f, 0.95f}[Cfg.get().size] * win.getHeight() / H)));
		k = px / (float) win.getGuiScale();
		if (win.getHeight() < H + 8) k = (height - 2) / (float) H;
		ox = Math.max(Math.round(24 * k), Math.round(width * 0.27f - W * k / 2));
		oy = Math.round((height - H * k) * 0.42f);
		mx = (int) Math.floor((mouseX - ox) / k);
		my = (int) Math.floor((mouseY - oy) / k);
		regions.clear();
		Hand.open((ox + W * k * 0.5f) / width, (oy + H * k * 0.5f) / height, W * k / width, H);
		boolean first = Minecraft.getInstance().options.getCameraType().isFirstPerson();
		// сначала телефон поднимается в руке, потом загорается экран
		if (!shown && first && !Hand.ready() && now - born < 450_000_000L) return;
		if (!shown) {
			shown = true;
			shownAt = now;
		}
		tip = "";
		boolean calling = PhoneState.call != null && !browse, done = PhoneState.call == null && System.currentTimeMillis() - PhoneState.endAt < 2000;
		boolean cam = page == Page.CAMERA && !calling && !done;
		g.pose().pushMatrix();
		g.pose().translate(ox, oy);
		g.pose().scale(k, k);
		Mc.phone(g, 0, 0, W, H, X1, Look.body());
		if (!cam) wall(g, X1, Y1, X2, END);
		// на страницах фон темнее, чтобы буквы читались
		if (!cam) g.fill(X1, Y1, X2, END, calling || done ? 0x50000000 : page == Page.HOME ? 0x18000000 : 0x8C0A0A12);
		// страница въезжает сбоку
		float in = Math.min(1, (now - pageAt) / 170_000_000f);
		int shift = calling || done ? 0 : Math.round(slide * 60 * (1 - in) * (1 - in));
		g.enableScissor(X1, Y1, X2, B);
		g.pose().pushMatrix();
		g.pose().translate(shift, 0);
		if (PhoneState.net() == null) {
			Mc.white(g, "Телефон не запустился", MID, 100, 1);
			Mc.text(g, "Смотри logs/latest.log", MID, 114, GRAY, 1, true);
		} else if (calling) call(g);
		else if (done) ended(g);
		else {
			browse &= PhoneState.call != null;
			switch (page) {
				case HOME -> home(g);
				case BOOK -> book(g);
				case RECENT -> recent(g);
				case PERSON -> person(g);
				case ADD -> add(g);
				case CHATS -> chats(g);
				case CHAT -> chatPage(g);
				case GROUP -> group(g);
				case SELECT -> select(g);
				case CAMERA -> camera(g);
				case ALBUM -> album(g);
				case PHOTO -> photo(g);
				case GAMES -> games(g);
				case GAME -> blocks(g);
				case PLAY -> play(g);
				case SETTINGS -> settings(g);
				case BLOCKED -> blocked(g);
			}
		}
		g.pose().popMatrix();
		status(g, calling);
		if (quick) quick(g);
		if (System.currentTimeMillis() - loudAt < 1200) {
			g.nextStratum();
			Mc.rr(g, MID - 58, 100, MID + 58, 120, 8, 0xE8101018);
			Mc.white(g, loud, MID, 106, 1);
		}
		g.disableScissor();
		nav(g);
		g.nextStratum();
		Mc.corners(g, X1, Y1, X2, END, 6, 0xFF08080B);
		// экран загорается
		float lit = Math.min(1, (now - shownAt) / 180_000_000f);
		if (lit < 1) {
			g.nextStratum();
			Mc.rr(g, X1, Y1, X2, END, 6, (int) (230 * (1 - lit)) << 24);
		}
		g.pose().popMatrix();
		if (!tip.isEmpty() && held < 0) g.setTooltipForNextFrame(font, Component.literal(tip), mouseX, mouseY);
		if (cam) {
			int x = ox + Math.round(W * k) + 14, y = height - 60;
			Mc.white(g, "WASD — идти, потяни мир мышкой — повернёшься", x, y, 0);
			if (selfie) Mc.white(g, "Колесо — рука ближе или дальше", x, y + 11, 0);
		}
	}

	/** Верхняя строка: время, связь, непрочитанное. Во время звонка — возврат к нему. */
	private void status(GuiGraphicsExtractor g, boolean calling) {
		g.nextStratum();
		boolean back = PhoneState.call != null && !calling;
		g.fill(X1, Y1, X2, TOP, back ? 0xFF2E8A2A : over(X1, Y1, X2, TOP) ? 0x60FFFFFF : page == Page.CAMERA && !calling ? 0xB0000000 : 0x38000000);
		Mc.white(g, back ? "< Звонок " + PhoneState.status() : LocalDateTime.now().format(HM), X1 + 5, Y1 + 2, 0);
		if (back) hit(X1, Y1, X2, TOP, () -> browse = false);
		for (int i = 0; i < 4; i++) g.fill(X2 - 30 + i * 3, Y1 + 8 - i * 2, X2 - 28 + i * 3, Y1 + 10, PhoneState.online ? 0xFFFFFFFF : 0x50FFFFFF);
		g.fill(X2 - 15, Y1 + 2, X2 - 5, Y1 + 10, 0xFFFFFFFF);
		g.fill(X2 - 5, Y1 + 4, X2 - 4, Y1 + 8, 0xFFFFFFFF);
		g.fill(X2 - 14, Y1 + 3, X2 - 6, Y1 + 9, 0xFF3FA03A);
		if (back) return;
		if (!calling) hit(X1, Y1, X2, TOP, () -> quick = !quick);
		if (!calling && over(X1, Y1, X2, TOP)) tip = "Быстрые кнопки";
		if (!PhoneState.online) Mc.text(g, "нет сети", X2 - 34, Y1 + 2, PINK, 2, true);
		else if (Cfg.get().silent) Mc.text(g, "без звука", X2 - 34, Y1 + 2, GRAY, 2, true);
		else if (PhoneState.unreadAll() > 0 && page != Page.HOME) Icon.draw(g, "chat", X2 - 41, Y1 + 6, 1, YELLOW);
	}

	/** Кнопки корпуса: назад и домой. */
	private void nav(GuiGraphicsExtractor g) {
		key(g, "back", MID - 40, "Назад", () -> {
			if (!free()) onClose();
			else back();
		});
		key(g, "home", MID + 4, "Домой", () -> {
			if (PhoneState.call != null) browse = true;
			to(Page.HOME);
		});
	}

	private void key(GuiGraphicsExtractor g, String i, int x, String name, Runnable r) {
		int y = B + 3;
		boolean h = over(x, y, x + 36, y + 14);
		if (h) Mc.rr(g, x, y - 1, x + 36, y + 13, 6, 0x38FFFFFF);
		if (i.equals("home")) Mc.rr(g, x + 4, y + 5, x + 32, y + 8, 1, 0xF0FFFFFF);
		else Icon.draw(g, i, x + 18, y + 6, 1, 0xF0FFFFFF);
		hit(x, y - 2, x + 36, y + 17, r);
	}

	// ---------- главный экран ----------

	private void app(GuiGraphicsExtractor g, String icon, String name, int i, int y, int color, int badge, Runnable r) {
		int cx = X1 + 29 + i * 53, x = cx - 17;
		boolean h = over(x - 4, y - 2, x + 38, y + 46);
		int up = h ? 1 : 0;
		Mc.bevel(g, x, y - up, x + 34, y + 34 - up, color, h);
		Icon.draw(g, icon, cx, y + 16 - up, 2, 0xFFFFFFFF);
		if (!name.isEmpty()) Mc.white(g, name, cx, y + 37, 1);
		if (badge > 0) {
			String b = badge > 9 ? "9+" : "" + badge;
			int w = Mc.width(b) + 6;
			Mc.rr(g, x + 38 - w, y - 5, x + 38, y + 7, 6, 0xFFE8384A);
			Mc.text(g, b, x + 38 - w / 2, y - 3, 0xFFFFFFFF, 1, false);
		}
		hit(x - 6, y - 4, x + 40, y + (name.isEmpty() ? 38 : 46), r);
	}

	static void trayOff() {
		tray = false;
	}

	/** Можно ли сейчас ходить с открытым телефоном: когда снимаешь или разговариваешь. */
	private boolean walks() {
		return !free() || page == Page.CAMERA || Cam.clipping();
	}

	private boolean walked;

	@Override
	public void tick() {
		var mc = Minecraft.getInstance();
		boolean w = walks();
		if (!w && !walked) return;
		walked = w;
		var o = mc.options;
		for (var m : List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint)) {
			var key = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(m);
			// пробел в камере — это спуск, а не прыжок
			boolean on = w && key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD && key.getValue() > 0 && !(page == Page.CAMERA && free() && m == o.keyJump);
			m.setDown(on && com.mojang.blaze3d.platform.InputConstants.isKeyDown(key.getValue()));
		}
	}

	private void home(GuiGraphicsExtractor g) {
		LocalDateTime d = LocalDateTime.now();
		Mc.big(g, d.format(HM), MID, 24, 3, 0xFFFFFFFF);
		Mc.white(g, DAYS[d.getDayOfWeek().getValue() - 1] + ", " + d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1], MID, 49, 1);
		// последнее непрочитанное: нажал — открылось
		Games.Invite inv = Games.invite;
		if (inv != null) {
			boolean h = over(X1 + 5, 61, X2 - 5, 87);
			Mc.bevel(g, X1 + 5, 61, X2 - 5, 87, PURPLE, h);
			Face.head(g, inv.from(), X1 + 10, 66, 16, false);
			Mc.text(g, Mc.fit(PhoneState.nameOf(inv.from()), 118), X1 + 31, 65, YELLOW, 0, true);
			Mc.white(g, "Зовёт поиграть", X1 + 31, 75, 0);
			hit(X1 + 5, 61, X2 - 5, 87, () -> to(Page.GAMES));
		}
		String n = PhoneState.chats().stream().filter(c -> PhoneState.unread(c) > 0).findFirst().orElse(null);
		int y = 61;
		if (inv != null) y = 61;
		else if (n != null || !PhoneState.REQUESTS.isEmpty()) {
			boolean h = over(X1 + 5, y, X2 - 5, y + 26);
			Mc.rr(g, X1 + 5, y, X2 - 5, y + 26, 7, h ? 0xE0404050 : 0xC01C1C28);
			String t = n != null ? PhoneState.nameOf(n) : PhoneState.REQUESTS.getFirst().name(), u = n != null ? PhoneState.preview(PhoneState.CHATS.get(n).msgs.getLast()) : "Просится в книжку";
			if (n != null) Face.head(g, n, X1 + 10, y + 5, 16, false);
			else Icon.draw(g, "invite", X1 + 18, y + 13, 1, 0xFFFFFFFF);
			Mc.text(g, Mc.fit(t, 118), X1 + 31, y + 4, YELLOW, 0, true);
			Mc.white(g, Mc.fit(u, 118), X1 + 31, y + 14, 0);
			hit(X1 + 5, y, X2 - 5, y + 26, () -> {
				if (n != null) chat(n);
				else to(Page.BOOK);
			});
		} else world(g, y);
		app(g, "picture", "Альбом", 0, 93, ORANGE, 0, () -> {
			peer = null;
			to(Page.ALBUM);
		});
		app(g, "games", "Игры", 1, 93, PURPLE, Games.invite != null ? 1 : 0, () -> to(Page.GAMES));
		app(g, "gear", "Опции", 2, 93, DARK, 0, () -> to(Page.SETTINGS));
		app(g, "people", "Группа", 0, 142, TEAL, 0, this::newGroup);
		app(g, "invite", "Друзья", 1, 142, 0xFFC0507A, PhoneState.REQUESTS.size(), () -> to(Page.ADD));
		app(g, "mic", "Проверка", 2, 142, 0xFF6A7A2A, 0, () -> dial(PhoneState.HELPER, true));
		Mc.rr(g, X1 + 3, B - 41, X2 - 3, B, 10, 0x40FFFFFF);
		app(g, "phone", "", 0, B - 37, GREEN, 0, () -> to(Page.BOOK));
		app(g, "chat", "", 1, B - 37, BLUE, PhoneState.unreadAll(), () -> to(Page.CHATS));
		app(g, "camera", "", 2, B - 37, 0xFF3A3A44, 0, () -> to(Page.CAMERA));
	}

	/** Карточка мира: день и время в игре, погода, где стою и сколько рядом людей с телефоном. */
	private void world(GuiGraphicsExtractor g, int y) {
		var mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		boolean h = over(X1 + 5, y, X2 - 5, y + 26);
		Mc.rr(g, X1 + 5, y, X2 - 5, y + 26, 7, h ? 0x90303040 : 0x70101018);
		long t = mc.level.getOverworldClockTime();
		int hour = (int) ((t / 1000 + 6) % 24), min = (int) (t % 1000 * 60 / 1000);
		boolean night = hour < 6 || hour >= 19, rain = mc.level.isRaining();
		Mc.item(g, rain ? "water_bucket" : night ? "clock" : "sunflower", X1 + 9, y + 5);
		Mc.white(g, "День " + (t / 24000 + 1) + ", " + String.format("%02d:%02d", hour, min), X1 + 30, y + 4, 0);
		Mc.text(g, mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ(), X1 + 30, y + 15, GRAY, 0, true);
		long near = PhoneState.CONTACTS.values().stream().filter(c -> c.here && !c.id.equals(PhoneState.HELPER)).count();
		if (near > 0) {
			Icon.draw(g, "people", X2 - 26, y + 13, 1, LIME);
			Mc.text(g, "" + near, X2 - 10, y + 9, LIME, 2, true);
		}
		if (h) tip = near > 0 ? "Рядом с телефоном: " + near + ". Открыть книжку" : "Открыть книжку";
		hit(X1 + 5, y, X2 - 5, y + 26, () -> to(Page.BOOK));
	}

	/** Шторка: нажатие на верхнюю строку. */
	private void quick(GuiGraphicsExtractor g) {
		if (!free()) {
			quick = false;
			return;
		}
		regions.clear();
		tip = "";
		hit(X1, Y1, X2, END, () -> quick = false);
		g.nextStratum();
		g.fill(X1, TOP, X2, B, 0x90000000);
		int top = TOP + 3, low = top + 150;
		Mc.rr(g, X1 + 3, top, X2 - 3, low, 9, 0xF41A1A24);
		hit(X1 + 3, top, X2 - 3, low, () -> {
		});
		Cfg c = Cfg.get();
		fast(g, 0, top + 6, "bell", "Без звука", c.silent, "Звонки и сообщения без звука", () -> c.silent = !c.silent);
		fast(g, 1, top + 6, "mic", "Шумодав", c.denoise, "Убирать шум моего микрофона", () -> c.denoise = !c.denoise);
		fast(g, 2, top + 6, "world", "Мой мир", c.share, "Собеседник слышит звуки вокруг меня", () -> c.share = !c.share);
		fast(g, 0, top + 48, "phone", "В руке", c.overlay, "Показывать телефон в руке во время звонка", () -> c.overlay = !c.overlay);
		fast(g, 1, top + 48, "size", "Размер", false, "Размер телефона", () -> c.size = (c.size + 1) % 3);
		fast(g, 2, top + 48, "paint", "Цвет", false, "Цвет темы: " + Look.THEME_NAMES[c.theme], () -> c.theme = (c.theme + 1) % Look.THEME_NAMES.length);
		row = top + 90;
		slider(g, "Голос собеседника", c.voice, 3f, v -> c.voice = v);
		slider(g, "Громкость звонка", c.ringVolume, 1f, v -> c.ringVolume = v);
	}

	private void fast(GuiGraphicsExtractor g, int i, int y, String icon, String name, boolean on, String hint, Runnable r) {
		int x = X1 + 7 + i * 51;
		boolean h = over(x, y, x + 48, y + 38);
		if (on) Mc.bevel(g, x, y, x + 48, y + 38, Look.accent(), h, 8);
		else Mc.rr(g, x, y, x + 48, y + 38, 8, h ? CARD_ON : CARD);
		Icon.draw(g, icon, x + 24, y + 14, 1, 0xFFFFFFFF);
		Mc.white(g, Mc.fit(name, 47), x + 24, y + 26, 1);
		if (h) tip = hint;
		hit(x, y, x + 48, y + 38, () -> {
			r.run();
			Cfg.get().save();
		});
	}

	/** Для проверок: открыть шторку. */
	public void quick(boolean on) {
		quick = on;
	}

	private void newGroup() {
		CHOSEN.clear();
		groupName = "";
		choose = "group";
		to(Page.SELECT);
	}

	// ---------- звонки: книжка и недавние ----------

	private void tabs(GuiGraphicsExtractor g, boolean first) {
		Mc.rr(g, X1 + 4, TOP + 2, X2 - 4, TOP + 20, 8, 0x30FFFFFF);
		tab(g, "Книжка", X1 + 4, MID, first, () -> to(Page.BOOK));
		tab(g, "Недавние", MID, X2 - 4, !first, () -> to(Page.RECENT));
	}

	private void tab(GuiGraphicsExtractor g, String s, int x1, int x2, boolean on, Runnable r) {
		if (on) Mc.bevel(g, x1 + 1, TOP + 3, x2 - 1, TOP + 19, Look.accent(), false, 7);
		else if (over(x1, TOP, x2, TOP + 20)) Mc.rr(g, x1 + 1, TOP + 3, x2 - 1, TOP + 19, 7, 0x30FFFFFF);
		Mc.text(g, s, (x1 + x2) / 2, TOP + 6, on ? 0xFFFFFFFF : GRAY, 1, true);
		hit(x1, TOP, x2, TOP + 20, r);
	}

	private void book(GuiGraphicsExtractor g) {
		tabs(g, true);
		int top = TOP + 24, low = B - 26, x1 = X1 + 4, x2 = X2 - 4, y = top + 5 - scroll;
		clip(g, top, low);
		for (PhoneState.Request q : List.copyOf(PhoneState.REQUESTS)) {
			Mc.rr(g, x1, y, x2, y + 28, 5, 0x5040B040);
			Mc.text(g, Mc.fit(q.name(), 92), x1 + 8, y + 5, INK, 0, false);
			Mc.text(g, "просится сюда", x1 + 8, y + 16, FADE, 0, false);
			if (over(x1, y, x1 + 100, y + 28)) tip = "Номер " + Keys.pretty(q.id());
			icon(g, "ok", x2 - 49, y + 3, 22, GREEN, false, "Сохранить", () -> PhoneState.net().allow(q.pub(), true));
			icon(g, "x", x2 - 25, y + 3, 22, RED, false, "Отказать", () -> PhoneState.net().allow(q.pub(), false));
			y += 30;
		}
		List<PhoneState.Contact> l = PhoneState.contacts();
		String part = "";
		if (l.stream().noneMatch(c -> c.here && !c.id.equals(PhoneState.HELPER))) {
			Mc.text(g, "НА СЕРВЕРЕ", x1 + 8, y, FADE, 0, false);
			Mc.text(g, "Пока никого с этим модом", x1 + 8, y + 12, FADE, 0, false);
			y += 28;
			part = "НА СЕРВЕРЕ";
		}
		for (PhoneState.Contact c : l) {
			boolean helper = c.id.equals(PhoneState.HELPER);
			String p = helper ? "ПРОВЕРКА" : c.here ? "НА СЕРВЕРЕ" : "СОХРАНЁННЫЕ";
			if (!p.equals(part)) {
				Mc.text(g, p, x1 + 8, y, FADE, 0, false);
				y += 11;
				part = p;
			}
			boolean o = over(x1 + 3, y, x2, y + 27);
			Mc.rr(g, x1, y, x2, y + 27, 5, o ? CARD_ON : CARD);
			if (o) {
				tip = c.online ? "Позвонить: " + c.name : c.name + ": " + state(c);
			}
			Face.head(g, c.id, x1 + 8, y + 5, 16, !c.online);
			boolean plus = !helper && !c.saved;
			int right = x2 - (plus ? 72 : 49);
			Mc.text(g, Mc.fit(helper ? "Проверка" : c.name, right - x1 - 30), x1 + 29, y + 5, c.twin ? 0xFFFFA070 : c.online ? INK : FADE, 0, false);
			Mc.text(g, Mc.fit(plus && c.theirs ? "сохранил тебя" : helper ? "звук и камера" : c.here ? "рядом" : c.online ? "в сети" : c.theirs ? "не в сети" : "ждём его", right - x1 - 30), x1 + 29, y + 15, c.online ? LIME : FADE, 0, false);
			hit(x1 + 3, y, right, y + 27, c.online ? () -> dial(c.id, false) : () -> person(c.id), () -> person(c.id));
			hit(x1 + 3, y, x1 + 27, y + 27, () -> person(c.id));
			if (over(x1 + 3, y, x1 + 27, y + 27)) tip = "Карточка: " + c.name;
			if (plus) icon(g, "star", x2 - 72, y + 3, 21, ORANGE, false, "Сохранить в книжку: звонить с любых серверов", () -> PhoneState.net().keep(c.id, true));
			icon(g, "chat", x2 - 48, y + 3, 21, BLUE, false, "Написать", () -> chat(c.id));
			icon(g, "video", x2 - 25, y + 3, 21, c.online ? GREEN : DARK, false, c.online ? "Видеозвонок" : state(c), () -> {
				if (c.online) dial(c.id, true);
			});
			y += 28;
		}
		if (!PhoneState.BLOCKED.isEmpty()) {
			boolean o = over(x1 + 3, y + 2, x2, y + 18);
			Mc.text(g, "Заблокированные: " + PhoneState.BLOCKED.size() + " >", x1 + 8, y + 6, o ? INK : 0xFFFF9A8A, 0, false);
			hit(x1 + 3, y + 2, x2, y + 18, () -> to(Page.BLOCKED));
			y += 20;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - low);
		button(g, "+ Добавить друга", X1 + 4, B - 23, X2 - 4, GREEN, true, () -> to(Page.ADD));
	}

	/** Последние звонки из всех переписок. */
	private void recent(GuiGraphicsExtractor g) {
		tabs(g, false);
		record Row(String peer, PhoneState.Msg m) {
		}
		List<Row> l = new ArrayList<>();
		for (var e : PhoneState.CHATS.entrySet()) if (known(e.getKey())) for (PhoneState.Msg m : e.getValue().msgs) if (m.type().equals("call")) l.add(new Row(e.getKey(), m));
		l.sort(Comparator.comparingLong(x -> -x.m.time()));
		int top = TOP + 22, y = top - scroll;
		if (l.isEmpty()) Mc.white(g, "Звонков ещё не было", MID, 110, 1);
		clip(g, top, B);
		for (Row w : l.subList(0, Math.min(40, l.size()))) {
			boolean mine = w.m.from().equals(PhoneState.me()), missed = !mine && w.m.text().startsWith("missed");
			line(g, y, 28);
			Face.head(g, w.peer, X1 + 8, y + 6, 16, false);
			Mc.text(g, Mc.fit(PhoneState.nameOf(w.peer), 98), X1 + 30, y + 5, missed ? PINK : 0xFFFFFFFF, 0, true);
			Icon.draw(g, mine ? "out" : "in", X1 + 33, y + 20, 1, missed ? PINK : LIME);
			Mc.text(g, Mc.fit(when(w.m.time()) + " " + PhoneState.callText(w.m), 92), X1 + 41, y + 16, GRAY, 0, true);
			icon(g, "phone", X2 - 27, y + 3, 22, GREEN, false, "Перезвонить", () -> dial(w.peer, false));
			hit(X1 + 3, y, X2 - 28, y + 28, () -> chat(w.peer));
			y += 30;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - B);
	}

	/** Карточка человека. */
	private void person(GuiGraphicsExtractor g) {
		PhoneState.Contact c = PhoneState.CONTACTS.get(peer);
		if (c == null) {
			page = Page.BOOK;
			return;
		}
		String id = c.id;
		boolean helper = id.equals(PhoneState.HELPER);
		Face.head(g, id, MID - 24, 26, 48, !c.online);
		Mc.big(g, Mc.width(c.name) > 78 ? Mc.fit(c.name, 156) : c.name, MID, 80, Mc.width(c.name) > 78 ? 1 : 2, 0xFFFFFFFF);
		Mc.text(g, state(c), MID, 99, c.online ? LIME : GRAY, 1, true);
		if (c.twin) Mc.text(g, "У этого ника был другой номер!", MID, 110, YELLOW, 1, true);
		else if (!helper) Mc.text(g, Keys.pretty(id), MID, 110, GRAY, 1, true);
		round(g, "phone", "Звонок", MID - 50, 123, c.online ? GREEN : DARK, false, () -> dial(id, false));
		round(g, "video", "Видео", MID, 123, c.online ? GREEN : DARK, false, () -> dial(id, true));
		round(g, "chat", "Чат", MID + 50, 123, BLUE, false, () -> chat(id));
		if (helper) return;
		row = 168;
		option(g, "В книжке", c.saved ? c.theirs ? "да" : "ждём его" : "нет", c.saved, () -> PhoneState.net().keep(id, !c.saved));
		if (over(X1, 168, X2, 188)) tip = "Когда вы оба сохранены, звонить можно с разных серверов";
		option(g, "Быстрая связь", c.direct ? "да" : "нет", c.direct, () -> PhoneState.net().direct(id, !c.direct));
		if (over(X1, 188, X2, 208)) tip = "Голос без задержки и чёткое видео, но он сможет узнать твой IP";
		button(g, sure.equals("del") ? "Точно?" : "Удалить", X1 + 3, B - 21, MID - 1, DARK, true, () -> gone(id, "del"));
		button(g, sure.equals("block") ? "Точно?" : "Блок", MID + 1, B - 21, X2 - 3, RED, true, () -> gone(id, "block"));
		if (over(MID + 1, B - 21, X2 - 3, B - 1)) tip = "Не сможет писать и звонить. Вернуть можно в любой момент, переписка сохранится";
		if (over(X1 + 3, B - 21, MID - 1, B - 1)) tip = "Убрать из книжки вместе с перепиской";
	}

	private void gone(String id, String how) {
		if (!sure.equals(how)) {
			sure = how;
			return;
		}
		if (how.equals("block")) {
			PhoneState.net().block(id);
			to(Page.BLOCKED);
		} else {
			PhoneState.net().remove(id);
			to(Page.BOOK);
		}
	}

	/** Чёрный список: каждого можно вернуть отдельно. */
	private void blocked(GuiGraphicsExtractor g) {
		header(g, "Заблокированные");
		int top = TOP + 22, low = B - 26, y = top - scroll;
		List<PhoneState.Blocked> l = List.copyOf(PhoneState.BLOCKED);
		if (l.isEmpty()) Mc.white(g, "Здесь никого нет", MID, 110, 1);
		clip(g, top, low);
		for (PhoneState.Blocked b : l) {
			String id = b.c().id;
			boolean ask = sure.equals(id);
			line(g, y, 48);
			Face.head(g, id, X1 + 8, y + 5, 16, true);
			Mc.white(g, Mc.fit(b.c().name, 120), X1 + 30, y + 4, 0);
			Mc.text(g, Keys.pretty(id), X1 + 30, y + 14, GRAY, 0, true);
			button(g, ask ? "Точно разблокировать?" : "Разблокировать", X1 + 8, y + 25, X2 - 8, ask ? GREEN : DARK, true, () -> {
				if (!ask) {
					sure = id;
					return;
				}
				PhoneState.net().unblock(b.pub());
				sure = "";
				if (PhoneState.CONTACTS.containsKey(id)) person(id);
			});
			y += 51;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - low);
		Mc.text(g, "Они не видят тебя в сети,", MID, low + 4, GRAY, 1, true);
		Mc.text(g, "не пишут и не звонят", MID, low + 14, GRAY, 1, true);
	}

	private void field(GuiGraphicsExtractor g, String s, String hint, int x1, int y, int x2) {
		Mc.rr(g, x1, y, x2, y + 20, 7, 0x90000000);
		Mc.ring(g, x1, y, x2, y + 20, 7, Mc.shade(Look.accent(), 0.25f));
		while (Mc.width(s) > x2 - x1 - 14 && s.length() > 1) s = s.substring(1);
		if (s.isEmpty()) Mc.text(g, hint, x1 + 6, y + 6, 0xFF808080, 0, true);
		Mc.white(g, s + (System.currentTimeMillis() / 400 % 2 == 0 ? "_" : ""), x1 + 6, y + 6, 0);
	}

	/** Добавить того, кто на другом сервере: по нику или номеру. */
	private void add(GuiGraphicsExtractor g) {
		header(g, "Добавить друга");
		field(g, query, "Ник или номер", X1 + 4, 44, X2 - 4);
		button(g, "Отправить запрос", X1 + 4, 67, X2 - 4, GREEN, !query.isBlank(), this::ask);
		int y = 93;
		PhoneState.Toast t = PhoneState.toast;
		if (t != null && t.peer() == null && System.currentTimeMillis() - t.at() < 4000) Mc.text(g, Mc.fit(t.text(), 154), MID, y, LIME, 1, true);
		else for (FormattedCharSequence q : Mc.wrap("Другу нужен этот же мод. Он увидит запрос в своей книжке.", 152)) {
			g.text(font, q, X1 + 6, y, 0xFFE0E0E0, true);
			y += 10;
		}
		y = 119;
		for (PhoneState.Request q : List.copyOf(PhoneState.REQUESTS)) {
			if (y > B - 80) break;
			line(g, y, 24);
			Mc.white(g, Mc.fit(q.name() + " просится", 104), X1 + 8, y + 8, 0);
			icon(g, "ok", X2 - 47, y + 2, 20, GREEN, false, "Сохранить", () -> PhoneState.net().allow(q.pub(), true));
			icon(g, "x", X2 - 25, y + 2, 20, RED, false, "Отказать", () -> PhoneState.net().allow(q.pub(), false));
			y += 26;
		}
		for (String a : List.copyOf(PhoneState.ASKS)) {
			if (y > B - 72) break;
			line(g, y, 18);
			Mc.text(g, Mc.fit("Ждём: " + Keys.pretty(a), 126), X1 + 8, y + 5, YELLOW, 0, true);
			boolean h = over(X2 - 22, y, X2 - 3, y + 18);
			Icon.draw(g, "x", X2 - 12, y + 9, 1, h ? PINK : GRAY);
			hit(X2 - 22, y, X2 - 3, y + 18, () -> PhoneState.net().unask(a));
			y += 20;
		}
		Mc.rr(g, X1 + 4, B - 52, X2 - 4, B - 3, 8, CARD);
		Mc.text(g, "Мой номер", MID, B - 48, GRAY, 1, true);
		Mc.white(g, Keys.pretty(PhoneState.me()), MID, B - 37, 1);
		button(g, sure.equals("copied") ? "Скопировано" : "Скопировать", MID - 45, B - 26, MID + 45, BLUE, true, () -> {
			Minecraft.getInstance().keyboardHandler.setClipboard(Keys.pretty(PhoneState.me()));
			sure = "copied";
		});
	}

	private void ask() {
		if (query.isBlank()) return;
		PhoneState.net().add(query);
		query = "";
	}

	// ---------- переписка ----------

	private void chats(GuiGraphicsExtractor g) {
		header(g, "Сообщения");
		icon(g, "people", X2 - 24, TOP, 20, TEAL, false, "Новая группа", this::newGroup);
		int top = TOP + 22, y = top - scroll;
		List<String> l = PhoneState.chats();
		if (l.isEmpty()) {
			Mc.white(g, "Переписки пока нет", MID, 96, 1);
			button(g, "Открыть книжку", MID - 55, 112, MID + 55, GREEN, true, () -> to(Page.BOOK));
		}
		clip(g, top, B);
		for (String c : l) {
			PhoneState.Chat h = PhoneState.CHATS.get(c);
			PhoneState.Msg m = h == null || h.msgs.isEmpty() ? null : h.msgs.getLast();
			boolean gr = PhoneState.GROUPS.containsKey(c);
			int n = PhoneState.unread(c);
			line(g, y, 32);
			Face.head(g, c, X1 + 9, y + 6, 20, !gr && !PhoneState.CONTACTS.get(c).online);
			String tm = m == null ? "" : when(m.time());
			Mc.white(g, Mc.fit(PhoneState.nameOf(c), 122 - Mc.width(tm)), X1 + 36, y + 6, 0);
			Mc.text(g, tm, X2 - 8, y + 6, GRAY, 2, true);
			String who = m == null || m.type().equals("call") ? "" : m.from().equals(PhoneState.me()) ? "Ты: " : gr ? PhoneState.nameOf(m.from()) + ": " : "";
			Mc.text(g, Mc.fit(m == null ? "Напиши первым" : who + PhoneState.preview(m), n > 0 ? 104 : 120), X1 + 36, y + 18, n > 0 ? 0xFFFFFFFF : GRAY, 0, true);
			if (n > 0) {
				int w = Mc.width("" + n) + 6;
				Mc.rr(g, X2 - 8 - w, y + 16, X2 - 8, y + 28, 6, 0xFFE8384A);
				Mc.text(g, "" + n, X2 - 8 - w / 2, y + 18, 0xFFFFFFFF, 1, false);
			}
			hit(X1 + 3, y, X2 - 3, y + 32, () -> chat(c));
			y += 34;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - B);
	}

	private void chatPage(GuiGraphicsExtractor g) {
		PhoneState.Contact c = PhoneState.CONTACTS.get(peer);
		PhoneState.Group gr = PhoneState.GROUPS.get(peer);
		if (c == null && gr == null) {
			page = Page.CHATS;
			return;
		}
		if (Cam.clipping()) {
			clipPage(g);
			return;
		}
		String id = peer;
		int alive = gr == null ? 0 : (int) gr.members().stream().filter(i -> PhoneState.CONTACTS.containsKey(i) && PhoneState.CONTACTS.get(i).online).count();
		boolean on = gr == null ? c.online : alive > 0;
		g.fill(X1, TOP, X2, TOP + 24, 0x50000000);
		Face.head(g, id, X1 + 6, TOP + 4, 16, !on);
		Mc.white(g, Mc.fit(PhoneState.nameOf(id), 84), X1 + 27, TOP + 3, 0);
		Mc.text(g, gr != null ? gr.members().size() + " чел., в сети " + alive : Mc.fit(state(c), 84), X1 + 27, TOP + 14, on ? LIME : GRAY, 0, true);
		hit(X1, TOP, X2 - 50, TOP + 24, () -> to(gr != null ? Page.GROUP : Page.PERSON));
		icon(g, "phone", X2 - 47, TOP + 1, 22, on ? GREEN : DARK, false, on ? "Позвонить" : "Никого нет в сети", () -> dial(id, false));
		icon(g, "video", X2 - 24, TOP + 1, 22, on ? GREEN : DARK, false, on ? "Видеозвонок" : "Никого нет в сети", () -> dial(id, true));
		PhoneState.markRead(id);
		int y = B - 23;
		messages(g, TOP + 25, y - 2 - (attach ? 47 : 0));
		if (joining.startsWith("Ты не") && System.currentTimeMillis() - joinAt < 3000) Mc.text(g, joining, MID, y - 12, YELLOW, 1, true);
		if (Memo.recording) {
			Mc.rr(g, X1 + 2, y, X2 - 48, y + 20, 7, 0xE0000000);
			if (System.currentTimeMillis() / 400 % 2 == 0) g.fill(X1 + 7, y + 7, X1 + 13, y + 13, 0xFFFF4040);
			Mc.white(g, "0:" + String.format("%02d", Memo.seconds()), X1 + 18, y + 6, 0);
			for (int i = 0; i < 12; i++) {
				int h = i < 12 * Voice.level ? 4 + i % 3 * 3 : 2;
				g.fill(X1 + 46 + i * 5, y + 10 - h / 2, X1 + 49 + i * 5, y + 10 + h / 2 + 1, LIME);
			}
			icon(g, "trash", X2 - 46, y - 1, 22, RED, false, "Удалить запись", Memo::cancel);
			icon(g, "send", X2 - 23, y - 1, 22, GREEN, false, "Отправить", this::sendVoice);
			if (Memo.seconds() >= Memo.MAX_SECONDS) sendVoice();
			return;
		}
		if (attach) {
			Mc.rr(g, X1 + 2, y - 48, X2 - 2, y - 2, 8, 0xF41A1A24);
			String[] say = {"Иду!", "Где ты?", "Подожди", "Ок"};
			int[] at = {6, 40, 84, 134, 160};
			for (int i = 0; i < 4; i++) {
				String t = say[i];
				int a = X1 + at[i], b = X1 + at[i + 1] - 3;
				Mc.rr(g, a, y - 45, b, y - 31, 6, over(a, y - 45, b, y - 31) ? Look.accent() : CARD_ON);
				Mc.white(g, t, (a + b) / 2, y - 42, 1);
				hit(a, y - 45, b, y - 31, () -> {
					PhoneState.net().text(peer, t);
					Snd.play("sent", 0.6f);
					attach = false;
					scroll = 0;
				});
			}
			icon(g, "picture", X1 + 8, y - 27, 24, ORANGE, false, "Фото из альбома", () -> to(Page.ALBUM));
			icon(g, "camera", X1 + 48, y - 27, 24, DARK, false, "Сделать фото", () -> to(Page.CAMERA));
			icon(g, "pin", X1 + 88, y - 27, 24, TEAL, false, "Мои координаты", this::sendPlace);
			icon(g, "world", X1 + 128, y - 27, 24, PURPLE, false, "Позвать на этот сервер", this::sendServer);
		}
		icon(g, attach ? "x" : "plus", X1 + 2, y - 1, 22, BLUE, false, attach ? "Закрыть" : "Прикрепить", () -> attach = !attach);
		field(g, draft, "Сообщение", X1 + 25, y, X2 - (draft.isBlank() ? 49 : 25));
		if (draft.isBlank()) icon(g, "circle", X2 - 48, y - 1, 22, PhoneState.call == null ? PURPLE : DARK, false, PhoneState.call != null ? "Во время звонка нельзя" : "Записать кружок", () -> {
			if (PhoneState.call == null) clipStart();
		});
		if (draft.isBlank()) icon(g, "mic", X2 - 24, y - 1, 22, PhoneState.call == null ? GREEN : DARK, false, PhoneState.call != null ? "Во время звонка нельзя" : Memo.error != null ? Memo.error : "Записать голосовое", () -> {
			if (PhoneState.call == null) Memo.start();
		});
		else icon(g, "send", X2 - 24, y - 1, 22, GREEN, false, "Отправить", this::sendDraft);
	}

	private void sendDraft() {
		if (draft.isBlank() || peer == null) return;
		PhoneState.net().text(peer, draft);
		Snd.play("sent", 0.6f);
		draft = "";
		scroll = 0;
	}

	private void sendVoice() {
		int s = Memo.seconds();
		byte[] b = Memo.finish();
		if (b == null) return;
		PhoneState.net().voice(peer, b, s);
		Snd.play("sent", 0.6f);
		scroll = 0;
	}

	private void sendPlace() {
		var pl = Minecraft.getInstance().player;
		if (pl == null) return;
		PhoneState.net().place(peer, pl.getBlockX() + " " + pl.getBlockY() + " " + pl.getBlockZ() + " " + pl.level().dimension().identifier());
		Snd.play("sent", 0.6f);
		attach = false;
	}

	private void sendServer() {
		var s = Minecraft.getInstance().getCurrentServer();
		attach = false;
		if (s == null) {
			joining = "Ты не на сервере: звать некуда";
			joinAt = System.currentTimeMillis();
			return;
		}
		PhoneState.net().server(peer, s.ip, s.name == null ? "" : s.name);
		Snd.play("sent", 0.6f);
	}

	/** Зайти по приглашению: первое нажатие спрашивает, второе заходит. */
	private void join(String text) {
		String[] a = text.split("\\|", 2);
		if (!joining.equals(text) || System.currentTimeMillis() - joinAt > 6000) {
			joining = text;
			joinAt = System.currentTimeMillis();
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		String name = a.length > 1 && !a[1].isBlank() ? a[1] : a[0];
		mc.execute(() -> {
			var parent = new JoinMultiplayerScreen(new TitleScreen());
			mc.disconnect(parent, false);
			ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(a[0]), new ServerData(name, a[0], ServerData.Type.OTHER), false, null);
		});
	}

	/** Сообщения снизу вверх; прокрутка считается от последнего. */
	private void messages(GuiGraphicsExtractor g, int top, int low) {
		PhoneState.Chat c = PhoneState.CHATS.get(peer);
		if (c == null || c.msgs.isEmpty()) {
			Mc.text(g, "Напиши первым", MID, (top + low) / 2, GRAY, 1, true);
			maxScroll = 0;
			return;
		}
		clip(g, top, low);
		boolean many = PhoneState.GROUPS.containsKey(peer);
		int y = low - 3 + scroll, start = y;
		for (int i = c.msgs.size() - 1; i >= 0; i--) {
			PhoneState.Msg m = c.msgs.get(i);
			boolean mine = m.from().equals(PhoneState.me());
			// между сообщениями разных дней — дата
			if (i < c.msgs.size() - 1 && !day(m.time()).equals(day(c.msgs.get(i + 1).time()))) {
				y -= 16;
				if (y < low && y > top - 14) {
					String s = dayName(day(c.msgs.get(i + 1).time()));
					int dw = Mc.width(s) / 2 + 6;
					Mc.rr(g, MID - dw, y + 1, MID + dw, y + 13, 6, 0x60000000);
					Mc.text(g, s, MID, y + 3, GRAY, 1, true);
				}
			}
			if (m.type().equals("call")) {
				y -= 15;
				if (y < low && y > top - 15) {
					Mc.text(g, Mc.fit(PhoneState.callText(m), 150), MID, y + 2, !mine && m.text().startsWith("missed") ? PINK : GRAY, 1, true);
					if (over(X1, y, X2, y + 12)) tip = when(m.time());
				}
				continue;
			}
			boolean named = many && !mine, clip = m.type().equals("clip"), photo = m.type().equals("photo") || clip, server = m.type().equals("server"), place = m.type().equals("place") || server, voice = m.type().equals("voice");
			boolean asking = server && joining.equals(m.text()) && System.currentTimeMillis() - joinAt < 6000;
			List<FormattedCharSequence> lines = photo ? List.of() : Mc.wrap(voice ? "0:" + String.format("%02d", Integer.parseInt(m.text())) : server ? serverText(m.text()) + "\n" + (asking ? "Точно зайти?" : "Нажми, чтобы зайти") : place ? placeText(m.text()) : m.text(), server ? 104 : 112);
			int w = clip ? 104 : photo ? 84 : 8, h = clip ? 104 : photo ? 112 : lines.size() * 10;
			for (FormattedCharSequence q : lines) w = Math.max(w, font.width(q));
			if (place) w += 18;
			if (voice) w = 100;
			if (named) w = Math.max(w, Math.min(112, Mc.width(PhoneState.nameOf(m.from()))));
			int bw = w + 12, bh = Math.max(h + 9, place ? 24 : 0) + (named ? 10 : 0);
			y -= bh + 4;
			// новое сообщение выскальзывает снизу
			long age = System.currentTimeMillis() - m.time();
			if (i == c.msgs.size() - 1 && age >= 0 && age < 220) y += Math.round((bh + 3) * (1 - age / 220f));
			if (y >= low || y + bh <= top) continue;
			int x = mine ? X2 - 4 - bw : X1 + 4;
			if (clip) {
				clipBubble(g, m, x + 6, y + (named ? 10 : 0) + 4);
				if (named) Mc.white(g, Mc.fit(PhoneState.nameOf(m.from()), 100), x + 6, y + 2, 0);
				Mc.text(g, (mine ? c.peerRead >= m.id() || c.ok.contains(m.id()) ? "✔ " : "… " : "") + "0:" + String.format("%02d", Integer.parseInt(m.text())), mine ? x : x + bw, y + bh - 10, mine && c.peerRead >= m.id() ? LIME : GRAY, mine ? 0 : 2, true);
				if (over(x, y, x + bw, y + bh)) tip = when(m.time()) + (mine && !c.ok.contains(m.id()) && c.peerRead < m.id() ? ", отправляется" : "");
				continue;
			}
			int bc = mine ? Mc.shade(Look.accent(), -0.22f) : 0xFF363644;
			Mc.grad(g, x, y, x + bw, y + bh, 6, Mc.shade(bc, 0.08f), Mc.shade(bc, -0.1f));
			if (named) {
				Mc.text(g, Mc.fit(PhoneState.nameOf(m.from()), 112), x + 6, y + 4, Mc.shade(0xFF000000 | m.from().hashCode() * 2654435 & 0xFFFFFF, 0.55f), 0, true);
			}
			int ny = y + (named ? 10 : 0);
			if (photo) {
				Cam.Tex t = PhoneState.photo(m.id());
				if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x + 6, ny + 5, 84, 112);
				hit(x, y, x + bw, y + bh, () -> {
					shot = null;
					shotMsg = m.id();
					to(Page.PHOTO);
				});
			} else {
				if (place) Mc.item(g, server ? "ender_eye" : "compass", x + 4, ny + 4);
				if (place && !server) {
					hit(x, y, x + bw, y + bh, () -> PhoneState.mark(mine ? "Моя метка" : PhoneState.nameOf(peer), m.text()));
					if (PhoneState.mark != null && m.text().equals(PhoneState.mark.x() + " " + PhoneState.mark.y() + " " + PhoneState.mark.z() + " " + PhoneState.mark.world())) Mc.frame(g, x, y, x + bw, y + bh, YELLOW);
				}
				if (server) hit(x, y, x + bw, y + bh, () -> join(m.text()));
				if (voice) {
					boolean on = Memo.playing == m.id();
					Icon.draw(g, on ? "stop" : "play", x + 11, ny + 9, 1, on ? PINK : LIME);
					g.fill(x + 21, ny + 8, x + 78, ny + 11, 0xFF000000);
					if (on) g.fill(x + 21, ny + 8, x + 21 + Math.round(57 * Memo.progress), ny + 11, LIME);
					hit(x, y, x + bw, y + bh, () -> {
						if (Memo.playing == m.id()) Memo.stopPlay();
						else {
							byte[] d = PhoneState.net().photoBytes(m.id());
							if (d != null) Memo.play(m.id(), d);
						}
					});
				}
				int ly = ny + 5;
				for (FormattedCharSequence q : lines) {
					g.text(font, q, x + 6 + (place ? 19 : voice ? 78 : 0), ly, 0xFFFFFFFF, true);
					ly += 10;
				}
			}
			// «…» — ещё не дошло, серая галочка — дошло, зелёная — прочитано
			boolean read = c.peerRead >= m.id(), ok = read || c.ok.contains(m.id());
			if (mine) Mc.text(g, ok ? "✔" : "…", x - 3, y + bh - 9, read ? LIME : GRAY, 2, true);
			if (over(x, y, x + bw, y + bh)) tip = (place && !server ? "Нажми: метка, куда идти. " : "") + when(m.time()) + (!mine ? "" : read ? ", прочитано" : ok ? ", доставлено" : ", ещё не дошло");
		}
		unclip(g);
		maxScroll = Math.max(0, start - y - (low - top - 6));
	}

	private static LocalDate day(long t) {
		return LocalDate.ofInstant(Instant.ofEpochMilli(t), ZoneId.systemDefault());
	}

	private static String dayName(LocalDate d) {
		LocalDate now = LocalDate.now();
		return d.equals(now) ? "Сегодня" : d.equals(now.minusDays(1)) ? "Вчера" : d.getDayOfMonth() + " " + MONTHS[d.getMonthValue() - 1] + (d.getYear() == now.getYear() ? "" : " " + d.getYear());
	}

	private static String serverText(String t) {
		String[] a = t.split("\\|", 2);
		return a.length > 1 && !a[1].isBlank() ? a[1] + "\n" + a[0] : a[0];
	}

	private static String placeText(String t) {
		String[] a = t.split(" ");
		if (a.length < 4) return t;
		return a[0] + " " + a[1] + " " + a[2] + "\n" + (a[3].contains("nether") ? "Нижний мир" : a[3].contains("the_end") ? "Край" : "Верхний мир");
	}

	// ---------- группы ----------

	private void group(GuiGraphicsExtractor g) {
		PhoneState.Group gr = PhoneState.GROUPS.get(peer);
		if (gr == null) {
			page = Page.CHATS;
			return;
		}
		header(g, gr.name());
		Mc.text(g, gr.members().size() + " чел.", X2 - 8, TOP + 6, GRAY, 2, true);
		int top = TOP + 22, low = B - 24, y = top - scroll;
		clip(g, top, low);
		for (String i : gr.members()) {
			PhoneState.Contact c = PhoneState.CONTACTS.get(i);
			boolean me = i.equals(PhoneState.me());
			line(g, y, 24);
			Face.head(g, i, X1 + 8, y + 4, 16, !me && (c == null || !c.online));
			Mc.white(g, Mc.fit(PhoneState.nameOf(i), 84), X1 + 30, y + 8, 0);
			if (me || c != null) Mc.text(g, me || c.online ? "в сети" : "нет", X2 - 8, y + 8, me || c.online ? LIME : GRAY, 2, true);
			if (!me && c != null) hit(X1 + 3, y, X2 - 3, y + 24, () -> person(i));
			y += 26;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - low);
		button(g, "+ Добавить", X1 + 3, B - 22, MID - 1, GREEN, gr.members().size() < PhoneNet.MAX_GROUP, () -> {
			CHOSEN.clear();
			choose = "members";
			to(Page.SELECT);
		});
		button(g, sure.equals("leave") ? "Точно?" : "Выйти", MID + 1, B - 22, X2 - 3, RED, true, () -> {
			if (!sure.equals("leave")) {
				sure = "leave";
				return;
			}
			PhoneState.net().leaveGroup(peer);
			to(Page.CHATS);
		});
	}

	/** Список людей с галочками: группа, добавить в звонок, кому отправить фото. */
	private void select(GuiGraphicsExtractor g) {
		boolean play = choose.equals("play"), send = choose.equals("photo"), join = choose.equals("join"), fresh = choose.equals("group");
		header(g, play ? "С кем играть" : send ? "Кому отправить" : join ? "Позвать в звонок" : fresh ? "Новая группа" : "Добавить в группу");
		int top = TOP + 22, low = send || join || play ? B : B - 24;
		if (fresh) {
			field(g, groupName, "Название группы", X1 + 3, top, X2 - 3);
			top += 23;
		}
		PhoneState.Group gr = PhoneState.GROUPS.get(peer);
		List<String> ids = new ArrayList<>();
		if (send) ids.addAll(PhoneState.GROUPS.keySet());
		if (play) ids.add(PhoneState.HELPER);
		for (PhoneState.Contact c : PhoneState.contacts()) {
			if (!send && c.id.equals(PhoneState.HELPER) || play && !c.online || join && (!c.online || PhoneState.call == null || PhoneState.others().stream().anyMatch(m -> m.id.equals(c.id))) || choose.equals("members") && gr != null && gr.members().contains(c.id)) continue;
			ids.add(c.id);
		}
		int y = top - scroll;
		if (ids.isEmpty()) Mc.white(g, "Пока некого: сохрани друзей", MID, 110, 1);
		clip(g, top, low);
		for (String i : ids) {
			boolean on = send ? SENT.contains(i) : CHOSEN.contains(i);
			line(g, y, 24);
			PhoneState.Contact c = PhoneState.CONTACTS.get(i);
			Face.head(g, i, X1 + 8, y + 4, 16, c != null && !c.online);
			Mc.white(g, Mc.fit(play && i.equals(PhoneState.HELPER) ? "Компьютер" : PhoneState.nameOf(i), on && send ? 62 : 104), X1 + 30, y + 8, 0);
			if (send) {
				if (on) Mc.text(g, "отправлено", X2 - 8, y + 8, LIME, 2, true);
				else Icon.draw(g, "send", X2 - 15, y + 12, 1, 0xFFFFFFFF);
			} else if (play) Icon.draw(g, "play", X2 - 15, y + 12, 1, LIME);
			else if (join) Icon.draw(g, "phone", X2 - 15, y + 12, 1, LIME);
			else {
				g.fill(X2 - 21, y + 6, X2 - 9, y + 18, 0xFF000000);
				g.fill(X2 - 20, y + 7, X2 - 10, y + 17, on ? GREEN : 0xFF505058);
				if (on) Icon.draw(g, "ok", X2 - 15, y + 12, 1, 0xFFFFFFFF);
			}
			if (!(send && on)) hit(X1 + 3, y, X2 - 3, y + 24, () -> {
				if (send) {
					SENT.add(i);
					send(i);
				} else if (play) {
					Games.start(i.equals(PhoneState.HELPER) ? null : i);
					open(Games.row, "four");
				} else if (join) {
					PhoneState.net().join(i);
					browse = false;
					to(Page.HOME);
				} else if (!CHOSEN.remove(i)) CHOSEN.add(i);
			});
			y += 26;
		}
		unclip(g);
		maxScroll = Math.max(0, y + scroll - low);
		if (send || join || play) return;
		button(g, fresh ? "Создать: " + (CHOSEN.size() + 1) + " чел." : "Добавить: " + CHOSEN.size(), X1 + 3, B - 22, X2 - 3, GREEN, !CHOSEN.isEmpty(), () -> {
			List<String> l = List.copyOf(CHOSEN);
			if (fresh) {
				String id = PhoneState.net().makeGroup(groupName, l);
				if (id != null) chat(id);
			} else {
				PhoneState.net().addToGroup(peer, l);
				to(Page.GROUP);
			}
		});
	}

	// ---------- камера и альбом ----------

	private void camera(GuiGraphicsExtractor g) {
		Cam.finder(selfie ? 1 : 2);
		Cam.Tex t = Cam.get("frame" + PhoneState.me());
		g.fill(X1, Y1, X2, B, 0xFF000000);
		// с открытой полкой картинка поднимается, чтобы лицо было видно
		if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), X1, TOP, X2 - X1, (tray ? B - 106 : B) - TOP);
		if (System.currentTimeMillis() - flash < 120) g.fill(X1, TOP, X2, B, 0xE0FFFFFF);
		g.nextStratum();
		int y = B - 40;
		g.fill(X1, y - 4, X2, B, 0x80000000);
		// спуск
		boolean h = over(MID - 16, y, MID + 16, y + 32);
		Mc.rr(g, MID - 16, y, MID + 16, y + 32, 16, 0xFFFFFFFF);
		Mc.rr(g, MID - 14, y + 2, MID + 14, y + 30, 14, 0xFF101014);
		Mc.rr(g, MID - 12, y + 4, MID + 12, y + 28, 12, h ? 0xFFFFD0D0 : 0xFFFFFFFF);
		if (h) tip = "Снять (пробел)";
		hit(MID - 18, y - 2, MID + 18, y + 34, this::snap);
		// последний снимок
		String last = Album.list().isEmpty() ? null : Album.list().getFirst();
		g.fill(X1 + 9, y + 2, X1 + 33, y + 30, 0xFFFFFFFF);
		Cam.Tex p = last == null ? null : Album.picture(last);
		if (p != null) Mc.cover(g, p.id(), p.w(), p.h(), X1 + 10, y + 3, 22, 26);
		else g.fill(X1 + 10, y + 3, X1 + 32, y + 29, 0xFF303038);
		if (over(X1 + 9, y + 2, X1 + 33, y + 30)) tip = "Альбом";
		hit(X1 + 6, y, X1 + 36, y + 32, () -> {
			peer = null;
			to(Page.ALBUM);
		});
		icon(g, "flip", X2 - 36, y + 3, 26, DARK, false, selfie ? "Обычная камера" : "Селфи", () -> selfie = !selfie);
		icon(g, "mask", X2 - 27, TOP + 4, 22, tray ? GREEN : PURPLE, false, "Маски, фильтры и позы", () -> tray = !tray);
		if (tray) tray(g, y - 66, selfie);
	}

	/** Полка с масками, фильтрами и позами. */
	private void tray(GuiGraphicsExtractor g, int y, boolean face) {
		g.nextStratum();
		g.fill(X1, y, X2, y + 62, 0xE0101018);
		hit(X1, y, X2, y + 62, () -> {
		});
		int now = face ? tab : 1;
		String[] n = {"Маски", "Фильтры", "Позы"};
		for (int i = 0; i < 3; i++) {
			int x = X1 + i * 55, t = i;
			boolean can = face || i == 1;
			Mc.text(g, n[i], x + 27, y + 3, now == i ? YELLOW : can ? 0xFFFFFFFF : 0xFF606068, 1, true);
			if (now == i) g.fill(x + 6, y + 12, x + 49, y + 13, YELLOW);
			if (can) hit(x, y, x + 55, y + 14, () -> tab = t);
		}
		String[][] l = now == 0 ? Fx.MASKS : now == 1 ? Fx.FILTERS : Fx.POSES;
		int on = now == 0 ? Fx.mask : now == 1 ? Fx.filter : Fx.pose;
		for (int i = 0; i < l.length; i++) {
			int x = X1 + 2 + i % 7 * 23, ty = y + 15 + i / 7 * 23, id = i;
			boolean h = over(x, ty, x + 22, ty + 22);
			Mc.rr(g, x, ty, x + 22, ty + 22, 5, on == i ? 0xFFFFFFFF : h ? CARD_ON : CARD);
			if (on == i) Mc.rr(g, x + 1, ty + 1, x + 21, ty + 21, 4, Look.accent());
			Mc.item(g, l[i][1], x + 3, ty + 3);
			if (h) tip = l[i][0];
			hit(x, ty, x + 23, ty + 23, () -> {
				if (now == 0) Fx.mask = id;
				else if (now == 1) Fx.filter = id;
				else Fx.pose = id;
				loud = l[id][0];
				loudAt = System.currentTimeMillis();
			});
		}
	}

	/** Для проверок. */
	public static void tray(boolean on, int t) {
		tray = on;
		tab = t;
	}

	// ---------- кружки ----------

	private void clipStart() {
		clipsOff();
		attach = false;
		ClipRec.start(peer);
	}

	private void clipPage(GuiGraphicsExtractor g) {
		int ms = Cam.clipTime();
		boolean face = Cam.clipMode == 1;
		g.fill(X1, TOP, X2, B, 0xC8000000);
		int s = 150, x = MID - s / 2, y = TOP + 9;
		Cam.Tex t = Cam.get("clipme");
		if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, y, s, s);
		ClipRec.ring(g, MID, y + s / 2f, s / 2f + 2, 1, 0x50FFFFFF);
		ClipRec.ring(g, MID, y + s / 2f, s / 2f + 2, ms / (Clip.SECONDS * 1000f), 0xFFFF5050);
		g.nextStratum();
		if (System.currentTimeMillis() / 400 % 2 == 0) g.fill(X1 + 6, B - 40, X1 + 12, B - 34, 0xFFFF4040);
		Mc.white(g, String.format("%d,%d", ms / 1000, ms / 100 % 10), X1 + 16, B - 41, 0);
		for (int i = 0; i < 16; i++) {
			int h = i < 16 * Voice.level ? 4 + i % 3 * 3 : 2;
			g.fill(X1 + 44 + i * 5, B - 37 - h / 2, X1 + 47 + i * 5, B - 36 + h / 2, LIME);
		}
		if (Memo.error != null) Mc.text(g, "без звука", X2 - 5, B - 41, PINK, 2, true);
		int by = B - 27;
		icon(g, "trash", X1 + 5, by, 24, RED, false, "Не отправлять", ClipRec::cancel);
		icon(g, "mask", X1 + 37, by, 24, PURPLE, false, "Маска: " + Fx.MASKS[Fx.mask][0], () -> Fx.mask = (Fx.mask + 1) % Fx.MASKS.length);
		icon(g, "filter", X1 + 69, by, 24, PURPLE, false, "Фильтр: " + Fx.FILTERS[Fx.filter][0], () -> Fx.filter = (Fx.filter + 1) % Fx.FILTERS.length);
		icon(g, "flip", X1 + 101, by, 24, DARK, false, face ? "Показать, что я вижу" : "Показать лицо", () -> Cam.clipMode = 3 - Cam.clipMode);
		icon(g, "send", X1 + 133, by, 26, GREEN, false, "Отправить", ClipRec::send);
	}

	private static final java.util.Map<Long, Clip> CLIPS = new java.util.HashMap<>();
	private static long clipOn = -1, clipAt;
	private static int clipFrame;

	/** Остановить и забыть кружки: кадры занимают память. */
	private static void clipsOff() {
		if (clipOn >= 0) Memo.stopPlay();
		clipOn = -1;
		CLIPS.clear();
		Cam.drop("clip");
	}

	/** Включить кружок или остановить. */
	private static void clipPlay(long id) {
		Clip old = CLIPS.get(clipOn);
		if (old != null) Cam.show("clip" + clipOn, old.frames().getFirst().jpeg());
		Memo.stopPlay();
		boolean same = clipOn == id;
		clipOn = -1;
		Clip c = CLIPS.get(id);
		if (same || c == null) return;
		clipOn = id;
		clipAt = System.currentTimeMillis();
		clipFrame = -1;
		if (c.sound().length > 0) Memo.play(-2 - id, c.sound());
	}

	private void clipBubble(GuiGraphicsExtractor g, PhoneState.Msg m, int x, int y) {
		long id = m.id();
		Clip c = CLIPS.get(id);
		if (c == null && !CLIPS.containsKey(id)) {
			c = Clip.read(PhoneState.net().photoBytes(id));
			CLIPS.put(id, c);
			if (c != null) Cam.show("clip" + id, c.frames().getFirst().jpeg());
		}
		if (c == null) {
			Mc.text(g, "не открылся", x + 52, y + 48, GRAY, 1, true);
			return;
		}
		boolean on = clipOn == id;
		long ms = System.currentTimeMillis() - clipAt, all = Math.max(500, Math.max(c.frames().getLast().at() + 80, Integer.parseInt(m.text()) * 1000L - 500));
		if (on && ms >= all) {
			clipPlay(id);
			on = false;
		}
		if (on) {
			int i = c.index(ms);
			if (i != clipFrame) Cam.show("clip" + id, c.frames().get(clipFrame = i).jpeg());
		}
		Cam.Tex t = Cam.get("clip" + id);
		boolean h = over(x, y, x + 104, y + 104);
		if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x + 2, y + 2, 100, 100);
		ClipRec.ring(g, x + 52, y + 52, 52, 1, h ? 0xFFFFFFFF : 0x80FFFFFF);
		if (on) ClipRec.ring(g, x + 52, y + 52, 52, ms / (float) all, LIME);
		else {
			g.fill(x + 41, y + 41, x + 63, y + 63, 0x90000000);
			Icon.draw(g, "play", x + 53, y + 52, 1, 0xFFFFFFFF);
		}
		hit(x, y, x + 104, y + 104, () -> clipPlay(id));
	}

	/** Для проверок. */
	public void clip(String what) {
		switch (what) {
			case "start" -> clipStart();
			case "send" -> ClipRec.send();
			default -> clipPlay(PhoneState.CHATS.get(peer).msgs.getLast().id());
		}
	}

	private void snap() {
		Snd.play("shutter", 0.9f);
		flash = System.currentTimeMillis();
		Cam.photo(selfie ? 1 : 2, b -> {
			shot = Album.save(b);
			if (shot != null && page == Page.CAMERA) to(Page.PHOTO);
		});
	}

	private void album(GuiGraphicsExtractor g) {
		// из переписки альбом открывается, чтобы сразу отправить снимок
		String who = peer != null && known(peer) ? peer : null;
		header(g, who == null ? "Альбом" : "Выбери фото");
		int top = TOP + 21, i = 0;
		List<String> l = List.copyOf(Album.list());
		if (l.isEmpty()) {
			Mc.white(g, "Снимков пока нет", MID, 96, 1);
			button(g, "Открыть камеру", MID - 55, 112, MID + 55, GREEN, true, () -> to(Page.CAMERA));
		}
		clip(g, top, B);
		for (String n : l) {
			int x = X1 + 2 + i % 3 * 54, y = top + 1 + i / 3 * 71 - scroll;
			i++;
			if (y > B || y + 70 < top) continue;
			boolean h = over(x, y, x + 52, y + 69);
			g.fill(x, y, x + 52, y + 69, CARD);
			Cam.Tex t = Album.picture(n);
			if (t != null) Mc.cover(g, t.id(), t.w(), t.h(), x, y, 52, 69);
			if (h) Mc.frame(g, x, y, x + 52, y + 69, 0xFFFFFFFF);
			hit(x, y, x + 52, y + 69, () -> {
				shot = n;
				if (who == null) to(Page.PHOTO);
				else {
					send(who);
					chat(who);
				}
			});
		}
		unclip(g);
		maxScroll = Math.max(0, (l.size() + 2) / 3 * 71 + 2 - (B - top));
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

	private void photo(GuiGraphicsExtractor g) {
		boolean mine = shot != null;
		g.fill(X1, TOP, X2, B, 0xFF000000);
		Cam.Tex t = mine ? Album.picture(shot) : PhoneState.photo(shotMsg);
		int w = X2 - X1, h = B - TOP - 26;
		if (t != null) {
			if (t.w() > t.h()) {
				int r = w * t.h() / t.w();
				Mc.cover(g, t.id(), t.w(), t.h(), X1, TOP + (h - r) / 2, w, r);
			} else {
				int r = Math.min(w, h * t.w() / t.h());
				Mc.cover(g, t.id(), t.w(), t.h(), MID - r / 2, TOP, r, h);
			}
		}
		int y = B - 24;
		button(g, "Отправить", X1 + 2, y, X1 + 74, GREEN, true, () -> {
			SENT.clear();
			choose = "photo";
			to(Page.SELECT);
		});
		if (mine) {
			boolean bg = Cfg.get().photo.equals(shot);
			icon(g, "picture", X2 - 76, y - 1, 22, bg ? GREEN : BLUE, false, bg ? "Убрать с фона телефона" : "Поставить на фон телефона", () -> {
				Cfg.get().photo = bg ? "" : shot;
				Cfg.get().save();
			});
			button(g, sure.equals("photo") ? "Точно?" : "Удалить", X2 - 52, y, X2 - 2, RED, true, () -> {
				if (!sure.equals("photo")) {
					sure = "photo";
					return;
				}
				Album.delete(shot);
				to(Page.ALBUM);
			});
		} else button(g, sure.equals("saved") ? "Сохранено" : "В альбом", X1 + 78, y, X2 - 2, BLUE, !sure.equals("saved"), () -> {
			byte[] b = bytes();
			if (b != null && Album.save(b) != null) sure = "saved";
		});
	}

	// ---------- игры ----------

	private static Games.Game play;
	private static String playName = "";

	/** Открыта ли сейчас игра с другом. */
	static boolean playing() {
		return Minecraft.getInstance().gui.screen() instanceof PhoneScreen s && page == Page.PLAY && play == Games.row && s.free();
	}

	private void open(Games.Game p, String name) {
		play = p;
		playName = name;
		counted = false;
		to(Page.PLAY);
	}

	/** Для проверок. */
	public static Games.Game test(Games.Game p, String name) {
		play = p;
		playName = name;
		return p;
	}

	private static Games.Game make(String n) {
		return switch (n) {
			case "snake" -> new Games.Snake();
			case "merge" -> new Games.Merge();
			case "chicken" -> new Games.Chicken();
			default -> new Games.Mines();
		};
	}

	private void game(GuiGraphicsExtractor g, int i, int top, String name, String record, String tex, int tint, String item, Runnable r) {
		int x = X1 + 4 + i % 2 * 79, y = top + i / 2 * 58;
		boolean h = over(x, y, x + 77, y + 56);
		Mc.rr(g, x, y, x + 77, y + 56, 3, h ? 0xFFFFFFFF : 0x90000000);
		Mc.tile(g, tex, x + 1, y + 1, x + 76, y + 55, tint);
		g.pose().pushMatrix();
		g.pose().translate(x + 26, y + 5);
		g.pose().scale(1.6f, 1.6f);
		Mc.item(g, item, 0, 0);
		g.pose().popMatrix();
		g.nextStratum();
		g.fill(x + 1, y + 33, x + 76, y + 55, 0xB8000000);
		Mc.white(g, name, x + 38, y + 35, 1);
		Mc.text(g, record, x + 38, y + 45, YELLOW, 1, true);
		hit(x, y, x + 77, y + 56, r);
	}

	private void games(GuiGraphicsExtractor g) {
		header(g, "Игры");
		int top = TOP + 24;
		Games.Invite v = Games.invite;
		if (v != null) {
			// приглашение занимает верх, плитки чуть уезжают под прокрутку
			Mc.rr(g, X1 + 3, top - 2, X2 - 3, top + 24, 7, 0xF0503070);
			Face.head(g, v.from(), X1 + 8, top + 3, 16, false);
			Mc.text(g, Mc.fit(PhoneState.nameOf(v.from()), 78), X1 + 29, top + 2, YELLOW, 0, true);
			Mc.white(g, "4 в ряд?", X1 + 29, top + 12, 0);
			icon(g, "ok", X2 - 53, top, 22, GREEN, false, "Играть", () -> {
				Games.accept();
				if (Games.row != null) open(Games.row, "four");
			});
			icon(g, "x", X2 - 28, top, 22, RED, false, "Не сейчас", Games::refuse);
			top += 28;
		}
		clip(g, top - 2, B);
		int y = top - scroll;
		var rec = Cfg.get().records;
		game(g, 0, y, "Блоки", "рекорд " + Cfg.get().best, "deepslate_tiles", 0xFFB0A0E0, "diamond_block", () -> to(Page.GAME));
		game(g, 1, y, "4 в ряд", "с другом", "lapis_block", 0xFFC0C0FF, "gold_block", () -> {
			if (Games.row != null && !Games.row.over) open(Games.row, "four");
			else {
				choose = "play";
				to(Page.SELECT);
			}
		});
		game(g, 2, y, "Змейка", "рекорд " + rec.getOrDefault("snake", 0), "moss_block", 0xFFFFFFFF, "apple", () -> open(make("snake"), "snake"));
		game(g, 3, y, "2048", "рекорд " + rec.getOrDefault("merge", 0), "spruce_planks", 0xFFFFFFFF, "netherite_block", () -> open(playName.equals("merge") && !play.over ? play : make("merge"), "merge"));
		game(g, 4, y, "Курица", "рекорд " + rec.getOrDefault("chicken", 0), "light_blue_concrete", 0xFFFFFFFF, "egg", () -> open(make("chicken"), "chicken"));
		game(g, 5, y, "Сапёр", "рекорд " + rec.getOrDefault("mines", 0), "stone", 0xFFFFFFFF, "tnt", () -> open(make("mines"), "mines"));
		unclip(g);
		maxScroll = Math.max(0, top + 174 - B);
	}

	private boolean counted;

	private void play(GuiGraphicsExtractor g) {
		if (play == null) {
			page = Page.GAMES;
			return;
		}
		boolean four = play instanceof Games.Row;
		Games.Row r = four ? (Games.Row) play : null;
		header(g, four ? r.peer == null ? "Ты против компьютера" : "Ты и " + PhoneState.nameOf(r.peer) : "Счёт " + play.score);
		int best = Math.max(play.score, Cfg.get().records.getOrDefault(playName, 0));
		if (!four) Mc.text(g, "Рекорд " + best, X2 - 5, TOP + 6, YELLOW, 2, true);
		g.fill(X1, TOP + 20, X2, B, 0xFF1A1A22);
		int oy = TOP + 21;
		hit(X1, oy, X2, B, () -> play.press(mx - X1, my - oy, false), () -> play.press(mx - X1, my - oy, true));
		g.pose().pushMatrix();
		g.pose().translate(X1, oy);
		g.enableScissor(0, 0, Games.W, Games.H + 1);
		play.draw(g, mx - X1, my - oy);
		g.disableScissor();
		g.pose().popMatrix();
		if (play.ready && !play.over) {
			g.nextStratum();
			g.fill(X1, B - 16, X2, B, 0xA0000000);
			Mc.white(g, play.help(), MID, B - 12, 1);
		}
		if (!play.over) {
			counted = false;
			return;
		}
		if (!counted) {
			counted = true;
			if (!four && play.score > Cfg.get().records.getOrDefault(playName, 0)) {
				Cfg.get().records.put(playName, play.score);
				Cfg.get().save();
				record = true;
			} else record = false;
		}
		g.nextStratum();
		int y = four ? B - 30 : 92;
		if (!four) {
			Mc.rr(g, X1 + 14, y, X2 - 14, y + 66, 9, 0xF0141420);
			Mc.big(g, play.won ? "Победа!" : "Конец", MID, y + 8, 2, play.won ? LIME : 0xFFFFFFFF);
			Mc.text(g, record ? "Новый рекорд: " + play.score : "Счёт: " + play.score, MID, y + 29, YELLOW, 1, true);
			y += 42;
		}
		button(g, "Ещё раз", MID - 45, y, MID + 45, GREEN, true, () -> {
			if (four) {
				Games.start(r.peer);
				open(Games.row, "four");
			} else open(make(playName), playName);
		});
	}

	private boolean record;

	// ---------- игра «Блоки» ----------

	public static int score() {
		return game().score;
	}

	private static final int BX = 24, BY = 38;

	private static Blocks game() {
		if (game == null) game = Blocks.load(Cfg.get().blocks, new Random());
		return game;
	}

	private void blocks(GuiGraphicsExtractor g) {
		Blocks b = game();
		g.fill(X1, TOP, X2, TOP + 18, 0xB0000000);
		Mc.white(g, "Счёт " + b.score, X1 + 5, TOP + 6, 0);
		int best = Math.max(b.score, Cfg.get().best);
		boolean hb = over(MID, TOP, X2, TOP + 18);
		Mc.text(g, "Рекорд " + best, X2 - 5, TOP + 6, hb ? 0xFFFFFFFF : YELLOW, 2, true);
		if (hb) tip = "Рекорды друзей";
		hit(MID, TOP, X2, TOP + 18, () -> tops = !tops);
		if (tops) {
			tops(g, best);
			return;
		}
		Mc.inset(g, BX, BY, BX + 128, BY + 128, 0xFF16161A);
		for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
			int px = BX + x * 16, py = BY + y * 16, c = b.cells[y * 8 + x];
			if (c > 0) Mc.block(g, Blocks.TEX[c - 1], px, py, 16, 0xFFFFFFFF);
			else g.fill(px + 1, py + 1, px + 15, py + 15, (x + y) % 2 == 0 ? 0xFF2A2A31 : 0xFF25252B);
		}
		// фигуры внизу
		int ty = BY + 132, th = B - ty - 2;
		for (int i = 0; i < 3; i++) {
			int sx = X1 + 4 + i * 54;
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
			button(g, "Ещё раз", BX + 24, BY + 74, BX + 104, GREEN, true, () -> {
				game = new Blocks(new Random());
				keep();
				});
		}
	}

	/** Рекорды: я и люди из книжки. */
	private void tops(GuiGraphicsExtractor g, int best) {
		record Row(String id, String name, int best) {
		}
		List<Row> l = new ArrayList<>(List.of(new Row(PhoneState.me(), "Ты", best)));
		for (PhoneState.Contact c : PhoneState.contacts()) if (c.best > 0) l.add(new Row(c.id, c.name, c.best));
		l.sort(java.util.Comparator.comparingInt(x -> -x.best));
		int y = BY;
		for (int i = 0; i < l.size() && y < B - 44; i++) {
			Row o = l.get(i);
			Mc.rr(g, X1 + 4, y, X2 - 4, y + 20, 5, o.name.equals("Ты") ? Mc.shade(Look.accent(), -0.2f) : CARD);
			Mc.text(g, i + 1 + ".", X1 + 9, y + 6, i == 0 ? YELLOW : GRAY, 0, true);
			Face.head(g, o.id, X1 + 25, y + 3, 14, false);
			Mc.white(g, Mc.fit(o.name, 66), X1 + 45, y + 6, 0);
			Mc.text(g, "" + o.best, X2 - 9, y + 6, YELLOW, 2, true);
			y += 22;
		}
		if (l.size() == 1) Mc.text(g, "Друзья ещё не играли", MID, y + 8, GRAY, 1, true);
		button(g, "Играть", MID - 40, B - 24, MID + 40, GREEN, true, () -> tops = false);
	}

	private static final long base = System.currentTimeMillis();

	private static void draw(GuiGraphicsExtractor g, Blocks.Piece p, int x, int y, int s, int tint) {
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

	private void settings(GuiGraphicsExtractor g) {
		header(g, "Опции");
		Cfg c = Cfg.get();
		int top = TOP + 21;
		clip(g, top, B);
		row = top + 1 - scroll;
		title(g, "ЗВОНКИ");
		slider(g, "Громкость голоса", c.voice, 3f, v -> c.voice = v);
		slider(g, "Звуки вокруг друга", c.around, 1.5f, v -> c.around = v);
		option(g, "Он слышит мой мир", yes(c.share), c.share, () -> c.share = !c.share);
		if (micList == null) micList = Voice.mics();
		List<String> mics = new ArrayList<>(List.of(""));
		mics.addAll(micList);
		option(g, "Микрофон", c.mic.isEmpty() ? "системный" : c.mic.replaceFirst("(?i)^openal soft on ", ""), false, () -> c.mic = mics.get((Math.max(0, mics.indexOf(c.mic)) + 1) % mics.size()));
		slider(g, "Мой микрофон", c.micGain, 3f, v -> c.micGain = v);
		option(g, "Ровная громкость", yes(c.auto), c.auto, () -> c.auto = !c.auto);
		option(g, "Шумоподавление", yes(c.denoise), c.denoise, () -> c.denoise = !c.denoise);
		option(g, "Звук как в трубке", yes(c.trubka), c.trubka, () -> c.trubka = !c.trubka);
		option(g, "Видео", new String[]{"экономно", "хорошее", "лучшее"}[c.video], false, () -> c.video = (c.video + 1) % 3);
		int far = c.dist < 2 ? 0 : c.dist < 3 ? 1 : c.dist < 4 ? 2 : 3;
		option(g, "Камера", new String[]{"близко", "обычно", "далеко", "очень далеко"}[far], false, () -> c.dist = new float[]{2.4f, 3.4f, 4.6f, 1.5f}[far]);
		option(g, "Телефон в руке", yes(c.overlay), c.overlay, () -> c.overlay = !c.overlay);
		title(g, "СИГНАЛЫ");
		option(g, "Мелодия", TUNES[c.ringtone], false, () -> {
			c.ringtone = (c.ringtone + 1) % 4;
			Snd.loop(null, 0);
			Snd.loop("ring" + (c.ringtone + 1), c.ringVolume);
			previewUntil = System.currentTimeMillis() + 3000;
		});
		slider(g, "Громкость звонка", c.ringVolume, 1f, v -> c.ringVolume = v);
		option(g, "Без звука", yes(c.silent), c.silent, () -> c.silent = !c.silent);
		title(g, "ТЕЛЕФОН");
		option(g, "Размер", new String[]{"маленький", "обычный", "большой"}[c.size], false, () -> c.size = (c.size + 1) % 3);
		option(g, "Корпус", Look.BODY_NAMES[c.body], false, () -> c.body = (c.body + 1) % Look.BODY_NAMES.length);
		option(g, "Цвет темы", Look.THEME_NAMES[c.theme], false, () -> c.theme = (c.theme + 1) % Look.THEME_NAMES.length);
		option(g, "Фон", !c.photo.isEmpty() ? "моё фото" : c.wallpaper < WALLS.length ? WALL_NAMES[c.wallpaper] : Look.LIVE[c.wallpaper - WALLS.length], false, () -> {
			if (c.photo.isEmpty()) c.wallpaper = (c.wallpaper + 1) % (WALLS.length + Look.LIVE.length);
			c.photo = "";
		});
		option(g, "Находить по нику", yes(c.findable), c.findable, () -> c.findable = !c.findable);
		option(g, "Заблокированные", PhoneState.BLOCKED.size() + " >", false, () -> to(Page.BLOCKED));
		int end = row;
		unclip(g);
		maxScroll = Math.max(0, end + scroll - B);
	}

	private void title(GuiGraphicsExtractor g, String s) {
		Mc.text(g, s, X1 + 7, row + 4, Mc.shade(Look.accent(), 0.45f), 0, true);
		row += 14;
	}

	private static String yes(boolean b) {
		return b ? "да" : "нет";
	}

	/** Строка настройки: да/нет показывается переключателем. */
	private void option(GuiGraphicsExtractor g, String s, String v, boolean on, Runnable r) {
		int y = row;
		line(g, y, 19);
		Mc.white(g, s, X1 + 8, y + 6, 0);
		if (v.equals("да") || v.equals("нет")) {
			int x = X2 - 30;
			Mc.rr(g, x, y + 4, x + 22, y + 15, 5, on ? Look.accent() : 0xFF565664);
			Mc.rr(g, on ? x + 12 : x + 1, y + 5, on ? x + 21 : x + 10, y + 14, 4, 0xFFFFFFFF);
		} else Mc.text(g, Mc.fit(v, 140 - Mc.width(s)), X2 - 8, y + 6, YELLOW, 2, true);
		hit(X1 + 3, y, X2 - 3, y + 19, () -> {
			r.run();
			Cfg.get().save();
		});
		row += 20;
	}

	private void slider(GuiGraphicsExtractor g, String name, float v, float max, Consumer<Float> set) {
		int y = row, x1 = X1 + 8, w = X2 - 8 - x1;
		boolean h = line(g, y, 27);
		Mc.white(g, name, x1, y + 4, 0);
		Mc.text(g, Math.round(v * 100) + "%", X2 - 8, y + 4, YELLOW, 2, true);
		Mc.rr(g, x1, y + 18, x1 + w, y + 22, 2, 0x90000000);
		int at = x1 + Math.round((w - 8) * v / max);
		Mc.rr(g, x1, y + 18, at + 4, y + 22, 2, Mc.shade(Look.accent(), 0.15f));
		Mc.rr(g, at, y + 16, at + 8, y + 24, 4, h ? 0xFFFFFFFF : 0xFFE4E4EC);
		regions.add(new Region(X1 + 3, Math.max(clip1, y), X2 - 3, Math.min(clip2, y + 27), null, m -> {
			set.accept((float) Math.max(0, Math.min(1, (m - x1 - 4) / (w - 8))) * max);
			Cfg.get().apply();
		}, null));
		row += 28;
	}

	// ---------- звонок ----------

	private void ended(GuiGraphicsExtractor g) {
		if (known(PhoneState.endId)) Face.head(g, PhoneState.endId, MID - 24, 70, 48, true);
		Mc.white(g, Mc.fit(PhoneState.endName, 150), MID, 128, 1);
		Mc.text(g, PhoneState.endText, MID, 141, GRAY, 1, true);
	}

	private void call(GuiGraphicsExtractor g) {
		PhoneState.Member me = PhoneState.mine(), o = PhoneState.other();
		boolean many = PhoneState.others().size() > 1, stage = PhoneState.talking() && (CallView.hasVideo() || many) || many && !PhoneState.ringing();
		int low = B - (stage ? 58 : 0);
		// в группе под кнопку связи отводится своя полоса, чтобы не закрывать лица
		int from = TOP + (many && PhoneState.slow() ? 46 : 22);
		boolean look = stage && tray && me.video != 0;
		if (look) CallView.tile(g, me, X1, from, X2 - X1, B - 90 - from, false);
		else if (stage) CallView.stage(g, X1, from, X2 - X1, low - from);
		g.nextStratum();
		if (stage) {
			g.fill(X1, TOP, X2, TOP + 22, 0x90000000);
			Mc.white(g, Mc.fit(PhoneState.title(), 152), MID, TOP + 2, 1);
			Mc.text(g, PhoneState.status(), MID, TOP + 12, PhoneState.talking() ? LIME : YELLOW, 1, true);
		} else {
			int s = 64, x = MID - s / 2, y = 42;
			boolean beat = PhoneState.ringing() ? System.currentTimeMillis() / 300 % 2 == 0 : Voice.talking(o.id);
			// волны от головы: звонит или говорит
			float wave = System.currentTimeMillis() % 1400 / 1400f;
			for (int i = 0; i < 2 && (PhoneState.ringing() || beat); i++) {
				float t = (wave + i * 0.5f) % 1;
				int d = Math.round(3 + 13 * t);
				Mc.ring(g, x - d, y - d, x + s + d, y + s + d, 6 + d / 2, (int) (200 * (1 - t)) << 24 | 0x55FF7A);
			}
			Mc.rr(g, x - 3, y - 3, x + s + 3, y + s + 3, 5, beat ? LIME : 0x80FFFFFF);
			Face.head(g, PhoneState.call.main, x, y, s, false);
			String t = PhoneState.title();
			boolean big = Mc.width(t) <= 78;
			Mc.big(g, big ? t : Mc.fit(t, 156), MID, 114, big ? 2 : 1, 0xFFFFFFFF);
			Mc.text(g, o.muted ? "выключил микрофон" : PhoneState.status(), MID, 133, PhoneState.talking() ? LIME : YELLOW, 1, true);
		}
		if (PhoneState.ringing()) {
			round(g, "hang", "Сброс", MID - 52, 172, RED, false, PhoneState::hangup);
			round(g, "video", "С видео", MID, 172, BLUE, false, () -> PhoneState.accept(true));
			round(g, "phone", "Ответить", MID + 52, 172, GREEN, false, () -> PhoneState.accept(false));
			return;
		}
		String warn = PhoneState.warning();
		int ny = stage ? TOP + 26 : 146;
		if (warn != null) Mc.text(g, Mc.fit(warn, 154), MID, ny, PINK, 1, true);
		else if (PhoneState.slow() && !look) {
			if (PhoneState.agreed()) {
				g.fill(X1 + 20, ny - 3, X2 - 20, ny + 10, 0xB0000000);
				Mc.text(g, "Ждём согласия друга", MID, ny, YELLOW, 1, true);
			} else {
				boolean asks = PhoneState.others().stream().anyMatch(m -> PhoneState.CONTACTS.containsKey(m.id) && PhoneState.CONTACTS.get(m.id).peerDirect);
				int bx = stage ? X1 + 4 : X1 + 14, bx2 = many ? X2 - 4 : stage ? X2 - 58 : X2 - 14;
				if (over(bx, ny - 2, bx2, ny + 18)) tip = "Звук без задержки, видео чёткое и плавное. Вы сможете узнать IP друг друга";
				button(g, asks ? "Друг просит: быстро" : stage ? "Улучшить связь" : "Улучшить звук и видео", bx, ny - 2, bx2, ORANGE, true, PhoneState::fast);
			}
		}
		int on = 0xFFDADAE0;
		Runnable mic = () -> PhoneState.state(me.video, !me.muted), cam = () -> PhoneState.state(me.video == 0 ? 1 : 0, me.muted), flip = () -> PhoneState.state(me.video == 1 ? 2 : 1, me.muted), more = () -> {
			choose = "join";
			browse = true;
			to(Page.SELECT);
		}, talk = () -> {
			browse = true;
			if (known(PhoneState.call.main)) chat(PhoneState.call.main);
			else to(Page.CHATS);
		};
		if (stage) {
			g.fill(X1, low, X2, B, 0xE0121219);
			int y = low + 4, st = 32, x = X1 + 7;
			if (look) {
				// полка ложится поверх кнопок, чтобы себя было видно крупно
				tray(g, B - 90, me.video == 1);
				icon(g, "mask", X2 - 28, B - 118, 24, GREEN, false, "Закрыть", () -> tray = false);
				button(g, "Завершить", X1 + 7, y + 30, X2 - 41, RED, true, PhoneState::hangup);
				icon(g, "ok", X2 - 36, y + 30, 20, GREEN, false, "Готово", () -> tray = false);
				return;
			}
			icon(g, "mic", x, y, 24, me.muted ? RED : DARK, me.muted, me.muted ? "Включить микрофон" : "Выключить микрофон", mic);
			icon(g, "video", x + st, y, 24, me.video == 0 ? DARK : GREEN, me.video == 0, me.video == 0 ? "Включить камеру" : "Выключить камеру", cam);
			icon(g, "flip", x + st * 2, y, 24, DARK, false, me.video == 2 ? "Показать лицо" : "Показать, что я вижу", flip);
			icon(g, "invite", x + st * 3, y, 24, DARK, false, "Позвать ещё человека", more);
			icon(g, "chat", x + st * 4, y, 24, BLUE, false, "Сообщения", talk);
			if (me.video != 0) {
				icon(g, "mask", X1 + 4, low - 27, 24, PURPLE, false, "Маски, фильтры и позы", () -> tray = true);
			}
			level(g, me, x, y + 26);
			button(g, "Завершить", X1 + 7, y + 30, X2 - 41, RED, true, PhoneState::hangup);
			icon(g, "down", X2 - 36, y + 30, 20, DARK, false, "Свернуть в руку", this::onClose);
			return;
		}
		int y = 158 + (PhoneState.slow() ? 10 : 0);
		if (PhoneState.talking()) {
			int st = 32, x = X1 + 7;
			icon(g, "mic", x, y + 2, 24, me.muted ? RED : DARK, me.muted, me.muted ? "Включить микрофон" : "Выключить микрофон", mic);
			icon(g, "video", x + st, y + 2, 24, DARK, true, "Включить камеру", cam);
			icon(g, "invite", x + st * 2, y + 2, 24, DARK, false, "Позвать ещё человека", more);
			icon(g, "chat", x + st * 3, y + 2, 24, BLUE, false, "Сообщения", talk);
			icon(g, "down", x + st * 4, y + 2, 24, DARK, false, "Свернуть в руку", this::onClose);
			level(g, me, x, y + 28);
		}
		round(g, "hang", "", MID, B - 34, RED, false, PhoneState::hangup);
	}

	/** Полоска под микрофоном: слышно ли меня. */
	private static void level(GuiGraphicsExtractor g, PhoneState.Member me, int x, int y) {
		g.fill(x, y, x + 24, y + 2, 0xFF000000);
		if (PhoneState.talking() && !me.muted) g.fill(x, y, x + Math.round(24 * Voice.level), y + 2, LIME);
	}

	// ---------- ввод ----------

	@Override
	protected void init() {
		super.init();
		// без этого игра не присылает набранные буквы
		minecraft.textInputManager().onTextInputFocusChange(this, true);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		int x = (int) Math.floor((e.x() - ox) / k), y = (int) Math.floor((e.y() - oy) / k);
		boolean right = e.button() == InputConstants.MOUSE_BUTTON_RIGHT;
		mx = x;
		my = y;
		pressX = right ? Integer.MIN_VALUE : x;
		pressY = y;
		if (!right && e.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(e, dbl);
		for (int i = regions.size() - 1; i >= 0; i--) {
			Region r = regions.get(i);
			if (x < r.x1 || x >= r.x2 || y < r.y1 || y >= r.y2) continue;
			if (right) {
				if (r.right != null) r.right.run();
			} else if (r.drag != null) {
				dragging = r.drag;
				dragging.accept(x);
			} else {
				if (held < 0 && page != Page.GAME && page != Page.PLAY || !free()) Snd.click();
				r.click.run();
			}
			return true;
		}
		if (x < 0 || y < 0 || x > W || y > H) {
			if (free() && (page == Page.CAMERA || Cam.clipping()) || !free() && tray) turning = true;
			else onClose();
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging != null) dragging.accept((e.x() - ox) / k);
		var p = Minecraft.getInstance().player;
		if (turning && p != null) p.turn(dx * 4, dy * (Cam.mode() == 1 ? -4 : 4));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		turning = false;
		if (pressX != Integer.MIN_VALUE) {
			if (page == Page.PLAY && play != null && free()) play.swipe((int) Math.floor((e.x() - ox) / k) - pressX, (int) Math.floor((e.y() - oy) / k) - pressY);
			pressX = Integer.MIN_VALUE;
		}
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
		if (free() ? page == Page.CAMERA || Cam.clipping() : tray) {
			Cfg c = Cfg.get();
			c.dist = Cam.dist = (float) Math.max(1, Math.min(6, Cam.dist - sy * 0.2));
			return true;
		}
		if (!free()) {
			// во время разговора колесо меняет громкость
			Cfg c = Cfg.get();
			c.voice = Math.max(0, Math.min(3, Math.round(c.voice * 10 + (float) Math.signum(sy)) / 10f));
			c.apply();
			loud = "Громкость " + Math.round(c.voice * 100) + "%";
			loudAt = System.currentTimeMillis();
			return true;
		}
		// в переписке колесо вверх листает к старым сообщениям
		scroll = Math.max(0, Math.min(maxScroll, scroll + (int) Math.round(sy * 24 * (page == Page.CHAT ? 1 : -1))));
		return true;
	}

	private boolean typing() {
		return (page == Page.CHAT || page == Page.ADD || page == Page.SELECT && choose.equals("group")) && !Cam.clipping() && free() && PhoneState.net() != null;
	}

	private String input() {
		return page == Page.ADD ? query : page == Page.SELECT ? groupName : draft;
	}

	private void input(String s) {
		int max = page == Page.ADD ? 20 : page == Page.SELECT ? 24 : 256;
		if (s.length() > max) s = s.substring(0, max);
		if (page == Page.ADD) query = s;
		else if (page == Page.SELECT) groupName = s;
		else draft = s;
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!typing() || !e.isAllowedChatCharacter()) return false;
		input(input() + e.codepointAsString());
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		int c = e.key();
		if (page == Page.PLAY && play != null && free() && !play.over && play.key(c)) return true;
		if (typing()) {
			if (c == InputConstants.KEY_RETURN || c == InputConstants.KEY_NUMPADENTER) {
				if (page == Page.ADD) ask();
				else if (page == Page.CHAT) sendDraft();
				return true;
			}
			if (c == InputConstants.KEY_BACKSPACE) {
				String t = input();
				if (!t.isEmpty()) {
					int n = t.offsetByCodePoints(t.length(), -1);
					if (e.hasControlDown()) n = Math.max(0, t.stripTrailing().lastIndexOf(' ') + 1);
					input(t.substring(0, n));
				}
				return true;
			}
			if (e.isPaste()) {
				input(input() + Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\\p{Cntrl}§]", " "));
				return true;
			}
		} else if (PhoneClient.open.matches(e)) {
			onClose();
			return true;
		} else if (page == Page.CAMERA && free() && (c == InputConstants.KEY_RETURN || c == InputConstants.KEY_SPACE)) {
			snap();
			return true;
		}
		if (c == InputConstants.KEY_ESCAPE && quick) {
			quick = false;
			return true;
		}
		if (c == InputConstants.KEY_ESCAPE && free() && parent() != null) {
			back();
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void removed() {
		closedAt = System.currentTimeMillis();
		// кружок продолжает сниматься и без открытого телефона
		if (!Cam.clipping()) {
			Memo.cancel();
			clipsOff();
		}
		Memo.stopPlay();
		if (previewing()) {
			previewUntil = 0;
			Snd.loop(null, 0);
		}
		Cfg.get().save();
		super.removed();
	}
}
