package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Общая основа для всех полосок (здоровье, голод, броня, воздух, опыт, маунт, цель).
 * Стиль, размеры, текст, иконка, «призрачный» след — настраиваются у каждой полоски отдельно.
 */
public abstract class BarModule extends HudModule {
	public enum Style implements Labeled {
		LIQUID("Жидкость"), FLAT("Плоская"), GRADIENT("Градиент"), SEGMENTED("Сегменты"), THIN("Тонкая линия");
		private final String l;
		Style(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum TextMode implements Labeled {
		NONE("Нет"), VALUE("Значение"), VALUE_MAX("Значение / максимум"), PERCENT("Проценты");
		private final String l;
		TextMode(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum TextPos implements Labeled {
		INSIDE("Внутри"), RIGHT("Справа"), LEFT("Слева"), ABOVE("Над полоской");
		private final String l;
		TextPos(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	protected final EnumSetting<Style> style;
	protected final IntSetting barW, barH;
	protected final BoolSetting reverse;
	protected final BoolSetting icon;
	protected final EnumSetting<TextMode> textMode;
	protected final EnumSetting<TextPos> textPos;
	protected final ColorSetting fill, back, textColor;
	protected final BoolSetting ghost;
	protected final ColorSetting ghostColor;
	protected final IntSetting ghostDelay;
	protected final FloatSetting smooth;
	protected final IntSetting segments;
	protected final BoolSetting frame;
	protected final BoolSetting colorByValue;
	protected final IntSetting tickEvery;
	protected final BoolSetting flashOnChange;

	private float shownFrac = -1, ghostFrac = -1, lastValue = -1, ghostHoldUntil, healFlashAt = -99;

	protected BarModule(String id, String title, String description, boolean on, Anchor a, int x, int y,
						Theme.Slot fillSlot, int w, int h, Style st, TextMode tm) {
		super(id, title, description, on, a, x, y);
		style = add(new EnumSetting<>("style", "Стиль полоски", st));
		barW = add(new IntSetting("bar_w", "Длина", w, 10, 400).suffix("px"));
		barH = add(new IntSetting("bar_h", "Толщина", h, 1, 30).suffix("px"));
		reverse = add(new BoolSetting("reverse", "Заполнять справа налево", false));
		frame = add(new BoolSetting("frame", "Фон-панель вокруг", false));
		icon = add(new BoolSetting("icon", "Иконка", true));
		textMode = add(new EnumSetting<>("text", "Текст", tm));
		textPos = add(new EnumSetting<>("text_pos", "Положение текста", TextPos.RIGHT));
		fill = add(new ColorSetting("fill", "Цвет заполнения", fillSlot));
		back = add(new ColorSetting("back", "Цвет фона полоски", 0x66000000));
		textColor = add(new ColorSetting("text_color", "Цвет текста", Theme.Slot.TEXT));
		ghost = add(new BoolSetting("ghost", "След при уменьшении", true)
				.hint("Как в файтингах: потерянная часть сначала остаётся светлой, потом «стекает»."));
		ghostColor = add(new ColorSetting("ghost_color", "Цвет следа", Theme.Slot.GHOST));
		ghostDelay = add(new IntSetting("ghost_delay", "Задержка следа", 12, 0, 60).suffix(" тиков"));
		smooth = add(new FloatSetting("smooth", "Плавность изменения", 0.5f, 0f, 1f, 0.05f).percent());
		segments = add(new IntSetting("segments", "Число сегментов", 10, 2, 40));
		colorByValue = add(new BoolSetting("color_by_value", "Цвет по уровню (красный → свой)", false)
				.hint("Чем меньше значение, тем ближе цвет к «негативному» цвету темы."));
		tickEvery = add(new IntSetting("tick_every", "Деления на полоске каждые", 0, 0, 20).suffix(" ед.")
				.hint("0 — без делений. Например, 2 для здоровья = деление на каждое сердце."));
		flashOnChange = add(new BoolSetting("flash", "Мигнуть при изменении", true));
		textPos.showIf(() -> !textMode.is(TextMode.NONE));
		textColor.showIf(() -> !textMode.is(TextMode.NONE));
		ghostColor.showIf(ghost::on);
		ghostDelay.showIf(ghost::on);
		segments.showIf(() -> style.is(Style.SEGMENTED));
	}

	// -------- что показывает конкретная полоска --------

	protected abstract float value(HudContext ctx);

	protected abstract float max(HudContext ctx);

	/** Значение для превью в редакторе. */
	protected float previewValue(HudContext ctx) {
		return max(ctx) * 0.72f;
	}

	/** Иконка-спрайт (null — без иконки). */
	protected Identifier iconSprite(HudContext ctx) {
		return null;
	}

	/** Итоговый цвет заполнения (можно переопределить, например «мало здоровья»). */
	protected int fillColor(HudContext ctx, float frac) {
		return fill.c();
	}

	/** Дополнительный слой поверх (поглощение, насыщение). Рисуется внутри полоски. */
	protected void overlay(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac) {
	}

	/** Текст справа от числа (например «+4» поглощения). */
	protected String extraText(HudContext ctx) {
		return "";
	}

	protected String format(float v) {
		return Draw.num(v);
	}

	/** Свой текст вместо «значение» / «значение/максимум» (null — стандартный). */
	protected String customText(HudContext ctx, float val, float max, boolean withMax) {
		return null;
	}

	// -------- геометрия --------

	protected int iconSpace() {
		return icon.on() ? 11 : 0;
	}

	protected int textSpace(HudContext ctx) {
		if (textMode.is(TextMode.NONE)) return 0;
		TextPos p = textPos.e();
		if (p == TextPos.LEFT || p == TextPos.RIGHT) return Draw.width(sampleText(ctx)) + 3;
		return 0;
	}

	private String sampleText(HudContext ctx) {
		float m = max(ctx);
		if (textMode.is(TextMode.VALUE) || textMode.is(TextMode.VALUE_MAX)) {
			String c = customText(ctx, m, m, textMode.is(TextMode.VALUE_MAX));
			if (c != null) return c;
		}
		return switch (textMode.e()) {
			case VALUE -> format(m);
			case VALUE_MAX -> format(m) + "/" + format(m);
			case PERCENT -> "100%";
			default -> "";
		} + extraText(ctx);
	}

	protected int barHeightEff() {
		return style.is(Style.THIN) ? Math.min(2, barH.i()) : barH.i();
	}

	protected int rowH() {
		return Math.max(barHeightEff(), (icon.on() || (!textMode.is(TextMode.NONE) && !textPos.is(TextPos.ABOVE) && !textPos.is(TextPos.INSIDE))) ? 9 : barHeightEff());
	}

	protected int aboveSpace() {
		return (!textMode.is(TextMode.NONE) && textPos.is(TextPos.ABOVE)) ? 10 : 0;
	}

	@Override
	public int width(HudContext ctx) {
		return iconSpace() + barW.i() + textSpace(ctx) + (frame.on() ? 6 : 0);
	}

	@Override
	public int height(HudContext ctx) {
		return rowH() + aboveSpace() + (frame.on() ? 6 : 0);
	}

	// -------- логика анимации --------

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		float v = value(ctx);
		if (lastValue >= 0 && Math.abs(v - lastValue) > 0.001f) {
			changed(ctx);
			if (v < lastValue) {
				ghostHoldUntil = ctx.time + ghostDelay.i() / 20f;
				onDecrease(ctx, lastValue - v);
			} else {
				healFlashAt = ctx.time;
			}
		}
		lastValue = v;
	}

	/** Сбросить анимацию (например, при смене цели). */
	protected void resetAnim() {
		shownFrac = -1;
		ghostFrac = -1;
		lastValue = -1;
	}

	/** Запустить задержку «следа» вручную. */
	protected void holdGhost(HudContext ctx) {
		ghostHoldUntil = ctx.time + ghostDelay.i() / 20f;
	}

	/** Хук для эффектов при уменьшении (например, вспышка урона). */
	protected void onDecrease(HudContext ctx, float amount) {
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		float max = Math.max(0.0001f, max(ctx));
		float val = ctx.editing && !isActive(ctx) ? previewValue(ctx) : value(ctx);
		float target = Math.max(0f, Math.min(1f, val / max));

		if (shownFrac < 0) {
			shownFrac = target;
			ghostFrac = target;
		}
		float speed = 4f + (1f - smooth.f()) * 40f;
		shownFrac = smooth.f() <= 0.001f ? target : Anim.approach(shownFrac, target, speed * ctx.animSpeed, ctx.dt);
		if (!ghost.on() || target >= ghostFrac) ghostFrac = Math.max(target, shownFrac);
		else if (ctx.time > ghostHoldUntil) ghostFrac = Anim.approach(ghostFrac, target, 5f * ctx.animSpeed, ctx.dt);

		int ox = frame.on() ? 3 : 0, oy = (frame.on() ? 3 : 0) + aboveSpace();
		if (frame.on()) Draw.panel(g, 0, 0, width(ctx), height(ctx));

		int h = barHeightEff();
		int rh = rowH();
		int bx = ox + iconSpace();
		if (!textMode.is(TextMode.NONE) && textPos.is(TextPos.LEFT)) bx += textSpace(ctx);
		int by = oy + (rh - h) / 2;
		int w = barW.i();

		// иконка
		if (icon.on()) {
			Identifier spr = iconSprite(ctx);
			int iy = oy + (rh - 9) / 2;
			if (spr != null) Draw.sprite(g, spr, ox, iy, 9, 9);
			else Draw.disc(g, ox + 4.5f, iy + 4.5f, 3.5f, fill.c());
		}

		int fc = fillColor(ctx, target);
		if (colorByValue.on()) fc = Colors.lerp(kz.alish.aurorahud.render.Theme.get(kz.alish.aurorahud.render.Theme.Slot.BAD), fc, Math.min(1f, target * 1.6f));
		drawBar(g, ctx, bx, by, w, h, shownFrac, ghostFrac, fc);
		if (tickEvery.i() > 0) {
			float step = tickEvery.i() / max;
			if (step > 0.02f) {
				for (float f = step; f < 0.999f; f += step) {
					int tx = bx + Math.round(w * (reverse.on() ? 1 - f : f));
					Draw.rect(g, tx, by, tx + 1, by + h, 0x55000000);
				}
			}
		}
		if (flashOnChange.on() && ctx.time - lastChange < 0.25f) {
			float k = 1f - (ctx.time - lastChange) / 0.25f;
			Draw.outline(g, bx - 1, by - 1, bx + w + 1, by + h + 1, 0, Colors.withAlpha(0xFFFFFF, Math.round(160 * k)));
		}

		// текст
		if (!textMode.is(TextMode.NONE)) {
			String custom = textMode.is(TextMode.VALUE) || textMode.is(TextMode.VALUE_MAX)
					? customText(ctx, val, max, textMode.is(TextMode.VALUE_MAX)) : null;
			String s = custom != null ? custom : switch (textMode.e()) {
				case VALUE -> format(val);
				case VALUE_MAX -> format(val) + "/" + format(max);
				case PERCENT -> Math.round(target * 100) + "%";
				default -> "";
			} + extraText(ctx);
			int tc = textColor.c();
			int ty = oy + (rh - 8) / 2;
			switch (textPos.e()) {
				case RIGHT -> Draw.text(g, s, bx + w + 3, ty, tc);
				case LEFT -> Draw.textRight(g, s, bx - 3, ty, tc);
				case ABOVE -> Draw.textCentered(g, s, bx + w / 2, oy - 10, tc);
				case INSIDE -> {
					if (h >= 8) Draw.textCentered(g, s, bx + w / 2, by + (h - 8) / 2 + 1, tc);
					else Draw.textCentered(g, s, bx + w / 2, by - 9, tc);
				}
			}
		}
	}

	protected void drawBar(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac, float ghostF, int color) {
		int bg = back.c();
		Style st = style.e();
		if (st == Style.LIQUID && kz.alish.aurorahud.perf.PerfFx.eco()) st = Style.GRADIENT;
		int r = st == Style.THIN ? 0 : Math.min(Draw.radius, h / 2);
		Draw.round(g, x, y, x + w, y + h, r, bg);

		int fw = Math.round(w * frac);
		int gw = Math.round(w * ghostF);
		boolean rev = reverse.on();

		// след
		if (gw > fw) {
			int gx1 = rev ? x + w - gw : x + fw, gx2 = rev ? x + w - fw : x + gw;
			Draw.rect(g, gx1, y, gx2, y + h, ghostColor.c());
		}

		// вспышка лечения
		float heal = ctx.time - healFlashAt;
		int c = heal < 0.35f ? Colors.lerp(Colors.shade(color, 0.6f), color, heal / 0.35f) : color;

		switch (st) {
			case FLAT, THIN -> fillRect(g, x, y, w, h, fw, rev, c);
			case GRADIENT -> {
				int x1 = rev ? x + w - fw : x, x2 = rev ? x + w : x + fw;
				Draw.gradientV(g, x1, y, x2, y + h, Colors.shade(c, 0.25f), Colors.shade(c, -0.3f));
			}
			case SEGMENTED -> {
				int n = segments.i();
				float segW = (w - (n - 1)) / (float) n;
				for (int i = 0; i < n; i++) {
					int sx1 = x + Math.round(i * (segW + 1)), sx2 = x + Math.round(i * (segW + 1) + segW);
					float segStart = i / (float) n, segEnd = (i + 1) / (float) n;
					float part = Math.max(0, Math.min(1, (frac - segStart) / (segEnd - segStart)));
					if (rev) {
						int t1 = x + w - (sx2 - x), t2 = x + w - (sx1 - x);
						sx1 = t1;
						sx2 = t2;
					}
					Draw.rect(g, sx1, y, sx2, y + h, Colors.withAlpha(0x000000, 70));
					if (part > 0) {
						int pw = Math.round((sx2 - sx1) * part);
						if (rev) Draw.rect(g, sx2 - pw, y, sx2, y + h, c);
						else Draw.rect(g, sx1, y, sx1 + pw, y + h, c);
					}
				}
			}
			case LIQUID -> drawLiquid(g, ctx, x, y, w, h, frac, rev, c);
		}

		overlay(g, ctx, x, y, w, h, frac);
	}

	private void fillRect(GuiGraphicsExtractor g, int x, int y, int w, int h, int fw, boolean rev, int c) {
		if (rev) Draw.rect(g, x + w - fw, y, x + w, y + h, c);
		else Draw.rect(g, x, y, x + fw, y + h, c);
	}

	private void drawLiquid(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac, boolean rev, int c) {
		float base = w * frac;
		if (base <= 0.01f) return;
		int light = Colors.shade(c, 0.35f), dark = Colors.shade(c, -0.25f);
		float amp = frac >= 0.999f ? 0 : Math.min(2.5f, h * 0.35f);
		for (int row = 0; row < h; row++) {
			float wave = amp * (float) Math.sin(ctx.time * 3.2f + row * 0.9f) + amp * 0.5f * (float) Math.sin(ctx.time * 5.1f - row * 1.7f);
			int len = Math.max(0, Math.min(w, Math.round(base + wave)));
			float t = h <= 1 ? 0 : row / (float) (h - 1);
			int rc = Colors.lerp(light, dark, t);
			if (rev) Draw.rect(g, x + w - len, y + row, x + w, y + row + 1, rc);
			else Draw.rect(g, x, y + row, x + len, y + row + 1, rc);
		}
		// блик сверху
		if (h >= 4) {
			int hl = Math.max(0, Math.round(base) - 2);
			if (rev) Draw.rect(g, x + w - hl, y + 1, x + w - 1, y + 2, Colors.withAlpha(0xFFFFFF, 70));
			else Draw.rect(g, x + 1, y + 1, x + hl, y + 2, Colors.withAlpha(0xFFFFFF, 70));
		}
		// пузырьки
		if (h >= 6 && base > 6) {
			for (int i = 0; i < 3; i++) {
				float phase = (ctx.time * (0.6f + i * 0.23f) + i * 0.37f) % 1f;
				int bxp = (int) ((i * 0.31f + 0.15f) * base);
				int byp = y + h - 2 - Math.round(phase * (h - 3));
				int px = rev ? x + w - 1 - bxp : x + bxp;
				Draw.rect(g, px, byp, px + 1, byp + 1, Colors.withAlpha(0xFFFFFF, Math.round(90 * (1 - phase))));
			}
		}
	}
}
