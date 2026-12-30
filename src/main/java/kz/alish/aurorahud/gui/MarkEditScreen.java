package kz.alish.aurorahud.gui;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.map.Icons;
import kz.alish.aurorahud.map.Waypoint;
import kz.alish.aurorahud.map.Waypoints;
import kz.alish.aurorahud.map.Zone;
import kz.alish.aurorahud.map.Zones;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Редактор метки или зоны: название, иконка, цвет, координаты, удаление. */
public class MarkEditScreen extends Screen {
	private static final int CELL = 18, COLS = 8;
	private final Screen parent;
	private final Waypoint wp;
	private final Zone zone;
	private final boolean isNew;
	private EditBox name, bx, by, bz;
	private String icon;
	private int color;
	private int panelX, panelY, panelW = 220, panelH;
	private int iconsY, colorsY;

	private MarkEditScreen(Screen parent, Waypoint wp, Zone zone, boolean isNew) {
		super(Component.literal(wp != null ? "Метка" : "Зона"));
		this.parent = parent;
		this.wp = wp;
		this.zone = zone;
		this.isNew = isNew;
		this.icon = wp != null ? wp.icon() : zone.icon();
		this.color = wp != null ? wp.color : zone.color;
	}

	public static MarkEditScreen waypoint(Screen parent, Waypoint wp, boolean isNew) {
		return new MarkEditScreen(parent, wp, null, isNew);
	}

	public static MarkEditScreen zone(Screen parent, Zone z, boolean isNew) {
		return new MarkEditScreen(parent, null, z, isNew);
	}

	@Override
	protected void init() {
		int rows = (Icons.ALL.length + COLS - 1) / COLS;
		panelH = 24 + 22 + 12 + rows * CELL + 12 + CELL + 8 + (wp != null ? 34 : 14) + 26 + (wp != null ? 24 : 0);
		panelX = (width - panelW) / 2;
		panelY = Math.max(4, (height - panelH) / 2);
		int x = panelX + 10, y = panelY + 22, w = panelW - 20;

		name = new EditBox(font, x, y, w, 18, Component.literal("Название"));
		name.setMaxLength(40);
		name.setValue(wp != null ? wp.name : zone.name);
		addRenderableWidget(name);
		y += 22 + 12;
		iconsY = y;
		y += rows * CELL + 12;
		colorsY = y;
		y += CELL + 8;
		if (wp != null) {
			int cw = (w - 8) / 3;
			bx = coord(x, y + 10, cw, wp.x);
			by = coord(x + cw + 4, y + 10, cw, wp.y);
			bz = coord(x + 2 * (cw + 4), y + 10, cw, wp.z);
			y += 34;
		} else {
			y += 14;
		}
		int bw = (w - 8) / 3;
		addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> save()).bounds(x, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Удалить"), b -> {
			if (isNew) {
				if (wp != null) Waypoints.get().remove(wp);
				else Zones.get().remove(zone);
			} else if (wp != null) {
				Waypoints.get().remove(wp);
				if (kz.alish.aurorahud.map.Route.isTarget(wp)) kz.alish.aurorahud.map.Route.clear();
			}
			else Zones.get().remove(zone);
			onClose();
		}).bounds(x + bw + 4, y, bw, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose()).bounds(x + 2 * (bw + 4), y, bw, 20).build());
		if (wp != null) {
			boolean going = kz.alish.aurorahud.map.Route.isTarget(wp);
			addRenderableWidget(Button.builder(Component.literal(going ? "✕ Убрать путь" : "➤ Вести сюда"), b -> {
				save();
				if (going) kz.alish.aurorahud.map.Route.clear();
				else {
					kz.alish.aurorahud.map.Route.set(wp);
					minecraft.gui.setScreen(null);
				}
			}).bounds(x, y + 24, w, 20).build());
		}
		setInitialFocus(name);
	}

	private EditBox coord(int x, int y, int w, int v) {
		EditBox b = new EditBox(font, x, y, w, 16, Component.literal(""));
		b.setMaxLength(9);
		b.setValue(String.valueOf(v));
		String[] good = {b.getValue()};
		b.setResponder(s -> {
			if (s.matches("-?\\d{0,8}")) good[0] = s;
			else b.setValue(good[0]);
		});
		addRenderableWidget(b);
		return b;
	}

	private static int parse(EditBox b, int def) {
		try {
			return Integer.parseInt(b.getValue().trim());
		} catch (Exception e) {
			return def;
		}
	}

	private void save() {
		String n = name.getValue().trim();
		if (wp != null) {
			if (!n.isEmpty()) wp.name = n;
			wp.icon = icon;
			wp.color = color;
			wp.x = parse(bx, wp.x);
			wp.y = parse(by, wp.y);
			wp.z = parse(bz, wp.z);
			Waypoints.get().changed();
		} else {
			if (!n.isEmpty()) zone.name = n;
			zone.icon = icon;
			zone.color = color;
			Zones.get().changed();
		}
		onClose();
	}

	@Override
	public void onClose() {
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) {
			save();
			return true;
		}
		return super.keyPressed(e);
	}

	private int iconAt(double mx, double my) {
		int x0 = panelX + 10 + (panelW - 20 - COLS * CELL) / 2;
		int c = (int) Math.floor((mx - x0) / CELL), r = (int) Math.floor((my - iconsY) / CELL);
		if (mx < x0 || my < iconsY || c < 0 || c >= COLS || r < 0) return -1;
		int i = r * COLS + c;
		return i < Icons.ALL.length ? i : -1;
	}

	private int colorAt(double mx, double my) {
		int n = Waypoints.PALETTE.length;
		int x0 = panelX + 10 + (panelW - 20 - n * CELL) / 2;
		if (my < colorsY || my >= colorsY + CELL || mx < x0) return -1;
		int c = (int) Math.floor((mx - x0) / CELL);
		return c < n ? c : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean dbl) {
		int i = iconAt(e.x(), e.y());
		if (i >= 0) {
			icon = Icons.ALL[i];
			return true;
		}
		int c = colorAt(e.x(), e.y());
		if (c >= 0) {
			color = Waypoints.PALETTE[c];
			return true;
		}
		return super.mouseClicked(e, dbl);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		Draw.alpha = 1f;
		Draw.rect(g, 0, 0, width, height, 0x88000000);
		Draw.panel(g, panelX, panelY, panelX + panelW, panelY + panelH);
		int acc = Theme.get(Theme.Slot.ACCENT);
		Draw.rect(g, panelX, panelY, panelX + panelW, panelY + 2, color);
		String title = (isNew ? "Новая " : "") + (wp != null ? "метка" : "зона");
		Draw.text(g, icon + "  " + title, panelX + 10, panelY + 8, color);
		if (zone != null) {
			Draw.textRight(g, zone.sizeX() + "×" + zone.sizeZ() + " бл", panelX + panelW - 10, panelY + 8, Theme.get(Theme.Slot.TEXT_DIM));
		}
		Draw.text(g, "Иконка", panelX + 10, iconsY - 11, Theme.get(Theme.Slot.TEXT_DIM));
		int x0 = panelX + 10 + (panelW - 20 - COLS * CELL) / 2;
		for (int i = 0; i < Icons.ALL.length; i++) {
			int cx = x0 + (i % COLS) * CELL, cy = iconsY + (i / COLS) * CELL;
			boolean sel = Icons.ALL[i].equals(icon);
			boolean hov = iconAt(mx, my) == i;
			if (sel) Draw.round(g, cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 3, Colors.withAlpha(color, 90));
			else if (hov) Draw.round(g, cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 3, 0x30FFFFFF);
			if (sel) Draw.outline(g, cx + 1, cy + 1, cx + CELL - 1, cy + CELL - 1, 3, color);
			Draw.textCentered(g, Icons.ALL[i], cx + CELL / 2, cy + 5, sel ? 0xFFFFFFFF : Theme.get(Theme.Slot.TEXT));
		}
		Draw.text(g, "Цвет", panelX + 10, colorsY - 11, Theme.get(Theme.Slot.TEXT_DIM));
		int n = Waypoints.PALETTE.length;
		int cx0 = panelX + 10 + (panelW - 20 - n * CELL) / 2;
		for (int i = 0; i < n; i++) {
			int cx = cx0 + i * CELL;
			int c = Waypoints.PALETTE[i];
			if (c == color) Draw.round(g, cx, colorsY, cx + CELL, colorsY + CELL, 4, 0xFFFFFFFF);
			Draw.round(g, cx + 2, colorsY + 2, cx + CELL - 2, colorsY + CELL - 2, 3, c);
		}
		if (wp != null) {
			int y = colorsY + CELL + 8;
			Draw.text(g, "X", bx.getX(), y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.text(g, "Y", by.getX(), y, Theme.get(Theme.Slot.TEXT_DIM));
			Draw.text(g, "Z", bz.getX(), y, Theme.get(Theme.Slot.TEXT_DIM));
		}
		Draw.textScaled(g, "Enter — сохранить", panelX + panelW / 2f, panelY + panelH + 4, 0.7f, acc, true);
		super.extractRenderState(g, mx, my, pt);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
	}
}
