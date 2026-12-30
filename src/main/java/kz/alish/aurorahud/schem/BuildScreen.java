package kz.alish.aurorahud.schem;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.aurorahud.gui.UiScreen;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Меню стройки: схемы, сохранение выделения, размещение, материалы. */
public class BuildScreen extends UiScreen {
	private enum Tab {LIST("☰ Схемы"), SAVE("⬚ Сохранить"), PLACE("✥ Размещение"), MATS("▤ Материалы");
		final String label;

		Tab(String l) {
			label = l;
		}
	}

	private static Tab tab = Tab.LIST;
	private EditBox name;
	private float scroll;
	private String toast;
	private long toastUntil, deleteConfirmUntil;
	private Path deleteTarget;

	public BuildScreen() {
		super(Component.literal("Стройка"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int wx() {
		return (width - ww()) / 2;
	}

	private int wy() {
		return (height - wh()) / 2;
	}

	private int ww() {
		return Math.min(width - 16, 360);
	}

	private int wh() {
		return Math.min(height - 16, 260);
	}

	@Override
	protected void init() {
		super.init();
		name = new EditBox(font, wx() + 14, wy() + 112, ww() - 28, 16, Component.literal("Название"));
		name.setHint(Component.literal("Название постройки"));
		name.setMaxLength(40);
		addRenderableWidget(name);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		Draw.rect(g, 0, 0, width, height, 0x50000000);
	}

	private void toast(String s) {
		toast = s;
		toastUntil = System.currentTimeMillis() + 2500;
	}

	@Override
	protected void draw(GuiGraphicsExtractor g) {
		int x = wx(), y = wy(), w = ww(), h = wh();
		int acc = accent();
		Draw.round(g, x, y, x + w, y + h, 6, UI_BG);
		Draw.outline(g, x, y, x + w, y + h, 6, Colors.withAlpha(acc, 150));
		Draw.textScaled(g, "⌂ Стройка по схемам", x + 10, y + 8, 1.3f, UI_TEXT, false);
		// вкладки
		int tx = x + 10;
		for (Tab t : Tab.values()) {
			int tw = Draw.width(t.label) + 12;
			button(g, tx, y + 24, tw, 15, t.label, tab == t, () -> {
				tab = t;
				scroll = 0;
			});
			tx += tw + 3;
		}
		name.visible = tab == Tab.SAVE;
		name.setX(x + 14);
		name.setY(y + 112);
		name.setWidth(w - 28);
		int cy = y + 46;
		switch (tab) {
			case LIST -> drawList(g, x, cy, w, h);
			case SAVE -> drawSave(g, x, cy, w);
			case PLACE -> drawPlace(g, x, cy, w);
			case MATS -> drawMats(g, x, cy, w, h);
		}
		button(g, x + w - 70, y + h - 22, 60, 16, "Закрыть", true, this::onClose);
		if (toast != null && System.currentTimeMillis() < toastUntil) {
			int tw2 = Draw.width(toast) + 16;
			Draw.round(g, x + (w - tw2) / 2, y + h - 44, x + (w + tw2) / 2, y + h - 28, 4, UI_BG2);
			Draw.text(g, toast, x + (w - tw2) / 2 + 8, y + h - 40, UI_TEXT);
		}
	}

	// ---------------- схемы
	private void drawList(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (BuildFx.schem != null) {
			Draw.round(g, x + 10, y, x + w - 10, y + 30, 4, Colors.withAlpha(accent(), 45));
			Draw.text(g, "Сейчас: " + BuildFx.schem.name, x + 16, y + 4, UI_TEXT);
			Draw.textScaled(g, BuildFx.schem.sx + "×" + BuildFx.schem.sy + "×" + BuildFx.schem.sz + " · блоков: " + BuildFx.schem.nonAir(),
					x + 16, y + 16, 0.75f, UI_DIM, false);
			button(g, x + w - 100, y + 7, 84, 15, "Убрать", false, () -> {
				BuildFx.unload(minecraft);
				toast("Голограмма убрана");
			});
			y += 36;
		}
		List<Path> files = Schematic.list();
		if (files.isEmpty()) {
			wrappedText(g, "Схем пока нет. В одиночке открой «Сохранить»: отметь два угла постройки и дай ей имя. Файлы лежат в config/aurorahud/schematics — их можно передать другу.",
					x + 14, y + 4, w - 28, UI_DIM);
			return;
		}
		int bottom = y + h - 80;
		g.enableScissor(x + 8, y, x + w - 8, bottom);
		int ry = y - Math.round(scroll);
		for (Path f : files) {
			String n = f.getFileName().toString().replace(".aschem", "");
			boolean cur = f.getFileName().toString().equals(BuildFx.schemFile);
			Draw.round(g, x + 10, ry, x + w - 10, ry + 20, 4, cur ? Colors.withAlpha(accent(), 60) : UI_CARD);
			Draw.text(g, (cur ? "▶ " : "") + n, x + 16, ry + 6, UI_TEXT);
			button(g, x + w - 150, ry + 3, 70, 14, "Загрузить", !cur, () -> {
				BuildFx.load(f, minecraft);
				tab = Tab.PLACE;
				toast("Загружено. Поставь постройку на место");
			});
			boolean confirm = f.equals(deleteTarget) && System.currentTimeMillis() < deleteConfirmUntil;
			button(g, x + w - 76, ry + 3, 60, 14, confirm ? "Точно?" : "Удалить", false, () -> {
				if (f.equals(deleteTarget) && System.currentTimeMillis() < deleteConfirmUntil) {
					try {
						Files.deleteIfExists(f);
						toast("Схема удалена");
					} catch (Exception e) {
						toast("Не удалось удалить");
					}
					deleteTarget = null;
				} else {
					deleteTarget = f;
					deleteConfirmUntil = System.currentTimeMillis() + 2500;
				}
			});
			ry += 23;
		}
		g.disableScissor();
	}

	// ---------------- сохранение
	private void drawSave(GuiGraphicsExtractor g, int x, int y, int w) {
		wrappedText(g, "Наведи прицел на угол постройки и нажми «Точка 1», потом на противоположный угол — «Точка 2». "
				+ "Удобнее клавишами (Управление → Aurora HUD), не открывая это окно.", x + 14, y, w - 28, UI_DIM);
		y += 30;
		BlockPos p1 = BuildFx.pos1, p2 = BuildFx.pos2;
		button(g, x + 14, y, 100, 16, "Точка 1", false, () -> {
			BuildFx.setPos1();
		});
		Draw.text(g, p1 == null ? "—" : p1.getX() + " " + p1.getY() + " " + p1.getZ(), x + 120, y + 4, 0xFF7CE38B);
		y += 20;
		button(g, x + 14, y, 100, 16, "Точка 2", false, () -> {
			BuildFx.setPos2();
		});
		Draw.text(g, p2 == null ? "—" : p2.getX() + " " + p2.getY() + " " + p2.getZ(), x + 120, y + 4, 0xFF4FC3F7);
		y += 52;
		if (p1 != null && p2 != null) {
			int sx = Math.abs(p1.getX() - p2.getX()) + 1, sy = Math.abs(p1.getY() - p2.getY()) + 1, sz = Math.abs(p1.getZ() - p2.getZ()) + 1;
			Draw.text(g, "Размер: " + sx + " × " + sy + " × " + sz + "  (" + (sx * sy * sz) + " блоков)", x + 14, y, UI_TEXT);
		}
		y += 14;
		button(g, x + 14, y, w - 28, 18, "💾 Сохранить схему", true, () -> {
			if (BuildFx.pos1 == null || BuildFx.pos2 == null) {
				toast("Сначала отметь обе точки");
				return;
			}
			String n = name.getValue().trim();
			if (n.isEmpty()) n = "Постройка " + (Schematic.list().size() + 1);
			try {
				Schematic s = Schematic.capture(minecraft.level, BuildFx.pos1, BuildFx.pos2, n);
				s.save();
				toast("Сохранено: " + n + " (" + s.nonAir() + " блоков)");
			} catch (Exception e) {
				toast(e.getMessage() == null ? "Ошибка сохранения" : e.getMessage());
			}
		});
	}

	// ---------------- размещение
	private void drawPlace(GuiGraphicsExtractor g, int x, int y, int w) {
		if (BuildFx.schem == null) {
			wrappedText(g, "Сначала загрузи схему во вкладке «Схемы».", x + 14, y + 4, w - 28, UI_DIM);
			return;
		}
		BlockPos o = BuildFx.origin;
		Draw.text(g, BuildFx.schem.name + "  ·  угол: " + o.getX() + " " + o.getY() + " " + o.getZ(), x + 14, y, UI_TEXT);
		y += 14;
		button(g, x + 14, y, 150, 16, "⌖ Поставить у ног", true, () -> {
			BuildFx.origin = minecraft.player.blockPosition();
			BuildFx.moved(minecraft);
		});
		button(g, x + 168, y, 150, 16, "⌖ На блок под прицелом", false, () -> {
			BlockPos t = BuildFx.target(minecraft);
			if (t != null) {
				BuildFx.origin = t.above();
				BuildFx.moved(minecraft);
			}
		});
		y += 22;
		String[] labels = {"X −", "X +", "Y −", "Y +", "Z −", "Z +"};
		int[][] d = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};
		for (int i = 0; i < 6; i++) {
			int[] dd = d[i];
			button(g, x + 14 + i * 52, y, 48, 16, labels[i], false, () -> {
				int step = hasShift() ? 5 : 1;
				BuildFx.origin = BuildFx.origin.offset(dd[0] * step, dd[1] * step, dd[2] * step);
				BuildFx.moved(minecraft);
			});
		}
		y += 18;
		Draw.textScaled(g, "Shift — шаг 5 блоков", x + 14, y, 0.65f, UI_DIM, false);
		y += 12;
		button(g, x + 14, y, 100, 16, "⟳ Повернуть", false, () -> {
			BuildFx.rot = (BuildFx.rot + 1) & 3;
			BuildFx.moved(minecraft);
		});
		button(g, x + 118, y, 100, 16, BuildFx.mirror ? "⇋ Отражено" : "⇋ Отразить", BuildFx.mirror, () -> {
			BuildFx.mirror = !BuildFx.mirror;
			BuildFx.moved(minecraft);
		});
		Draw.text(g, "Поворот: " + BuildFx.rot * 90 + "°", x + 226, y + 4, UI_DIM);
		y += 24;
		// слои
		var st = BuildFx.settings;
		button(g, x + 14, y, 150, 16, st.layers.e().label(), false, () -> {
			st.layers.cycle(1);
			BuildFx.resetScan();
		});
		button(g, x + 168, y, 30, 16, "−", false, () -> {
			BuildFx.layer = Math.max(0, BuildFx.layer - 1);
			BuildFx.moved(minecraft);
		});
		Draw.textCentered(g, "слой " + (BuildFx.layer + 1) + "/" + BuildFx.schem.sy, x + 238, y + 4, UI_TEXT);
		button(g, x + 278, y, 30, 16, "+", false, () -> {
			BuildFx.layer = Math.min(BuildFx.schem.sy - 1, BuildFx.layer + 1);
			BuildFx.moved(minecraft);
		});
		y += 24;
		int pct = BuildFx.total == 0 ? 0 : BuildFx.placed * 100 / BuildFx.total;
		Draw.text(g, "Построено: " + BuildFx.placed + " / " + BuildFx.total + "  (" + pct + "%)", x + 14, y, UI_TEXT);
		Draw.round(g, x + 14, y + 12, x + w - 14, y + 17, 2, 0x50000000);
		Draw.round(g, x + 14, y + 12, x + 14 + Math.round((w - 28) * pct / 100f), y + 17, 2, accent());
		y += 24;
		Draw.textScaled(g, "Призрачные блоки — поставить · красные — не тот блок · оранжевые — повернуть", x + 14, y, 0.65f, UI_DIM, false);
	}

	private static boolean hasShift() {
		long win = net.minecraft.client.Minecraft.getInstance().getWindow().handle();
		return org.lwjgl.glfw.GLFW.glfwGetKey(win, org.lwjgl.glfw.InputConstants.KEY_LSHIFT) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
	}

	// ---------------- материалы
	private static String stacks(int n, int max) {
		if (n <= 0) return "0";
		if (max <= 1) return String.valueOf(n);
		int st = n / max, r = n % max;
		if (n >= max * 27) {
			int sh = n / (max * 27);
			return n + " (" + sh + " шалк" + (st - sh * 27 > 0 ? " + " + (st - sh * 27) + " ст" : "") + ")";
		}
		return st == 0 ? String.valueOf(n) : n + " (" + st + " ст" + (r > 0 ? " + " + r : "") + ")";
	}

	private void drawMats(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		if (BuildFx.schem == null) {
			wrappedText(g, "Сначала загрузи схему во вкладке «Схемы».", x + 14, y + 4, w - 28, UI_DIM);
			return;
		}
		Map<Item, int[]> mats = BuildFx.materials;
		int dim = UI_DIM;
		Draw.textScaled(g, "Предмет", x + 34, y, 0.7f, dim, false);
		Draw.textScaled(g, "осталось", x + w - 150, y, 0.7f, dim, false);
		Draw.textScaled(g, "есть", x + w - 86, y, 0.7f, dim, false);
		Draw.textScaled(g, "не хватает", x + w - 56, y, 0.7f, dim, false);
		y += 10;
		int bottom = y + h - 90;
		g.enableScissor(x + 8, y, x + w - 8, bottom);
		int ry = y - Math.round(scroll);
		int missingTypes = 0;
		for (Map.Entry<Item, int[]> e : mats.entrySet()) {
			Item it = e.getKey();
			int need = e.getValue()[0], done = e.getValue()[1];
			int left = Math.max(0, need - done);
			int have = BuildFx.have(minecraft, it);
			int lack = Math.max(0, left - have);
			if (lack > 0) missingTypes++;
			ItemStack st = new ItemStack(it);
			if (ry > y - 18 && ry < bottom) {
				if (left == 0) Draw.round(g, x + 10, ry, x + w - 10, ry + 17, 3, 0x2030C070);
				else if (lack > 0) Draw.round(g, x + 10, ry, x + w - 10, ry + 17, 3, 0x22FF4060);
				g.item(st, x + 12, ry);
				String nm = st.getHoverName().getString();
				if (nm.length() > 18) nm = nm.substring(0, 17) + "…";
				Draw.text(g, nm, x + 32, ry + 5, left == 0 ? dim : UI_TEXT);
				Draw.textScaled(g, left == 0 ? "✔" : stacks(left, st.getMaxStackSize()), x + w - 150, ry + 6, 0.7f, left == 0 ? 0xFF7CE38B : UI_TEXT, false);
				Draw.textScaled(g, String.valueOf(have), x + w - 86, ry + 6, 0.7f, UI_TEXT, false);
				Draw.textScaled(g, lack == 0 ? "—" : String.valueOf(lack), x + w - 56, ry + 6, 0.7f, lack > 0 ? 0xFFFF6A6A : dim, false);
				final String q = nm;
				region(x + 10, ry, x + w - 10, ry + 17, null, () -> {
					var res = kz.alish.aurorahud.sort.ChestSorter.search(BuildFx.materialName(it));
					if (res.isEmpty()) toast("На складе не найдено: " + q);
					else {
						kz.alish.aurorahud.sort.ChestSorter.highlight(res, q);
						toast("Подсвечено сундуков: " + res.size());
					}
				});
			}
			ry += 19;
		}
		g.disableScissor();
		Draw.textScaled(g, (missingTypes == 0 ? "Всего хватает ✔" : "Не хватает видов: " + missingTypes) + "  ·  ПКМ по строке — найти на складе",
				x + 14, bottom + 4, 0.7f, missingTypes == 0 ? 0xFF7CE38B : dim, false);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scroll = Math.max(0, scroll - (float) v * 20);
		return true;
	}
}
