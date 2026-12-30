package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Статистика с момента входа: время, путь, убийства, смерти, урон, подобрано. */
public class SessionStatsModule extends HudModule {
	final BoolSetting time = add(new BoolSetting("time", "Время в игре", true));
	final BoolSetting distance = add(new BoolSetting("distance", "Пройдено блоков", true));
	final BoolSetting kills = add(new BoolSetting("kills", "Убийства", true));
	final BoolSetting deaths = add(new BoolSetting("deaths", "Смерти", true));
	final BoolSetting dealt = add(new BoolSetting("dealt", "Нанесено урона", true));
	final BoolSetting taken = add(new BoolSetting("taken", "Получено урона", true));
	final BoolSetting picked = add(new BoolSetting("picked", "Подобрано предметов", false));
	final BoolSetting panel = add(new BoolSetting("panel", "Фон", true));

	public static float sKills, sDealt, sPicked;
	private long startMs = System.currentTimeMillis();
	private double lastX, lastZ, dist;
	private boolean has, wasDead;
	private int sDeaths;
	private float sTaken, lastHp = -1;

	public SessionStatsModule() {
		super("session", "Статистика сессии", "Время, путь, убийства, смерти и урон с момента входа в мир.",
				false, Anchor.CENTER_LEFT, 4, -40);
	}

	public static void kill() {
		sKills++;
	}

	public static void dealt(float d) {
		sDealt += d;
	}

	public static void picked(int n) {
		sPicked += n;
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		var p = ctx.player;
		if (has) {
			double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
			double d = Math.sqrt(dx * dx + dz * dz);
			if (d < 50) dist += d; // телепорты не считаем
		}
		lastX = p.getX();
		lastZ = p.getZ();
		has = true;
		boolean dead = p.isDeadOrDying();
		if (dead && !wasDead) sDeaths++;
		wasDead = dead;
		float hp = p.getHealth();
		if (lastHp >= 0 && hp < lastHp && !dead) sTaken += lastHp - hp;
		lastHp = hp;
	}

	private List<String[]> lines() {
		List<String[]> l = new ArrayList<>();
		if (time.on()) {
			long s = (System.currentTimeMillis() - startMs) / 1000;
			l.add(new String[]{"Время", (s / 3600) + ":" + String.format("%02d:%02d", s / 60 % 60, s % 60)});
		}
		if (distance.on()) l.add(new String[]{"Путь", dist >= 1000 ? Draw.num((float) (dist / 1000)) + " км" : Math.round(dist) + " бл"});
		if (kills.on()) l.add(new String[]{"Убийства", Integer.toString((int) sKills)});
		if (deaths.on()) l.add(new String[]{"Смерти", Integer.toString(sDeaths)});
		if (dealt.on()) l.add(new String[]{"Нанесено", Draw.num(sDealt) + " ♥"});
		if (taken.on()) l.add(new String[]{"Получено", Draw.num(sTaken) + " ♥"});
		if (picked.on()) l.add(new String[]{"Подобрано", Integer.toString((int) sPicked)});
		return l;
	}

	@Override
	public int width(HudContext ctx) {
		return 100;
	}

	@Override
	public int height(HudContext ctx) {
		return Math.max(1, lines().size()) * 10 + 14;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int w = width(ctx);
		if (panel.on()) Draw.panel(g, 0, 0, w, height(ctx));
		Draw.text(g, "Сессия", 4, 3, Theme.get(Theme.Slot.ACCENT));
		int y = 14;
		for (String[] ln : lines()) {
			Draw.text(g, ln[0], 4, y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.textRight(g, ln[1], w - 4, y, Theme.get(Theme.Slot.TEXT));
			y += 10;
		}
	}
}
