package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;

public class FoodModule extends BarModule {
	final BoolSetting shanks = add(new BoolSetting("shanks_units", "Считать в окорочках, как в игре", true)
			.hint("10 окорочков вместо 20 очков сытости, с половинками."));
	final BoolSetting saturation = add(new BoolSetting("saturation", "Показывать насыщение", true)
			.hint("Скрытый запас сытости — тратится раньше, чем видимая еда."));
	final ColorSetting satColor = add(new ColorSetting("sat_color", "Цвет насыщения", Theme.Slot.SATURATION));
	final BoolSetting hungerTint = add(new BoolSetting("hunger_tint", "Цвет от эффекта голода", true));

	public FoodModule() {
		super("food", "Голод", "Сытость и насыщение в одной полоске.",
				true, Anchor.BOTTOM_CENTER, 61, -38, Theme.Slot.FOOD, 80, 7, Style.LIQUID, TextMode.VALUE);
		replaces(VanillaHudElements.FOOD_BAR);
		reverse.set(true);
		satColor.showIf(saturation::on);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.survivalLike() && !ctx.player.isSpectator();
	}

	@Override
	protected float value(HudContext ctx) {
		return ctx.player.getFoodData().getFoodLevel();
	}

	@Override
	protected float max(HudContext ctx) {
		return 20;
	}

	@Override
	protected String format(float v) {
		return shanks.on() ? kz.alish.aurorahud.render.Draw.num(v / 2f) : kz.alish.aurorahud.render.Draw.num(v);
	}

	@Override
	protected Identifier iconSprite(HudContext ctx) {
		if (hungerTint.on() && ctx.player.hasEffect(MobEffects.HUNGER)) return Identifier.withDefaultNamespace("hud/food_full_hunger");
		return Identifier.withDefaultNamespace("hud/food_full");
	}

	@Override
	protected int fillColor(HudContext ctx, float frac) {
		if (hungerTint.on() && ctx.player.hasEffect(MobEffects.HUNGER)) return 0xFF6B8E23;
		return fill.c();
	}

	@Override
	protected void overlay(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac) {
		if (!saturation.on()) return;
		float sat = ctx.editing && !isActive(ctx) ? 9 : ctx.player.getFoodData().getSaturationLevel();
		if (sat <= 0) return;
		int sw = Math.round(w * Math.min(1f, sat / 20f));
		int sh = Math.max(1, h / 3);
		if (reverse.on()) Draw.rect(g, x + w - sw, y + h - sh, x + w, y + h, satColor.c());
		else Draw.rect(g, x, y + h - sh, x + sw, y + h, satColor.c());
	}
}
