package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Чат стрима в углу экрана: все сообщения Twitch и TikTok подряд, новые внизу. */
public class StreamChatModule extends HudModule {
	private record Row(TwitchChat.Msg msg, FormattedCharSequence seq, boolean first) {
	}

	private final IntSetting lines = add(new IntSetting("lines", "Сколько строк видно", 9, 3, 24));
	private final IntSetting wide = add(new IntSetting("width", "Ширина", 165, 100, 320).suffix("px"));
	private final IntSetting hide = add(new IntSetting("hide_after", "Прятать сообщение через", 0, 0, 600).suffix(" с").hint("0 — не прятать никогда."));
	private final FloatSetting back = add(new FloatSetting("back", "Плотность фона", 0.55f, 0f, 1f, 0.05f).percent());
	private final BoolSetting mark = add(new BoolSetting("mark_questions", "Выделять вопросы", true));

	private final List<Row> rows = new ArrayList<>();
	private int builtVersion = -1, builtW, builtLines;
	private boolean builtFont, builtEdit;
	private long builtAt;

	public StreamChatModule() {
		super("stream_chat", "Чат стрима в углу", "Все сообщения из TikTok и Twitch подряд. Перетащить в другой угол — клавиша H.", true, Anchor.BOTTOM_RIGHT, -4, -62);
	}

	private static final List<TwitchChat.Msg> DEMO = List.of(new TwitchChat.Msg("Аружан", 0xFFFF8FB1, "привет, крутой скин!", 0, false, false, StreamFeed.Source.TIKTOK, "", "", false, false, false),
			new TwitchChat.Msg("kotik_mur", 0xFF7FD3FF, "во что играем сегодня?", 0, false, false, StreamFeed.Source.TWITCH, "", "", false, false, false),
			new TwitchChat.Msg("Данияр", 0xFFFFD166, "подписался", 0, false, false, StreamFeed.Source.TIKTOK, "", "", true, false, false));

	private void build(HudContext ctx) {
		boolean edit = ctx.editing;
		// на маленьком экране не занимаем больше трети высоты
		int max = Math.max(3, Math.min(lines.i(), Math.round(ctx.screenH * 0.34f / effScale() / 10)));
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
			List<FormattedCharSequence> l = Draw.font().split(line(m), wide.i() - 14);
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
		return Draw.ui(badge + m.nick()).copy().withColor(m.color() & 0xFFFFFF).append(Draw.ui((m.event() ? " " : ": ") + m.text()).copy().withColor(c));
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (ctx.editing) return true;
		if (TwitchChat.settings == null || !TwitchChat.settings.chat.on()) return false;
		build(ctx);
		return !rows.isEmpty();
	}

	@Override
	public int width(HudContext ctx) {
		return wide.i();
	}

	@Override
	public int height(HudContext ctx) {
		build(ctx);
		return Math.max(1, rows.size()) * 10 + 6;
	}

	@Override
	public void render(GuiGraphics g, HudContext ctx) {
		build(ctx);
		int w = width(ctx), h = height(ctx);
		if (back.f() > 0.01f) Draw.round(g, 0, 0, w, h, 6, Colors.withAlpha(0x120A1E, Math.round(back.f() * 255)));
		long now = System.currentTimeMillis();
		int y = 3;
		float old = Draw.alpha;
		for (Row r : rows) {
			long age = now - r.msg.time();
			if (!ctx.editing && !r.msg.past()) Draw.alpha = old * Math.min(1f, 0.15f + age / 200f);
			if (mark.on() && !r.msg.event() && (r.msg.ask() || StreamFeed.isAsk(r.msg.text()))) Draw.rect(g, 3, y - 1, w - 3, y + 9, 0x2EFFC94D);
			Draw.rect(g, 4, y - (r.first ? 0 : 1), 6, y + 9, Colors.withAlpha(r.msg.src().color, 0xD0));
			g.drawString(Draw.font(), r.seq, 10, y, Draw.col(0xFFFFFFFF), Draw.textShadow && !Draw.smoothFont);
			Draw.alpha = old;
			y += 10;
		}
	}
}
