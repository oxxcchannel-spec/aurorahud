package kz.alish.craftofon.client;

import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.craftofon.Craftofon;
import kz.alish.craftofon.mixin.BiomeManagerAccess;
import kz.alish.craftofon.net.Bus;
import kz.alish.craftofon.net.Mqtt;
import kz.alish.craftofon.net.PhoneNet;
import kz.alish.craftofon.voice.Voice;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import org.lwjgl.glfw.GLFW;

import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PhoneClient implements ClientModInitializer {
	public static KeyMapping open, accept, hangup, mute;
	public static PhoneNet net;
	public static Voice voice;
	/** Для проверок: своя почта вместо открытых серверов. */
	public static Bus testBus;
	private int ticks;
	private Connection line;

	@Override
	public void onInitializeClient() {
		KeyMapping.Category cat = KeyMapping.Category.register(Craftofon.id("main"));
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
			if (mc.getConnection() != null) line = mc.getConnection().getConnection();
			// вышел из мира или с сервера. Переход между мирами одного сервера соединение не рвёт
			else if (line != null && !line.isConnected()) {
				line = null;
				PhoneState.mark = null;
				net.where(List.of(), n -> false);
			}
			if (ticks % 100 == 0) {
				about(mc);
				net.best(Cfg.get().best);
			}
			if (ticks++ % 20 == 0) where(mc);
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
		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, Craftofon.id("hud"), (g, t) -> PhoneHud.render(g));
		// самый первый элемент: в кадре уже есть мир, но ещё нет интерфейса
		HudElementRegistry.addFirst(Craftofon.id("camera"), (g, t) -> Cam.onFrame());
	}

	private void start(Minecraft mc) {
		try {
			voice = new Voice(b -> {
				PhoneNet n = net;
				if (n != null) n.voice(b);
			});
			Bus bus = testBus != null ? testBus : new Mqtt(Boolean.getBoolean("craftofon.offline") ? java.util.List.of() : Mqtt.PUBLIC);
			net = new PhoneNet(FabricLoader.getInstance().getConfigDir().resolve("craftofon"), bus, mc::execute, PhoneState::on, voice);
			about(mc);
			net.sync();
		} catch (RuntimeException e) {
			Craftofon.LOG.error("Телефон не запустился", e);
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
		net.about(new PhoneNet.Me(mc.player != null ? mc.player.getGameProfile().name() : u.getName(), u.getProfileId().toString(), tex.length() > 4000 ? "" : tex, sig), Cfg.get().findable);
	}

	/** Для проверок: кто ещё считается игроком на этом сервере. */
	public static final Set<String> testNearby = new HashSet<>();

	/** Для проверок: метка этого мира. */
	public static String room() {
		return "world " + ((BiomeManagerAccess) Minecraft.getInstance().level.getBiomeManager()).craftofon$seed();
	}

	/** На каком я сервере и кто на нём есть. */
	private static void where(Minecraft mc) {
		var con = mc.getConnection();
		if (con == null || mc.level == null || mc.player == null) {
			return;
		}
		List<String> r = new ArrayList<>();
		if (mc.getCurrentServer() != null) r.add("host " + mc.getCurrentServer().ip.toLowerCase().replaceFirst(":25565$", ""));
		if (con.getConnection().getRemoteAddress() instanceof InetSocketAddress a && a.getAddress() != null) r.add("addr " + a.getAddress().getHostAddress() + ":" + a.getPort());
		r.add(room());
		Set<String> names = new HashSet<>(testNearby);
		con.getOnlinePlayers().forEach(p -> names.add(p.getProfile().name()));
		net.where(r, names::contains);
	}

	private static KeyMapping key(String n, int k, KeyMapping.Category c) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.craftofon." + n, InputConstants.Type.KEYSYM, k, c));
	}
}
