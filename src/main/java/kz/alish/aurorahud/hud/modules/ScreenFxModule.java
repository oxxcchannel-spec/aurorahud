package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Эффекты на весь экран: виньетка при малом HP, вспышка урона, иней при замерзании, жар при горении. */
public class ScreenFxModule extends HudModule {
	final BoolSetting lowHp = add(new BoolSetting("low_hp", "Пульс по краям при малом HP", true));
	final IntSetting lowHpBelow = add(new IntSetting("low_hp_below", "Порог малого HP", 30, 5, 80).suffix("%"));
	final ColorSetting lowHpColor = add(new ColorSetting("low_hp_color", "Цвет пульса", Theme.Slot.HEALTH_LOW));
	final BoolSetting flash = add(new BoolSetting("flash", "Вспышка при уроне", true));
	final ColorSetting flashColor = add(new ColorSetting("flash_color", "Цвет вспышки", Theme.Slot.BAD));
	final BoolSetting frost = add(new BoolSetting("frost", "Иней при замерзании", true));
	final BoolSetting fire = add(new BoolSetting("fire", "Жар по краям при горении", true));
	final FloatSetting intensity = add(new FloatSetting("intensity", "Сила эффектов", 0.7f, 0.1f, 1f, 0.05f).percent());
	final IntSetting thickness = add(new IntSetting("thickness", "Ширина краёв", 18, 5, 40).suffix("% экрана"));

	private static float flashAt = -99, flashStrength;

	public ScreenFxModule() {
		super("screen_fx", "Эффекты на экране", "Пульс при малом здоровье, вспышка урона, иней, жар.",
				true, Anchor.TOP_LEFT, 0, 0);
		lowHpBelow.showIf(lowHp::on);
		lowHpColor.showIf(lowHp::on);
		flashColor.showIf(flash::on);
		// позиция и масштаб для полноэкранного модуля не нужны
		scale.hidden = true;
		anchor.hidden = true;
		offX.hidden = true;
		offY.hidden = true;
	}

	public static void damageFlash(HudContext ctx, float frac) {
		flashAt = ctx.time;
		flashStrength = Math.min(1f, 0.35f + frac * 2f);
	}

	@Override
	public boolean positionable() {
		return false;
	}

	@Override
	public int width(HudContext ctx) {
		return ctx.screenW;
	}

	@Override
	public int height(HudContext ctx) {
		return ctx.screenH;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.survivalLike() && !ctx.player.isSpectator();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		if (ctx.editing) return;
		int w = ctx.screenW, h = ctx.screenH;
		float k = intensity.f();
		float hpFrac = ctx.player.getHealth() / Math.max(1f, ctx.player.getMaxHealth());

		if (lowHp.on() && hpFrac * 100 < lowHpBelow.i() && ctx.player.isAlive()) {
			float depth = 1f - hpFrac * 100 / lowHpBelow.i();
			float beat = (ctx.time * 1.4f) % 1f;
			float pulse = beat < 0.12f ? beat / 0.12f : beat < 0.24f ? 1 - (beat - 0.12f) / 0.12f
					: beat < 0.36f ? (beat - 0.24f) / 0.12f * 0.7f : beat < 0.5f ? 0.7f * (1 - (beat - 0.36f) / 0.14f) : 0;
			float a = k * (0.25f + 0.45f * depth) * (0.55f + 0.45f * pulse);
			vignette(g, w, h, Colors.mulAlpha(lowHpColor.c(), a), 1f + 0.3f * pulse);
		}
		float fa = ctx.time - flashAt;
		if (flash.on() && fa < 0.45f) {
			float a = k * flashStrength * (1 - fa / 0.45f);
			vignette(g, w, h, Colors.mulAlpha(flashColor.c(), a), 1.2f);
		}
		if (frost.on()) {
			float fr = ctx.player.getPercentFrozen();
			if (fr > 0) {
				vignette(g, w, h, Colors.mulAlpha(0xFFCFF4FF, k * fr * 0.8f), 0.8f + fr * 0.6f);
				// «кристаллики» по краям
				int n = Math.round(40 * fr);
				for (int i = 0; i < n; i++) {
					float rx = hash(i * 3 + 1), ry = hash(i * 7 + 2);
					boolean side = hash(i * 11 + 5) > 0.5f;
					int x = side ? Math.round(rx < 0.5f ? rx * w * 0.12f : w - (rx - 0.5f) * w * 0.12f) : Math.round(rx * w);
					int y = side ? Math.round(ry * h) : Math.round(ry < 0.5f ? ry * h * 0.12f : h - (ry - 0.5f) * h * 0.12f);
					int s = 1 + Math.round(hash(i * 13 + 3) * 2);
					Draw.rect(g, x, y, x + s, y + s, Colors.mulAlpha(0xFFFFFFFF, k * fr * 0.7f));
				}
			}
		}
		if (fire.on() && ctx.player.isOnFire() && !ctx.player.fireImmune()) {
			float flick = 0.75f + 0.25f * (float) Math.sin(ctx.time * 13) * (float) Math.sin(ctx.time * 7.3f);
			int c = Colors.mulAlpha(0xFFFF7A1A, k * 0.45f * flick);
			int band = Math.round(h * thickness.i() / 100f);
			Draw.gradientV(g, 0, h - band, w, h, Colors.withAlpha(c, 0), c);
		}
	}

	private static float hash(int n) {
		n = (n << 13) ^ n;
		return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
	}

	/** Виньетка из градиентов по четырём краям. */
	private void vignette(GuiGraphicsExtractor g, int w, int h, int c, float sizeMul) {
		int band = Math.round(Math.min(w, h) * thickness.i() / 100f * sizeMul);
		if (band <= 0) return;
		int clear = Colors.withAlpha(c, 0);
		Draw.gradientV(g, 0, 0, w, band, c, clear);
		Draw.gradientV(g, 0, h - band, w, h, clear, c);
		// боковые края — полосками по 2px
		for (int i = 0; i < band; i += 2) {
			float t = 1f - i / (float) band;
			int cc = Colors.mulAlpha(c, t * t);
			Draw.rect(g, i, 0, i + 2, h, cc);
			Draw.rect(g, w - i - 2, 0, w - i, h, cc);
		}
	}
}
