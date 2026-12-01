package kz.alish.aurorahud.compat;

import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.mixin.ContainerScreenAccessor;
import kz.alish.aurorahud.mixin.GameModeAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.Slot;

/**
 * Безопасный доступ к приватным полям игры через миксины.
 * Если миксин не применился (другая версия игры, конфликт модов) — функция просто выключается.
 */
public final class Access {
	private static boolean gameModeBroken, screenBroken;

	private Access() {
	}

	private static void fail(String what, Throwable t) {
		AuroraHud.LOGGER.warn("Aurora HUD: {} недоступно, функция отключена ({})", what, t.toString());
	}

	/** Прогресс ломания блока 0..1 или -1, если ничего не ломается. */
	public static float breakProgress() {
		if (gameModeBroken) return -1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameMode == null) return -1;
		try {
			GameModeAccessor a = (GameModeAccessor) mc.gameMode;
			return a.aurora$isDestroying() ? a.aurora$getDestroyProgress() : -1;
		} catch (Throwable t) {
			gameModeBroken = true;
			fail("прогресс ломания", t);
			return -1;
		}
	}

	public static BlockPos breakPos() {
		if (gameModeBroken) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc.gameMode == null) return null;
		try {
			return ((GameModeAccessor) mc.gameMode).aurora$getDestroyBlockPos();
		} catch (Throwable t) {
			gameModeBroken = true;
			fail("позиция ломания", t);
			return null;
		}
	}

	/** {left, top, width, height} окна контейнера. */
	public static int[] screenBox(AbstractContainerScreen<?> s) {
		if (!screenBroken) {
			try {
				ContainerScreenAccessor a = (ContainerScreenAccessor) s;
				return new int[]{a.aurora$getLeftPos(), a.aurora$getTopPos(), a.aurora$getImageWidth(), a.aurora$getImageHeight()};
			} catch (Throwable t) {
				screenBroken = true;
				fail("позиция окна инвентаря", t);
			}
		}
		return new int[]{(s.width - 176) / 2, (s.height - 166) / 2, 176, 166};
	}

	public static Slot hoveredSlot(AbstractContainerScreen<?> s) {
		if (screenBroken) return null;
		try {
			return ((ContainerScreenAccessor) s).aurora$getHoveredSlot();
		} catch (Throwable t) {
			screenBroken = true;
			fail("слот под курсором", t);
			return null;
		}
	}
}
