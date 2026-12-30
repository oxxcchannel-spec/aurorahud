package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Надетая броня и предметы в руках с прочностью. */
public class EquipmentModule extends HudModule {
	public enum Layout implements Labeled {
		COLUMN("Столбиком"), ROW("В ряд");
		private final String l;
		Layout(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Number implements Labeled {
		PERCENT("Проценты"), VALUE("Остаток прочности"), NONE("Без чисел");
		private final String l;
		Number(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Расположение", Layout.COLUMN));
	final EnumSetting<Number> number = add(new EnumSetting<>("number", "Числа", Number.PERCENT));
	final BoolSetting hands = add(new BoolSetting("hands", "Предметы в руках", true));
	final BoolSetting armor = add(new BoolSetting("armor", "Броня", true));
	final BoolSetting bars = add(new BoolSetting("bars", "Полоски прочности", true));
	final BoolSetting onlyDamageable = add(new BoolSetting("only_damageable", "Только предметы с прочностью", true));
	final IntSetting warnBelow = add(new IntSetting("warn_below", "Мигать при прочности ниже", 15, 0, 60).suffix("%"));
	final BoolSetting panel = add(new BoolSetting("panel", "Фон", true));

	public EquipmentModule() {
		super("equipment", "Броня и предметы в руках", "Прочность и предупреждение, если вот-вот сломается.",
				false, Anchor.CENTER_LEFT, 4, 0);
	}

	private List<ItemStack> items(HudContext ctx) {
		List<ItemStack> l = new ArrayList<>();
		if (armor.on()) {
			for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
				addIf(l, ctx.player.getItemBySlot(s));
			}
		}
		if (hands.on()) {
			addIf(l, ctx.player.getMainHandItem());
			addIf(l, ctx.player.getOffhandItem());
		}
		if (l.isEmpty() && ctx.editing) {
			ItemStack a = new ItemStack(Items.DIAMOND_CHESTPLATE);
			a.setDamageValue(a.getMaxDamage() / 3);
			ItemStack b = new ItemStack(Items.IRON_PICKAXE);
			b.setDamageValue(b.getMaxDamage() * 9 / 10);
			l.add(a);
			l.add(b);
		}
		return l;
	}

	private void addIf(List<ItemStack> l, ItemStack st) {
		if (st.isEmpty()) return;
		if (onlyDamageable.on() && !st.isDamageableItem()) return;
		l.add(st);
	}

	private int cellW() {
		return layout.is(Layout.COLUMN) ? 18 + (number.is(Number.NONE) ? 0 : 28) : 18;
	}

	private int cellH() {
		return layout.is(Layout.COLUMN) ? 18 : 18 + (number.is(Number.NONE) ? 0 : 8);
	}

	@Override
	public int width(HudContext ctx) {
		int n = Math.max(1, items(ctx).size());
		int pad = panel.on() ? 6 : 0;
		return (layout.is(Layout.ROW) ? n * cellW() : cellW()) + pad;
	}

	@Override
	public int height(HudContext ctx) {
		int n = Math.max(1, items(ctx).size());
		int pad = panel.on() ? 6 : 0;
		return (layout.is(Layout.COLUMN) ? n * cellH() : cellH()) + pad;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !items(ctx).isEmpty() && !ctx.player.isSpectator();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		List<ItemStack> l = items(ctx);
		if (panel.on()) Draw.panel(g, 0, 0, width(ctx), height(ctx));
		int o = panel.on() ? 3 : 0;
		for (int i = 0; i < l.size(); i++) {
			ItemStack st = l.get(i);
			int x = o + (layout.is(Layout.ROW) ? i * cellW() : 0);
			int y = o + (layout.is(Layout.COLUMN) ? i * cellH() : 0);
			Draw.item(g, st, x + 1, y + 1);
			if (!st.isDamageableItem()) continue;
			int max = Math.max(1, st.getMaxDamage());
			int left = max - st.getDamageValue();
			float frac = left / (float) max;
			int c = frac > 0.5f
					? Colors.lerp(Theme.get(Theme.Slot.WARN), Theme.get(Theme.Slot.GOOD), (frac - 0.5f) * 2)
					: Colors.lerp(Theme.get(Theme.Slot.BAD), Theme.get(Theme.Slot.WARN), frac * 2);
			boolean warn = frac * 100 < warnBelow.i();
			if (warn && ((int) (ctx.time * 4)) % 2 == 0) {
				Draw.round(g, x, y, x + 18, y + 18, 2, Colors.withAlpha(Theme.get(Theme.Slot.BAD), 70));
			}
			if (bars.on()) {
				Draw.rect(g, x + 2, y + 16, x + 16, y + 17, 0xAA000000);
				Draw.rect(g, x + 2, y + 16, x + 2 + Math.round(14 * frac), y + 17, c);
			}
			if (!number.is(Number.NONE)) {
				String t = number.is(Number.PERCENT) ? Math.round(frac * 100) + "%" : Integer.toString(left);
				if (layout.is(Layout.COLUMN)) Draw.text(g, t, x + 20, y + 5, c);
				else Draw.textScaled(g, t, x + 9, y + 18, 0.75f, c, true);
			}
		}
	}
}
