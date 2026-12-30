package kz.alish.aurorahud.trade;

import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.mixin.ContainerScreenAccessor;
import kz.alish.aurorahud.mixin.MerchantScreenAccessor;
import net.fabricmc.fabric.api.client.gui.screen().v1.ScreenEvents;
import net.fabricmc.fabric.api.client.gui.screen().v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Автоторговля: выбирает сделку (как клик по ней), ждёт, пока сервер положит предметы,
 * забирает результат Shift-кликом. Останавливается, если не хватает предметов, нет места или сделка закончилась.
 */
public final class AutoTrade {
	public static AutoTradeSettings settings;

	private enum Mode {OFF, ONE, ALL}

	private static Mode mode = Mode.OFF;
	private static int index, wait, misses, done;
	private static boolean justTook;
	private static Button oneBtn, allBtn;

	private AutoTrade() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			var cs = kz.alish.aurorahud.sort.ChestSorter.settings;
			if (cs == null || !cs.enabled.on() || !HudManager.get().masterOn()) return;
			if (!(screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen chest)) return;
			if (kz.alish.aurorahud.sort.ChestSorter.running()) return;
			ContainerScreenAccessor a = (ContainerScreenAccessor) chest;
			Button b = Button.builder(Component.literal("⇅ Склад: сортировка и поиск"),
							btn -> mc.execute(() -> {
								if (mc.player != null) mc.player.closeContainer();
								mc.gui.setScreen(new kz.alish.aurorahud.sort.SortScreen());
							}))
					.bounds(a.aurora$getLeftPos(), a.aurora$getTopPos() + a.aurora$getImageHeight() + 4, a.aurora$getImageWidth(), 18).build();
			Screens.getButtons(chest).add(b);
		});
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof MerchantScreen ms) || settings == null || !settings.enabled.on() || !HudManager.get().masterOn()) return;
			stop(null);
			ContainerScreenAccessor a = (ContainerScreenAccessor) ms;
			int x = a.aurora$getLeftPos() + a.aurora$getImageWidth() - 132, y = a.aurora$getTopPos() - 22;
			oneBtn = Button.builder(Component.literal("⟳ Авто: выбранная"), b -> toggle(ms, Mode.ONE)).bounds(x, y, 80, 18).build();
			allBtn = Button.builder(Component.literal("⟳ Все"), b -> toggle(ms, Mode.ALL)).bounds(x + 82, y, 50, 18).build();
			Screens.getButtons(ms).add(oneBtn);
			Screens.getButtons(ms).add(allBtn);
		});
	}

	private static void toggle(MerchantScreen ms, Mode m) {
		if (mode == m) {
			stop("Автоторговля остановлена");
			return;
		}
		mode = m;
		index = m == Mode.ONE ? ((MerchantScreenAccessor) ms).aurora$getShopItem() : 0;
		wait = 0;
		misses = 0;
		done = 0;
		justTook = false;
		labels();
	}

	private static void labels() {
		if (oneBtn != null) oneBtn.setMessage(Component.literal(mode == Mode.ONE ? "■ Стоп (" + done + ")" : "⟳ Авто: выбранная"));
		if (allBtn != null) allBtn.setMessage(Component.literal(mode == Mode.ALL ? "■ " + done : "⟳ Все"));
	}

	private static void stop(String why) {
		if (mode != Mode.OFF && why != null) {
			Minecraft.getInstance().gui.setOverlayMessage(Component.literal("Автоторговля: " + why + (done > 0 ? " · сделок: " + done : "")), false);
		}
		mode = Mode.OFF;
		labels();
	}

	public static void tick(Minecraft mc) {
		if (mode == Mode.OFF) return;
		if (!(mc.gui.screen() instanceof MerchantScreen ms) || mc.player == null || mc.gameMode == null || mc.getConnection() == null) {
			mode = Mode.OFF;
			return;
		}
		if (wait > 0) {
			wait--;
			return;
		}
		MerchantMenu menu = ms.getMenu();
		MerchantOffers offers = menu.getOffers();
		if (offers.isEmpty()) return;
		if (index >= offers.size()) {
			stop("все сделки пройдены");
			return;
		}
		MerchantOffer offer = offers.get(index);
		var result = menu.getSlot(2);

		if (offer.isOutOfStock()) {
			if (mode == Mode.ALL && settings.skipLocked.on()) {
				next();
				return;
			}
			stop("сделка закончилась — житель устал");
			return;
		}
		if (justTook && result.hasItem() && !hasSpace(mc)) {
			stop("инвентарь полон");
			return;
		}
		justTook = false;
		// за один тик: выбрать сделку (сервер доложит полные стопки в оплату) и сразу забрать результат
		// Shift-кликом — ванила при Shift-клике повторяет сделку, пока хватает оплаты
		for (int burst = 0; burst < settings.burst.i(); burst++) {
			menu.setSelectionHint(index);
			menu.tryMoveItems(index);
			mc.getConnection().send(new ServerboundSelectTradePacket(index));
			if (!result.hasItem()) {
				misses++;
				if (misses > 2) {
					if (mode == Mode.ALL) next();
					else stop("не хватает предметов для сделки");
				}
				break;
			}
			mc.gameMode.handleInventoryMouseClick(menu.containerId, 2, 0, ClickType.QUICK_MOVE, mc.player);
			done++;
			misses = 0;
			justTook = true;
			if (settings.max.i() > 0 && done >= settings.max.i()) {
				stop("достигнут лимит");
				return;
			}
			if (offer.isOutOfStock()) break;
		}
		labels();
		wait = settings.delay.i();
	}

	private static void next() {
		index++;
		misses = 0;
		wait = settings.delay.i();
	}

	private static boolean hasSpace(Minecraft mc) {
		var inv = mc.player.getInventory();
		for (int i = 0; i < 36; i++) if (inv.getItem(i).isEmpty()) return true;
		return false;
	}
}
