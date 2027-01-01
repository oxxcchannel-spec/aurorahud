package kz.alish.aurorahud.gui;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.map.MapDepth;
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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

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
	private static boolean follow, sidebar;
	private long eraseConfirmUntil;
	private boolean menuOpen;
	private int menuX, menuY;
	private double menuWx, menuWz;
	private String toast;
	private long toastUntil;

	/** Выбранный вручную слой глубины; null — тот, где игрок. */
	private Integer picked;
	private static int layer = MapDepth.SURFACE;

	/** Чужая карта или другое измерение; null — та, где игрок сейчас. */
	private final kz.alish.aurorahud.map.MapView view;

	public MapScreen() {
		this(null);
	}

	public MapScreen(kz.alish.aurorahud.map.MapView view) {
		super(Component.literal("Карта"));
		this.view = view;
	}

	private void show(kz.alish.aurorahud.map.MapView v) {
		minecraft.gui.setScreen(new MapScreen(v));
	}

	@Override
	public void removed() {
		if (view != null) view.close();
		super.removed();
	}

	@Override
	protected void init() {
		if (view != null) {
			follow = false;
			String vw = view.entry.id + "|" + view.dim;
			if (!vw.equals(camWorld)) {
				double[] c = view.center();
				camX = c[0];
				camZ = c[1];
			}
			camWorld = vw;
			return;
		}
		String w = MapStorage.get().worldId() + "|" + MapStorage.get().dimension();
		if (Double.isNaN(camX) || !w.equals(camWorld)) centerOnPlayer();
		camWorld = w;
		// подгружаем все исследованные регионы этого измерения
		for (int[] r : MapStorage.get().regionsOnDisk(MapDepth.SURFACE)) MapStorage.get().region(r[0], r[1], true);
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
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float partial) {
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
	protected void draw(GuiGraphicsExtractor g) {
		if (view == null) {
			drawMap(g);
			return;
		}
		view.push();
		try {
			drawMap(g);
		} finally {
			kz.alish.aurorahud.map.MapView.pop();
		}
	}

	/** Какая это карта, её измерения и список остальных. */
	private void worldBar(GuiGraphicsExtractor g) {
		var e = view != null ? view.entry : kz.alish.aurorahud.map.MapWorlds.live();
		if (e == null) return;
		int x = 6, y = 22;
		String t = e.title.length() > 40 ? e.title.substring(0, 39) + "…" : e.title;
		int w = Draw.width(t) + 24;
		button(g, x, y, w, 14, t + " ▾", view != null, () -> minecraft.gui.setScreen(new MapWorldsScreen(this::show)));
		x += w + 4;
		String now = MapStorage.get().dimension();
		for (String d : dims(e, now)) {
			String n = kz.alish.aurorahud.map.MapWorlds.dimensionName(d);
			int dw = Draw.width(n) + 12;
			boolean on = d.equals(now);
			button(g, x, y, dw, 14, n, on, () -> {
				if (on) return;
				boolean here = e == kz.alish.aurorahud.map.MapWorlds.live() && d.equals(minecraft.level.dimension().identifier().toString());
				show(here ? null : new kz.alish.aurorahud.map.MapView(e, d));
			});
			x += dw + 2;
		}
		if (view != null) {
			button(g, x + 4, y, Draw.width("Вернуться к себе") + 12, 14, "Вернуться к себе", false, () -> show(null));
			return;
		}
		var old = kz.alish.aurorahud.map.MapWorlds.pendingLegacy();
		if (old != null) {
			String s = "Перенести старую карту и метки";
			button(g, x + 4, y, Draw.width(s) + 12, 14, s, false, () -> {
				kz.alish.aurorahud.map.MapWorlds.merge(old);
				toast("Переношу. Новое поверх не затрётся");
			});
		}
	}

	private Integer viewAuto;
	private boolean needCenter;
	private long viewAt;

	/** Старый Незер раскладывается по слоям в фоне, поэтому начальный слой и центр уточняем на ходу. */
	private int viewLayer() {
		if (viewAuto == null || System.currentTimeMillis() - viewAt > 500) {
			viewAt = System.currentTimeMillis();
			int l = view.layer();
			if (viewAuto == null || viewAuto != l) needCenter = !view.entry.pos.containsKey(view.dim);
			viewAuto = l;
		}
		if (needCenter && !moved) {
			double[] c = view.filled(viewAuto);
			if (c != null) {
				camX = c[0];
				camZ = c[1];
				needCenter = false;
			}
		}
		return viewAuto;
	}

	private List<Integer> layerCache;
	private long layerAt;

	private List<Integer> layers() {
		if (layerCache == null || System.currentTimeMillis() - layerAt > 1000) {
			layerAt = System.currentTimeMillis();
			layerCache = new java.util.ArrayList<>(MapStorage.get().layers());
			if (!layerCache.contains(layer)) {
				layerCache.add(layer);
				layerCache.sort((a, b) -> a == MapDepth.SURFACE ? -1 : b == MapDepth.SURFACE ? 1 : b - a);
			}
		}
		return layerCache;
	}

	public int shownLayer() {
		return layer;
	}

	private void pick(int l) {
		picked = l;
		layerCache = null;
	}

	/** Слои глубины справа: сверху поверхность, ниже — этажи по 16 блоков. */
	private void depthBar(GuiGraphicsExtractor g) {
		List<Integer> all = layers();
		if (all.size() < 2 && picked == null && layer == MapDepth.SURFACE) return;
		int w = 78, row = 13, x = width - w - 6 - (sidebar ? 184 : 0), y = 56;
		int fit = Math.max(3, (height - 14 - 8 - y - 28) / row);
		int at = Math.max(0, all.indexOf(layer)), from = Math.max(0, Math.min(at - fit / 2, all.size() - fit)), to = Math.min(all.size(), from + fit);
		int auto = view == null ? row + 2 : 0;
		Draw.panel(g, x - 4, y - 4, x + w + 4, y + 11 + auto + (to - from) * row + 3);
		Draw.textScaled(g, "Глубина", x + w / 2f, y, 0.8f, UI_DIM, true);
		y += 11;
		if (view == null) {
			button(g, x, y, w, 12, "Где я", picked == null, () -> {
				picked = null;
				layerCache = null;
			});
			y += auto;
		}
		String dim = MapStorage.get().dimension();
		for (int i = from; i < to; i++, y += row) {
			int l = all.get(i);
			button(g, x, y, w, 12, MapDepth.label(l, dim), l == layer, () -> pick(l));
			if (view == null && l == MapDepth.current()) Draw.disc(g, x + 6, y + 6, 1.8f, 0xFFFFFFFF);
		}
	}

	private List<String> dimCache;
	private long dimAt;

	private List<String> dims(kz.alish.aurorahud.map.MapWorlds.Entry e, String now) {
		if (dimCache == null || System.currentTimeMillis() - dimAt > 2000) {
			dimAt = System.currentTimeMillis();
			dimCache = kz.alish.aurorahud.map.MapWorlds.dimensions(e);
			if (now != null && !dimCache.contains(now)) dimCache.add(0, now);
		}
		return dimCache;
	}

	private void drawMap(GuiGraphicsExtractor g) {
		Draw.alpha = 1f;
		if (minecraft == null || minecraft.player == null) return;
		if (follow) centerOnPlayer();
		layer = picked != null ? picked : view != null ? viewLayer() : MapDepth.current();
		if (MapScanner.settings != null) MapRegion.setMode(MapScanner.settings.layer.e().mode());
		g.enableScissor(0, 0, width, height);
		web = kz.alish.aurorahud.map.WebMap.available(view != null ? view.entry : kz.alish.aurorahud.map.MapWorlds.live(), MapStorage.get().dimension());
		var wm = kz.alish.aurorahud.map.WebMap.mode();
		boolean site = web && layer == MapDepth.SURFACE && wm != kz.alish.aurorahud.map.WebMap.Mode.OWN, plain = MapScanner.settings == null || MapScanner.settings.layer.e() == kz.alish.aurorahud.map.MapSettings.Layer.NORMAL;
		if (web) kz.alish.aurorahud.map.WebMap.touch(MapScanner.settings.webPlayers.on());
		if (site) kz.alish.aurorahud.map.WebMap.tiles(g, width / 2f, height / 2f, camX, camZ, scale, 0, 0, width, height);
		if (!site || wm == kz.alish.aurorahud.map.WebMap.Mode.MIX || !plain) MapDraw.tiles(g, layer, width / 2f, height / 2f, camX, camZ, scale, 0, 0, width, height, false, 4);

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
		if ((MapScanner.settings == null || MapScanner.settings.biomeLabels.on()) && !(site && plain && wm == kz.alish.aurorahud.map.WebMap.Mode.SITE)) biomeLabels(g);
		if (web && MapScanner.settings.webZones.on()) {
			kz.alish.aurorahud.map.WebMap.zones(g, width / 2f, height / 2f, camX, camZ, scale, 0, 18, width, height - 14, true);
			kz.alish.aurorahud.map.WebMap.names(g, width / 2f, height / 2f, camX, camZ, scale, MapScanner.settings.webPlayers.on());
		}
		if (scale >= 4) {
			int bx0 = (int) Math.floor(worldX(mouseX)), bz0 = (int) Math.floor(worldZ(mouseY));
			Draw.outline(g, Math.round(screenX(bx0)), Math.round(screenY(bz0)), Math.round(screenX(bx0 + 1)), Math.round(screenY(bz0 + 1)), 0, 0xC0FFFFFF);
		}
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
		// след и путь
		if (view == null) {
			kz.alish.aurorahud.map.Trail.draw(g, width / 2f, height / 2f, camX, camZ, scale, layer, 0, 18, width, height - 14);
			var goal = kz.alish.aurorahud.map.Route.goal();
			if (goal != null) {
				float gx = screenX(goal.x()), gy = screenY(goal.z());
				kz.alish.aurorahud.map.Route.line(g, screenX(minecraft.player.getX()), screenY(minecraft.player.getZ()), gx, gy, goal.color(), 4000);
				if (goal.portal()) MapDraw.badge(g, gx, gy, goal.color(), "◎", "Портал → " + goal.name(), true, 1.15f);
			}
		}
		hoveredPlace = web && MapScanner.settings.webPlaces.on() ? kz.alish.aurorahud.map.WebMap.places(g, width / 2f, height / 2f, camX, camZ, scale, mouseX, mouseY) : null;
		boolean wc = MapScanner.settings != null && MapScanner.settings.webPlayers.on() && kz.alish.aurorahud.map.WebMap.server(view != null ? view.entry : kz.alish.aurorahud.map.MapWorlds.live());
		if (wc && !web) kz.alish.aurorahud.map.WebMap.touch(true);
		hoveredOnline = wc ? kz.alish.aurorahud.map.WebMap.players(g, dim, width / 2f, height / 2f, camX, camZ, scale, view == null, mouseX, mouseY) : null;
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
		if (view == null && death.isPresent() && death.get().dimension().equals(minecraft.player.level().dimension())) {
			BlockPos bp = death.get().pos();
			Draw.textScaled(g, "☠", screenX(bp.getX() + 0.5), screenY(bp.getZ() + 0.5) - 4, 1.2f, Theme.get(Theme.Slot.WARN), true);
		}
		// радар
		net.minecraft.world.entity.player.Player hp = view != null ? null : kz.alish.aurorahud.map.MapRadar.draw(g, width / 2f, height / 2f, camX, camZ, scale,
				0, 18, width, height - 14, true, mouseX, mouseY);
		if (hp != null) {
			float hx = screenX(hp.getX()), hy = screenY(hp.getZ());
			String info = hp.getName().getString() + "  " + hp.getBlockX() + " " + hp.getBlockY() + " " + hp.getBlockZ();
			int tw = Draw.width(info) + 8;
			Draw.rect(g, Math.round(hx) + 8, Math.round(hy) - 6, Math.round(hx) + 8 + tw, Math.round(hy) + 6, 0xDD000000);
			Draw.text(g, info, Math.round(hx) + 12, Math.round(hy) - 4, 0xFFFFFFFF);
		}
		// игрок
		if (view == null) MapDraw.arrow(g, screenX(minecraft.player.getX()), screenY(minecraft.player.getZ()), minecraft.player.getYRot() + 180, 5, 0xFFFFFFFF, 0xE0000000);
		g.disableScissor();

		// верхняя панель
		Draw.rect(g, 0, 0, width, 18, 0xCC0B0812);
		Draw.text(g, "Карта мира", 6, 5, accent());
		String zoom = Math.round(scale * 100) / 100f + "×";
		Draw.text(g, zoom, 70, 5, UI_DIM);
		// переключатель слоёв — второй ряд справа
		if (MapScanner.settings != null) {
			int lx = width - 6;
			var layers = kz.alish.aurorahud.map.MapSettings.Layer.values();
			for (int i = layers.length - 1; i >= 0; i--) {
				var l = layers[i];
				int lw = Draw.width(l.label()) + 12;
				lx -= lw;
				button(g, lx, 22, lw, 14, l.label(), MapScanner.settings.layer.e() == l, () -> {
					MapScanner.settings.layer.set(l);
					kz.alish.aurorahud.hud.HudManager.get().save();
				});
				lx -= 2;
			}
		}
		int bx = width - 6;
		bx -= 60;
		button(g, bx, 2, 58, 14, "Закрыть", true, this::onClose);
		if (view == null) {
		bx -= 82;
		button(g, bx, 2, 80, 14, "Импорт Xaero", false, () -> {
			int n = XaeroImport.run(minecraft);
			toast(n < 0 ? "Для этого мира меток Xaero не найдено" : "Перенесено меток: " + n);
		});
		bx -= 64;
		button(g, bx, 2, 62, 14, "К игроку", false, this::centerOnPlayer);
		bx -= 66;
		button(g, bx, 2, 64, 14, follow ? "◎ Следим" : "◎ Следить", follow, () -> follow = !follow);
		bx -= 92;
		boolean confirmOld = System.currentTimeMillis() < eraseConfirmUntil;
		button(g, bx, 2, 90, 14, confirmOld ? "Точно? Ещё раз" : "⟲ Стереть старое", confirmOld, () -> {
			if (System.currentTimeMillis() < eraseConfirmUntil) {
				int n = MapStorage.get().eraseOld();
				eraseConfirmUntil = 0;
				toast(n == 0 ? "Старых участков нет" : "Стёрто старых пикселей: " + n + " — пройди там заново");
			} else {
				eraseConfirmUntil = System.currentTimeMillis() + 3000;
				toast("Удалит участки старой версии (неверные цвета). Нажми ещё раз");
			}
		});
		}
		bx -= 62;
		button(g, bx, 2, 60, 14, "☰ Список", sidebar, () -> sidebar = !sidebar);
		if (view == null) {
		bx -= 86;
		button(g, bx, 2, 84, 14, zoneMode ? "✔ Выдели зону" : "⌂ Новая зона", zoneMode, () -> {
			zoneMode = !zoneMode;
			if (zoneMode) toast("Зажми ЛКМ и выдели территорию");
		});
		}
		worldBar(g);
		if (web) webBar(g);
		depthBar(g);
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
		Draw.textScaled(g, "N ▲", width - 16, 42, 0.8f, accent(), true);

		// нижняя строка: координаты под курсором и подсказки
		int wx = (int) Math.floor(worldX(mouseX)), wz = (int) Math.floor(worldZ(mouseY));
		Draw.rect(g, 0, height - 14, width, height, 0xCC0B0812);
		Draw.text(g, "X " + wx + "   Z " + wz, 6, height - 11, Theme.get(Theme.Slot.TEXT));
		kz.alish.aurorahud.map.Zone under = dim == null ? null : kz.alish.aurorahud.map.Zones.get().at(dim, worldX(mouseX), worldZ(mouseY));
		if (under != null) {
			String zl = under.label() + "  ·  " + under.sizeX() + "×" + under.sizeZ();
			Draw.text(g, zl, 6 + Draw.width("X " + wx + "   Z " + wz) + 14, height - 11, under.color);
		}
		String hint = view != null ? "Просмотр   ·   тащи — двигать   ·   колёсико — масштаб" : hoveredWp != null ? "ЛКМ — открыть «" + hoveredWp.name + "» и проложить путь   ·   ПКМ — удалить"
				: hoveredZone != null ? "ЛКМ — изменить зону   ·   ПКМ — удалить"
				: zoneMode ? "Зажми ЛКМ и выдели территорию   ·   Esc — выйти из режима"
				: "Тащи — двигать   ·   колёсико — масштаб   ·   ПКМ — меню   ·   Shift+тащи — зона";
		Draw.textRight(g, hint, width - 6, height - 11, UI_DIM);

		if (!webInfo(g)) hoverInfo(g);
		legend(g);
		if (sidebar) sidebar(g, dim);
		if (menuOpen) contextMenu(g);

		if (toast != null && System.currentTimeMillis() < toastUntil) {
			int tw = Draw.width(toast) + 16;
			Draw.round(g, width / 2 - tw / 2, 24, width / 2 + tw / 2, 40, 3, UI_BG2);
			Draw.outline(g, width / 2 - tw / 2, 24, width / 2 + tw / 2, 40, 3, accent());
			Draw.textCentered(g, toast, width / 2, 28, UI_TEXT);
		}
	}

	@Override
	protected boolean onEmptyClick(double x, double y, int button) {
		if (menuOpen) {
			menuOpen = false;
			return true;
		}
		if (view != null) {
			dragging = button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
			lastMx = x;
			lastMy = y;
			return true;
		}
		if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
			if (hoveredWp != null) {
				minecraft.gui.setScreen(MarkEditScreen.waypoint(this, hoveredWp, false));
				return true;
			}
			if (hoveredZone != null && !zoneMode) {
				minecraft.gui.setScreen(MarkEditScreen.zone(this, hoveredZone, false));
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
		if (button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) {
			if (hoveredWp != null) {
				toast("Метка «" + hoveredWp.name + "» удалена");
				if (kz.alish.aurorahud.map.Route.isTarget(hoveredWp)) kz.alish.aurorahud.map.Route.clear();
				Waypoints.get().remove(hoveredWp);
				hoveredWp = null;
			} else if (hoveredZone != null) {
				toast("Зона «" + hoveredZone.name + "» удалена");
				kz.alish.aurorahud.map.Zones.get().remove(hoveredZone);
				hoveredZone = null;
			} else if (minecraft.player != null) {
				menuOpen = true;
				menuX = (int) x;
				menuY = (int) y;
				menuWx = worldX(x);
				menuWz = worldZ(y);
			}
			return true;
		}
		return false;
	}

	private void placeWaypoint(int wx, int wz) {
		int y = minecraft.player.getBlockY();
		int inf = infoAt(wx, wz);
		int hh = kz.alish.aurorahud.map.MapPalette.heightOf(inf);
		if (hh != Integer.MIN_VALUE) y = hh + 1;
		String name = "Метка " + (Waypoints.get().all().size() + 1);
		Waypoint wp = new Waypoint(name, wx, y, wz, Waypoints.get().nextColor(), MapStorage.get().dimension());
		Waypoints.get().add(wp);
		minecraft.gui.setScreen(MarkEditScreen.waypoint(this, wp, true));
	}

	private static int infoAt(int wx, int wz) {
		MapRegion r = MapStorage.get().region(layer, wx >> 9, wz >> 9, false);
		return r == null ? 0 : r.info(wx & 511, wz & 511);
	}

	private static int colorAt(int wx, int wz) {
		MapRegion r = MapStorage.get().region(layer, wx >> 9, wz >> 9, false);
		return r == null ? 0 : r.get(wx & 511, wz & 511);
	}

	private void contextMenu(GuiGraphicsExtractor g) {
		int wx = (int) Math.floor(menuWx), wz = (int) Math.floor(menuWz);
		boolean going = kz.alish.aurorahud.map.Route.active();
		String[] labels = {going ? "✕ Убрать путь" : "➤ Вести сюда", "⚑ Поставить метку здесь", "⌂ Новая зона", "⎘ Копировать координаты", "✛ Центр сюда"};
		int w = 0;
		for (String l : labels) w = Math.max(w, Draw.width(l));
		w += 16;
		int h = 14 + labels.length * 14 + 4;
		int x = Math.min(menuX, width - w - 2), y = Math.min(menuY, height - h - 16);
		Draw.panel(g, x, y, x + w, y + h);
		Draw.textScaled(g, "X " + wx + "  Z " + wz, x + 6, y + 4, 0.75f, UI_DIM, false);
		Runnable[] acts = {
				() -> {
					if (going) {
						kz.alish.aurorahud.map.Route.clear();
						return;
					}
					int hh = kz.alish.aurorahud.map.MapPalette.heightOf(infoAt(wx, wz));
					kz.alish.aurorahud.map.Route.set(new Waypoint(wx + " " + wz, wx, hh == Integer.MIN_VALUE ? minecraft.player.getBlockY() : hh + 1, wz, accent(), MapStorage.get().dimension()));
					toast("Путь проложен. Стрелка — вверху экрана");
				},
				() -> placeWaypoint(wx, wz),
				() -> {
					zoneMode = true;
					toast("Зажми ЛКМ и выдели территорию");
				},
				() -> {
					int inf = infoAt(wx, wz);
					int hh = kz.alish.aurorahud.map.MapPalette.heightOf(inf);
					String c = hh == Integer.MIN_VALUE ? wx + " ~ " + wz : wx + " " + (hh + 1) + " " + wz;
					minecraft.keyboardHandler.setClipboard(c);
					toast("Скопировано: " + c);
				},
				() -> {
					follow = false;
					camX = menuWx;
					camZ = menuWz;
				}};
		for (int i = 0; i < labels.length; i++) {
			int iy = y + 14 + i * 14;
			boolean hov = hovered(x + 2, iy, x + w - 2, iy + 13);
			if (hov) Draw.round(g, x + 2, iy, x + w - 2, iy + 13, 2, Colors.withAlpha(accent(), 80));
			Draw.text(g, labels[i], x + 8, iy + 3, hov ? 0xFFFFFFFF : UI_TEXT);
			Runnable a = acts[i];
			region(x + 2, iy, x + w - 2, iy + 13, () -> {
				menuOpen = false;
				a.run();
			}, null);
		}
	}

	private boolean web;
	private kz.alish.aurorahud.map.WebMap.Place hoveredPlace;
	private kz.alish.aurorahud.map.WebMap.Online hoveredOnline;

	/** Webcraft: чья карта и что с сайта показывать. */
	private void webBar(GuiGraphicsExtractor g) {
		var s = MapScanner.settings;
		int x = 6, y = height - 52;
		for (var m : kz.alish.aurorahud.map.WebMap.Mode.values()) {
			int w = Draw.width(m.label()) + 12;
			button(g, x, y, w, 14, m.label(), s.web.e() == m, () -> {
				s.web.set(m);
				kz.alish.aurorahud.hud.HudManager.get().save();
			});
			x += w + 2;
		}
		x += 6;
		int n = kz.alish.aurorahud.map.WebMap.online().size();
		Object[][] t = {{"Игроки" + (n > 0 ? " " + n : ""), s.webPlayers}, {"Государства", s.webZones}, {"Места", s.webPlaces}};
		for (Object[] o : t) {
			var b = (kz.alish.aurorahud.config.BoolSetting) o[1];
			int w = Draw.width((String) o[0]) + 12;
			button(g, x, y, w, 14, (String) o[0], b.on(), () -> {
				b.set(!b.on());
				kz.alish.aurorahud.hud.HudManager.get().save();
			});
			x += w + 2;
		}
		if (kz.alish.aurorahud.map.WebMap.failed()) Draw.text(g, "Сайт не отвечает, показываю сохранённое", x + 6, y + 3, 0xFFFFD98A);
	}

	/** Подсказка о государстве, месте или игроке с сайта; false — под курсором ничего такого. */
	private boolean webInfo(GuiGraphicsExtractor g) {
		if (!web && hoveredOnline == null || menuOpen || mouseY < 18 || mouseY > height - 54 || hoveredWp != null || hoveredZone != null) return false;
		var c = web && MapScanner.settings.webZones.on() ? kz.alish.aurorahud.map.WebMap.cityAt(worldX(mouseX), worldZ(mouseY)) : null;
		java.util.List<String> l = new java.util.ArrayList<>();
		int col = 0xFFFFFFFF;
		if (hoveredOnline != null) {
			l.add(hoveredOnline.name());
			l.add((int) hoveredOnline.x() + " " + (int) hoveredOnline.z());
			for (var q : kz.alish.aurorahud.map.WebMap.cities()) if (q.nicks().contains(hoveredOnline.name().toLowerCase(java.util.Locale.ROOT))) {
				l.add(q.title());
				col = q.color();
				break;
			}
		} else if (hoveredPlace != null) {
			l.add(hoveredPlace.title());
			if (!hoveredPlace.city().isEmpty()) l.add(hoveredPlace.city());
			l.add(hoveredPlace.x() + " " + hoveredPlace.z());
			col = hoveredPlace.color();
		} else if (c != null) {
			l.add(c.title());
			if (!c.note().isEmpty()) l.add(c.note());
			if (!c.leader().isEmpty()) l.add("Глава: " + c.leader());
			l.add("Жителей: " + c.residents() + (MapScanner.settings.webPlayers.on() ? ", онлайн: " + kz.alish.aurorahud.map.WebMap.onlineOf(c) : ""));
			if (c.area() > 0) l.add("Площадь: " + String.format(java.util.Locale.ROOT, "%,d", c.area()).replace(',', ' ') + " бл");
			col = c.color();
		} else return false;
		int w = 0;
		for (String s : l) w = Math.max(w, Draw.width(s));
		int x = mouseX + 12, y = mouseY + 10, h = l.size() * 10 + 6;
		if (x + w + 10 > width) x = mouseX - w - 18;
		if (y + h > height - 54) y = mouseY - h - 6;
		Draw.round(g, x, y, x + w + 10, y + h, 3, 0xE0101018);
		Draw.outline(g, x, y, x + w + 10, y + h, 3, Colors.withAlpha(col, 200));
		for (int i = 0; i < l.size(); i++) Draw.text(g, l.get(i), x + 5, y + 4 + i * 10, i == 0 ? 0xFFFFFFFF : UI_DIM);
		return true;
	}

	/** Подсказка под курсором: биом, блок, высота. */
	private void hoverInfo(GuiGraphicsExtractor g) {
		if (MapScanner.settings != null && !MapScanner.settings.hoverInfo.on()) return;
		if (menuOpen || mouseY < 18 || mouseY > height - 14) return;
		int wx = (int) Math.floor(worldX(mouseX)), wz = (int) Math.floor(worldZ(mouseY));
		int inf = infoAt(wx, wz);
		if (colorAt(wx, wz) == 0) return;
		var pal = kz.alish.aurorahud.map.MapPalette.get();
		java.util.List<String> lines = new java.util.ArrayList<>();
		java.util.List<Integer> cols = new java.util.ArrayList<>();
		if (inf == 0) {
			lines.add("Старый участок — пройди тут снова,");
			lines.add("чтобы обновить цвета и данные");
			cols.add(UI_DIM);
			cols.add(UI_DIM);
		} else {
			int bi = kz.alish.aurorahud.map.MapPalette.biomeOf(inf);
			lines.add("■ " + pal.biomeName(bi));
			cols.add(kz.alish.aurorahud.map.MapModes.biomeColor(bi) | 0xFF000000);
			lines.add(pal.blockName(kz.alish.aurorahud.map.MapPalette.blockOf(inf)));
			cols.add(UI_TEXT);
			int hh = kz.alish.aurorahud.map.MapPalette.heightOf(inf);
			if (hh != Integer.MIN_VALUE) {
				lines.add("Высота " + hh);
				cols.add(UI_DIM);
			}
		}
		int w = 0;
		for (String l : lines) w = Math.max(w, Draw.width(l));
		int x = mouseX + 12, y = mouseY + 10;
		if (x + w + 10 > width) x = mouseX - w - 18;
		if (y + lines.size() * 10 + 8 > height - 14) y = mouseY - lines.size() * 10 - 12;
		if (hoveredWp != null || hoveredZone != null) return;
		Draw.round(g, x, y, x + w + 10, y + lines.size() * 10 + 6, 3, 0xE0101018);
		Draw.outline(g, x, y, x + w + 10, y + lines.size() * 10 + 6, 3, Colors.withAlpha(cols.get(0), 160));
		for (int i = 0; i < lines.size(); i++) Draw.text(g, lines.get(i), x + 5, y + 4 + i * 10, cols.get(i));
	}

	/** Названия биомов поверх карты: центр каждого заметного биома на экране. */
	private void biomeLabels(GuiGraphicsExtractor g) {
		if (scale > 6) return;
		int step = 24;
		java.util.Map<Integer, double[]> acc = new java.util.HashMap<>();
		for (int sy = 18 + step / 2; sy < height - 14; sy += step) {
			for (int sx = step / 2; sx < width; sx += step) {
				int inf = infoAt((int) Math.floor(worldX(sx)), (int) Math.floor(worldZ(sy)));
				if (inf == 0) continue;
				int b = kz.alish.aurorahud.map.MapPalette.biomeOf(inf);
				double[] a = acc.computeIfAbsent(b, k -> new double[3]);
				a[0] += sx;
				a[1] += sy;
				a[2]++;
			}
		}
		var pal = kz.alish.aurorahud.map.MapPalette.get();
		boolean biomeLayer = MapScanner.settings != null && MapScanner.settings.layer.e() == kz.alish.aurorahud.map.MapSettings.Layer.BIOMES;
		int minCount = biomeLayer ? 3 : 8;
		for (var e : acc.entrySet()) {
			double[] a = e.getValue();
			if (a[2] < minCount) continue;
			float cx = (float) (a[0] / a[2]), cy = (float) (a[1] / a[2]);
			String n = pal.biomeName(e.getKey());
			float ts = biomeLayer ? 0.9f : 0.75f;
			int tw = Math.round(Draw.width(n) * ts);
			Draw.rect(g, Math.round(cx) - tw / 2 - 3, Math.round(cy) - 2, Math.round(cx) + tw / 2 + 3, Math.round(cy + 9 * ts) + 1, 0x70000000);
			Draw.textScaled(g, n, cx, cy, ts, biomeLayer ? 0xFFFFFFFF : 0xE0FFFFFF, true);
		}
	}

	private void legend(GuiGraphicsExtractor g) {
		if (MapScanner.settings == null) return;
		var layer = MapScanner.settings.layer.e();
		if (layer == kz.alish.aurorahud.map.MapSettings.Layer.HEIGHT) {
			int x = 8, y = 44, w = 12, h = 120;
			Draw.panel(g, x - 4, y - 4, x + w + 40, y + h + 14);
			for (int i = 0; i < h; i++) {
				int yy = 260 - (int) (i / (float) h * 324);
				Draw.rect(g, x, y + i, x + w, y + i + 1, 0xFF000000 | kz.alish.aurorahud.map.MapModes.heightColor(yy));
			}
			for (int yy : new int[]{256, 192, 128, 64, 0, -64}) {
				int py = y + Math.round((260 - yy) / 324f * h);
				Draw.textScaled(g, String.valueOf(yy), x + w + 4, py - 3, 0.7f, UI_TEXT, false);
			}
			Draw.textScaled(g, "линии: 8 / 32 бл", x - 1, y + h + 4, 0.6f, UI_DIM, false);
		}
	}

	private void sidebar(GuiGraphicsExtractor g, String dim) {
		int w = 180, x = width - w - 4, y = 52;
		java.util.List<Object> items = new java.util.ArrayList<>();
		if (dim != null) {
			items.addAll(Waypoints.get().inDimension(dim));
			items.addAll(kz.alish.aurorahud.map.Zones.get().inDimension(dim));
		}
		int rows = Math.max(1, Math.min(items.size(), (height - 60) / 14));
		int h = 16 + rows * 14 + 4;
		Draw.panel(g, x, y, x + w, y + h);
		Draw.text(g, "Метки и зоны  ·  " + items.size(), x + 6, y + 4, accent());
		if (items.isEmpty()) {
			Draw.textScaled(g, "ПКМ по карте — поставить метку", x + w / 2f, y + 18, 0.7f, UI_DIM, true);
			return;
		}
		double px = minecraft.player.getX(), pz = minecraft.player.getZ();
		for (int i = 0; i < rows; i++) {
			Object o = items.get(i);
			int iy = y + 16 + i * 14;
			String label;
			int col;
			double cx, cz;
			Runnable edit;
			if (o instanceof Waypoint wp) {
				label = wp.label();
				col = wp.color;
				cx = wp.x + 0.5;
				cz = wp.z + 0.5;
				edit = view != null ? null : () -> minecraft.gui.setScreen(MarkEditScreen.waypoint(this, wp, false));
			} else {
				kz.alish.aurorahud.map.Zone z = (kz.alish.aurorahud.map.Zone) o;
				label = z.label();
				col = z.color;
				cx = (z.x1 + z.x2 + 1) / 2.0;
				cz = (z.z1 + z.z2 + 1) / 2.0;
				edit = view != null ? null : () -> minecraft.gui.setScreen(MarkEditScreen.zone(this, z, false));
			}
			boolean hov = hovered(x + 2, iy, x + w - 2, iy + 13);
			if (hov) Draw.round(g, x + 2, iy, x + w - 2, iy + 13, 2, Colors.withAlpha(col, 60));
			if (label.length() > 22) label = label.substring(0, 21) + "…";
			Draw.text(g, label, x + 6, iy + 3, col);
			int d = (int) Math.hypot(cx - px, cz - pz);
			if (view == null) Draw.textRight(g, d >= 1000 ? (d / 100) / 10f + "км" : d + "м", x + w - 6, iy + 3, UI_DIM);
			double fcx = cx, fcz = cz;
			region(x + 2, iy, x + w - 2, iy + 13, () -> {
				follow = false;
				camX = fcx;
				camZ = fcz;
			}, edit);
		}
		Draw.textScaled(g, "ЛКМ — показать  ·  ПКМ — изменить", x + w / 2f, y + h + 3, 0.6f, UI_DIM, true);
	}

	private static boolean hasShiftDown() {
		long win = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
		return com.mojang.blaze3d.platform.InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || com.mojang.blaze3d.platform.InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (dragging) {
			follow = false;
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
				minecraft.gui.setScreen(MarkEditScreen.zone(this, z, true));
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
		if (e.key() == InputConstants.KEY_ESCAPE && (zoneMode || selecting)) {
			zoneMode = false;
			selecting = false;
			return true;
		}
		if (e.key() == InputConstants.KEY_PAGEUP || e.key() == InputConstants.KEY_PAGEDOWN) {
			if (view != null) view.push();
			List<Integer> l = layers();
			kz.alish.aurorahud.map.MapView.pop();
			int i = l.indexOf(layer) + (e.key() == InputConstants.KEY_PAGEUP ? -1 : 1);
			if (i >= 0 && i < l.size()) pick(l.get(i));
			return true;
		}
		if (e.key() == InputConstants.KEY_SPACE && view == null) {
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
