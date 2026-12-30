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

/** Счётчик комбо: попадания подряд без большой паузы — «×7 КОМБО» с тряской. */
public class ComboModule extends HudModule {
	final FloatSetting window = add(new FloatSetting("window", "Окно между ударами", 2.5f, 0.5f, 6f, 0.25f).suffix(" сек"));
	final IntSetting minShow = add(new IntSetting("min_show", "Показывать с", 2, 1, 10).suffix(" ударов"));
	final BoolSetting shake = add(new BoolSetting("shake", "Тряска при ударе", true));
	final BoolSetting damageSum = add(new BoolSetting("damage_sum", "Сумма урона за комбо", true));
	final ColorSetting color = add(new ColorSetting("color", "Цвет", Theme.Slot.WARN));

	private static int combo;
	private static float lastHit = -99, sum;
	private static ComboModule instance;

	public ComboModule() {
		super("combo", "Комбо", "Удары подряд: счётчик с тряской и суммой урона.",
				true, Anchor.CENTER, 60, 20);
		instance = this;
	}

	/** Вызывается модулем цели при попадании. */
	public static void hit(HudContext ctx, float dmg) {
		if (instance == null) return;
		if (ctx.time - lastHit > instance.window.f()) {
			combo = 0;
			sum = 0;
		}
		combo++;
		sum += dmg;
		lastHit = ctx.time;
	}

	@Override
	public int width(HudContext ctx) {
		return 70;
	}

	@Override
	public int height(HudContext ctx) {
		return 28;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return combo >= minShow.i() && ctx.time - lastHit < window.f();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int n = ctx.editing && !isActive(ctx) ? 7 : combo;
		float s = ctx.editing && !isActive(ctx) ? 14.5f : sum;
		float age = ctx.editing ? 1 : ctx.time - lastHit;
		float dx = 0, dy = 0;
		if (shake.on() && age < 0.2f) {
			float k = (0.2f - age) * 10;
			dx = (float) Math.sin(ctx.time * 90) * 1.5f * k;
			dy = (float) Math.cos(ctx.time * 77) * 1.5f * k;
		}
		float pop = age < 0.15f ? 1.35f - age / 0.15f * 0.35f : 1f;
		int c = color.c();
		if (n >= 10) c = Colors.lerp(c, Theme.get(Theme.Slot.BAD), Math.min(1f, (n - 10) / 10f));
		Draw.textScaled(g, "×" + n, 2 + dx, 2 + dy, 2f * pop, c, false);
		Draw.textScaled(g, "КОМБО", 2 + Draw.width("×" + n) * 2f * pop + 4, 4, 0.8f, Theme.get(Theme.Slot.TEXT), false);
		if (damageSum.on()) Draw.textScaled(g, Draw.num(s) + " урона", 2, 21, 0.7f, Theme.get(Theme.Slot.TEXT_DIM), false);
		// полоска оставшегося окна
		float left = Math.max(0, 1 - age / window.f());
		Draw.rect(g, 2, 27, 2 + Math.round(60 * left), 28, Colors.withAlpha(c, 180));
	}
}
