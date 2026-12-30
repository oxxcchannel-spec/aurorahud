package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Чат стрима в углу экрана: все сообщения Twitch и TikTok подряд, новые внизу. */
public class StreamChatModule extends HudModule {
	private record Row(TwitchChat.Msg msg, FormattedCharSequence seq, boolean first) {
	}

	private final IntSetting lines = add(new IntSetting("lines2", "Сколько строк видно", 15, 3, 40));
	private final IntSetting wide = add(new IntSetting("width", "Ширина", 165, 100, 320).suffix("px"));
	private final IntSetting each = add(new IntSetting("each", "Строк на одно сообщение", 3, 1, 10).hint("Длинное сообщение не выталкивает остальные. Целиком оно есть в окне чата."));
	private final IntSetting hide = add(new IntSetting("hide_after", "Прятать сообщение через", 0, 0, 600).suffix(" с").hint("0 — не прятать никогда."));
	private final FloatSetting back = add(new FloatSetting("back", "Плотность фона", 0.55f, 0f, 1f, 0.05f).percent());
	private final BoolSetting mark = add(new BoolSetting("mark_questions", "Выделять вопросы и подарки", true));

	private final BoolSetting showLikes = add(new BoolSetting("show_likes", "Счётчик лайков", true));
	private final BoolSetting showFollowers = add(new BoolSetting("show_followers", "Счётчик подписчиков", true));
	private final BoolSetting showViewers = add(new BoolSetting("show_viewers", "Сколько зрителей", true));
	private final BoolSetting showGifts = add(new BoolSetting("show_gifts", "Счётчик подарков", true));
	private final FloatSetting counterSize = add(new FloatSetting("counter_size", "Размер счётчиков", 1f, 0.7f, 2f, 0.05f).percent());
	private final BoolSetting messages = add(new BoolSetting("messages", "Показывать сообщения", true).hint("Выключи, чтобы остались только счётчики."));

	private record Count(String icon, String text, int color, long at) {
	}

	private List<Count> counts(boolean edit) {
		List<Count> l = new ArrayList<>();
		boolean live = TikTokChat.live();
		if (!edit && !live) return l;
		boolean demo = edit && !live;
		if (showLikes.on()) l.add(new Count("health", num(demo ? 12480 : Math.max(0, TikTokChat.likes)), 0xFFFF5C7A, TikTokChat.likedAt));
		if (showFollowers.on() && (demo || TikTokChat.followers >= 0)) l.add(new Count("users", num(demo ? 2357 : TikTokChat.followers), 0xFFB48CFF, TikTokChat.followedAt));
		if (showViewers.on() && (demo || TikTokChat.viewers >= 0)) l.add(new Count("eye", num(demo ? 86 : TikTokChat.viewers), 0xFF7FD3FF, 0));
		if (showGifts.on()) l.add(new Count("gift", num(demo ? 7 : TikTokChat.gifts), 0xFFFF9ACB, TikTokChat.giftAt));
		return l;
	}

	/** 12480 → «12 480», миллионы коротко. */
	private static String num(int v) {
		return v >= 1_000_000 ? String.format(java.util.Locale.ROOT, "%.1f млн", v / 1e6) : String.format(java.util.Locale.ROOT, "%,d", v).replace(',', ' ');
	}

	private int countW(Count c) {
		return Math.round((Draw.width(c.text) + 13) * counterSize.f()) + 7;
	}

	/** Высота строк со счётчиками; g == null — только посчитать. */
	private int counters(GuiGraphicsExtractor g, List<Count> l) {
		if (l.isEmpty()) return 0;
		float k = counterSize.f();
		int row = Math.round(11 * k) + 2, x = 6, y = 4;
		long now = System.currentTimeMillis();
		for (Count c : l) {
			int w = countW(c);
			if (x > 6 && x + w > wide.i()) {
				x = 6;
				y += row;
			}
			if (g != null) {
				float hot = Math.max(0f, 1f - (now - c.at) / 600f);
				g.pose().pushMatrix();
				g.pose().translate(x, y);
				g.pose().scale(k, k);
				float s = 9 + 3 * hot;
				kz.alish.aurorahud.render.Icons.center(g, c.icon, 4.5f, 4.5f, s, c.color);
				Draw.text(g, c.text, 12, 0, Colors.lerp(0xFFFFFFFF, c.color, hot));
				g.pose().popMatrix();
			}
			x += w;
		}
		return y + row - 1;
	}

	private final List<Row> rows = new ArrayList<>();
	private int builtVersion = -1, builtW, builtLines;
	private boolean builtFont, builtEdit;
	private long builtAt;

	public StreamChatModule() {
		super("stream_chat", "Чат и лайки в углу", "Лайки, подписчики, зрители, подарки и все сообщения TikTok и Twitch. Перетащить в другой угол — клавиша H.", true, Anchor.BOTTOM_RIGHT, -4, -62);
	}

	private static final List<TwitchChat.Msg> DEMO = List.of(new TwitchChat.Msg("Аружан", 0xFFFF8FB1, "привет, крутой скин!", 0, false, false, StreamFeed.Source.TIKTOK, "", "", false, false, false),
			new TwitchChat.Msg("kotik_mur", 0xFF7FD3FF, "во что играем сегодня?", 0, false, false, StreamFeed.Source.TWITCH, "", "", false, false, false),
			new TwitchChat.Msg("Данияр", 0xFFFFD166, "подписался", 0, false, false, StreamFeed.Source.TIKTOK, "", "", true, false, false));

	private void build(HudContext ctx) {
		boolean edit = ctx.editing;
		// на маленьком экране не занимаем больше половины высоты
		int max = Math.max(3, Math.min(lines.i(), Math.round(ctx.screenH * 0.5f / effScale() / 11)));
		long now = System.currentTimeMillis();
		if (builtVersion == StreamFeed.version && builtW == wide.i() && builtLines == max && builtFont == Draw.smoothFont && builtEdit == edit && now - builtAt < 500) return;
		builtVersion = StreamFeed.version;
		builtW = wide.i();
		builtLines = max;
		builtFont = Draw.smoothFont;
		builtEdit = edit;
		builtAt = now;
		rows.clear();
		List<TwitchChat.Msg> src = edit && StreamFeed.LOG.isEmpty() ? DEMO : StreamFeed.LOG;
		for (int i = src.size() - 1; i >= 0 && rows.size() < max; i--) {
			TwitchChat.Msg m = src.get(i);
			if (!edit && hide.i() > 0 && now - m.time() > hide.i() * 1000L) break;
			List<FormattedCharSequence> l = ChatText.lines(line(m), wide.i() - 16, each.i());
			// длинное сообщение новее остальных — показываем с начала
			int from = Math.min(l.size(), max - rows.size());
			boolean cut = from < l.size();
			if (cut && !rows.isEmpty()) break;
			for (int k = from - 1; k >= 0; k--) rows.addFirst(new Row(m, l.get(k), k == 0));
		}
	}

	static Component line(TwitchChat.Msg m) {
		String badge = m.broadcaster() ? "★ " : m.mod() ? "⚔ " : "";
		int c = m.event() ? 0xFFD66B : 0xF2ECFF;
		return ChatText.comp(badge + m.nick(), m.color()).append(Draw.ui(m.event() ? " " : ": ").copy().withColor(c)).append(ChatText.comp(m.text(), c));
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (ctx.editing) return true;
		if (TwitchChat.settings == null || !TwitchChat.settings.chat.on()) return false;
		build(ctx);
		return messages.on() && !rows.isEmpty() || !counts(false).isEmpty();
	}

	@Override
	public int width(HudContext ctx) {
		return wide.i();
	}

	/** Просветы между сообщениями. */
	private int gaps() {
		int n = 0;
		for (int i = 1; i < rows.size(); i++) if (rows.get(i).first) n++;
		return n * 2;
	}

	@Override
	public int height(HudContext ctx) {
		build(ctx);
		int top = counters(null, counts(ctx.editing));
		return (messages.on() ? Math.max(top > 0 ? 0 : 1, rows.size()) * 10 + gaps() : 0) + (top > 0 ? top + 1 + (messages.on() && !rows.isEmpty() ? 3 : 0) : 6);
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		build(ctx);
		int w = width(ctx), h = height(ctx);
		if (back.f() > 0.01f) Draw.round(g, 0, 0, w, h, 6, Colors.withAlpha(0x120A1E, Math.round(back.f() * 255)));
		long now = System.currentTimeMillis();
		int top = counters(g, counts(ctx.editing));
		if (!messages.on()) return;
		if (top > 0 && !rows.isEmpty()) Draw.rect(g, 6, top + 1, w - 6, top + 2, 0x24FFFFFF);
		int y = top > 0 ? top + 4 : 3;
		float old = Draw.alpha;
		for (Row r : rows) {
			if (r.first && r != rows.getFirst()) y += 2;
			long age = now - r.msg.time();
			if (!ctx.editing && !r.msg.past()) Draw.alpha = old * Math.min(1f, 0.15f + age / 200f);
			if (mark.on()) {
				if (Questions.is(r.msg)) Draw.rect(g, 3, y - 1, w - 3, y + 9, 0x2EFFC94D);
				else if (r.msg.event() && r.msg.text().startsWith("подарил")) Draw.rect(g, 3, y - 1, w - 3, y + 9, 0x3CFF7AB8);
			}
			Draw.rect(g, 4, y - (r.first ? 0 : 1), 6, y + 9, Colors.withAlpha(r.msg.src().color, 0xD0));
			ChatText.draw(g, r.seq, 10, y);
			Draw.alpha = old;
			y += 10;
		}
	}
}
