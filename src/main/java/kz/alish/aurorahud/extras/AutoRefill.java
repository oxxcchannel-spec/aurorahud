package kz.alish.aurorahud.extras;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Кончились блоки в руке — сразу берём такие же: из другого слота хотбара или подтягиваем из инвентаря в этот слот. */
public final class AutoRefill {
	private static int lastSlot = -1, lastCount;
	private static Item lastItem;
	private static ItemStack lastStack = ItemStack.EMPTY;

	private AutoRefill() {
	}

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null) {
			lastItem = null;
			return;
		}
		Inventory inv = p.getInventory();
		int slot = inv.getSelectedSlot();
		ItemStack cur = inv.getSelectedItem();
		var st = ExtrasFx.settings;
		boolean on = st != null && st.autoRefill.on() && mc.gui.screen() == null && !p.isCreative() && !p.isSpectator();
		if (on && slot == lastSlot && lastItem != null && lastCount > 0 && cur.isEmpty() && !mc.options.keyDrop.isDown()
				&& (lastItem instanceof BlockItem || st.autoRefillAll.on())) {
			refill(mc, p, inv, slot);
		}
		ItemStack now = inv.getSelectedItem();
		lastSlot = slot;
		lastItem = now.isEmpty() ? null : now.getItem();
		lastCount = now.getCount();
		lastStack = now.isEmpty() ? ItemStack.EMPTY : now.copy();
	}

	private static boolean same(ItemStack a) {
		return !a.isEmpty() && ItemStack.isSameItemSameComponents(a, lastStack);
	}

	private static void refill(Minecraft mc, LocalPlayer p, Inventory inv, int slot) {
		// сначала точно такой же предмет (те же свойства), потом просто того же типа
		int best = -1;
		for (int pass = 0; pass < 2 && best < 0; pass++) {
			for (int i = 9; i < 36 && best < 0; i++) {
				ItemStack s = inv.getItem(i);
				if (pass == 0 ? same(s) : s.is(lastItem)) best = i;
			}
			for (int i = 0; i < 9 && best < 0; i++) {
				if (i == slot) continue;
				ItemStack s = inv.getItem(i);
				if (pass == 0 ? same(s) : s.is(lastItem)) best = i;
			}
		}
		if (best < 0) return;
		if (best < 9) {
			// в хотбаре — подтягиваем в текущий слот, чтобы рука не прыгала
			mc.gameMode.handleContainerInput(p.inventoryMenu.containerId, 36 + best, slot, ContainerInput.SWAP, p);
		} else {
			// слоты 9–35 инвентаря совпадают с номерами слотов меню инвентаря
			mc.gameMode.handleContainerInput(p.inventoryMenu.containerId, best, slot, ContainerInput.SWAP, p);
		}
	}
}
