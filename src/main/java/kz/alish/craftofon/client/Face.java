package kz.alish.craftofon.client;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import kz.alish.craftofon.render.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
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

	static PlayerSkin skin(PhoneState.Contact c) {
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

	/** Голова в рамке, как ячейка инвентаря. */
	public static void head(GuiGraphicsExtractor g, String id, int x, int y, int size, boolean dim) {
		g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);
		PhoneState.Group gr = PhoneState.GROUPS.get(id);
		if (gr != null) {
			// группа: лица первых четырёх
			g.fill(x, y, x + size, y + size, 0xFF2B3A55);
			int h = size / 2;
			for (int i = 0; i < Math.min(4, gr.members().size()); i++) face(g, gr.members().get(i), x + i % 2 * h, y + i / 2 * h, h, dim);
			return;
		}
		face(g, id, x, y, size, dim);
	}

	private static void face(GuiGraphicsExtractor g, String id, int x, int y, int size, boolean dim) {
		PhoneState.Contact c = PhoneState.CONTACTS.get(id);
		if (c == null) for (PhoneState.Blocked b : PhoneState.BLOCKED) if (b.c().id.equals(id)) c = b.c();
		Minecraft mc = Minecraft.getInstance();
		boolean me = id.equals(PhoneState.me());
		if (c == null && !(me && mc.player != null) || id.equals(PhoneState.HELPER)) {
			Mc.block(g, id.equals(PhoneState.HELPER) ? "note_block" : "stone", x, y, size, 0xFFFFFFFF);
			return;
		}
		PlayerFaceExtractor.extractRenderState(g, me ? mc.player.getSkin() : skin(c), x, y, size, dim ? 0xFF707070 : 0xFFFFFFFF);
	}
}
