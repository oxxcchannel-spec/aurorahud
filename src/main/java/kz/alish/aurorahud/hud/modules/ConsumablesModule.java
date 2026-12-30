package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** Счётчик расходников: стрелы, тотемы, жемчуг, золотые яблоки, фейерверки, еда. */
public class ConsumablesModule extends HudModule {
	public enum Layout implements Labeled {
		COLUMN("Столбиком"), ROW("В ряд");
		private final String l;
		Layout(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Расположение", Layout.ROW));
	final BoolSetting arrows = add(new BoolSetting("arrows", "Стрелы (только с луком/арбалетом в руке)", true));
	final BoolSetting totems = add(new BoolSetting("totems", "Тотемы бессмертия", true));
	final BoolSetting pearls = add(new BoolSetting("pearls", "Эндер-жемчуг", true));
	final BoolSetting gapples = add(new BoolSetting("gapples", "Золотые яблоки", true));
	final BoolSetting rockets = add(new BoolSetting("rockets", "Фейерверки (в полёте на элитрах)", true));
	final BoolSetting xpBottles = add(new BoolSetting("xp_bottles", "Пузырьки опыта", false));
	final BoolSetting hideZero = add(new BoolSetting("hide_zero", "Прятать, если 0", true));
	final IntSetting warnBelow = add(new IntSetting("warn_below", "Красным, если меньше", 3, 0, 32));

	private record Entry(ItemStack icon, int count) {
	}

	public ConsumablesModule() {
		super("consumables", "Стрелы, тотемы, жемчуг", "Сколько осталось стрел, тотемов, жемчуга, яблок и фейерверков.",
				true, Anchor.BOTTOM_CENTER, 120, -4);
	}

	private int count(HudContext ctx, Item... items) {
		int n = 0;
		var inv = ctx.player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			for (Item it : items) if (s.is(it)) n += s.getCount();
		}
		return n;
	}

	private List<Entry> entries(HudContext ctx) {
		List<Entry> l = new ArrayList<>();
		boolean bow = ctx.player.getMainHandItem().is(Items.BOW) || ctx.player.getMainHandItem().is(Items.CROSSBOW)
				|| ctx.player.getOffhandItem().is(Items.BOW) || ctx.player.getOffhandItem().is(Items.CROSSBOW);
		if (arrows.on() && (bow || ctx.editing)) add(l, Items.ARROW, count(ctx, Items.ARROW, Items.SPECTRAL_ARROW, Items.TIPPED_ARROW));
		if (totems.on()) add(l, Items.TOTEM_OF_UNDYING, count(ctx, Items.TOTEM_OF_UNDYING));
		if (pearls.on()) add(l, Items.ENDER_PEARL, count(ctx, Items.ENDER_PEARL));
		if (gapples.on()) add(l, Items.GOLDEN_APPLE, count(ctx, Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE));
		if (rockets.on() && (ctx.player.isFallFlying() || ctx.editing)) add(l, Items.FIREWORK_ROCKET, count(ctx, Items.FIREWORK_ROCKET));
		if (xpBottles.on()) add(l, Items.EXPERIENCE_BOTTLE, count(ctx, Items.EXPERIENCE_BOTTLE));
		if (ctx.editing && l.isEmpty()) add(l, Items.TOTEM_OF_UNDYING, 2);
		return l;
	}

	private void add(List<Entry> l, Item icon, int n) {
		if (n == 0 && hideZero.on()) return;
		l.add(new Entry(new ItemStack(icon), n));
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !ctx.player.isSpectator() && !entries(ctx).isEmpty();
	}

	@Override
	public int width(HudContext ctx) {
		int n = Math.max(1, entries(ctx).size());
		return layout.is(Layout.ROW) ? n * 34 : 40;
	}

	@Override
	public int height(HudContext ctx) {
		int n = Math.max(1, entries(ctx).size());
		return layout.is(Layout.ROW) ? 20 : n * 19;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		List<Entry> l = entries(ctx);
		for (int i = 0; i < l.size(); i++) {
			Entry e = l.get(i);
			int x = layout.is(Layout.ROW) ? i * 34 : 0, y = layout.is(Layout.ROW) ? 0 : i * 19;
			Draw.panel(g, x, y, x + 32, y + 18);
			if (Draw.alpha > 0.5f) Draw.item(g, e.icon, x + 1, y + 1);
			int c = e.count < warnBelow.i() ? Theme.get(Theme.Slot.BAD) : Theme.get(Theme.Slot.TEXT);
			Draw.textRight(g, Integer.toString(e.count), x + 30, y + 5, c);
		}
	}
}
