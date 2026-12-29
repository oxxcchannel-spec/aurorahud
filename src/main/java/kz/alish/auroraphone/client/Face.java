package kz.alish.auroraphone.client;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import kz.alish.auroraphone.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Лица знакомых: скин с сервера, если играем вместе, иначе тот, что он прислал о себе. */
public final class Face {
	private record Key(String uuid, String tex) {
	}

	private static final Map<Key, Supplier<PlayerSkin>> SKINS = new HashMap<>();

	private Face() {
	}

	private static PlayerSkin skin(PhoneState.Contact c) {
		Minecraft mc = Minecraft.getInstance();
		var n = mc.getConnection();
		if (n != null) for (PlayerInfo i : n.getOnlinePlayers()) if (i.getProfile().name().equalsIgnoreCase(c.name)) return i.getSkin();
		UUID u;
		try {
			u = UUID.fromString(c.uuid);
		} catch (IllegalArgumentException e) {
			u = UUID.nameUUIDFromBytes(c.name.getBytes(StandardCharsets.UTF_8));
		}
		if (c.tex.isEmpty()) return DefaultPlayerSkin.get(u);
		UUID id = u;
		return SKINS.computeIfAbsent(new Key(c.uuid, c.tex), k -> {
			try {
				Property p = new Property("textures", c.tex, c.sig.isEmpty() ? null : c.sig);
				return mc.getSkinManager().createLookup(new GameProfile(id, c.name, new PropertyMap(ImmutableMultimap.of("textures", p))), false);
			} catch (RuntimeException e) {
				return () -> DefaultPlayerSkin.get(id);
			}
		}).get();
	}

	/** Круглая рамка с головой. */
	public static void head(GuiGraphics g, String id, float cx, float cy, float r, boolean dim) {
		Draw.disc(g, cx, cy, r, dim ? 0xFF2A2338 : 0xFF3A2A5E);
		if (id.equals(PhoneState.HELPER)) {
			Draw.icon(g, "signal", cx, cy, r * 1.1f, 0xFFD9B8FF);
			return;
		}
		PhoneState.Contact c = PhoneState.CONTACTS.get(id);
		Minecraft mc = Minecraft.getInstance();
		boolean me = id.equals(PhoneState.me());
		if (c == null && !(me && mc.player != null)) {
			Draw.icon(g, "user", cx, cy, r * 1.15f, 0xFFD9B8FF);
			return;
		}
		float s = r * 1.24f;
		g.pose().pushMatrix();
		g.pose().translate(cx - s / 2, cy - s / 2);
		g.pose().scale(s / 32f, s / 32f);
		PlayerFaceRenderer.draw(g, me ? mc.player.getSkin() : skin(c), 0, 0, 32, Draw.col(dim ? 0xFF8A8A9A : 0xFFFFFFFF));
		g.pose().popMatrix();
	}
}
