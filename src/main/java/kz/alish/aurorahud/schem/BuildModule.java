package kz.alish.aurorahud.schem;

import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Прогресс стройки на экране: название, процент, слой, сколько видов блоков не хватает. */
public class BuildModule extends HudModule {
	public BuildModule() {
		super("build_hud", "Стройка: прогресс", "Название постройки, сколько поставлено, текущий слой и чего не хватает.", true, Anchor.TOP_RIGHT, -4, 60);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.editing || BuildFx.schem != null && BuildFx.settings != null && BuildFx.settings.hologram.on();
	}

	@Override
	public int width(HudContext ctx) {
		return 130;
	}

	@Override
	public int height(HudContext ctx) {
		return 38;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int w = width(ctx);
		Draw.panel(g, 0, 0, w, 38);
		String n = BuildFx.schem == null ? "Постройка" : BuildFx.schem.name;
		if (n.length() > 18) n = n.substring(0, 17) + "…";
		int acc = Theme.get(Theme.Slot.ACCENT);
		Draw.text(g, "⌂ " + n, 5, 4, acc);
		int pct = BuildFx.total == 0 ? 0 : BuildFx.placed * 100 / BuildFx.total;
		Draw.textRight(g, pct + "%", w - 5, 4, Theme.get(Theme.Slot.TEXT));
		Draw.round(g, 5, 15, w - 5, 19, 2, 0x50000000);
		Draw.round(g, 5, 15, 5 + Math.round((w - 10) * pct / 100f), 19, 2, acc);
		int lack = 0;
		for (var e : BuildFx.materials.entrySet()) {
			int left = Math.max(0, e.getValue()[0] - e.getValue()[1]);
			if (left > BuildFx.have(ctx.mc, e.getKey())) lack++;
		}
		String layer = BuildFx.schem == null ? "" : "слой " + (BuildFx.layer + 1) + "/" + BuildFx.schem.sy;
		Draw.textScaled(g, layer, 5, 25, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), false);
		String l = lack == 0 ? "всего хватает" : "не хватает: " + lack;
		Draw.textScaled(g, l, w - 5 - Draw.width(l) * 0.75f, 25, 0.75f, lack == 0 ? Theme.get(Theme.Slot.GOOD) : Theme.get(Theme.Slot.WARN), false);
	}
}
