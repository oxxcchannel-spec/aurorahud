package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphics;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;

/** Монитор производительности: FPS, время кадра с графиком, память, сборка мусора. */
public class PerformanceModule extends HudModule {
	final BoolSetting graph = add(new BoolSetting("graph", "График времени кадра", true));
	final BoolSetting memory = add(new BoolSetting("memory", "Память", true));
	final BoolSetting gc = add(new BoolSetting("gc", "Сборка мусора (фризы)", true));
	final BoolSetting entities = add(new BoolSetting("entities", "Сущностей в мире", false));

	private final float[] frames = new float[120];
	private int head;
	private long lastGcCount = -1, lastGcTime;
	private float gcPerSec, gcMsPerSec;
	private float gcTimer;

	public PerformanceModule() {
		super("performance", "Монитор FPS", "FPS, время кадра с графиком, загрузка памяти и сборка мусора — видно, что именно тормозит.",
				false, Anchor.TOP_LEFT, 4, 80);
	}

	@Override
	public int width(HudContext ctx) {
		return 120;
	}

	@Override
	public int height(HudContext ctx) {
		int h = 14;
		if (graph.on()) h += 22;
		if (memory.on()) h += 10;
		if (gc.on()) h += 10;
		if (entities.on()) h += 10;
		return h + 2;
	}

	@Override
	public void render(GuiGraphics g, HudContext ctx) {
		float ms = ctx.dt * 1000f;
		frames[head] = ms;
		head = (head + 1) % frames.length;

		gcTimer += ctx.dt;
		if (gcTimer >= 1f) {
			long count = 0, time = 0;
			for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
				count += Math.max(0, b.getCollectionCount());
				time += Math.max(0, b.getCollectionTime());
			}
			if (lastGcCount >= 0) {
				gcPerSec = (count - lastGcCount) / gcTimer;
				gcMsPerSec = (time - lastGcTime) / gcTimer;
			}
			lastGcCount = count;
			lastGcTime = time;
			gcTimer = 0;
		}

		float sum = 0, max = 0;
		int n = 0;
		for (float f : frames) {
			if (f <= 0) continue;
			sum += f;
			max = Math.max(max, f);
			n++;
		}
		float avg = n == 0 ? 0 : sum / n;
		int w = width(ctx);
		Draw.panel(g, 0, 0, w, height(ctx));
		int fps = ctx.mc.getFps();
		int fc = fps >= 55 ? Theme.get(Theme.Slot.GOOD) : fps >= 30 ? Theme.get(Theme.Slot.WARN) : Theme.get(Theme.Slot.BAD);
		Draw.text(g, fps + " FPS", 4, 3, fc);
		Draw.textRight(g, Draw.num(avg) + " / " + Math.round(max) + " мс", w - 4, 3, Theme.get(Theme.Slot.TEXT_DIM));
		int y = 14;

		if (graph.on()) {
			int gh = 20, gx = 4, gw = w - 8;
			Draw.rect(g, gx, y, gx + gw, y + gh, 0x33000000);
			// линии 60 и 30 FPS
			int y60 = y + gh - Math.round(gh * Math.min(1f, 16.7f / 50f));
			int y30 = y + gh - Math.round(gh * Math.min(1f, 33.3f / 50f));
			Draw.rect(g, gx, y60, gx + gw, y60 + 1, 0x33FFFFFF);
			Draw.rect(g, gx, y30, gx + gw, y30 + 1, 0x33FF8888);
			for (int i = 0; i < gw; i++) {
				int idx = (head - gw + i + frames.length * 4) % frames.length;
				float f = frames[idx];
				if (f <= 0) continue;
				int bh = Math.max(1, Math.round(gh * Math.min(1f, f / 50f)));
				int c = f <= 17.5f ? Theme.get(Theme.Slot.GOOD) : f <= 34f ? Theme.get(Theme.Slot.WARN) : Theme.get(Theme.Slot.BAD);
				Draw.rect(g, gx + i, y + gh - bh, gx + i + 1, y + gh, Colors.withAlpha(c, 200));
			}
			y += gh + 2;
		}
		if (memory.on()) {
			Runtime rt = Runtime.getRuntime();
			long used = (rt.totalMemory() - rt.freeMemory()) >> 20, maxM = rt.maxMemory() >> 20;
			float k = used / (float) Math.max(1, maxM);
			Draw.text(g, "Память", 4, y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.textRight(g, used + " / " + maxM + " МБ", w - 4, y, k > 0.85f ? Theme.get(Theme.Slot.BAD) : Theme.get(Theme.Slot.TEXT));
			y += 10;
		}
		if (gc.on()) {
			Draw.text(g, "Сборка мусора", 4, y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.textRight(g, Draw.num(gcPerSec) + "/с · " + Math.round(gcMsPerSec) + " мс", w - 4, y,
					gcMsPerSec > 30 ? Theme.get(Theme.Slot.BAD) : Theme.get(Theme.Slot.TEXT));
			y += 10;
		}
		if (entities.on() && ctx.mc.level != null) {
			Draw.text(g, "Сущности", 4, y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.textRight(g, Integer.toString(ctx.mc.level.getEntityCount()), w - 4, y, Theme.get(Theme.Slot.TEXT));
		}
	}
}
