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

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Дуга дня и ночи: солнце/луна идут по небосводу, время, фаза луны, «когда можно спать». */
public class ClockModule extends HudModule {
	final IntSetting w = add(new IntSetting("w", "Ширина", 90, 50, 200).suffix("px"));
	final BoolSetting gameTime = add(new BoolSetting("game_time", "Игровое время", true));
	final BoolSetting realTime = add(new BoolSetting("real_time", "Реальное время", false));
	final BoolSetting moon = add(new BoolSetting("moon", "Фаза луны", true));
	final BoolSetting sleep = add(new BoolSetting("sleep", "Подсказка «можно спать»", true));
	final BoolSetting day = add(new BoolSetting("day", "Номер дня", true));
	final ColorSetting sun = add(new ColorSetting("sun", "Цвет солнца", 0xFFFFD36E));
	final ColorSetting moonColor = add(new ColorSetting("moon_color", "Цвет луны", 0xFFE8E4FF));

	private static final String[] PHASES = {"Полнолуние", "Убывающая", "Последняя четверть", "Старая луна", "Новолуние", "Молодая луна", "Первая четверть", "Растущая"};

	public ClockModule() {
		super("clock", "Часы и небо", "Дуга дня и ночи с солнцем и луной, время, фаза луны, когда можно лечь спать.",
				false, Anchor.TOP_RIGHT, -4, 40);
	}

	@Override
	public int width(HudContext ctx) {
		return w.i();
	}

	@Override
	public int height(HudContext ctx) {
		int lines = (gameTime.on() || realTime.on() ? 1 : 0) + (moon.on() || day.on() ? 1 : 0) + (sleep.on() ? 1 : 0);
		return w.i() / 2 + 8 + lines * 9;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.mc.level != null;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int width = w.i(), h = height(ctx);
		Draw.panel(g, 0, 0, width, h);
		long t = ctx.mc.level == null ? 6000 : ctx.mc.level.getOverworldClockTime();
		long dt = Math.floorMod(t, 24000L);
		float cx = width / 2f, cy = width / 2f + 2, r = width / 2f - 8;

		// небо: дуга горизонта
		Draw.ring(g, cx, cy, r, 1, 0.75f, 0.5f, Colors.withAlpha(Theme.get(Theme.Slot.TEXT_DIM), 120));
		Draw.rect(g, 4, Math.round(cy), width - 4, Math.round(cy) + 1, Colors.withAlpha(Theme.get(Theme.Slot.TEXT_DIM), 160));

		// 0 тиков = восход (6:00), 6000 = полдень, 12000 = закат, 18000 = полночь
		boolean isDay = dt < 12000;
		float p = (dt % 12000) / 12000f;
		double ang = Math.PI * (1 - p); // слева направо по дуге
		float bx = cx + (float) Math.cos(ang) * r, by = cy - (float) Math.sin(ang) * r;
		int body = isDay ? sun.c() : moonColor.c();
		Draw.disc(g, bx, by, isDay ? 4 : 3.5f, body);
		if (isDay) Draw.ring(g, bx, by, 6.5f, 1, 0, 1, Colors.withAlpha(body, 90));

		int y = Math.round(cy) + 4;
		StringBuilder line = new StringBuilder();
		if (gameTime.on()) {
			int hh = (int) ((dt / 1000 + 6) % 24), mm = (int) (dt % 1000 * 60 / 1000);
			line.append(String.format("%02d:%02d", hh, mm));
		}
		if (realTime.on()) {
			if (!line.isEmpty()) line.append("  ·  ");
			line.append(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
		}
		if (!line.isEmpty()) {
			Draw.textCentered(g, line.toString(), width / 2, y, Theme.get(Theme.Slot.TEXT));
			y += 9;
		}
		if (moon.on() || day.on()) {
			String s = "";
			if (day.on()) s += "День " + (t / 24000L + 1);
			if (moon.on()) s += (s.isEmpty() ? "" : " · ") + PHASES[(int) Math.floorMod(t / 24000L, 8L)];
			Draw.textScaled(g, s, width / 2f, y + 1, 0.7f, Theme.get(Theme.Slot.TEXT_DIM), true);
			y += 9;
		}
		if (sleep.on()) {
			boolean canSleep = dt >= 12542 && dt <= 23459;
			String s;
			if (canSleep) s = "Можно спать";
			else {
				int left = (int) ((12542 - dt + 24000) % 24000) / 20;
				s = "Сон через " + (left / 60) + ":" + String.format("%02d", left % 60);
			}
			Draw.textScaled(g, s, width / 2f, y + 1, 0.7f, canSleep ? Theme.get(Theme.Slot.GOOD) : Theme.get(Theme.Slot.TEXT_DIM), true);
		}
	}
}
