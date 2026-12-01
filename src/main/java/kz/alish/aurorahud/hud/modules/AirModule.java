package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public class AirModule extends BarModule {
	public AirModule() {
		super("air", "Воздух", "Запас воздуха под водой. Появляется только когда нужен.",
				true, Anchor.BOTTOM_CENTER, 64, -48, Theme.Slot.AIR, 80, 4, Style.SEGMENTED, TextMode.VALUE);
		replaces(VanillaHudElements.AIR_BAR);
		reverse.set(true);
		segments.set(10);
		textPos.set(TextPos.RIGHT);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (!ctx.survivalLike() || ctx.player.isSpectator()) return false;
		return ctx.player.getAirSupply() < ctx.player.getMaxAirSupply() || ctx.player.isUnderWater();
	}

	@Override
	protected float value(HudContext ctx) {
		return Math.max(0, ctx.player.getAirSupply()) / 20f;
	}

	@Override
	protected float max(HudContext ctx) {
		return ctx.player.getMaxAirSupply() / 20f;
	}

	@Override
	protected String format(float v) {
		return Math.round(v) + "с";
	}

	@Override
	protected int fillColor(HudContext ctx, float frac) {
		if (frac < 0.25f && !ctx.editing) {
			float p = 0.5f + 0.5f * (float) Math.sin(ctx.time * 10);
			return Colors.lerp(fill.c(), Theme.get(Theme.Slot.BAD), p);
		}
		return fill.c();
	}

	@Override
	protected Identifier iconSprite(HudContext ctx) {
		return Identifier.withDefaultNamespace("hud/air");
	}
}
