package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.map.MapDraw;
import kz.alish.aurorahud.map.MapScanner;
import kz.alish.aurorahud.map.MapStorage;
import kz.alish.aurorahud.map.Waypoint;
import kz.alish.aurorahud.map.Waypoints;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/** Миникарта: рисует записанную карту мира вокруг игрока, метки, точку смерти, других игроков. */
public class MinimapModule extends HudModule {
	final IntSetting size = add(new IntSetting("size", "Размер", 96, 48, 220).suffix("px"));
	final FloatSetting zoom = add(new FloatSetting("zoom", "Приближение", 1f, 0.25f, 4f, 0.25f).suffix(" px/блок"));
	final BoolSetting rotate = add(new BoolSetting("rotate", "Поворачивать карту за игроком", false)
			.hint("Выкл — север всегда сверху, стрелка крутится. Вкл — карта крутится, стрелка смотрит вверх."));
	final BoolSetting coords = add(new BoolSetting("coords", "Координаты под картой", true));
	final BoolSetting north = add(new BoolSetting("north", "Буква «С» (север)", true));
	final BoolSetting waypoints = add(new BoolSetting("waypoints", "Метки", true));
	final BoolSetting waypointNames = add(new BoolSetting("waypoint_names", "Названия меток", false));
	final BoolSetting frame = add(new BoolSetting("frame", "Рамка", true));
	final ColorSetting arrowColor = add(new ColorSetting("arrow_color", "Цвет стрелки", 0xFFFFFFFF));
	final ColorSetting background = add(new ColorSetting("background", "Фон неисследованного", 0xCC0E0A16));

	public MinimapModule() {
		super("minimap", "Миникарта", "Карта вокруг тебя с метками и точкой смерти. Полная карта — клавиша Y.",
				true, Anchor.TOP_RIGHT, -4, 4);
	}

	@Override
	public int width(HudContext ctx) {
		return size.i();
	}

	@Override
	public int height(HudContext ctx) {
		return size.i() + (coords.on() ? 11 : 0);
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int s = size.i();
		Player p = ctx.player;
		double px = p.getX(), pz = p.getZ();
		float sc = zoom.f();
		float c = s / 2f;
		float yaw = p.getYRot();

		Draw.rect(g, 0, 0, s, s, background.c());
		g.enableScissor(0, 0, s, s);
		g.pose().pushMatrix();
		if (rotate.on()) {
			g.pose().translate(c, c);
			g.pose().rotate((float) Math.toRadians(180 - yaw));
			g.pose().translate(-c, -c);
		}
		// с запасом по краям, чтобы при повороте не было пустых углов
		int pad = rotate.on() ? s / 2 : 0;
		boolean web = MapScanner.settings != null && MapScanner.settings.webMini.on() && kz.alish.aurorahud.map.MapDepth.current() == kz.alish.aurorahud.map.MapDepth.SURFACE
				&& kz.alish.aurorahud.map.WebMap.available(kz.alish.aurorahud.map.MapWorlds.live(), MapStorage.get().dimension());
		if (web) {
			kz.alish.aurorahud.map.WebMap.touch(false);
			kz.alish.aurorahud.map.WebMap.tiles(g, c, c, px, pz, sc, -pad, -pad, s + pad, s + pad);
		}
		MapDraw.tiles(g, kz.alish.aurorahud.map.MapDepth.current(), c, c, px, pz, sc, -pad, -pad, s + pad, s + pad, true, 2);

		String dim = MapStorage.get().dimension();
		if (web && MapScanner.settings.webZones.on()) kz.alish.aurorahud.map.WebMap.zones(g, c, c, px, pz, sc, -pad, -pad, s + pad, s + pad, false);
		if (dim != null && MapScanner.settings != null && MapScanner.settings.zones.on()) {
			for (kz.alish.aurorahud.map.Zone z : kz.alish.aurorahud.map.Zones.get().inDimension(dim)) {
				MapDraw.zone(g, z, c, c, px, pz, sc, MapScanner.settings.zoneNames.on(), 0.7f);
			}
		}
		kz.alish.aurorahud.map.Trail.draw(g, c, c, px, pz, sc, kz.alish.aurorahud.map.MapDepth.current(), -pad, -pad, s + pad, s + pad);
		var goal = kz.alish.aurorahud.map.Route.goal();
		if (goal != null) kz.alish.aurorahud.map.Route.line(g, c, c, c + (float) ((goal.x() - px) * sc), c + (float) ((goal.z() - pz) * sc), goal.color(), s);
		if (waypoints.on() && dim != null) {
			for (Waypoint w : Waypoints.get().inDimension(dim)) {
				float mx = c + (float) ((w.x + 0.5 - px) * sc), mz = c + (float) ((w.z + 0.5 - pz) * sc);
				// метки за краем прижимаются к краю
				float ex = Math.max(3, Math.min(s - 3, mx)), ez = Math.max(3, Math.min(s - 3, mz));
				if (!rotate.on()) {
					mx = ex;
					mz = ez;
				}
				MapDraw.badge(g, mx, mz, w.color, w.icon(), w.name, waypointNames.on(), 0.75f);
			}
		}
		if (MapScanner.settings != null && MapScanner.settings.deathMarker.on()) {
			Optional<GlobalPos> d = p.getLastDeathLocation();
			if (d.isPresent() && d.get().dimension().equals(p.level().dimension())) {
				BlockPos bp = d.get().pos();
				float mx = c + (float) ((bp.getX() + 0.5 - px) * sc), mz = c + (float) ((bp.getZ() + 0.5 - pz) * sc);
				if (!rotate.on()) {
					mx = Math.max(3, Math.min(s - 3, mx));
					mz = Math.max(3, Math.min(s - 3, mz));
				}
				Draw.textScaled(g, "☠", mx, mz - 3, 0.8f, Theme.get(Theme.Slot.WARN), true);
			}
		}
		kz.alish.aurorahud.map.MapRadar.draw(g, c, c, px, pz, sc, -pad, -pad, s + pad, s + pad, false, -1, -1);
		g.pose().popMatrix();
		g.disableScissor();

		// стрелка игрока
		float arrowAngle = rotate.on() ? 0 : yaw + 180;
		MapDraw.arrow(g, c, c, arrowAngle, 4, arrowColor.c(), 0xC0000000);

		if (north.on()) {
			float nx = c, ny = 6;
			if (rotate.on()) {
				double a = Math.toRadians(180 - yaw);
				nx = c + (float) (Math.sin(a) * (c - 6));
				ny = c - (float) (Math.cos(a) * (c - 6));
			}
			Draw.textScaled(g, "С", nx, ny - 3, 0.75f, Theme.get(Theme.Slot.BAD), true);
		}
		if (frame.on()) {
			Draw.outline(g, -1, -1, s + 1, s + 1, 0, Theme.get(Theme.Slot.BORDER));
			Draw.outline(g, -2, -2, s + 2, s + 2, 0, Colors.withAlpha(0x000000, 90));
		}
		int layer = kz.alish.aurorahud.map.MapDepth.current();
		if (layer != kz.alish.aurorahud.map.MapDepth.SURFACE) {
			String t = kz.alish.aurorahud.map.MapDepth.label(layer, dim);
			int tw = Math.round(Draw.width(t) * 0.65f);
			Draw.rect(g, 0, s - 8, tw + 5, s, 0xB0000000);
			Draw.textScaled(g, t, 2, s - 6, 0.65f, Theme.get(Theme.Slot.TEXT), false);
		}
		if (coords.on()) {
			String t = p.getBlockX() + ", " + p.getBlockY() + ", " + p.getBlockZ();
			Draw.textCentered(g, t, s / 2, s + 2, Theme.get(Theme.Slot.TEXT));
		}
	}
}
