package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.map.MapDraw;
import kz.alish.aurorahud.map.Route;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Стрелка к выбранной метке: куда повернуть, сколько осталось и примерное время. */
public class RouteModule extends HudModule {
	final BoolSetting eta = add(new BoolSetting("eta", "Сколько ещё идти", true));
	private double speed, lastX, lastZ;

	public RouteModule() {
		super("route", "Путь до метки", "Выбери цель на карте (Y): клик по метке → «Вести сюда» или ПКМ по любому месту.",
				true, Anchor.TOP_CENTER, 0, 34);
	}

	private String name() {
		var g = Route.goal();
		return g == null ? "База" : Draw.fit(g.portal() ? "Портал → " + g.name() : g.name(), 110);
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		double d = Math.hypot(ctx.player.getX() - lastX, ctx.player.getZ() - lastZ) * 20;
		lastX = ctx.player.getX();
		lastZ = ctx.player.getZ();
		if (d < 200) speed = speed * 0.95 + d * 0.05;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return Route.goal() != null;
	}

	@Override
	public int width(HudContext ctx) {
		return Math.max(84, Draw.width(name()) + 32);
	}

	@Override
	public int height(HudContext ctx) {
		return 25;
	}

	@Override
	public void render(GuiGraphics g, HudContext ctx) {
		var goal = Route.goal();
		if (goal == null && !ctx.editing) return;
		int w = width(ctx), col = goal == null ? Theme.get(Theme.Slot.ACCENT) : goal.color();
		double dx = goal == null ? 200 : goal.x() - ctx.player.getX(), dz = goal == null ? -100 : goal.z() - ctx.player.getZ();
		Draw.panel(g, 0, 0, w, 25);
		float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
		MapDraw.arrow(g, 13, 12.5f, bearing - ctx.player.getYRot(), 6, col, 0xB0000000);
		Draw.text(g, name(), 26, 4, Theme.get(Theme.Slot.TEXT));
		double dist = Math.hypot(dx, dz);
		String s = dist >= 1000 ? Draw.num((float) (dist / 1000)) + " км" : Math.round(dist) + " м";
		if (goal != null && !goal.portal() && Math.abs(goal.y() - ctx.player.getY()) >= 6) {
			long dy = Math.round(goal.y() - ctx.player.getY());
			s += dy > 0 ? "  ↑" + dy : "  ↓" + -dy;
		}
		if (eta.on() && speed > 1.5) {
			long sec = Math.round(dist / speed);
			s += "  ·  " + (sec >= 60 ? sec / 60 + " мин" : sec + " с");
		}
		Draw.textScaled(g, s, 26, 15, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), false);
	}
}
