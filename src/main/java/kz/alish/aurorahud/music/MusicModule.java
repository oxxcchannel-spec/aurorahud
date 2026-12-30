package kz.alish.aurorahud.music;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Icons;
import kz.alish.aurorahud.render.Shapes;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

/** Карточка «Сейчас играет»: обложка, название, полоса, волна громкости и строка текста. */
public class MusicModule extends HudModule {
	public enum Look implements Labeled {
		CARD("Карточка"), COMPACT("Компактно"), LINE("Одна строка");
		private final String l;
		Look(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	private static MusicModule self;
	final EnumSetting<Look> look = add(new EnumSetting<>("look", "Вид", Look.CARD));
	final IntSetting w = add(new IntSetting("w", "Ширина", 160, 90, 300).suffix("px"));
	final BoolSetting cover = add(new BoolSetting("cover", "Обложка", true));
	final BoolSetting bar = add(new BoolSetting("bar", "Полоса и время", true));
	final BoolSetting wave = add(new BoolSetting("wave", "Волна громкости", true));
	final BoolSetting line = add(new BoolSetting("line", "Строка текста под карточкой", false));
	final BoolSetting tint = add(new BoolSetting("tint", "Подкрашивать цветом обложки", true));

	private float slide;
	private String lastTitle = "";

	public MusicModule() {
		super("music_hud", "Сейчас играет", "Трек из Spotify или другого плеера: обложка, время, волна и текст.", true, Anchor.BOTTOM_RIGHT, -4, -4);
		self = this;
	}

	static boolean shownOnHud() {
		return self != null && self.enabled.on();
	}

	static boolean visualizerOn() {
		return self != null && self.enabled.on() && self.wave.on();
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return Music.on() && Music.track() != null;
	}

	private int cardH() {
		return switch (look.e()) {
			case CARD -> bar.on() ? 42 : 34;
			case COMPACT -> 24;
			case LINE -> 12;
		};
	}

	@Override
	public int width(HudContext ctx) {
		return w.i();
	}

	@Override
	public int height(HudContext ctx) {
		return cardH() + (line.on() ? 13 : 0);
	}

	public static String time(long ms) {
		long s = Math.max(0, ms / 1000);
		return s / 60 + ":" + String.format("%02d", s % 60);
	}

	public static void coverArt(GuiGraphicsExtractor g, int x, int y, int size, int accent) {
		if (Music.hasCover()) {
			int c = Draw.col(0xFFFFFFFF);
			if (Colors.a(c) > 3) g.blit(RenderPipelines.GUI_TEXTURED, Music.cover(), x, y, 0f, 0f, size, size, 256, 256, 256, 256, c);
		} else {
			Draw.round(g, x, y, x + size, y + size, Math.max(2, size / 9), Colors.withAlpha(accent, 70));
			Icons.center(g, "music", x + size / 2f, y + size / 2f, size * 0.5f, 0xE0FFFFFF);
		}
	}

	/** Бегущая строка: длинное название плавно ездит туда-обратно. */
	static void marquee(GuiGraphicsExtractor g, String s, int x, int y, int max, int color, boolean bold, float time) {
		int tw = bold ? Draw.boldWidth(s) : Draw.width(s);
		if (tw <= max) {
			if (bold) Draw.bold(g, s, x, y, 1, color, false);
			else Draw.text(g, s, x, y, color);
			return;
		}
		int extra = tw - max;
		float period = 4f + extra / 14f;
		float t = (time % (period * 2)) / period;
		if (t > 1) t = 2 - t;
		t = Math.max(0, Math.min(1, (t - 0.18f) / 0.64f));
		t = t * t * (3 - 2 * t);
		g.enableScissor(x, y - 2, x + max, y + 11);
		g.pose().pushMatrix();
		g.pose().translate(-extra * t, 0);
		if (bold) Draw.bold(g, s, x, y, 1, color, false);
		else Draw.text(g, s, x, y, color);
		g.pose().popMatrix();
		g.disableScissor();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		Music.Track t = Music.track();
		boolean sample = t == null;
		if (sample) {
			if (!ctx.editing) return;
			t = new Music.Track("Название песни", "Исполнитель", "", "Spotify");
		}
		int W = w.i(), H = cardH();
		int acc = tint.on() && !sample ? Music.color() : Theme.get(Theme.Slot.ACCENT);
		if (!t.title().equals(lastTitle)) {
			lastTitle = t.title();
			slide = 0;
		}
		slide = Anim.approach(slide, 1, 6, ctx.dt);
		int text = Theme.get(Theme.Slot.TEXT), dim = Theme.get(Theme.Slot.TEXT_DIM);
		long pos = sample ? 72_000 : Music.position(), dur = sample ? 200_000 : Music.duration();
		float prog = dur > 0 ? Math.min(1, pos / (float) dur) : 0;
		if (look.is(Look.LINE)) {
			Icons.draw(g, "music", 0, 1, 9, acc);
			marquee(g, t.artist().isEmpty() ? t.title() : t.title() + "  ·  " + t.artist(), 13, 2, W - 13, text, false, ctx.time);
			lyric(g, W, H, acc);
			return;
		}
		if (tint.on()) Shapes.glow(g, 2, 2, W - 2, H - 2, 7, Colors.withAlpha(acc, Math.round(26 + 70 * Beat.pulse())));
		Draw.panel(g, 0, 0, W, H);
		int pad = look.is(Look.CARD) ? 5 : 4;
		int cs = look.is(Look.CARD) ? 32 : 16;
		if (look.is(Look.CARD) && !bar.on()) cs = 24;
		int x = pad;
		if (cover.on()) {
			coverArt(g, pad, pad, cs, acc);
			if (!Music.playing() && !sample) {
				Draw.round(g, pad, pad, pad + cs, pad + cs, Math.max(2, cs / 9), 0x90000000);
				Icons.center(g, "pause", pad + cs / 2f, pad + cs / 2f, cs * 0.45f, 0xFFFFFFFF);
			}
			x += cs + 6;
		}
		int right = W - pad;
		int waveW = wave.on() ? 22 : 0;
		int max = right - x - (waveW > 0 ? waveW + 4 : 0);
		float old = Draw.alpha;
		Draw.alpha = old * slide;
		g.pose().pushMatrix();
		g.pose().translate((1 - slide) * 8, 0);
		if (look.is(Look.CARD)) {
			marquee(g, t.title(), x, pad + 2, max, text, true, ctx.time);
			marquee(g, t.artist().isEmpty() ? t.appName() : t.artist(), x, pad + 13, max, dim, false, ctx.time);
		} else {
			marquee(g, t.artist().isEmpty() ? t.title() : t.title() + "  ·  " + t.artist(), x, 8, max, text, false, ctx.time);
		}
		g.pose().popMatrix();
		Draw.alpha = old;
		if (wave.on()) {
			int bx = right - waveW, base = look.is(Look.CARD) ? pad + 19 : H - 6, mh = look.is(Look.CARD) ? 16 : 13;
			for (int i = 0; i < 6; i++) {
				float v = sample ? 0.35f + 0.3f * (float) Math.sin(ctx.time * 4 + i) : Music.playing() ? Beat.history((5 - i) * 2) : 0;
				int h = Math.max(2, Math.round(v * mh));
				Draw.round(g, bx + i * 4, base - h, bx + i * 4 + 3, base, 1, Colors.withAlpha(acc, 130 + i * 25));
			}
		}
		if (look.is(Look.CARD) && bar.on()) {
			String a = time(pos), b = time(dur);
			int by = pad + 27, tw = Math.round(Draw.width("00:00") * 0.7f) + 3;
			Draw.textScaled(g, a, x, by - 1.5f, 0.7f, dim, false);
			Draw.textScaled(g, b, right - Draw.width(b) * 0.7f, by - 1.5f, 0.7f, dim, false);
			int x0 = x + tw, x1 = right - tw;
			Draw.round(g, x0, by, x1, by + 3, 1, 0x38FFFFFF);
			int fx = x0 + Math.round((x1 - x0) * prog);
			if (fx > x0 + 1) Draw.round(g, x0, by, fx, by + 3, 1, acc);
			Draw.disc(g, fx, by + 1.5f, 2.5f, 0xFFFFFFFF);
		} else if (look.is(Look.COMPACT) && bar.on()) {
			Draw.round(g, pad, H - 3, W - pad, H - 2, 1, 0x30FFFFFF);
			Draw.rect(g, pad, H - 3, pad + Math.round((W - 2 * pad) * prog), H - 2, acc);
		}
		lyric(g, W, H, acc);
	}

	private void lyric(GuiGraphicsExtractor g, int W, int H, int acc) {
		if (!line.on()) return;
		Lyrics.Song song = Lyrics.song();
		if (song == null || song.lines().isEmpty()) return;
		long now = Lyrics.time();
		int i = song.at(now);
		if (i < 0 || now > song.lines().get(i).end() + 2500) return;
		String s = Draw.fit(song.lines().get(i).text(), W);
		float in = Math.min(1, (now - song.lines().get(i).start()) / 220f);
		float old = Draw.alpha;
		Draw.alpha = old * in;
		Draw.text(g, s, 1, H + 4, Colors.lerp(acc, 0xFFFFFFFF, 0.35f));
		Draw.alpha = old;
	}
}
