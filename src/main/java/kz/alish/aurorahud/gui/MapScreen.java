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
	private static float scale = 1f;
	private static String camWorld;
	private boolean dragging, moved;
	private double lastMx, lastMy;
	private Waypoint hoveredWp;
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
		if (MapScanner.settings == null || MapScanner.settings.grid.on()) {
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

		// метки
		hoveredWp = null;
		String dim = MapStorage.get().dimension();
		if (dim != null) {
			for (Waypoint w : Waypoints.get().inDimension(dim)) {
				float x = screenX(w.x + 0.5), y = screenY(w.z + 0.5);
				boolean hov = Math.abs(mouseX - x) < 6 && Math.abs(mouseY - y) < 6;
				if (hov) hoveredWp = w;
				MapDraw.marker(g, x, y, w.color, w.name, true);
				if (hov) Draw.textScaled(g, w.x + " " + w.y + " " + w.z, x, y + 11, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), true);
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

		// нижняя строка: координаты под курсором и подсказки
		int wx = (int) Math.floor(worldX(mouseX)), wz = (int) Math.floor(worldZ(mouseY));
		Draw.rect(g, 0, height - 14, width, height, 0xCC0B0812);
		Draw.text(g, "X " + wx + "   Z " + wz, 6, height - 11, Theme.get(Theme.Slot.TEXT));
		String hint = hoveredWp != null ? "ПКМ — удалить «" + hoveredWp.name + "»   ·   ЛКМ — сменить цвет"
				: "Тащи — двигать   ·   колёсико — масштаб   ·   ПКМ — поставить метку   ·   Пробел — к игроку";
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
				int i = 0;
				for (int k = 0; k < Waypoints.PALETTE.length; k++) if (Waypoints.PALETTE[k] == hoveredWp.color) i = k + 1;
				hoveredWp.color = Waypoints.PALETTE[i % Waypoints.PALETTE.length];
				Waypoints.get().changed();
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
			} else if (minecraft.player != null) {
				int wx = (int) Math.floor(worldX(x)), wz = (int) Math.floor(worldZ(y));
				String name = "Метка " + (Waypoints.get().all().size() + 1);
				Waypoints.get().add(new Waypoint(name, wx, minecraft.player.getBlockY(), wz, Waypoints.get().nextColor(), MapStorage.get().dimension()));
				toast("Поставлена «" + name + "»");
			}
			return true;
		}
		return false;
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
