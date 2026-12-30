package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class HotbarModule extends HudModule {
	public enum Layout implements Labeled {
		HORIZONTAL("Горизонтально"), VERTICAL("Вертикально");
		private final String l;
		Layout(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Selector implements Labeled {
		BOX("Рамка"), FILL("Заливка"), UNDERLINE("Подчёркивание"), CORNERS("Уголки"), RING("Кольцо");
		private final String l;
		Selector(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Durability implements Labeled {
		RING("Кольцо вокруг"), BAR("Полоска снизу"), VANILLA("Ванильная"), HIDDEN("Не показывать");
		private final String l;
		Durability(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Numbers implements Labeled {
		NONE("Нет"), SELECTED("Только у выбранного"), ALL("У всех");
		private final String l;
		Numbers(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Offhand implements Labeled {
		AUTO("По ведущей руке"), LEFT("Слева"), RIGHT("Справа"), HIDDEN("Не показывать");
		private final String l;
		Offhand(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Расположение", Layout.HORIZONTAL));
	final IntSetting slot = add(new IntSetting("slot", "Размер слота", 20, 16, 30).suffix("px"));
	final IntSetting gap = add(new IntSetting("gap", "Промежуток", 2, 0, 10).suffix("px"));
	final IntSetting pad = add(new IntSetting("pad", "Отступ панели", 3, 0, 10).suffix("px"));
	final BoolSetting panel = add(new BoolSetting("panel", "Панель под слотами", true));
	final ColorSetting panelColor = add(new ColorSetting("panel_color", "Цвет панели", Theme.Slot.PANEL));
	final ColorSetting slotColor = add(new ColorSetting("slot_color", "Цвет слота", 0x26FFFFFF));
	final EnumSetting<Selector> selector = add(new EnumSetting<>("selector", "Выделение слота", Selector.BOX));
	final ColorSetting selectorColor = add(new ColorSetting("selector_color", "Цвет выделения", Theme.Slot.ACCENT));
	final BoolSetting slide = add(new BoolSetting("slide", "Плавный переход выделения", true));
	final FloatSetting bounce = add(new FloatSetting("bounce", "Упругость перехода", 0.45f, 0f, 1f, 0.05f).percent()
			.hint("0% — плавно без перелёта, 100% — пружинит."));
	final IntSetting lift = add(new IntSetting("lift", "Подъём выбранного", 3, 0, 10).suffix("px"));
	final EnumSetting<Durability> durability = add(new EnumSetting<>("durability", "Прочность", Durability.RING));
	final BoolSetting durabilityDamagedOnly = add(new BoolSetting("dur_damaged_only", "Прочность только у повреждённых", true));
	final IntSetting warnBelow = add(new IntSetting("warn_below", "Мигать при прочности ниже", 10, 0, 50).suffix("%"));
	final BoolSetting cooldown = add(new BoolSetting("cooldown", "Показывать перезарядку", true));
	final BoolSetting countPop = add(new BoolSetting("count_pop", "«Подпрыгивание» при подборе", true));
	final BoolSetting totalCount = add(new BoolSetting("total_count", "Количество во всём инвентаре", false)
			.hint("Вместо размера стака показывает, сколько таких предметов у тебя всего — удобно для блоков и стрел."));
	final BoolSetting hideEmptySlots = add(new BoolSetting("hide_empty", "Прятать фон пустых слотов", false));
	final ColorSetting countColor = add(new ColorSetting("count_color", "Цвет количества", Theme.Slot.TEXT));
	final EnumSetting<Numbers> numbers = add(new EnumSetting<>("numbers", "Номера слотов", Numbers.NONE));
	final ColorSetting numberColor = add(new ColorSetting("number_color", "Цвет номеров", Theme.Slot.TEXT_DIM));
	final EnumSetting<Offhand> offhand = add(new EnumSetting<>("offhand", "Вторая рука", Offhand.AUTO));
	final BoolSetting itemName = add(new BoolSetting("item_name", "Название предмета при смене", true));
	final IntSetting itemNameTime = add(new IntSetting("item_name_time", "Название видно", 2, 1, 10).suffix(" сек"));
	final IntSetting itemNameHeight = add(new IntSetting("item_name_height", "Высота названия над хотбаром", 46, 0, 160).suffix("px"));

	private final Anim.Spring sel = new Anim.Spring();
	private final int[] lastCount = new int[9];
	private final float[] popAt = new float[9];
	private int lastSelected = -1;
	private float selectedAt = -99;
	private ItemStack lastSelectedStack = ItemStack.EMPTY;

	public HotbarModule() {
		super("hotbar", "Хотбар", "Панель быстрого доступа: размер слотов, выделение, прочность, перезарядка, вторая рука.",
				true, Anchor.BOTTOM_CENTER, 0, -2);
		replaces(VanillaHudElements.HOTBAR, VanillaHudElements.HELD_ITEM_TOOLTIP);
		slotColor.hint = "По умолчанию свой цвет, а не из темы.";
		panelColor.showIf(panel::on);
		bounce.showIf(slide::on);
		durabilityDamagedOnly.showIf(() -> !durability.is(Durability.HIDDEN));
		numberColor.showIf(() -> !numbers.is(Numbers.NONE));
		itemNameTime.showIf(itemName::on);
		itemNameHeight.showIf(itemName::on);
	}

	@Override
	public boolean suppressesVanilla(net.minecraft.resources.Identifier id) {
		if (id.equals(VanillaHudElements.HELD_ITEM_TOOLTIP)) return suppressesVanilla() && itemName.on();
		return suppressesVanilla();
	}

	private boolean vertical() {
		return layout.is(Layout.VERTICAL);
	}

	private int mainLen() {
		return pad.i() * 2 + 9 * slot.i() + 8 * gap.i();
	}

	private int cross() {
		return pad.i() * 2 + slot.i();
	}

	private boolean offhandVisible(HudContext ctx) {
		if (offhand.is(Offhand.HIDDEN)) return false;
		return ctx.editing || !ctx.player.getOffhandItem().isEmpty();
	}

	private boolean offhandFirst(HudContext ctx) {
		return switch (offhand.e()) {
			case LEFT -> true;
			case RIGHT -> false;
			default -> ctx.player.getMainArm() == HumanoidArm.RIGHT;
		};
	}

	/** Место под вторую руку резервируется с обеих сторон, чтобы основной ряд всегда был по центру. */
	private int extra() {
		return offhand.is(Offhand.HIDDEN) ? 0 : cross() + 6;
	}

	@Override
	public int width(HudContext ctx) {
		return vertical() ? cross() + lift.i() : mainLen() + 2 * extra();
	}

	@Override
	public int height(HudContext ctx) {
		return vertical() ? mainLen() + 2 * extra() : cross() + lift.i();
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !ctx.player.isSpectator();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		Player p = ctx.player;
		int s = p.getInventory().getSelectedSlot();
		ItemStack cur = p.getInventory().getItem(s);
		if (s != lastSelected || !ItemStack.isSameItemSameComponents(cur, lastSelectedStack)) {
			if (lastSelected != -1) {
				selectedAt = ctx.time;
				changed(ctx);
			}
			lastSelected = s;
			lastSelectedStack = cur.copy();
		}
		for (int i = 0; i < 9; i++) {
			int c = p.getInventory().getItem(i).getCount();
			if (c > lastCount[i]) {
				popAt[i] = ctx.time;
				changed(ctx);
			}
			lastCount[i] = c;
		}
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		Player p = ctx.player;
		int size = slot.i(), gp = gap.i(), pd = pad.i(), lf = lift.i();
		boolean v = vertical();
		boolean offVis = offhandVisible(ctx);
		boolean offFirst = offhandFirst(ctx);
		int mainStart = extra();
		int top = lf; // по вертикали в горизонтальном режиме

		// координаты основной панели
		int px1, py1, px2, py2;
		if (v) {
			px1 = lf; py1 = mainStart; px2 = lf + cross(); py2 = mainStart + mainLen();
		} else {
			px1 = mainStart; py1 = top; px2 = mainStart + mainLen(); py2 = top + cross();
		}
		if (panel.on()) Draw.panel(g, px1, py1, px2, py2, panelColor.c(), Theme.get(Theme.Slot.BORDER));

		int selected = p.getInventory().getSelectedSlot();
		float selPos;
		if (slide.on()) {
			float b = bounce.f();
			float stiffness = 380f * ctx.animSpeed * ctx.animSpeed;
			float damping = (2f - 1.6f * b) * (float) Math.sqrt(stiffness);
			selPos = sel.update(selected, stiffness, damping, ctx.dt);
		} else {
			sel.snap(selected);
			selPos = selected;
		}

		// слоты
		for (int i = 0; i < 9; i++) {
			float liftK = Math.max(0f, 1f - Math.abs(selPos - i));
			int ox = v ? px1 : px1 + pd + i * (size + gp);
			int oy = v ? py1 + pd + i * (size + gp) : py1 + pd;
			if (v) ox += pd - Math.round(lf * liftK);
			else oy -= Math.round(lf * liftK);
			drawSlot(g, ctx, p.getInventory().getItem(i), ox, oy, size, i, i == selected);
		}

		// выделение
		float selOff = pd + selPos * (size + gp);
		float lifted = lf * Math.max(0f, 1f - Math.abs(selPos - Math.round(selPos)));
		g.pose().pushMatrix();
		if (v) g.pose().translate(px1 + pd - lifted, py1 + selOff);
		else g.pose().translate(px1 + selOff, py1 + pd - lifted);
		drawSelector(g, size, ctx);
		g.pose().popMatrix();

		// номера
		if (!numbers.is(Numbers.NONE)) {
			for (int i = 0; i < 9; i++) {
				if (numbers.is(Numbers.SELECTED) && i != selected) continue;
				int ox = v ? px1 + pd : px1 + pd + i * (size + gp);
				int oy = v ? py1 + pd + i * (size + gp) : py1 + pd;
				if (i == selected) {
					if (v) ox -= lf;
					else oy -= lf;
				}
				g.pose().pushMatrix();
				g.pose().translate(ox + 1.5f, oy + 1f);
				g.pose().scale(0.5f, 0.5f);
				Draw.text(g, Integer.toString(i + 1), 0, 0, numberColor.c());
				g.pose().popMatrix();
			}
		}

		// вторая рука
		if (offVis) {
			ItemStack off = p.getOffhandItem();
			if (off.isEmpty() && ctx.editing) off = new ItemStack(Items.SHIELD);
			int ox, oy;
			int along = offFirst ? mainStart - cross() - 6 : mainStart + mainLen() + 6;
			if (v) {
				ox = lf;
				oy = along;
			} else {
				ox = along;
				oy = top;
			}
			if (panel.on()) Draw.panel(g, ox, oy, ox + cross(), oy + cross(), panelColor.c(), Theme.get(Theme.Slot.BORDER));
			drawSlot(g, ctx, off, ox + pd, oy + pd, size, -1, false);
		}

		// название предмета
		if (itemName.on() && !v) {
			float age = ctx.time - selectedAt;
			float life = itemNameTime.i();
			ItemStack st = p.getInventory().getItem(selected);
			if (ctx.editing && st.isEmpty()) {
				st = new ItemStack(Items.DIAMOND_SWORD);
				age = 0.5f;
			}
			if (!st.isEmpty() && age < life) {
				float a = age < 0.15f ? age / 0.15f : (age > life - 0.5f ? (life - age) / 0.5f : 1f);
				float old = Draw.alpha;
				Draw.alpha = old * Math.max(0, a);
				String name = st.getHoverName().getString();
				Draw.textCentered(g, name, mainStart + mainLen() / 2, -itemNameHeight.i(), rarityColor(st));
				Draw.alpha = old;
			}
		}
	}

	private void drawSlot(GuiGraphicsExtractor g, HudContext ctx, ItemStack st, int x, int y, int size, int idx, boolean selected) {
		if (Colors.a(slotColor.c()) > 0 && !(hideEmptySlots.on() && st.isEmpty())) Draw.round(g, x, y, x + size, y + size, Math.min(2, Draw.radius), slotColor.c());
		if (st.isEmpty()) return;

		int ix = x + (size - 16) / 2, iy = y + (size - 16) / 2;
		float pop = idx >= 0 && countPop.on() ? ctx.time - popAt[idx] : 99;
		boolean popping = pop < 0.25f;
		if (popping) {
			float k = 1f + 0.25f * (float) Math.sin(pop / 0.25f * Math.PI);
			g.pose().pushMatrix();
			g.pose().translate(ix + 8, iy + 8);
			g.pose().scale(k, k);
			g.pose().translate(-8, -8);
			Draw.item(g, st, 0, 0);
			g.pose().popMatrix();
		} else {
			Draw.item(g, st, ix, iy);
		}

		// перезарядка
		if (cooldown.on()) {
			float cd = ctx.player.getCooldowns().getCooldownPercent(st, 0f);
			if (cd > 0) {
				int h = Math.round(size * cd);
				Draw.rect(g, x, y + size - h, x + size, y + size, 0x88000000);
				Draw.rect(g, x, y + size - h, x + size, y + size - h + 1, Colors.withAlpha(Theme.get(Theme.Slot.TEXT), 160));
			}
		}

		// прочность
		if (st.isDamageableItem() && !durability.is(Durability.HIDDEN)) {
			float frac = 1f - st.getDamageValue() / (float) Math.max(1, st.getMaxDamage());
			boolean show = !durabilityDamagedOnly.on() || st.getDamageValue() > 0;
			if (show) {
				int c = frac > 0.5f
						? Colors.lerp(Theme.get(Theme.Slot.WARN), Theme.get(Theme.Slot.GOOD), (frac - 0.5f) * 2)
						: Colors.lerp(Theme.get(Theme.Slot.BAD), Theme.get(Theme.Slot.WARN), frac * 2);
				boolean warn = frac * 100 < warnBelow.i();
				if (warn && ((int) (ctx.time * 4)) % 2 == 0) c = Theme.get(Theme.Slot.BAD);
				switch (durability.e()) {
					case RING -> {
						float cx = x + size / 2f, cy = y + size / 2f, r = size / 2f;
						Draw.ring(g, cx, cy, r, 1.2f, 0, 1, 0x40000000);
						Draw.ring(g, cx, cy, r, 1.2f, 0, frac, c);
					}
					case BAR -> {
						Draw.rect(g, x + 2, y + size - 2, x + size - 2, y + size - 1, 0xAA000000);
						Draw.rect(g, x + 2, y + size - 2, x + 2 + Math.round((size - 4) * frac), y + size - 1, c);
					}
					case VANILLA -> {
						// как ванильная полоска: 13px, цвет и длина от самого предмета
						Draw.rect(g, ix + 2, iy + 13, ix + 15, iy + 15, 0xFF000000);
						Draw.rect(g, ix + 2, iy + 13, ix + 2 + st.getBarWidth(), iy + 14, 0xFF000000 | st.getBarColor());
					}
					default -> {
					}
				}
				if (warn) Draw.rect(g, x, y, x + size, y + size, Colors.withAlpha(Theme.get(Theme.Slot.BAD), ((int) (ctx.time * 4)) % 2 == 0 ? 50 : 0));
			}
		}

		// количество
		int count = st.getCount();
		if (totalCount.on() && idx >= 0) {
			count = 0;
			var inv = ctx.player.getInventory();
			for (int i = 0; i < 36; i++) {
				ItemStack o = inv.getItem(i);
				if (ItemStack.isSameItemSameComponents(o, st)) count += o.getCount();
			}
		}
		if (count > 1) {
			String s = count >= 1000 ? (count / 1000) + "k" : Integer.toString(count);
			Draw.textRight(g, s, x + size - 1 + (size > 18 ? 0 : 1), y + size - 8, countColor.c());
		}
	}

	private void drawSelector(GuiGraphicsExtractor g, int size, HudContext ctx) {
		int c = selectorColor.c();
		switch (selector.e()) {
			case BOX -> {
				Draw.outline(g, -1, -1, size + 1, size + 1, Draw.radius, c);
				Draw.outline(g, 0, 0, size, size, Draw.radius, Colors.mulAlpha(c, 0.35f));
			}
			case FILL -> Draw.round(g, 0, 0, size, size, Math.min(2, Draw.radius), Colors.mulAlpha(c, 0.35f));
			case UNDERLINE -> Draw.rect(g, 2, size + 1, size - 2, size + 2, c);
			case CORNERS -> {
				int k = Math.max(3, size / 4);
				Draw.rect(g, -1, -1, k, 0, c);
				Draw.rect(g, -1, -1, 0, k, c);
				Draw.rect(g, size - k, -1, size + 1, 0, c);
				Draw.rect(g, size, -1, size + 1, k, c);
				Draw.rect(g, -1, size, k, size + 1, c);
				Draw.rect(g, -1, size - k, 0, size + 1, c);
				Draw.rect(g, size - k, size, size + 1, size + 1, c);
				Draw.rect(g, size, size - k, size + 1, size + 1, c);
			}
			case RING -> {
				float pulse = 0.8f + 0.2f * (float) Math.sin(ctx.time * 4);
				Draw.ring(g, size / 2f, size / 2f, size / 2f + 1.5f, 1.5f, 0, 1, Colors.mulAlpha(c, pulse));
			}
		}
	}

	static int rarityColor(ItemStack st) {
		return switch (st.getRarity()) {
			case UNCOMMON -> 0xFFFFFF55;
			case RARE -> 0xFF55FFFF;
			case EPIC -> 0xFFFF55FF;
			default -> Theme.get(Theme.Slot.TEXT);
		};
	}
}
