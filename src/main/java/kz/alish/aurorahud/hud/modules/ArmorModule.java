package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public class ArmorModule extends BarModule {
	final BoolSetting hideZero = add(new BoolSetting("hide_zero", "Прятать без брони", true));
	final BoolSetting toughness = add(new BoolSetting("toughness", "Показывать прочность брони (toughness)", true));

	public ArmorModule() {
		super("armor", "Броня", "Очки брони и её прочность.",
				true, Anchor.BOTTOM_CENTER, -54, -48, Theme.Slot.ARMOR, 80, 4, Style.SEGMENTED, TextMode.NONE);
		replaces(VanillaHudElements.ARMOR_BAR);
		segments.set(10);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (!ctx.survivalLike() || ctx.player.isSpectator()) return false;
		return !hideZero.on() || ctx.player.getArmorValue() > 0;
	}

	@Override
	protected float value(HudContext ctx) {
		return ctx.player.getArmorValue();
	}

	@Override
	protected float max(HudContext ctx) {
		return Math.max(20, ctx.player.getArmorValue());
	}

	@Override
	protected float previewValue(HudContext ctx) {
		return 14;
	}

	@Override
	protected Identifier iconSprite(HudContext ctx) {
		return Identifier.withDefaultNamespace("hud/armor_full");
	}

	@Override
	protected String extraText(HudContext ctx) {
		if (!toughness.on()) return "";
		double t = ctx.player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
		return t > 0 ? " ◆" + Draw.num((float) t) : "";
	}
}
