package kz.alish.aurorahud.extras;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Ходьба с открытым инвентарём/сундуком: состояние клавиш движения берём прямо с клавиатуры. */
public final class InvMove {
	private static boolean was;

	private InvMove() {
	}

	private static boolean typing(AbstractContainerScreen<?> s) {
		if (s.getFocused() instanceof EditBox) return true;
		for (var c : s.children()) if (c instanceof EditBox e && e.isFocused() && e.isVisible()) return true;
		return false;
	}

	public static void tick(Minecraft mc) {
		boolean active = ExtrasFx.settings != null && ExtrasFx.settings.invMove.on() && mc.player != null
				&& mc.gui.screen() instanceof AbstractContainerScreen<?> s && !typing(s);
		var o = mc.options;
		KeyMapping[] keys = {o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint};
		if (active) {
			for (KeyMapping k : keys) {
				InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(k);
				boolean down = key.getType() == InputConstants.Type.KEYBOARD && key.getValue() > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(mc.getWindow().handle(), key.getValue()) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
				k.setDown(down);
			}
			was = true;
		} else if (was) {
			was = false;
			if (mc.gui.screen() != null) for (KeyMapping k : keys) k.setDown(false);
		}
	}
}
