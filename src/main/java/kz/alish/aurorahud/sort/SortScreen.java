package kz.alish.aurorahud.sort;

import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Меню склада: все сундуки рядом с номерами прямо в мире.
 * ЛКМ — трогать/не трогать сундук, ПКМ — закрепить категорию. Поиск предмета по памяти сундуков.
 */
public class SortScreen extends UiScreen {
	private List<ChestSorter.Cand> cands = new ArrayList<>();
	private final Set<BlockPos> hot = new HashSet<>();
	private Map<BlockPos, Integer> matches = Map.of();
	private EditBox search;
	private String query = "";
	private float scroll;
	private final Projector proj = new Projector();
	private long refreshed;

	public SortScreen() {
		super(Component.literal("Склад"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	public List<ChestSorter.Cand> cands() {
		return cands;
	}

	public boolean selected(ChestSorter.Cand c) {
		return !StorageData.excluded(c.pos());
	}

	public boolean isHot(ChestSorter.Cand c) {
		return hot.contains(c.pos());
	}

	public Set<BlockPos> matches() {
		return matches.keySet();
	}

	@Override
	protected void init() {
		super.init();
		cands = ChestSorter.candidates(minecraft);
		search = new EditBox(font, 14, 40, 188, 16, Component.literal("Поиск"));
		search.setHint(Component.literal("⌕ Найти предмет в сундуках…"));
		search.setValue(query);
		search.setResponder(v -> {
			query = v;
			matches = ChestSorter.search(v);
		});
		addRenderableWidget(search);
		matches = ChestSorter.search(query);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		Draw.gradientH(g, 0, 0, 230, height, 0xC0000000, 0x00000000);
	}

	@Override
	public void onClose() {
		StorageData.save();
		if (!matches.isEmpty()) ChestSorter.highlight(matches, query.trim());
		super.onClose();
	}

	private static String catLabel(Category c) {
		return c == null ? "авто" : c.icon + " " + c.label;
	}

	private static Category nextCat(Category c) {
		Category[] all = Category.values();
		if (c == null) return all[0];
		return c.ordinal() + 1 < all.length ? all[c.ordinal() + 1] : null;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		if (System.currentTimeMillis() - refreshed > 1000) {
			cands = ChestSorter.candidates(minecraft);
			refreshed = System.currentTimeMillis();
		}
		hot.clear();
		int acc = accent();
		int x = 8, y = 8, w = 200;
		Draw.round(g, x, y, x + w, height - 8, 6, UI_BG);
		Draw.outline(g, x, y, x + w, height - 8, 6, Colors.withAlpha(acc, 150));
		Draw.textScaled(g, "⇅ Склад рядом", x + 8, y + 8, 1.3f, UI_TEXT, false);
		Draw.textScaled(g, "ЛКМ — трогать/нет · ПКМ — категория", x + 8, y + 22, 0.65f, UI_DIM, false);

		// найдено
		int ly = 60;
		if (!query.isBlank()) {
			String r = matches.isEmpty() ? "не найдено в памяти сундуков" : "нашлось в сундуках: " + matches.size();
			Draw.textScaled(g, r, x + 8, ly, 0.75f, matches.isEmpty() ? UI_DIM : 0xFFFFD166, false);
			ly += 10;
		}

		// список сундуков
		int listTop = ly + 4, listBottom = height - 96;
		int rowH = 22;
		int contentH = cands.size() * rowH;
		scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - (listBottom - listTop))));
		g.enableScissor(x + 2, listTop, x + w - 2, listBottom);
		int ry = listTop - Math.round(scroll);
		int nSel = 0;
		for (int i = 0; i < cands.size(); i++) {
			ChestSorter.Cand c = cands.get(i);
			boolean on = selected(c);
			if (on) nSel++;
			Category pin = StorageData.pinned(c.pos());
			boolean hov = hovered(x + 4, ry, x + w - 4, ry + rowH - 2) && mouseY >= listTop && mouseY < listBottom;
			if (hov) hot.add(c.pos());
			boolean match = matches.containsKey(c.pos());
			Draw.round(g, x + 4, ry, x + w - 4, ry + rowH - 2, 4, hov ? Colors.withAlpha(acc, 60) : UI_CARD);
			if (match) Draw.outline(g, x + 4, ry, x + w - 4, ry + rowH - 2, 4, 0xFFFFD166);
			Draw.disc(g, x + 15, ry + 10, 7, on ? (pin != null ? pin.color : acc) : 0xFF5A5A5A);
			Draw.textCentered(g, String.valueOf(i + 1), x + 15, ry + 6, 0xFFFFFFFF);
			Draw.text(g, c.label(), x + 27, ry + 2, on ? UI_TEXT : UI_DIM);
			Draw.textScaled(g, catLabel(pin) + (match ? "  ·  ⌕ ×" + matches.get(c.pos()) : ""), x + 27, ry + 12, 0.7f,
					pin != null ? pin.color : UI_DIM, false);
			Draw.textRight(g, on ? "✔" : "✖", x + w - 10, ry + 6, on ? 0xFF7CE38B : 0xFFFF6A6A);
			BlockPos p = c.pos();
			region(x + 4, ry, x + w - 4, ry + rowH - 2, () -> StorageData.setExcluded(p, on), () -> StorageData.setPinned(p, nextCat(StorageData.pinned(p))));
			ry += rowH;
		}
		g.disableScissor();
		if (cands.isEmpty()) wrappedText(g, "Рядом нет сундуков и бочек. Подойди ближе — нужно, чтобы до них можно было дотянуться.", x + 10, listTop + 4, w - 20, UI_DIM);

		// кнопки
		int by = height - 92;
		button(g, x + 8, by, 90, 16, "Все", false, () -> {
			for (ChestSorter.Cand c : cands) StorageData.setExcluded(c.pos(), false);
		});
		button(g, x + 102, by, 90, 16, "Ни одного", false, () -> {
			for (ChestSorter.Cand c : cands) StorageData.setExcluded(c.pos(), true);
		});
		var st = ChestSorter.settings;
		by += 20;
		toggle(g, x + 10, by + 3, st.newChestPerCategory.on());
		Draw.textScaled(g, "Категории по отдельным сундукам", x + 32, by + 4, 0.75f, UI_TEXT, false);
		region(x + 8, by, x + w - 8, by + 14, st.newChestPerCategory::toggle, null);
		by += 16;
		final int sel = nSel;
		button(g, x + 8, by, w - 16, 18, "▶ Сортировать выбранные (" + sel + ")", true, () -> {
			List<ChestSorter.Cand> chosen = new ArrayList<>();
			for (ChestSorter.Cand c : cands) if (selected(c)) chosen.add(c);
			StorageData.save();
			ChestSorter.start(chosen, false);
		});
		by += 22;
		button(g, x + 8, by, w - 16, 16, "⇣ Разложить инвентарь по сундукам", false, () -> {
			List<ChestSorter.Cand> chosen = new ArrayList<>();
			for (ChestSorter.Cand c : cands) if (selected(c)) chosen.add(c);
			StorageData.save();
			ChestSorter.start(chosen, true);
		});

		// номера сундуков прямо в мире
		proj.setup(minecraft, width, height);
		for (int i = 0; i < cands.size(); i++) {
			ChestSorter.Cand c = cands.get(i);
			var b = c.box();
			double[] s = proj.project((b.minX + b.maxX) / 2, b.maxY + 0.35, (b.minZ + b.maxZ) / 2);
			if (s[2] < 0.1 || s[0] < 215) continue;
			boolean on = selected(c);
			Category pin = StorageData.pinned(c.pos());
			int sx = (int) s[0], sy = (int) s[1];
			boolean hov = hovered(sx - 10, sy - 10, sx + 10, sy + 10);
			if (hov) hot.add(c.pos());
			int col = on ? (pin != null ? pin.color : acc) : 0xFF5A5A5A;
			Draw.disc(g, sx, sy, hov ? 10 : 8.5f, 0xD0000000);
			Draw.disc(g, sx, sy, hov ? 8.5f : 7, col);
			Draw.textCentered(g, String.valueOf(i + 1), sx, sy - 4, 0xFFFFFFFF);
			if (pin != null || hov) {
				String t = catLabel(pin) + (on ? "" : " · не трогать");
				int tw = Draw.width(t);
				Draw.round(g, sx - tw / 2 - 3, sy + 11, sx + tw / 2 + 3, sy + 22, 3, 0xC0000000);
				Draw.textCentered(g, t, sx, sy + 13, on ? 0xFFFFFFFF : 0xFFFF8A8A);
			}
			BlockPos p = c.pos();
			region(sx - 10, sy - 10, sx + 10, sy + 10, () -> StorageData.setExcluded(p, on), () -> StorageData.setPinned(p, nextCat(StorageData.pinned(p))));
		}
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		if (mx < 210) {
			scroll -= (float) v * 20;
			return true;
		}
		return super.mouseScrolled(mx, my, h, v);
	}
}
