package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class XpModule extends BarModule {
	final BoolSetting sparks = add(new BoolSetting("sparks", "Искры на полоске", true));
	final BoolSetting levelBurst = add(new BoolSetting("level_burst", "Вспышка при новом уровне", true));

	private int lastLevel = -1;
	private float levelUpAt = -99;

	public XpModule() {
		super("xp", "Опыт", "Полоска опыта с уровнем. Заменяет нижнюю ванильную полосу (опыт/локатор).",
				true, Anchor.BOTTOM_CENTER, 0, -32, Theme.Slot.XP, 182, 3, Style.FLAT, TextMode.VALUE);
		replaces(VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL);
		hideVanilla.hint = "Ванильная нижняя полоса — это ещё и локатор игроков и прыжок лошади (прыжок есть в модуле «Маунт»).";
		icon.set(false);
		ghost.set(false);
		textPos.set(TextPos.ABOVE);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.survivalLike() && !ctx.player.isSpectator();
	}

	@Override
	protected float value(HudContext ctx) {
		return ctx.player.experienceProgress;
	}

	@Override
	protected float max(HudContext ctx) {
		return 1;
	}

	@Override
	protected String customText(HudContext ctx, float val, float max, boolean withMax) {
		int lvl = ctx.editing && !isActive(ctx) ? 27 : ctx.player.experienceLevel;
		if (withMax) return lvl + " · " + Math.round(val / Math.max(0.0001f, max) * 100) + "%";
		return Integer.toString(lvl);
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		super.tick(mc, ctx);
		int lvl = ctx.player.experienceLevel;
		if (lastLevel >= 0 && lvl > lastLevel) levelUpAt = ctx.time;
		lastLevel = lvl;
	}

	@Override
	protected void overlay(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac) {
		int fw = Math.round(w * frac);
		if (sparks.on() && fw > 4 && !kz.alish.aurorahud.perf.PerfFx.eco()) {
			for (int i = 0; i < 5; i++) {
				float ph = (ctx.time * (0.25f + i * 0.07f) + i * 0.21f) % 1f;
				int sx = x + Math.round(ph * fw);
				if (reverse.on()) sx = x + w - Math.round(ph * fw);
				int a = Math.round(200 * (float) Math.sin(ph * Math.PI));
				Draw.rect(g, sx, y - 1, sx + 1, y + h + 1, Colors.withAlpha(0xFFFFFF, a));
			}
		}
		float age = ctx.time - levelUpAt;
		if (levelBurst.on() && age < 1.2f) {
			float k = age / 1.2f;
			int a = Math.round(220 * (1 - k));
			int c = Colors.withAlpha(Colors.shade(fill.c(), 0.5f), a);
			int grow = Math.round(k * 6);
			Draw.outline(g, x - grow, y - grow, x + w + grow, y + h + grow, 0, c);
			Draw.rect(g, x, y, x + w, y + h, Colors.withAlpha(0xFFFFFF, Math.round(120 * (1 - k))));
		}
	}

	@Override
	protected int fillColor(HudContext ctx, float frac) {
		float age = ctx.time - levelUpAt;
		if (age < 0.6f) return Colors.lerp(Theme.get(Theme.Slot.WARN), fill.c(), age / 0.6f);
		return fill.c();
	}
}
