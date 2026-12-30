package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.util.Mth;

import java.util.Optional;

/** Лента-компас в стиле Skyrim: стороны света, градусы, метка точки смерти. */
public class CompassModule extends HudModule {
	final IntSetting w = add(new IntSetting("w", "Ширина", 220, 60, 500).suffix("px"));
	final IntSetting fov = add(new IntSetting("fov", "Обзор ленты", 180, 60, 360).suffix("°"));
	final BoolSetting panel = add(new BoolSetting("panel", "Фон", true));
	final BoolSetting ticks = add(new BoolSetting("ticks", "Деления каждые 15°", true));
	final BoolSetting degrees = add(new BoolSetting("degrees", "Градус под центром", true));
	final BoolSetting intercardinal = add(new BoolSetting("intercardinal", "Промежуточные (СВ, ЮЗ…)", true));
	final BoolSetting english = add(new BoolSetting("english", "Буквы N/E/S/W вместо С/В/Ю/З", false));
	final BoolSetting waypoints = add(new BoolSetting("waypoints", "Метки карты", true));
	final BoolSetting death = add(new BoolSetting("death", "Метка последней смерти", true));
	final ColorSetting textColor = add(new ColorSetting("text_color", "Цвет букв", Theme.Slot.TEXT));
	final ColorSetting northColor = add(new ColorSetting("north_color", "Цвет севера", Theme.Slot.BAD));
	final ColorSetting markerColor = add(new ColorSetting("marker_color", "Цвет центральной метки", Theme.Slot.ACCENT));
	final ColorSetting deathColor = add(new ColorSetting("death_color", "Цвет метки смерти", Theme.Slot.WARN));

	public CompassModule() {
		super("compass", "Компас", "Лента сторон света вверху экрана с меткой точки смерти.",
				true, Anchor.TOP_CENTER, 0, 4);
		deathColor.showIf(death::on);
	}

	@Override
	public int width(HudContext ctx) {
		return w.i();
	}

	@Override
	public int height(HudContext ctx) {
		return 16 + (degrees.on() ? 9 : 0);
	}

	/** Угол yaw (0 = юг, 90 = запад, 180 = север, 270 = восток) → x на ленте, или NaN, если вне обзора. */
	private float xFor(float bearing, float yaw) {
		float d = Mth.wrapDegrees(bearing - yaw);
		float half = fov.i() / 2f;
		if (Math.abs(d) > half) return Float.NaN;
		return w.i() / 2f + d / fov.i() * w.i();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int width = w.i(), h = 16;
		float yaw = ctx.player.getYRot();
		if (panel.on()) Draw.panel(g, 0, 0, width, h);

		g.enableScissor(0, 0, width, h);
		if (ticks.on()) {
			for (int a = 0; a < 360; a += 15) {
				float x = xFor(a, yaw);
				if (Float.isNaN(x)) continue;
				float edge = 1f - Math.abs(x - width / 2f) / (width / 2f);
				int c = Colors.mulAlpha(Theme.get(Theme.Slot.TEXT_DIM), 0.3f + 0.7f * edge);
				int len = a % 45 == 0 ? 0 : 3;
				if (len > 0) Draw.rect(g, Math.round(x), h - 1 - len, Math.round(x) + 1, h - 1, c);
			}
		}
		String[] names = english.on()
				? new String[]{"S", "SW", "W", "NW", "N", "NE", "E", "SE"}
				: new String[]{"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
		for (int i = 0; i < 8; i++) {
			if (i % 2 == 1 && !intercardinal.on()) continue;
			float x = xFor(i * 45, yaw);
			if (Float.isNaN(x)) continue;
			float edge = 1f - Math.abs(x - width / 2f) / (width / 2f);
			int base = i == 4 ? northColor.c() : (i % 2 == 1 ? Theme.get(Theme.Slot.TEXT_DIM) : textColor.c());
			int c = Colors.mulAlpha(base, 0.25f + 0.75f * edge);
			if (i % 2 == 1) Draw.textScaled(g, names[i], x, 5, 0.75f, c, true);
			else Draw.textCentered(g, names[i], Math.round(x), 4, c);
		}

		if (death.on()) {
			Optional<GlobalPos> d = ctx.player.getLastDeathLocation();
			if (d.isPresent() && d.get().dimension().equals(ctx.player.level().dimension())) {
				BlockPos p = d.get().pos();
				double dx = p.getX() + 0.5 - ctx.player.getX(), dz = p.getZ() + 0.5 - ctx.player.getZ();
				float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
				float x = xFor(bearing, yaw);
				if (!Float.isNaN(x)) {
					int dc = deathColor.c();
					int xi = Math.round(x);
					Draw.rect(g, xi - 2, 2, xi + 3, 3, dc);
					Draw.rect(g, xi - 1, 3, xi + 2, 4, dc);
					Draw.rect(g, xi, 4, xi + 1, 5, dc);
					int dist = (int) Math.sqrt(dx * dx + dz * dz);
					Draw.textScaled(g, "☠ " + dist + "м", x, 9, 0.6f, dc, true);
				}
			}
		}
		String dimKey = kz.alish.aurorahud.map.MapStorage.get().dimension();
		if (waypoints.on() && !kz.alish.aurorahud.stream.Filming.map() && dimKey != null) {
			for (kz.alish.aurorahud.map.Waypoint w : kz.alish.aurorahud.map.Waypoints.get().inDimension(dimKey)) {
				double dx = w.x + 0.5 - ctx.player.getX(), dz = w.z + 0.5 - ctx.player.getZ();
				float x = xFor((float) Math.toDegrees(Math.atan2(-dx, dz)), yaw);
				if (Float.isNaN(x)) continue;
				int xi = Math.round(x);
				Draw.textScaled(g, w.icon(), x, 0, 0.7f, w.color, true);
				Draw.textScaled(g, (int) Math.sqrt(dx * dx + dz * dz) + "м", x, 9, 0.55f, w.color, true);
			}
		}
		g.disableScissor();

		// центральная метка
		int mc = markerColor.c();
		int cx = width / 2;
		Draw.rect(g, cx, 0, cx + 1, 3, mc);
		Draw.rect(g, cx - 1, 0, cx + 2, 1, mc);
		Draw.rect(g, cx, h - 3, cx + 1, h, mc);

		if (degrees.on()) {
			int deg = Math.floorMod(Math.round(yaw + 180), 360); // 0 = север, 90 = восток
			Draw.textScaled(g, deg + "°", cx + 0.5f, h + 1, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), true);
		}
	}
}
