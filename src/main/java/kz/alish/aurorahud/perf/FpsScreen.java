package kz.alish.aurorahud.perf;

import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.HashSet;
import java.util.Set;

/** Итог проверки FPS: что сколько съедает, с кнопкой «Выключить». */
public class FpsScreen extends UiScreen {
	private final Set<String> done = new HashSet<>();

	public FpsScreen() {
		super(Component.literal("Проверка FPS"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		Draw.rect(g, 0, 0, width, height, 0xA00B0812);
		int w = Math.min(400, width - 20), x = (width - w) / 2, rows = FpsCheck.results.size(), row = 19;
		int tipH = 0;
		for (String t : FpsCheck.tips) tipH += lines(t, w - 24).size() * 9 + 4;
		int h = 46 + rows * row + tipH + 34, y = Math.max(6, (height - h) / 2);
		Draw.panel(g, x, y, x + w, y + h);
		Draw.text(g, "Проверка FPS", x + 12, y + 10, accent());
		Draw.textRight(g, "сейчас около " + FpsCheck.baseFps + " FPS", x + w - 12, y + 10, UI_TEXT);
		Draw.textScaled(g, "Сколько FPS прибавится, если выключить", x + 12, y + 23, 0.75f, UI_DIM, false);
		int cy = y + 38;
		float max = 0.01f;
		for (var r : FpsCheck.results) max = Math.max(max, r.msSaved());
		for (var r : FpsCheck.results) {
			boolean off = done.contains(r.f().name());
			int bar = r.sure() ? Math.round((w - 24) * Math.max(0, r.msSaved()) / max) : 0;
			if (bar > 0) Draw.round(g, x + 12, cy, x + 12 + Math.max(6, bar), cy + row - 3, 3, Colors.withAlpha(accent(), 46));
			Draw.text(g, r.f().name(), x + 17, cy + 4, r.sure() ? UI_TEXT : UI_DIM);
			if (r.f().advice() != null) Draw.textScaled(g, r.f().advice(), x + 24 + Draw.width(r.f().name()), cy + 5, 0.65f, UI_DIM, false);
			boolean btn = r.sure() && r.f().disable() != null;
			int rx = x + w - 14 - (btn ? 66 : 0);
			Draw.textRight(g, off ? "готово" : r.sure() ? "+" + Math.max(1, r.gain()) + " FPS" : "почти не влияет", rx, cy + 4, r.sure() ? UI_TEXT : UI_DIM);
			if (btn && !off) button(g, x + w - 72, cy, 60, row - 4, "Выключить", false, () -> {
				r.f().disable().run();
				done.add(r.f().name());
			});
			cy += row;
		}
		for (String t : FpsCheck.tips) {
			for (String l : lines(t, w - 24)) {
				Draw.textScaled(g, l, x + 12, cy + 4, 0.8f, UI_DIM, false);
				cy += 9;
			}
			cy += 4;
		}
		int by = y + h - 24;
		button(g, x + 12, by, (w - 30) / 2, 16, "Проверить ещё раз", false, () -> {
			var mc = minecraft;
			onClose();
			FpsCheck.start(mc);
		});
		button(g, x + 18 + (w - 30) / 2, by, (w - 30) / 2, 16, "Закрыть", true, this::onClose);
	}

	private static java.util.List<String> lines(String s, int w) {
		java.util.List<String> l = new java.util.ArrayList<>();
		String cur = "";
		for (String p : s.split(" ")) {
			String t = cur.isEmpty() ? p : cur + " " + p;
			if (Draw.width(t) * 0.8f > w && !cur.isEmpty()) {
				l.add(cur);
				cur = p;
			} else cur = t;
		}
		l.add(cur);
		return l;
	}
}
