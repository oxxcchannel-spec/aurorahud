package kz.alish.auroraphone.client;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.auroraphone.AuroraPhone;
import kz.alish.auroraphone.Look;
import kz.alish.auroraphone.Pkt;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class PhoneClient implements ClientModInitializer {
	public static KeyMapping open, accept, hangup, mute;
	private int waited;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category cat = KeyMapping.Category.register(AuroraPhone.id("main"));
		open = key("open", GLFW.GLFW_KEY_O, cat);
		accept = key("accept", GLFW.GLFW_KEY_UNKNOWN, cat);
		hangup = key("hangup", GLFW.GLFW_KEY_UNKNOWN, cat);
		mute = key("mute", GLFW.GLFW_KEY_UNKNOWN, cat);
		AuroraPhone.openPhone = () -> Minecraft.getInstance().setScreen(new PhoneScreen());
		PhoneState.applyVoice();

		ClientPlayNetworking.registerGlobalReceiver(Pkt.TYPE, (p, c) -> PhoneState.on(p));
		ClientPlayNetworking.registerGlobalReceiver(Look.TYPE, (p, c) -> PhoneState.on(p));
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> mc.execute(() -> {
			waited = 0;
			if (!PhoneState.serverHas) PhoneState.reset();
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> {
			Snd.loop(null, 0);
			PhoneState.reset();
		}));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.player == null) return;
			// если список не пришёл сам при входе — попросить
			if (!PhoneState.serverHas && ++waited % 40 == 20 && waited < 400) PhoneState.act("hello");
			PhoneState.tick();
			while (open.consumeClick()) if (mc.screen == null) mc.setScreen(new PhoneScreen());
			while (accept.consumeClick()) PhoneState.accept(PhoneState.call != null && PhoneState.call.video);
			while (hangup.consumeClick()) PhoneState.hangup();
			while (mute.consumeClick()) {
				PhoneState.Member m = PhoneState.mine();
				if (m != null) PhoneState.state(m.video, !m.muted, m.speaker);
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, AuroraPhone.id("hud"), (g, t) -> PhoneHud.render(g));
		// самый первый элемент: в кадре уже есть мир, но ещё нет интерфейса
		HudElementRegistry.addFirst(AuroraPhone.id("camera"), (g, t) -> Cam.onFrame());
	}

	private static KeyMapping key(String n, int k, KeyMapping.Category c) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.auroraphone." + n, InputConstants.Type.KEYSYM, k, c));
	}
}
