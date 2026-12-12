package kz.alish.aurorahud.extras;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Автоинструмент: начал ломать блок — в руку встаёт самый быстрый подходящий инструмент (кирка, топор, лопата,
 * мотыга, ножницы, меч для паутины). Почти сломанные инструменты не трогаем. Отпустил кнопку — слот возвращается.
 */
public final class AutoTool {
	private static int prevSlot = -1, releaseTicks;

	private AutoTool() {
	}

	private static float score(ItemStack s, BlockState st) {
		if (s.isEmpty()) return 1f;
		if (s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() <= ExtrasFx.settings.autoToolKeep.i()) return -1f;
		float speed = s.getDestroySpeed(st);
		if (st.requiresCorrectToolForDrops() && !s.isCorrectToolForDrops(st)) speed *= 0.2f; // без дропа — хуже
		return speed;
	}

	/** Для копателя: поставить в руку лучший инструмент для блока (без возврата слота). */
	public static void equipBest(Minecraft mc, BlockState st, boolean fromInventory) {
		LocalPlayer p = mc.player;
		if (p == null || mc.gameMode == null || ExtrasFx.settings == null) return;
		Inventory inv = p.getInventory();
		int cur = inv.getSelectedSlot();
		float bestScore = Math.max(score(inv.getItem(cur), st), 1f) + 0.01f;
		int best = -1;
		for (int i = 0; i < (fromInventory ? 36 : 9); i++) {
			float sc = score(inv.getItem(i), st);
			if (sc > bestScore) {
				bestScore = sc;
				best = i;
			}
		}
		if (best < 0 || best == cur) return;
		if (best < 9) inv.setSelectedSlot(best);
		else mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, best, cur, ClickType.SWAP, p);
	}

	public static void tick(Minecraft mc) {
		var set = ExtrasFx.settings;
		LocalPlayer p = mc.player;
		if (set == null || !set.autoTool.on() || p == null || mc.level == null || mc.gameMode == null || p.isCreative() || p.isSpectator()
				|| mc.screen != null) {
			prevSlot = -1;
			return;
		}
		Inventory inv = p.getInventory();
		boolean mining = mc.options.keyAttack.isDown() && mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK;
		if (!mining) {
			if (prevSlot >= 0 && set.autoToolBack.on() && ++releaseTicks > 6) {
				inv.setSelectedSlot(prevSlot);
				prevSlot = -1;
			} else if (!set.autoToolBack.on()) prevSlot = -1;
			return;
		}
		releaseTicks = 0;
		BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
		BlockState st = mc.level.getBlockState(pos);
		if (st.isAir() || st.getDestroySpeed(mc.level, pos) == 0f) return; // ломается мгновенно — инструмент не нужен
		int cur = inv.getSelectedSlot();
		float curScore = score(inv.getItem(cur), st);
		// в бою мечом по случайному блоку не переключаем, если блок ломается рукой так же быстро
		int best = -1;
		float bestScore = Math.max(curScore, 1f) + 0.01f;
		for (int i = 0; i < 9; i++) {
			float sc = score(inv.getItem(i), st);
			if (sc > bestScore) {
				bestScore = sc;
				best = i;
			}
		}
		int fromInv = -1;
		if (set.autoToolInventory.on()) {
			for (int i = 9; i < 36; i++) {
				float sc = score(inv.getItem(i), st);
				if (sc > bestScore) {
					bestScore = sc;
					fromInv = i;
				}
			}
		}
		if (fromInv >= 0) {
			if (prevSlot < 0) prevSlot = cur;
			mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, fromInv, cur, ClickType.SWAP, p);
		} else if (best >= 0 && best != cur) {
			if (prevSlot < 0) prevSlot = cur;
			inv.setSelectedSlot(best);
		}
	}
}
