package kz.alish.auroraphone.client;

import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.auroraphone.AuroraPhone;
import kz.alish.auroraphone.net.Bus;
import kz.alish.auroraphone.net.Mqtt;
import kz.alish.auroraphone.net.PhoneNet;
import kz.alish.auroraphone.voice.Voice;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class PhoneClient implements ClientModInitializer {
	public static KeyMapping open, accept, hangup, mute;
	public static PhoneNet net;
	public static Voice voice;
	/** Для проверок: своя почта вместо открытых серверов. */
	public static Bus testBus;
	private int ticks;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category cat = KeyMapping.Category.register(AuroraPhone.id("main"));
		open = key("open", GLFW.GLFW_KEY_I, cat);
		accept = key("accept", GLFW.GLFW_KEY_UNKNOWN, cat);
		hangup = key("hangup", GLFW.GLFW_KEY_UNKNOWN, cat);
		mute = key("mute", GLFW.GLFW_KEY_UNKNOWN, cat);
		Cfg.get().apply();
		ClientLifecycleEvents.CLIENT_STARTED.register(this::start);
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			if (net != null) net.close();
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (net == null) return;
			if (ticks++ % 100 == 0) about(mc);
			net.tick();
			PhoneState.tick();
			if (mc.player == null) return;
			while (open.consumeClick()) if (mc.screen == null) mc.setScreen(new PhoneScreen());
			while (accept.consumeClick()) PhoneState.accept(PhoneState.call != null && PhoneState.call.video);
			while (hangup.consumeClick()) PhoneState.hangup();
			while (mute.consumeClick()) {
				PhoneState.Member m = PhoneState.mine();
				if (m != null) PhoneState.state(m.video, !m.muted);
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, AuroraPhone.id("hud"), (g, t) -> PhoneHud.render(g));
		// самый первый элемент: в кадре уже есть мир, но ещё нет интерфейса
		HudElementRegistry.addFirst(AuroraPhone.id("camera"), (g, t) -> Cam.onFrame());
	}

	private void start(Minecraft mc) {
		try {
			voice = new Voice(b -> {
				PhoneNet n = net;
				if (n != null) n.voice(b);
			});
			Bus bus = testBus != null ? testBus : new Mqtt(Boolean.getBoolean("auroraphone.offline") ? java.util.List.of() : Mqtt.PUBLIC);
			net = new PhoneNet(FabricLoader.getInstance().getConfigDir().resolve("auroraphone"), bus, mc::execute, PhoneState::on, voice);
			about(mc);
			net.sync();
		} catch (RuntimeException e) {
			AuroraPhone.LOG.error("Телефон не запустился", e);
		}
	}

	/** Имя и скин для знакомых. На серверах со своими скинами берётся тот, что виден на сервере. */
	private static void about(Minecraft mc) {
		String tex = "", sig = "";
		var i = mc.getConnection() == null || mc.player == null ? null : mc.getConnection().getPlayerInfo(mc.player.getUUID());
		var pr = i != null && i.getProfile().properties().containsKey("textures") ? i.getProfile() : mc.getGameProfile();
		for (Property p : pr.properties().get("textures")) {
			tex = p.value();
			sig = p.signature() == null ? "" : p.signature();
		}
		var u = mc.getUser();
		net.about(new PhoneNet.Me(u.getName(), u.getProfileId().toString(), tex.length() > 4000 ? "" : tex, sig), Cfg.get().findable);
	}

	private static KeyMapping key(String n, int k, KeyMapping.Category c) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.auroraphone." + n, InputConstants.Type.KEYSYM, k, c));
	}
}
