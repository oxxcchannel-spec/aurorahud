package kz.alish.craftofon.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kz.alish.craftofon.render.Mc;
import kz.alish.craftofon.render.Phone3D;
import kz.alish.craftofon.voice.Voice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Quaternionf;

/** Объёмный телефон в левой руке. Плавно поднимается, поворачивается и опускается. */
public final class Hand {
	/** Место и поворот: центр и ширина в долях окна, углы в градусах. */
	private static float cx = 0.1f, cy = 1.6f, w = 0.16f, yaw = 60, pitch = -35, roll = 25;
	private static float gx, gy, gw;
	private static int gh = 240;
	private static long guiAt, last, seenAt, drawnAt;

	/** Нарисована ли рука: сервер или другой мод могут её убрать. */
	static boolean drawn() {
		return System.nanoTime() - drawnAt < 400_000_000L;
	}

	private Hand() {
	}

	/** Телефон открыт на экране: x, y — его середина, width — ширина, в долях окна. */
	static void open(float x, float y, float width, int h) {
		gx = x;
		gy = y;
		gw = width;
		gh = h;
		guiAt = System.nanoTime();
	}

	private static boolean gui() {
		return System.nanoTime() - guiAt < 250_000_000L && Minecraft.getInstance().gui.screen() instanceof PhoneScreen;
	}

	private static boolean mini() {
		return (PhoneState.call != null || Cam.clipping()) && Cfg.get().overlay && !Minecraft.getInstance().gui.hud.isHidden();
	}

	/** Нужен ли телефон в руке (или он ещё опускается). */
	public static boolean visible() {
		return gui() || mini() || cy < 1.5f && System.nanoTime() - seenAt < 400_000_000L;
	}

	/** Поднялся ли телефон на место: до этого меню поверх него не рисуется. */
	static boolean ready() {
		return Math.abs(cx - gx) + Math.abs(cy - gy) < 0.004f && Math.abs(yaw) < 0.6f && Math.abs(w - gw) < 0.003f;
	}

	private static float to(float a, float b, float k) {
		return a + (b - a) * k;
	}

	private static void move() {
		long now = System.nanoTime();
		float dt = Math.min(0.1f, (now - last) / 1e9f), k = 1 - (float) Math.exp(-dt * 17);
		last = now;
		boolean g = gui(), m = !g && mini();
		if (g || m) seenAt = now;
		float t = (now / 1_000_000 % 1_000_000) / 1000f;
		float x = g ? gx : m ? 0.105f : 0.1f, y = g ? gy : m ? 0.76f : 1.7f, ww = g ? gw : m ? 0.098f : 0.16f;
		float a = g ? 0 : m ? 21 + 1.6f * (float) Math.sin(t * 1.3) : 60, b = g ? 0 : m ? -9 + 1.2f * (float) Math.sin(t * 1.7) : -35, c = g ? 0 : m ? 5 : 25;
		cx = to(cx, x, k);
		cy = to(cy, y, k);
		w = to(w, ww, k);
		yaw = to(yaw, a, k);
		pitch = to(pitch, b, k);
		roll = to(roll, c, k);
		if (g && ready()) {
			cx = x;
			cy = y;
			w = ww;
			yaw = pitch = roll = 0;
		}
	}

	public static void render(PoseStack p, SubmitNodeCollector n, LocalPlayer pl, EntityRenderDispatcher d, int light) {
		if (Cam.filming) return;
		if (!visible()) {
			last = System.nanoTime();
			return;
		}
		move();
		drawnAt = System.nanoTime();
		if (pl.isScoping()) return;
		var win = Minecraft.getInstance().getWindow();
		float aspect = win.getWidth() / (float) Math.max(1, win.getHeight()), half = (float) Math.tan(Math.toRadians(35)), s = w * 2 * aspect * half / Phone3D.W;
		int h = gh;
		p.pushPose();
		p.translate((cx * 2 - 1) * aspect * half, (1 - cy * 2) * half, -1);
		if (PhoneState.ringing() && !gui()) p.rotate(Axis.ZP.rotationDegrees(System.currentTimeMillis() / 700 % 2 == 0 ? 2.5f * (float) Math.sin(System.currentTimeMillis() / 18.0) : 0));
		p.rotate(Axis.YP.rotationDegrees(yaw));
		p.rotate(Axis.XP.rotationDegrees(pitch));
		p.rotate(Axis.ZP.rotationDegrees(roll));
		p.scale(s, s, s);
		Phone3D.body(p, n, light, h, Look.body());
		screen(p, n, h);
		if (!pl.isInvisible()) hand(p, n, pl, d, light, h);
		p.popPose();
	}

	private static void hand(PoseStack p, SubmitNodeCollector n, LocalPlayer pl, EntityRenderDispatcher d, int light, int h) {
		Identifier skin = pl.getSkin().body().texturePath();
		p.pushPose();
		p.translate(6, -h * 0.26f, -Phone3D.DEPTH - 58);
		p.rotate(new Quaternionf().rotationTo(0, 1, 0, 0.42f, 0.86f, -0.3f));
		p.scale(470, 470, 470);
		p.translate(-6 / 16f, -10.5f / 16f, 0);
		((net.minecraft.client.renderer.entity.player.AvatarRenderer<?>) (Object) d.getRenderer(pl)).renderLeftHand(p, n, light, skin, pl.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
		p.popPose();
	}

	/** Живой экран: во время звонка — видео или лицо, имя и время. */
	private static void screen(PoseStack p, SubmitNodeCollector n, int h) {
		float t = h / 2f, x1 = -80, x2 = 80, top = t - 8;
		Cam.Tex own = PhoneState.call == null && Cam.clipping() && !gui() ? Cam.get("clipme") : null;
		if (own != null) {
			Phone3D.picture(p, n, Phone3D.block("black_concrete"), 16, 16, x1, -t + 28, x2, top, 1, 0xFFFFFFFF);
			Phone3D.picture(p, n, own.id(), own.w(), own.h(), -76, 8 - 76, 76, 8 + 76, 2, 0xFFFFFFFF);
			return;
		}
		if (gui() || PhoneState.call == null) {
			back(p, n, x1, -t + 28, x2, top);
			return;
		}
		PhoneState.Member o = PhoneState.other(), me = PhoneState.mine();
		float low = -t + 46;
		Cam.Tex f = o.video != 0 && PhoneState.talking() ? Cam.get("frame" + o.id) : null;
		if (f != null) Phone3D.picture(p, n, f.id(), f.w(), f.h(), x1, low, x2, top, 1, 0xFFFFFFFF);
		else {
			back(p, n, x1, low, x2, top);
			float cy = (low + top) / 2;
			boolean beat = PhoneState.ringing() ? System.currentTimeMillis() / 300 % 2 == 0 : Voice.talking(o.id);
			if (beat) Phone3D.picture(p, n, Phone3D.block("lime_concrete"), 16, 16, -46, cy - 46, 46, cy + 46, 2, 0xFFFFFFFF);
			PhoneState.Contact c = PhoneState.CONTACTS.get(o.id);
			if (c == null || o.id.equals(PhoneState.HELPER)) Phone3D.picture(p, n, Phone3D.block("note_block"), 16, 16, -40, cy - 40, 40, cy + 40, 3, 0xFFFFFFFF);
			else {
				Identifier s = Face.skin(c).body().texturePath();
				n.submitCustomGeometry(p, RenderTypes.entityCutout(s), (q, v) -> {
					Phone3D.face(v, q, -40, cy - 40, 40, cy + 40, 3, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, 0xFFFFFFFF, Phone3D.BRIGHT);
					Phone3D.face(v, q, -40, cy - 40, 40, cy + 40, 4, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, 0xFFFFFFFF, Phone3D.BRIGHT);
				});
			}
		}
		Cam.Tex m = me.video != 0 && PhoneState.talking() ? Cam.get("frame" + PhoneState.me()) : null;
		if (m != null) {
			Phone3D.picture(p, n, Phone3D.block("white_concrete"), 16, 16, 28, low + 5, 76, low + 69, 5, 0xFFFFFFFF);
			Phone3D.picture(p, n, m.id(), m.w(), m.h(), 30, low + 7, 74, low + 67, 6, 0xFFFFFFFF);
		}
		text(p, n, Mc.fit(PhoneState.title(), 96), -t + 36, 1.6f, Look.ink());
		String key = PhoneClient.open.getTranslatedKeyMessage().getString();
		text(p, n, Mc.fit(PhoneState.ringing() ? "Ответить: " + key : PhoneState.status() + " [" + key + "]", 112), -t + 18, 1.35f, Look.ink() == 0xFFFFFFFF ? 0xFF7DF59A : 0xFF1E7A1E);
	}

	private static void back(PoseStack p, SubmitNodeCollector n, float x1, float y1, float x2, float y2) {
		Cam.Tex t = Album.wallpaper();
		if (t != null) Phone3D.picture(p, n, t.id(), t.w(), t.h(), x1, y1, x2, y2, 1, 0xFFA0A0A0);
		else if (Look.live()) Phone3D.wall(p, n, "white_concrete", x1, y1, x2, y2, 1, Look.flat());
		else Phone3D.wall(p, n, PhoneScreen.wall(), x1, y1, x2, y2, 1, 0xFF8E8E8E);
	}

	private static void text(PoseStack p, SubmitNodeCollector n, String s, float y, float k, int color) {
		p.pushPose();
		p.translate(-Mc.width(s) * k / 2, y, 1.5f);
		p.scale(k, -k, k);
		n.submitText(p, 0, 0, Component.literal(s).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, Phone3D.BRIGHT, color, 0, 0);
		p.popPose();
	}
}
