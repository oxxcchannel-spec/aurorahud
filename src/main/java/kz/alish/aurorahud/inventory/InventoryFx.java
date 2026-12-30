package kz.alish.aurorahud.inventory;

import kz.alish.aurorahud.compat.Access;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ExtractItemDecorationsCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class InventoryFx {
	public static InventorySettings settings;

	private InventoryFx() {
	}

	private static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			long openedAt = System.nanoTime();
			boolean[] pushed = {false};
			ScreenEvents.beforeExtract(screen).register((s, g, mx, my, td) -> {
				pushed[0] = false;
				if (!on() || !settings.openAnim.on()) return;
				float t = (System.nanoTime() - openedAt) / 1_000_000_000f / settings.openTime.f();
				if (t >= 1f) return;
				float k = 0.9f + 0.1f * Anim.easeOutBack(t);
				g.pose().pushMatrix();
				g.pose().translate(s.width / 2f, s.height / 2f);
				g.pose().scale(k, k);
				g.pose().translate(-s.width / 2f, -s.height / 2f);
				pushed[0] = true;
			});
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, td) -> {
				if (pushed[0]) {
					g.pose().popMatrix();
					pushed[0] = false;
				}
				if (on()) {
					try {
						afterRender(cs, g);
					} catch (Exception e) {
						kz.alish.aurorahud.AuroraHud.LOGGER.error("Ошибка отрисовки поверх инвентаря", e);
					}
				}
			});
		});

		ExtractItemDecorationsCallback.EVENT.register(InventoryFx::itemOverlay);
		ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> {
			if (on()) tooltip(stack, lines);
		});
	}

	// ---------------- поверх окна ----------------

	private static void afterRender(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
		HudManager.get().general.applyToDraw();
		Draw.alpha = 1f;
		int[] box = Access.screenBox(s);
		int left = box[0], top = box[1];
		Slot hovered = Access.hoveredSlot(s);
		int hl = Colors.withAlpha(settings.highlight.c(), 255);

		if (hovered != null && hovered.hasItem() && settings.sameItems.on()) {
			ItemStack ref = hovered.getItem();
			float pulse = 0.6f + 0.4f * (float) Math.sin(System.nanoTime() / 1e9 * 6);
			for (Slot sl : s.getMenu().slots) {
				if (sl == hovered || !sl.hasItem() || !ItemStack.isSameItem(sl.getItem(), ref)) continue;
				int x = left + sl.x, y = top + sl.y;
				Draw.rect(g, x, y, x + 16, y + 16, Colors.withAlpha(hl, Math.round(40 * pulse)));
				Draw.outline(g, x - 1, y - 1, x + 17, y + 17, 0, Colors.mulAlpha(hl, pulse));
			}
		}
		if (hovered != null && settings.hoverGlow.on()) {
			int x = left + hovered.x, y = top + hovered.y;
			Draw.outline(g, x - 1, y - 1, x + 17, y + 17, 0, hl);
			Draw.outline(g, x - 2, y - 2, x + 18, y + 18, 0, Colors.withAlpha(hl, 70));
		}

		if (settings.furnace.on()) {
			if (s instanceof AbstractFurnaceScreen<?> && s.getMenu() instanceof AbstractFurnaceMenu fm) {
				String a = "Готовка " + Math.round(fm.getBurnProgress() * 100) + "%";
				String b = fm.isLit() ? "Топливо " + Math.round(fm.getLitProgress() * 100) + "%" : "Огонь погас";
				infoBar(g, left, top + box[3] + 3, box[2], a, b, fm.getBurnProgress(), fm.isLit() ? fm.getLitProgress() : 0);
			} else if (s instanceof BrewingStandScreen && s.getMenu() instanceof BrewingStandMenu bm) {
				int ticks = bm.getBrewingTicks();
				float p = ticks > 0 ? 1f - ticks / 400f : 0f;
				String a = ticks > 0 ? "Варка: ещё " + Math.max(1, ticks / 20) + " сек" : "Не варится";
				String b = "Огненный порошок " + bm.getFuel() + "/20";
				infoBar(g, left, top + box[3] + 3, box[2], a, b, p, bm.getFuel() / 20f);
			}
		}

		// сводку прячем, пока открыта подсказка предмета — иначе панель наезжает на неё
		boolean tooltip = hovered != null && hovered.hasItem();
		if (settings.summary.on() && !tooltip) summary(s, g, left, top, box[2]);
	}

	private static void infoBar(GuiGraphicsExtractor g, int x, int y, int w, String a, String b, float pa, float pb) {
		if (y + 26 > g.guiHeight()) return;
		Draw.panel(g, x, y, x + w, y + 24);
		int acc = Theme.get(Theme.Slot.ACCENT), warn = Theme.get(Theme.Slot.WARN);
		Draw.text(g, a, x + 5, y + 3, Theme.get(Theme.Slot.TEXT));
		Draw.textRight(g, b, x + w - 5, y + 3, Theme.get(Theme.Slot.TEXT_DIM));
		int half = (w - 14) / 2;
		Draw.rect(g, x + 5, y + 15, x + 5 + half, y + 18, 0x55000000);
		Draw.rect(g, x + 5, y + 15, x + 5 + Math.round(half * Math.max(0, Math.min(1, pa))), y + 18, acc);
		Draw.rect(g, x + w - 5 - half, y + 15, x + w - 5, y + 18, 0x55000000);
		Draw.rect(g, x + w - 5 - half, y + 15, x + w - 5 - half + Math.round(half * Math.max(0, Math.min(1, pb))), y + 18, warn);
	}

	private static void summary(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int left, int top, int imageW) {
		if (s instanceof InventoryScreen || s instanceof CreativeModeInventoryScreen || s instanceof CraftingScreen) return;
		Map<Item, Integer> counts = new LinkedHashMap<>();
		Map<Item, ItemStack> icons = new LinkedHashMap<>();
		int total = 0, empty = 0;
		for (Slot sl : s.getMenu().slots) {
			if (sl.container instanceof Inventory) continue;
			total++;
			if (!sl.hasItem()) {
				empty++;
				continue;
			}
			ItemStack st = sl.getItem();
			counts.merge(st.getItem(), st.getCount(), Integer::sum);
			icons.putIfAbsent(st.getItem(), st);
		}
		if (total < 5) return;
		List<Map.Entry<Item, Integer>> list = new ArrayList<>(counts.entrySet());
		list.sort((x, y) -> Integer.compare(y.getValue(), x.getValue()));

		int rows = Math.min(list.size(), 10);
		int pw = 92, ph = 26 + rows * 12 + (list.size() > rows ? 10 : 0);
		int px = left + imageW + 4;
		if (px + pw > s.width - 2) px = left - pw - 4;
		if (px < 2) return;
		int py = top;
		Draw.panel(g, px, py, px + pw, py + ph);
		Draw.text(g, "Содержимое", px + 5, py + 4, Theme.get(Theme.Slot.ACCENT));
		float fillK = (total - empty) / (float) total;
		Draw.rect(g, px + 5, py + 15, px + pw - 5, py + 17, 0x55000000);
		Draw.rect(g, px + 5, py + 15, px + 5 + Math.round((pw - 10) * fillK), py + 17,
				fillK > 0.9f ? Theme.get(Theme.Slot.BAD) : Theme.get(Theme.Slot.GOOD));
		Draw.textScaled(g, "свободно " + empty + "/" + total, px + pw - 5 - Draw.width("свободно " + empty + "/" + total) * 0.6f, py + 18.5f, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), false);
		int y = py + 26;
		for (int i = 0; i < rows; i++) {
			Map.Entry<Item, Integer> e = list.get(i);
			ItemStack icon = icons.get(e.getKey());
			g.pose().pushMatrix();
			g.pose().translate(px + 4, y - 1);
			g.pose().scale(0.625f, 0.625f);
			g.item(icon, 0, 0);
			g.pose().popMatrix();
			String name = icon.getHoverName().getString();
			String cnt = "×" + e.getValue();
			int maxName = pw - 20 - Draw.width(cnt) - 4;
			while (Draw.width(name) > maxName && name.length() > 3) name = name.substring(0, name.length() - 1);
			Draw.text(g, name, px + 16, y + 1, Theme.get(Theme.Slot.TEXT));
			Draw.textRight(g, cnt, px + pw - 5, y + 1, Theme.get(Theme.Slot.TEXT_DIM));
			y += 12;
		}
		if (list.size() > rows) Draw.textScaled(g, "и ещё " + (list.size() - rows) + " видов…", px + 5, y + 1, 0.7f, Theme.get(Theme.Slot.TEXT_DIM), false);
	}

	// ---------------- поверх каждой иконки ----------------

	private static void itemOverlay(GuiGraphicsExtractor g, Font font, ItemStack st, int x, int y) {
		if (!on() || st.isEmpty()) return;
		Draw.alpha = 1f;
		if (settings.rarityMarks.on()) {
			int c = switch (st.getRarity()) {
				case UNCOMMON -> 0xFFFFFF55;
				case RARE -> 0xFF55FFFF;
				case EPIC -> 0xFFFF55FF;
				default -> 0;
			};
			if (c != 0) {
				Draw.rect(g, x, y, x + 3, y + 1, c);
				Draw.rect(g, x, y + 1, x + 2, y + 2, c);
				Draw.rect(g, x, y + 2, x + 1, y + 3, c);
			}
		}
		if (settings.enchantDot.on() && st.isEnchanted()) {
			Draw.rect(g, x + 14, y, x + 16, y + 2, 0xFFB388FF);
		}
		if (!settings.durability.is(InventorySettings.Durability.NONE) && st.isDamageableItem() && st.getDamageValue() > 0) {
			int max = Math.max(1, st.getMaxDamage());
			int left = max - st.getDamageValue();
			String t = settings.durability.is(InventorySettings.Durability.PERCENT) ? Math.round(left * 100f / max) + "%" : Integer.toString(left);
			float frac = left / (float) max;
			int c = frac > 0.5f ? 0xFFB5F5C8 : frac > 0.2f ? 0xFFFFD36E : 0xFFFF5C8A;
			g.pose().pushMatrix();
			g.pose().translate(x + 0.5f, y + 0.5f);
			g.pose().scale(0.5f, 0.5f);
			g.text(font, t, 0, 0, c, true);
			g.pose().popMatrix();
		}
	}

	// ---------------- подсказки ----------------

	private static void tooltip(ItemStack st, List<Component> lines) {
		if (settings.tipFood.on()) {
			FoodProperties food = st.get(DataComponents.FOOD);
			if (food != null) {
				lines.add(Component.literal("Еда: +" + food.nutrition() + " сытости, +" + Draw.num(food.saturation()) + " насыщения")
						.withStyle(ChatFormatting.GOLD));
			}
		}
		if (settings.tipDurability.on() && st.isDamageableItem()) {
			int max = st.getMaxDamage(), left = max - st.getDamageValue();
			ChatFormatting f = left * 5 < max ? ChatFormatting.RED : left * 2 < max ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
			lines.add(Component.literal("Прочность: " + left + " / " + max).withStyle(f));
		}
		if (settings.tipMod.on()) {
			String ns = BuiltInRegistries.ITEM.getKey(st.getItem()).getNamespace();
			lines.add(Component.literal("Мод: " + ns).withStyle(ChatFormatting.DARK_GRAY));
		}
	}

	/** Экран — инвентарь-подобный? (для внешних проверок) */
	public static boolean isContainer(Screen s) {
		return s instanceof AbstractContainerScreen<?>;
	}
}
