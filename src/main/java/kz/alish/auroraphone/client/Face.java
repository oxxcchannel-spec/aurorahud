package kz.alish.auroraphone.client;

import com.mojang.authlib.GameProfile;
import kz.alish.auroraphone.Look;
import kz.alish.auroraphone.render.Colors;
import kz.alish.auroraphone.render.Draw;
import kz.alish.auroraphone.voice.VoiceBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Лица и «фронтальная камера»: модель собеседника с его скином, вещами и поворотом головы. */
public final class Face {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};

	/** Игрок-кукла только для показа: слои скина включены. */
	private static final class Doll extends RemotePlayer {
		Doll(net.minecraft.client.multiplayer.ClientLevel l, GameProfile p) {
			super(l, p);
			entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 127);
		}
	}

	private static final Map<UUID, Doll> DOLLS = new HashMap<>();
	private static Object level;

	private Face() {
	}

	public static PlayerSkin skin(UUID id) {
		var c = Minecraft.getInstance().getConnection();
		PlayerInfo i = c == null ? null : c.getPlayerInfo(id);
		return i != null ? i.getSkin() : DefaultPlayerSkin.get(id);
	}

	/** Круглая рамка с головой. */
	public static void head(GuiGraphics g, String id, float cx, float cy, float r, boolean dim) {
		if (id.equals(PhoneState.ALL)) {
			Draw.disc(g, cx, cy, r, 0xFF6A3BD8);
			Draw.icon(g, "users", cx, cy, r * 1.15f, 0xFFFFFFFF);
			return;
		}
		Draw.disc(g, cx, cy, r, dim ? 0xFF2A2338 : 0xFF3A2A5E);
		if (id.equals(PhoneState.HELPER)) {
			Draw.icon(g, "signal", cx, cy, r * 1.1f, 0xFFD9B8FF);
			return;
		}
		float s = r * 1.24f;
		g.pose().pushMatrix();
		g.pose().translate(cx - s / 2, cy - s / 2);
		g.pose().scale(s / 32f, s / 32f);
		PlayerFaceRenderer.draw(g, skin(UUID.fromString(id)), 0, 0, 32, Draw.col(dim ? 0xFF8A8A9A : 0xFFFFFFFF));
		g.pose().popMatrix();
	}

	private static Doll doll(UUID id, String name) {
		Minecraft mc = Minecraft.getInstance();
		if (level != mc.level) {
			DOLLS.clear();
			level = mc.level;
		}
		return DOLLS.computeIfAbsent(id, u -> {
			PlayerInfo i = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(id);
			return new Doll(mc.level, i != null ? i.getProfile() : new GameProfile(id, name));
		});
	}

	private static void background(GuiGraphics g, int flags, int x, int y, int w, int h) {
		int top, bot;
		if ((flags & Look.NETHER) != 0) {
			top = 0xFF3A0A0A;
			bot = 0xFF8A2A14;
		} else if ((flags & Look.END) != 0) {
			top = 0xFF0C0716;
			bot = 0xFF2E2140;
		} else if ((flags & Look.WATER) != 0) {
			top = 0xFF2E6FC4;
			bot = 0xFF12315F;
		} else if ((flags & Look.CAVE) != 0) {
			top = 0xFF17171C;
			bot = 0xFF2C2A30;
		} else if ((flags & Look.NIGHT) != 0) {
			top = 0xFF070A1C;
			bot = 0xFF25204A;
		} else if ((flags & Look.RAIN) != 0) {
			top = 0xFF5D6B80;
			bot = 0xFF8D99A8;
		} else {
			top = 0xFF6EA8FF;
			bot = 0xFFCBE3FF;
		}
		Draw.gradient(g, x, y, x + w, y + h, top, bot);
		long t = System.currentTimeMillis();
		java.util.Random r = new java.util.Random(7);
		boolean sky = (flags & (Look.NETHER | Look.CAVE | Look.WATER)) == 0;
		if (sky && (flags & (Look.NIGHT | Look.END)) != 0) for (int i = 0; i < 16; i++) {
			int sx = x + r.nextInt(Math.max(1, w)), sy = y + r.nextInt(Math.max(1, h * 2 / 3));
			Draw.rect(g, sx, sy, sx + 1, sy + 1, Colors.withAlpha(0xFFFFFF, 90 + (int) (70 * Math.sin(t / 500.0 + i))));
		}
		if ((flags & Look.RAIN) != 0) for (int i = 0; i < 14; i++) {
			int sx = x + r.nextInt(Math.max(1, w)), sy = y + (int) ((r.nextInt(Math.max(1, h)) + t / 4) % Math.max(1, h));
			Draw.rect(g, sx, sy, sx + 1, Math.min(y + h, sy + 5), 0x60FFFFFF);
		}
	}

	/** Прямоугольник в координатах телефона; k, ox, oy — перевод в координаты экрана. */
	public static void camera(GuiGraphics g, PhoneState.Member m, int x, int y, int w, int h, float k, float ox, float oy) {
		Minecraft mc = Minecraft.getInstance();
		PhoneState.Seen s = PhoneState.LOOKS.get(m.id);
		boolean me = m.id.equals(PhoneState.me());
		int flags = s != null && s.last != null ? s.last.flags() : 0;
		background(g, flags, x, y, w, h);
		if (mc.level == null || mc.player == null) return;

		AbstractClientPlayer body;
		float yaw, pitch;
		if (me) {
			body = mc.player;
			yaw = net.minecraft.util.Mth.wrapDegrees(mc.player.yHeadRot - mc.player.yBodyRot);
			pitch = mc.player.getXRot();
		} else {
			Doll d = doll(m.id, m.name);
			body = d;
			if (s == null) s = new PhoneState.Seen();
			float ty = s.last == null ? 0 : s.last.headYaw(), tp = s.last == null ? 0 : s.last.pitch();
			s.yaw += (ty - s.yaw) * 0.25f;
			s.pitch += (tp - s.pitch) * 0.25f;
			yaw = s.yaw;
			pitch = s.pitch;
			List<ItemStack> it = s.items;
			for (int i = 0; i < SLOTS.length; i++) d.setItemSlot(SLOTS[i], i < it.size() ? it.get(i) : ItemStack.EMPTY);
			d.setPose((flags & Look.CROUCH) != 0 ? Pose.CROUCHING : Pose.STANDING);
			d.tickCount = mc.player.tickCount;
		}
		EntityRenderState st = mc.getEntityRenderDispatcher().extractEntity(body, 1f);
		st.lightCoords = 15728880;
		st.shadowPieces.clear();
		st.outlineColor = 0;
		st.nameTag = null;
		if (st instanceof LivingEntityRenderState l) {
			l.bodyRot = 180 + yaw * 0.35f;
			l.yRot = yaw * 0.65f;
			l.xRot = Math.max(-45, Math.min(45, pitch)) * 0.7f + (VoiceBridge.talking(m.id) ? (float) Math.sin(System.currentTimeMillis() / 70.0) * 2.5f : 0);
			l.walkAnimationSpeed = 0;
			l.pose = Pose.STANDING;
			l.hasRedOverlay = false;
			l.isInWater = false;
		}
		if (st instanceof HumanoidRenderState hs) {
			hs.isCrouching = (flags & Look.CROUCH) != 0;
			hs.isPassenger = false;
			hs.swimAmount = 0;
			float a = s == null || me ? 0 : (System.currentTimeMillis() - s.swing) / 300f;
			hs.attackTime = a > 0 && a < 1 ? a : 0;
		}
		// камера у лица: в кадре голова и плечи
		int x1 = Math.round(ox + x * k), y1 = Math.round(oy + y * k), x2 = Math.round(ox + (x + w) * k), y2 = Math.round(oy + (y + h) * k);
		float scale = Math.min(h * 0.72f, w * 1.05f) * k;
		float look = 1.42f - (h * k / scale - 1.39f) * 0.12f;
		g.pose().pushMatrix();
		g.pose().identity();
		g.submitEntityRenderState(st, scale, new Vector3f(0, look, 0), new Quaternionf().rotateZ((float) Math.PI), null, x1, y1, x2, y2);
		g.pose().popMatrix();
	}
}
