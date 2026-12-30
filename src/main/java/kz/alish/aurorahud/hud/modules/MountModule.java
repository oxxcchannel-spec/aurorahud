package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public class MountModule extends BarModule {
	final BoolSetting jump = add(new BoolSetting("jump", "Сила прыжка", true));
	final ColorSetting jumpColor = add(new ColorSetting("jump_color", "Цвет прыжка", Theme.Slot.ACCENT));

	public MountModule() {
		super("mount", "Лошадь и верблюд", "Здоровье того, на ком едешь, и сила прыжка.",
				true, Anchor.BOTTOM_CENTER, 61, -60, Theme.Slot.HEALTH, 80, 6, Style.LIQUID, TextMode.VALUE);
		replaces(VanillaHudElements.MOUNT_HEALTH);
		reverse.set(true);
		jumpColor.showIf(jump::on);
	}

	private LivingEntity mount(HudContext ctx) {
		Entity v = ctx.player.getVehicle();
		return v instanceof LivingEntity le ? le : null;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return mount(ctx) != null;
	}

	@Override
	protected float value(HudContext ctx) {
		LivingEntity m = mount(ctx);
		return m == null ? 0 : m.getHealth();
	}

	@Override
	protected float max(HudContext ctx) {
		LivingEntity m = mount(ctx);
		return m == null ? 30 : m.getMaxHealth();
	}

	@Override
	protected Identifier iconSprite(HudContext ctx) {
		return Identifier.withDefaultNamespace("hud/heart/vehicle_full");
	}

	@Override
	public int height(HudContext ctx) {
		return super.height(ctx) + (jump.on() ? 4 : 0);
	}

	@Override
	protected void overlay(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac) {
		if (!jump.on()) return;
		float j = ctx.editing && !isActive(ctx) ? 0.6f : (ctx.player.jumpableVehicle() != null ? ctx.player.getJumpRidingScale() : 0);
		int jy = y + h + 2;
		Draw.rect(g, x, jy, x + w, jy + 2, 0x55000000);
		if (j > 0) {
			int c = j > 0.9f ? Colors.lerp(jumpColor.c(), 0xFFFFFFFF, 0.5f + 0.5f * (float) Math.sin(ctx.time * 20)) : jumpColor.c();
			Draw.rect(g, x, jy, x + Math.round(w * j), jy + 2, c);
		}
	}
}
