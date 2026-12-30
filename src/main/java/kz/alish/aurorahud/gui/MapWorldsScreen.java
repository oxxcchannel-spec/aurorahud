package kz.alish.aurorahud.gui;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.map.MapView;
import kz.alish.aurorahud.map.MapWorlds;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Все карты: каждый сервер и мир отдельно. Посмотреть, переименовать, перенести в текущую, удалить. */
public class MapWorldsScreen extends UiScreen {
	private static final int ROW = 34;

	private record Row(MapWorlds.Entry e, List<String> dims) {
	}

	private final List<Row> rows = new ArrayList<>();
	private final java.util.function.Consumer<MapView> open;
	private int scroll;
	private EditBox name;
	private MapWorlds.Entry renaming, asking;
	private boolean askMerge;
	private long askUntil;

	public MapWorldsScreen(java.util.function.Consumer<MapView> open) {
		super(Component.literal("Мои карты"));
		this.open = open;
	}

	@Override
	protected void init() {
		rows.clear();
		MapWorlds.Entry live = MapWorlds.live();
		if (live != null) rows.add(new Row(live, MapWorlds.dimensions(live)));
		for (MapWorlds.Entry e : MapWorlds.all()) if (e != live) rows.add(new Row(e, MapWorlds.dimensions(e)));
		String was = name == null ? "" : name.getValue();
		name = new EditBox(font, 0, 0, 180, 14, Component.literal("Название"));
		name.setMaxLength(48);
		name.setValue(was);
		name.visible = renaming != null;
		addRenderableWidget(name);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
		Draw.rect(g, 0, 0, width, height, 0xFF0B0812);
	}

	private void ask(MapWorlds.Entry e, boolean merge, Runnable yes) {
		if (asking == e && askMerge == merge && System.currentTimeMillis() < askUntil) {
			asking = null;
			yes.run();
			init(width, height);
			return;
		}
		asking = e;
		askMerge = merge;
		askUntil = System.currentTimeMillis() + 3500;
	}

	private void finishRename(boolean ok) {
		if (renaming != null && ok) MapWorlds.rename(renaming, name.getValue());
		renaming = null;
		name.visible = false;
		setFocused(null);
	}

	private void view(Row r) {
		if (r.dims.isEmpty()) return;
		open.accept(r.e == MapWorlds.live() ? null : new MapView(r.e, r.dims.getFirst()));
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		Draw.alpha = 1f;
		int w = Math.min(560, width - 20), x = (width - w) / 2, top = 40, bottom = height - 12;
		Draw.text(g, "Мои карты", x, 12, accent());
		Draw.text(g, "Каждый сервер и мир хранится отдельно", x, 24, UI_DIM);
		button(g, x + w - 60, 12, 60, 16, "Назад", true, () -> open.accept(null));
		int max = Math.max(0, rows.size() * ROW - (bottom - top));
		scroll = Math.max(0, Math.min(max, scroll));
		if (rows.isEmpty()) Draw.textCentered(g, "Пока пусто: зайди в мир, и карта начнёт записываться", width / 2, top + 30, UI_DIM);
		MapWorlds.Entry live = MapWorlds.live();
		boolean sure = System.currentTimeMillis() < askUntil;
		g.enableScissor(0, top, width, bottom);
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			MapWorlds.Entry e = r.e;
			int y = top + i * ROW - scroll;
			if (y + ROW < top || y > bottom) continue;
			boolean now = e == live, inside = y >= top - 6 && y + ROW <= bottom + 6;
			boolean hov = hovered(x, y, x + w, y + ROW - 4);
			Draw.round(g, x, y, x + w, y + ROW - 4, 4, hov ? Colors.withAlpha(accent(), 45) : UI_CARD);
			if (now) Draw.outline(g, x, y, x + w, y + ROW - 4, 4, accent());
			int bx = x + w - 6;
			if (!now) {
				boolean q = sure && asking == e && !askMerge;
				bx -= q ? 60 : 54;
				if (inside) button(g, bx, y + 8, q ? 58 : 52, 14, q ? "Точно?" : "Удалить", q, () -> ask(e, false, () -> MapWorlds.delete(e)));
				if (live != null) {
					q = sure && asking == e && askMerge;
					bx -= 88;
					if (inside) button(g, bx, y + 8, 86, 14, q ? "Точно?" : "Влить в текущую", q, () -> ask(e, true, () -> MapWorlds.merge(e)));
				}
			}
			bx -= 34;
			if (inside) button(g, bx, y + 8, 32, 14, "Имя", renaming == e, () -> {
				renaming = e;
				name.setValue(e.title);
				name.visible = true;
				setFocused(name);
			});
			if (renaming == e) {
				name.setX(x + 8);
				name.setY(y + 4);
				name.setWidth(Math.min(200, bx - x - 16));
				name.visible = inside;
			} else Draw.text(g, fit(e.title, bx - x - 16), x + 8, y + 5, now ? accent() : UI_TEXT);
			StringBuilder s = new StringBuilder(now ? "Ты здесь" : new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date(e.last)));
			s.append("  ·  ").append(e.kind());
			if (e.server != null && e.server.startsWith("mp:")) s.append(" ").append(e.server.substring(3));
			for (String d : r.dims) s.append("  ·  ").append(MapWorlds.dimensionName(d));
			if (renaming != e) Draw.text(g, fit(s.toString(), bx - x - 16), x + 8, y + 17, UI_DIM);
			if (inside && renaming != e) region(x, y, bx - 2, y + ROW - 4, () -> view(r), null);
		}
		g.disableScissor();
		if (max > 0) {
			int h = bottom - top, th = Math.max(20, h * h / (rows.size() * ROW)), ty = top + (h - th) * scroll / max;
			Draw.round(g, x + w + 4, ty, x + w + 7, ty + th, 1, Colors.withAlpha(accent(), 160));
		}
	}

	private static String fit(String s, int w) {
		if (Draw.width(s) <= w) return s;
		while (s.length() > 1 && Draw.width(s + "…") > w) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scroll -= (int) (v * ROW);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (renaming != null) {
			if (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) finishRename(true);
			else if (e.key() == InputConstants.KEY_ESCAPE) finishRename(false);
			else return super.keyPressed(e);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public void onClose() {
		open.accept(null);
	}
}
