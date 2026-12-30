package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

/** Пинг с полосками сигнала, TPS сервера (оценка по ходу игрового времени), онлайн, адрес. */
public class ServerModule extends HudModule {
	final BoolSetting ping = add(new BoolSetting("ping", "Пинг", true));
	final BoolSetting tps = add(new BoolSetting("tps", "TPS сервера", true)
			.hint("Считается по тому, как быстро идёт игровое время. 20 — сервер не лагает."));
	final BoolSetting online = add(new BoolSetting("online", "Игроков онлайн", true));
	final BoolSetting address = add(new BoolSetting("address", "Адрес сервера", false));
	final BoolSetting panel = add(new BoolSetting("panel", "Фон", true));

	private long lastGameTime = -1, lastReal;
	private float curTps = 20;

	public ServerModule() {
		super("server", "Сервер", "Пинг, TPS, онлайн и адрес сервера.", true, Anchor.TOP_LEFT, 4, 60);
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		if (mc.level == null) return;
		long gt = mc.level.getGameTime(), now = System.currentTimeMillis();
		if (lastGameTime < 0) {
			lastGameTime = gt;
			lastReal = now;
			return;
		}
		long dtMs = now - lastReal;
		if (dtMs >= 2000) {
			float t = (gt - lastGameTime) * 1000f / dtMs;
			if (t >= 0 && t < 40) curTps = curTps * 0.5f + Math.min(20f, t) * 0.5f;
			lastGameTime = gt;
			lastReal = now;
		}
	}

	private int latency(HudContext ctx) {
		return kz.alish.aurorahud.net.PingTracker.ping(ctx.mc);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.mc.getSingleplayerServer() == null || ctx.editing;
	}

	@Override
	public int width(HudContext ctx) {
		int w = 0;
		if (ping.on()) w += kz.alish.aurorahud.net.PingTracker.offline() ? 86 : 46;
		if (tps.on()) w += 50;
		if (online.on()) w += 34;
		int base = Math.max(40, w);
		if (address.on() && ctx.mc.getCurrentServer() != null) base = Math.max(base, Draw.width(ctx.mc.getCurrentServer().ip) + 10);
		return base + (panel.on() ? 6 : 0);
	}

	@Override
	public int height(HudContext ctx) {
		return 12 + (address.on() ? 10 : 0) + (panel.on() ? 2 : 0);
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		if (panel.on()) Draw.panel(g, 0, 0, width(ctx), height(ctx));
		int x = panel.on() ? 4 : 0, y = 3;
		if (ping.on()) {
			if (kz.alish.aurorahud.net.PingTracker.offline() && !ctx.editing) {
				int bad = Theme.get(Theme.Slot.BAD);
				boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
				for (int i = 0; i < 4; i++) {
					int h = 2 + i * 2;
					Draw.rect(g, x + i * 3, y + 8 - h, x + i * 3 + 2, y + 8, blink ? bad : 0x55FFFFFF);
				}
				long sec = kz.alish.aurorahud.net.PingTracker.waitingMs() / 1000;
				Draw.text(g, "нет связи " + sec + "с", x + 14, y, bad);
				x += 46 + 40;
			} else {
			int ms = ctx.editing && latency(ctx) < 0 ? 42 : latency(ctx);
			int bars = ms < 0 ? 0 : ms < 80 ? 4 : ms < 150 ? 3 : ms < 250 ? 2 : 1;
			int col = bars >= 4 ? Theme.get(Theme.Slot.GOOD) : bars >= 2 ? Theme.get(Theme.Slot.WARN) : Theme.get(Theme.Slot.BAD);
			for (int i = 0; i < 4; i++) {
				int h = 2 + i * 2;
				Draw.rect(g, x + i * 3, y + 8 - h, x + i * 3 + 2, y + 8, i < bars ? col : 0x55FFFFFF);
			}
			Draw.text(g, (ms < 0 ? "—" : ms + "мс"), x + 14, y, Theme.get(Theme.Slot.TEXT));
			x += 46;
			}
		}
		if (tps.on()) {
			int col = curTps >= 18 ? Theme.get(Theme.Slot.GOOD) : curTps >= 14 ? Theme.get(Theme.Slot.WARN) : Theme.get(Theme.Slot.BAD);
			Draw.text(g, "TPS", x, y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.text(g, Draw.num(curTps), x + 20, y, col);
			x += 50;
		}
		if (online.on() && ctx.mc.getConnection() != null) {
			Draw.text(g, "☺", x, y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.text(g, Integer.toString(ctx.mc.getConnection().getOnlinePlayers().size()), x + 10, y, Theme.get(Theme.Slot.TEXT));
		}
		if (address.on() && ctx.mc.getCurrentServer() != null) {
			Draw.textScaled(g, ctx.mc.getCurrentServer().ip, panel.on() ? 4 : 0, 13, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), false);
		}
	}
}
