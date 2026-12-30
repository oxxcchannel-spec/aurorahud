package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Лента подобранных предметов: «+12 Булыжник», одинаковые складываются. */
public class PickupFeedModule extends HudModule {
	final IntSetting maxRows = add(new IntSetting("max_rows", "Строк максимум", 5, 1, 12));
	final FloatSetting lifetime = add(new FloatSetting("lifetime", "Время показа", 4f, 1f, 15f, 0.5f).suffix(" сек"));
	final BoolSetting icons = add(new BoolSetting("icons", "Иконки предметов", true));
	final BoolSetting losses = add(new BoolSetting("losses", "Показывать и потери (−)", false));
	final BoolSetting rarity = add(new BoolSetting("rarity", "Цвет по редкости", true));
	final BoolSetting ignoreScreens = add(new BoolSetting("ignore_screens", "Не считать перекладывание в сундуках/инвентаре", true));
	final BoolSetting rowPanel = add(new BoolSetting("row_panel", "Фон у строк", true));
	final BoolSetting newestTop = add(new BoolSetting("newest_top", "Новые сверху", false));
	final BoolSetting stripe = add(new BoolSetting("stripe", "Цветная полоска сбоку", true));

	private static final class Entry {
		ItemStack icon;
		int amount;
		float time;
		float slide; // 0..1
	}

	private final List<Entry> entries = new ArrayList<>();
	private Map<Item, Integer> last;
	private Map<Item, ItemStack> lastIcons = new HashMap<>();

	public PickupFeedModule() {
		super("pickup_feed", "Что я подобрал", "Лента: иконка, количество, название.",
				true, Anchor.CENTER_RIGHT, -4, 20);
	}

	private int rowH() {
		return 13;
	}

	@Override
	public int width(HudContext ctx) {
		return 150;
	}

	@Override
	public int height(HudContext ctx) {
		return maxRows.i() * (rowH() + 1);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !entries.isEmpty();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		Inventory inv = ctx.player.getInventory();
		Map<Item, Integer> now = new HashMap<>();
		Map<Item, ItemStack> icon = new HashMap<>();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack st = inv.getItem(i);
			if (st.isEmpty()) continue;
			now.merge(st.getItem(), st.getCount(), Integer::sum);
			icon.putIfAbsent(st.getItem(), st);
		}
		boolean frozen = ignoreScreens.on() && mc.gui.screen() != null;
		if (last != null && !frozen) {
			for (Map.Entry<Item, Integer> e : now.entrySet()) {
				int d = e.getValue() - last.getOrDefault(e.getKey(), 0);
				if (d > 0) {
					push(icon.get(e.getKey()), d, ctx);
					SessionStatsModule.picked(d);
				}
			}
			if (losses.on()) {
				for (Map.Entry<Item, Integer> e : last.entrySet()) {
					int d = now.getOrDefault(e.getKey(), 0) - e.getValue();
					if (d < 0) push(lastIcons.get(e.getKey()), d, ctx);
				}
			}
		}
		last = now;
		lastIcons = icon;
		entries.removeIf(en -> ctx.time - en.time > lifetime.f());
	}

	private void push(ItemStack st, int amount, HudContext ctx) {
		if (st == null) return;
		for (Entry en : entries) {
			if (ItemStack.isSameItem(en.icon, st) && Integer.signum(en.amount) == Integer.signum(amount)) {
				en.amount += amount;
				en.time = ctx.time;
				changed(ctx);
				return;
			}
		}
		Entry en = new Entry();
		en.icon = st.copyWithCount(1);
		en.amount = amount;
		en.time = ctx.time;
		entries.add(en);
		while (entries.size() > maxRows.i()) entries.remove(0);
		changed(ctx);
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		List<Entry> list = entries;
		if (ctx.editing && entries.isEmpty()) {
			list = new ArrayList<>();
			Object[][] demo = {{Items.COBBLESTONE, 12}, {Items.DIAMOND, 1}, {Items.ENCHANTED_GOLDEN_APPLE, 2}};
			for (Object[] d : demo) {
				Entry e = new Entry();
				e.icon = new ItemStack((Item) d[0]);
				e.amount = (Integer) d[1];
				e.time = ctx.time;
				e.slide = 1;
				list.add(e);
			}
		}
		boolean right = anchor.e().fx > 0.6f;
		int w = width(ctx), rh = rowH();
		int n = list.size();
		for (int i = 0; i < n; i++) {
			Entry e = list.get(i);
			int slot = newestTop.on() ? (n - 1 - i) : (maxRows.i() - n + i);
			int y = slot * (rh + 1);
			float age = ctx.time - e.time;
			if (!ctx.editing) e.slide = Anim.approach(e.slide, 1f, 14f * ctx.animSpeed, ctx.dt);
			float fade = age > lifetime.f() - 0.6f ? Math.max(0, (lifetime.f() - age) / 0.6f) : 1f;
			if (ctx.editing) fade = 1;

			String name = e.icon.getHoverName().getString();
			String txt = (e.amount > 0 ? "+" : "") + e.amount + "  " + name;
			int tw = Draw.width(txt) + (icons.on() ? 14 : 0) + 8;
			tw = Math.min(tw, w);
			float off = (1 - e.slide) * 40 * (right ? 1 : -1);
			int x0 = right ? w - tw : 0;

			float old = Draw.alpha;
			Draw.alpha = old * fade * e.slide;
			g.pose().pushMatrix();
			g.pose().translate(off, 0);
			if (rowPanel.on()) Draw.panel(g, x0, y, x0 + tw, y + rh);
			int accent = rarity.on() ? HotbarModule.rarityColor(e.icon) : Theme.get(Theme.Slot.ACCENT);
			if (e.amount < 0) accent = Theme.get(Theme.Slot.BAD);
			if (stripe.on()) Draw.rect(g, right ? x0 + tw - 1 : x0, y, right ? x0 + tw : x0 + 1, y + rh, accent);
			int tx = x0 + 4;
			if (icons.on()) {
				if (Draw.alpha > 0.5f) {
					g.pose().pushMatrix();
					g.pose().translate(tx, y + 0.5f);
					g.pose().scale(0.75f, 0.75f);
					Draw.item(g, e.icon, 0, 0);
					g.pose().popMatrix();
				}
				tx += 14;
			}
			String amount = (e.amount > 0 ? "+" : "") + e.amount;
			Draw.text(g, amount, tx, y + 3, e.amount > 0 ? Theme.get(Theme.Slot.GOOD) : Theme.get(Theme.Slot.BAD));
			Draw.text(g, name, tx + Draw.width(amount) + 4, y + 3, rarity.on() ? Colors.lerp(accent, Theme.get(Theme.Slot.TEXT), 0.3f) : Theme.get(Theme.Slot.TEXT));
			g.pose().popMatrix();
			Draw.alpha = old;
		}
	}
}
