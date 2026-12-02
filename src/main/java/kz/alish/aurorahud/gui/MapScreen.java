package kz.alish.aurorahud.gui;

import kz.alish.aurorahud.map.MapDraw;
import kz.alish.aurorahud.map.MapRegion;
import kz.alish.aurorahud.map.MapScanner;
import kz.alish.aurorahud.map.MapStorage;
import kz.alish.aurorahud.map.Waypoint;
import kz.alish.aurorahud.map.Waypoints;
import kz.alish.aurorahud.map.XaeroImport;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Optional;

/** Полная карта: всё, что ты когда-либо прошёл на этом сервере. Тащи мышью, колёсико — масштаб. */
public class MapScreen extends UiScreen {
	private static double camX = Double.NaN, camZ;
	private static float scale = 2f;
	private static String camWorld;
	private boolean dragging, moved;
	private double lastMx, lastMy;
	private Waypoint hoveredWp;
	private kz.alish.aurorahud.map.Zone hoveredZone;
	private boolean zoneMode, selecting;
	private double selX, selZ;
	private final java.util.List<Object[]> zoneLabels = new java.util.ArrayList<>();
	private String toast;
	private long toastUntil;

	public MapScreen() {
		super(Component.literal("Карта"));
	}

	@Override
	protected void init() {
		String w = MapStorage.get().worldId() + "|" + MapStorage.get().dimension();
		if (Double.isNaN(camX) || !w.equals(camWorld)) centerOnPlayer();
		camWorld = w;
		// подгружаем все исследованные регионы этого измерения
		for (int[] r : MapStorage.get().regionsOnDisk()) MapStorage.get().region(r[0], r[1], true);
	}

	private void centerOnPlayer() {
		if (minecraft != null && minecraft.player != null) {
			camX = minecraft.player.getX();
			camZ = minecraft.player.getZ();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
		Draw.rect(g, 0, 0, width, height, 0xFF0B0812);
	}

	private void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 2500;
	}

	private double worldX(double sx) {
		return camX + (sx - width / 2.0) / scale;
	}

	private double worldZ(double sy) {
		return camZ + (sy - height / 2.0) / scale;
	}

	private float screenX(double wx) {
		return (float) (width / 2.0 + (wx - camX) * scale);
	}

	private float screenY(double wz) {
		return (float) (height / 2.0 + (wz - camZ) * scale);
	}

	@Override
	protected void draw(GuiGraphics g) {
		Draw.alpha = 1f;
		if (minecraft == null || minecraft.player == null) return;
		g.enableScissor(0, 0, width, height);
		MapDraw.tiles(g, width / 2f, height / 2f, camX, camZ, scale, 0, 0, width, height, false, 4);

		// сетка чанков/регионов
		if (MapScanner.settings != null && MapScanner.settings.grid.on()) {
			int step = scale >= 2 ? 16 : scale >= 0.5f ? 128 : 512;
			int col = scale >= 2 ? 0x18FFFFFF : 0x22FFFFFF;
			double x0 = Math.floor(worldX(0) / step) * step;
			for (double x = x0; x < worldX(width); x += step) {
				int sx = Math.round(screenX(x));
				Draw.rect(g, sx, 0, sx + 1, height, col);
			}
			double z0 = Math.floor(worldZ(0) / step) * step;
			for (double z = z0; z < worldZ(height); z += step) {
				int sy = Math.round(screenY(z));
				Draw.rect(g, 0, sy, width, sy + 1, col);
			}
		}

		String dim = MapStorage.get().dimension();
		// зоны
		hoveredZone = null;
		zoneLabels.clear();
		if (dim != null && (MapScanner.settings == null || MapScanner.settings.zones.on())) {
			for (kz.alish.aurorahud.map.Zone z : kz.alish.aurorahud.map.Zones.get().inDimension(dim)) {
				int[] r = MapDraw.zone(g, z, width / 2f, height / 2f, camX, camZ, scale, true, 2f);
				if (r != null) zoneLabels.add(new Object[]{z, r});
			}
			for (Object[] o : zoneLabels) {
				int[] r = (int[]) o[1];
				if (mouseX >= r[0] && mouseX < r[2] && mouseY >= r[1] && mouseY < r[3]) hoveredZone = (kz.alish.aurorahud.map.Zone) o[0];
			}
		}
		// выделение новой зоны
		if (selecting) {
			double ax = Math.floor(selX), az = Math.floor(selZ), bx2 = Math.floor(worldX(mouseX)), bz2 = Math.floor(worldZ(mouseY));
			float x1 = screenX(Math.min(ax, bx2)), y1 = screenY(Math.min(az, bz2));
			float x2 = screenX(Math.max(ax, bx2) + 1), y2 = screenY(Math.max(az, bz2) + 1);
			int c = kz.alish.aurorahud.map.Zones.get().nextColor();
			Draw.rect(g, Math.round(x1), Math.round(y1), Math.round(x2), Math.round(y2), Colors.withAlpha(c, 60));
			Draw.outline(g, Math.round(x1), Math.round(y1), Math.round(x2), Math.round(y2), 0, c);
			int sx = (int) Math.abs(bx2 - ax) + 1, sz = (int) Math.abs(bz2 - az) + 1;
			Draw.text(g, sx + " × " + sz + " бл", Math.round(x2) + 4, Math.round(y2) + 2, 0xFFFFFFFF);
		}
		// метки
		hoveredWp = null;
		if (dim != null) {
			for (Waypoint w : Waypoints.get().inDimension(dim)) {
				float x = screenX(w.x + 0.5), y = screenY(w.z + 0.5);
				boolean hov = Math.abs(mouseX - x) < 6 && Math.abs(mouseY - y) < 6;
				if (hov) hoveredWp = w;
				MapDraw.badge(g, x, y, w.color, w.icon(), w.name, true, hov ? 1.35f : 1.15f);
				if (hov) Draw.textScaled(g, w.x + " " + w.y + " " + w.z, x, y + 19, 0.6f, Theme.get(Theme.Slot.TEXT), true);
			}
		}
		Optional<GlobalPos> death = minecraft.player.getLastDeathLocation();
		if (death.isPresent() && death.get().dimension().equals(minecraft.player.level().dimension())) {
			BlockPos bp = death.get().pos();
			Draw.textScaled(g, "☠", screenX(bp.getX() + 0.5), screenY(bp.getZ() + 0.5) - 4, 1.2f, Theme.get(Theme.Slot.WARN), true);
		}
		// радар
		net.minecraft.world.entity.player.Player hp = kz.alish.aurorahud.map.MapRadar.draw(g, width / 2f, height / 2f, camX, camZ, scale,
				0, 18, width, height - 14, true, mouseX, mouseY);
		if (hp != null) {
			float hx = screenX(hp.getX()), hy = screenY(hp.getZ());
			String info = hp.getName().getString() + "  " + hp.getBlockX() + " " + hp.getBlockY() + " " + hp.getBlockZ();
			int tw = Draw.width(info) + 8;
			Draw.rect(g, Math.round(hx) + 8, Math.round(hy) - 6, Math.round(hx) + 8 + tw, Math.round(hy) + 6, 0xDD000000);
			Draw.text(g, info, Math.round(hx) + 12, Math.round(hy) - 4, 0xFFFFFFFF);
		}
		// игрок
		MapDraw.arrow(g, screenX(minecraft.player.getX()), screenY(minecraft.player.getZ()), minecraft.player.getYRot() + 180, 5, 0xFFFFFFFF, 0xE0000000);
		g.disableScissor();

		// верхняя панель
		Draw.rect(g, 0, 0, width, 18, 0xCC0B0812);
		Draw.text(g, "Карта мира", 6, 5, accent());
		String dimName = switch (dim == null ? "" : dim) {
			case "minecraft:overworld" -> "Верхний мир";
			case "minecraft:the_nether" -> "Незер";
			case "minecraft:the_end" -> "Энд";
			default -> dim == null ? "" : dim;
		};
		Draw.text(g, dimName + "  ·  " + Math.round(scale * 100) / 100f + "×", 70, 5, UI_DIM);
		int bx = width - 6;
		bx -= 60;
		button(g, bx, 2, 58, 14, "Закрыть", true, this::onClose);
		bx -= 82;
		button(g, bx, 2, 80, 14, "Импорт Xaero", false, () -> {
			int n = XaeroImport.run(minecraft);
			toast(n < 0 ? "Для этого мира меток Xaero не найдено" : "Перенесено меток: " + n);
		});
		bx -= 64;
		button(g, bx, 2, 62, 14, "К игроку", false, this::centerOnPlayer);
		bx -= 86;
		button(g, bx, 2, 84, 14, zoneMode ? "✔ Выдели зону" : "⌂ Новая зона", zoneMode, () -> {
			zoneMode = !zoneMode;
			if (zoneMode) toast("Зажми ЛКМ и выдели территорию");
		});
		// масштабная линейка
		int[] steps = {1, 2, 5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000};
		int blocks = steps[steps.length - 1];
		for (int st : steps) if (st * scale >= 50) {
			blocks = st;
			break;
		}
		int len = Math.round(blocks * scale);
		int ry = height - 24;
		Draw.rect(g, 8, ry, 8 + len, ry + 2, 0xFFFFFFFF);
		Draw.rect(g, 8, ry - 3, 9, ry + 2, 0xFFFFFFFF);
		Draw.rect(g, 7 + len, ry - 3, 8 + len, ry + 2, 0xFFFFFFFF);
		Draw.textScaled(g, blocks + " бл", 8 + len / 2f, ry - 9, 0.7f, 0xFFFFFFFF, true);
		Draw.textScaled(g, "N ▲", width - 16, 24, 0.8f, accent(), true);

		// нижняя строка: координаты под курсором и подсказки
		int wx = (int) Math.floor(worldX(mouseX)), wz = (int) Math.floor(worldZ(mouseY));
		Draw.rect(g, 0, height - 14, width, height, 0xCC0B0812);
		Draw.text(g, "X " + wx + "   Z " + wz, 6, height - 11, Theme.get(Theme.Slot.TEXT));
		kz.alish.aurorahud.map.Zone under = dim == null ? null : kz.alish.aurorahud.map.Zones.get().at(dim, worldX(mouseX), worldZ(mouseY));
		if (under != null) {
			String zl = under.label() + "  ·  " + under.sizeX() + "×" + under.sizeZ();
			Draw.text(g, zl, 6 + Draw.width("X " + wx + "   Z " + wz) + 14, height - 11, under.color);
		}
		String hint = hoveredWp != null ? "ЛКМ — изменить «" + hoveredWp.name + "»   ·   ПКМ — удалить"
				: hoveredZone != null ? "ЛКМ — изменить зону   ·   ПКМ — удалить"
				: zoneMode ? "Зажми ЛКМ и выдели территорию   ·   Esc — выйти из режима"
				: "Тащи — двигать   ·   колёсико — масштаб   ·   ПКМ — метка   ·   Shift+тащи — зона";
		Draw.textRight(g, hint, width - 6, height - 11, UI_DIM);

		if (toast != null && System.currentTimeMillis() < toastUntil) {
			int tw = Draw.width(toast) + 16;
			Draw.round(g, width / 2 - tw / 2, 24, width / 2 + tw / 2, 40, 3, UI_BG2);
			Draw.outline(g, width / 2 - tw / 2, 24, width / 2 + tw / 2, 40, 3, accent());
			Draw.textCentered(g, toast, width / 2, 28, UI_TEXT);
		}
	}

	@Override
	protected boolean onEmptyClick(double x, double y, int button) {
		if (button == 0) {
			if (hoveredWp != null) {
				minecraft.setScreen(MarkEditScreen.waypoint(this, hoveredWp, false));
				return true;
			}
			if (hoveredZone != null && !zoneMode) {
				minecraft.setScreen(MarkEditScreen.zone(this, hoveredZone, false));
				return true;
			}
			if (zoneMode || hasShiftDown()) {
				selecting = true;
				selX = worldX(x);
				selZ = worldZ(y);
				return true;
			}
			dragging = true;
			moved = false;
			lastMx = x;
			lastMy = y;
			return true;
		}
		if (button == 1) {
			if (hoveredWp != null) {
				toast("Метка «" + hoveredWp.name + "» удалена");
				Waypoints.get().remove(hoveredWp);
				hoveredWp = null;
			} else if (hoveredZone != null) {
				toast("Зона «" + hoveredZone.name + "» удалена");
				kz.alish.aurorahud.map.Zones.get().remove(hoveredZone);
				hoveredZone = null;
			} else if (minecraft.player != null) {
				int wx = (int) Math.floor(worldX(x)), wz = (int) Math.floor(worldZ(y));
				String name = "Метка " + (Waypoints.get().all().size() + 1);
				Waypoint wp = new Waypoint(name, wx, minecraft.player.getBlockY(), wz, Waypoints.get().nextColor(), MapStorage.get().dimension());
				Waypoints.get().add(wp);
				minecraft.setScreen(MarkEditScreen.waypoint(this, wp, true));
			}
			return true;
		}
		return false;
	}

	private static boolean hasShiftDown() {
		long win = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
		return GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging) {
			camX -= (e.x() - lastMx) / scale;
			camZ -= (e.y() - lastMy) / scale;
			lastMx = e.x();
			lastMy = e.y();
			moved = true;
			return true;
		}
		return super.mouseDragged(e, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		dragging = false;
		if (selecting) {
			selecting = false;
			int ax = (int) Math.floor(selX), az = (int) Math.floor(selZ);
			int bx2 = (int) Math.floor(worldX(e.x())), bz2 = (int) Math.floor(worldZ(e.y()));
			if (Math.abs(bx2 - ax) >= 1 && Math.abs(bz2 - az) >= 1 && MapStorage.get().dimension() != null) {
				var zs = kz.alish.aurorahud.map.Zones.get();
				kz.alish.aurorahud.map.Zone z = new kz.alish.aurorahud.map.Zone("Зона " + (zs.all().size() + 1), ax, az, bx2, bz2,
						zs.nextColor(), MapStorage.get().dimension());
				zs.add(z);
				zoneMode = false;
				minecraft.setScreen(MarkEditScreen.zone(this, z, true));
			}
			return true;
		}
		return super.mouseReleased(e);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		double wx = worldX(mx), wz = worldZ(my);
		scale = (float) Math.max(0.0625, Math.min(16, scale * (v > 0 ? 1.25 : 0.8)));
		// масштаб относительно курсора
		camX = wx - (mx - width / 2.0) / scale;
		camZ = wz - (my - height / 2.0) / scale;
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == GLFW.GLFW_KEY_ESCAPE && (zoneMode || selecting)) {
			zoneMode = false;
			selecting = false;
			return true;
		}
		if (e.key() == GLFW.GLFW_KEY_SPACE) {
			centerOnPlayer();
			return true;
		}
		if (kz.alish.aurorahud.AuroraHud.mapKey != null && kz.alish.aurorahud.AuroraHud.mapKey.matches(e)) {
			onClose();
			return true;
		}
		return super.keyPressed(e);
	}

	@SuppressWarnings("unused")
	private static int regionCount(List<int[]> l) {
		return l.size() * MapRegion.SIZE;
	}

	@SuppressWarnings("unused")
	private static int dim(int c) {
		return Colors.mulAlpha(c, 0.5f);
	}
}
