package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Объёмная косметика из кубиков, привязанная к телу и голове игрока.
 * Локальные оси после поворота по телу: +X — влево, +Y — вверх, +Z — вперёд.
 */
public final class CosmeticsRender {
	private static boolean failed;

	private CosmeticsRender() {
	}

	public static void render(WorldRenderContext ctx) {
		CosmeticsSettings s = CosmeticsFx.settings;
		if (failed || s == null || !s.enabled.on() || !HudManager.get().masterOn()) return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null) return;
		try {
			if (CosmeticsFx.voxelPetActive()) drawPet(ctx, mc, s);
			if (p.isInvisible() || p.isSpectator()) return;
			if (mc.options.getCameraType().isFirstPerson() && !s.firstPerson.on()) return;
			if (s.wings.is(CosmeticsSettings.Wings.NONE) && s.head.is(CosmeticsSettings.Head.NONE)
					&& s.back.is(CosmeticsSettings.Back.NONE) && s.orbit.is(CosmeticsSettings.Orbit.NONE)) return;
			draw(ctx, mc, p, s);
		} catch (Throwable t) {
			failed = true;
			AuroraHud.LOGGER.error("Объёмная косметика отключена из-за ошибки", t);
		}
	}

	private static void drawPet(WorldRenderContext ctx, Minecraft mc, CosmeticsSettings s) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		Vec3 pos = CosmeticsFx.voxelPos(pt);
		if (pos == null) return;
		float size = s.petSize.f() * 1.6f;
		float time = (System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000f;
		VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		PoseStack ps = new PoseStack();
		ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		ps.mulPose(Axis.YP.rotationDegrees(-CosmeticsFx.voxelYaw(pt)));
		ps.scale(size, size, size);
		VoxelPets.draw(v, ps, CosmeticsFx.voxelType(), s.petBody.c(), s.petAccent.c(), time);
	}

	private static void draw(WorldRenderContext ctx, Minecraft mc, LocalPlayer p, CosmeticsSettings s) {
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		Vec3 pos = p.getPosition(pt);
		float bodyYaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot);
		float headYaw = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot);
		float pitch = p.getViewXRot(pt);
		float time = (System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000f;
		boolean crouch = p.isCrouching();
		float crouchDrop = crouch ? 0.2f : 0f;

		VertexConsumer v = ctx.consumers().getBuffer(RenderTypes.debugFilledBox());
		PoseStack ps = new PoseStack();
		ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);

		// ---- всё, что крепится к телу ----
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
		if (crouch) {
			ps.translate(0, 0, -0.1);
		}
		boolean chestplate = !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
		float backZ = chestplate ? -0.2f : -0.16f;

		if (!s.wings.is(CosmeticsSettings.Wings.NONE) && !p.isFallFlying()) {
			drawWings(v, ps, s, time, 1.38f - crouchDrop, backZ, p.isSprinting() || !p.onGround());
		}
		if (!s.back.is(CosmeticsSettings.Back.NONE)) drawBack(v, ps, s, time, crouchDrop, backZ, p);
		ps.popPose();

		// ---- орбиты: вокруг игрока, без привязки к повороту ----
		if (!s.orbit.is(CosmeticsSettings.Orbit.NONE)) drawOrbit(v, ps, s, time, p.getBbHeight());

		// ---- голова ----
		if (!s.head.is(CosmeticsSettings.Head.NONE)) {
			ps.pushPose();
			float neck = 1.5f - crouchDrop - (crouch ? 0.07f : 0f);
			ps.translate(0, neck, 0);
			ps.mulPose(Axis.YP.rotationDegrees(-headYaw));
			ps.mulPose(Axis.XP.rotationDegrees(pitch));
			drawHead(v, ps, s, time, !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
			ps.popPose();
		}
	}

	// ---------------- крылья ----------------

	private static void drawWings(VertexConsumer v, PoseStack ps, CosmeticsSettings s, float t, float y, float z, boolean active) {
		String[] shape = switch (s.wings.e()) {
			case ANGEL -> Models.ANGEL;
			case DEMON -> Models.DEMON;
			case DRAGON -> Models.DRAGON;
			case BUTTERFLY -> Models.BUTTERFLY;
			case FAIRY -> Models.FAIRY;
			case BAT -> Models.BAT;
			default -> null;
		};
		if (shape == null) return;
		int c1 = s.wingsColor.c(), c2 = s.wingsColor2.c();
		int c3 = Colors.shade(c2, -0.35f);
		if (s.wings.is(CosmeticsSettings.Wings.FAIRY)) {
			c1 = Colors.withAlpha(c1, 230);
			c2 = Colors.withAlpha(c2, 140);
		}
		int[] pal = {c1, c2, c3};
		float px = 0.055f * s.wingsSize.f();
		float speed = (active ? 2.2f : 1f) * s.wingsFlap.f();
		float flap = s.wingsFlap.f() <= 0.001f ? 0 : (float) Math.sin(t * 3.2f * speed) * (active ? 22 : 12);
		float open = 18 + flap;
		float h = shape.length * px;
		// side = +1 — левое крыло (растёт по +X), -1 — правое (по -X).
		// Поворот вокруг вертикали у позвоночника отводит кончики крыльев назад (-Z).
		for (int side = -1; side <= 1; side += 2) {
			ps.pushPose();
			ps.translate(side * 0.04f, y, z);
			ps.mulPose(Axis.YP.rotationDegrees(side * open));
			ps.translate(0, -h * 0.55f, 0);
			Voxel.sprite(v, ps.last().pose(), shape, pal, px, px * 0.7f, side < 0);
			ps.popPose();
		}
	}

	// ---------------- голова ----------------

	private static void drawHead(VertexConsumer v, PoseStack ps, CosmeticsSettings s, float t, boolean helmet) {
		Matrix4f m = ps.last().pose();
		int c1 = s.headColor.c(), c2 = s.headColor2.c();
		float top = helmet ? 0.56f : 0.52f;
		float p = 1 / 16f;
		switch (s.head.e()) {
			case HALO -> {
				ps.pushPose();
				ps.translate(0, top + 0.18f + (float) Math.sin(t * 2) * 0.02f, 0);
				ps.mulPose(Axis.YP.rotationDegrees(t * 40));
				Matrix4f hm = ps.last().pose();
				int n = 20;
				for (int i = 0; i < n; i++) {
					double a = i * Math.PI * 2 / n;
					float x = (float) Math.cos(a) * 0.27f, z = (float) Math.sin(a) * 0.27f;
					Voxel.cubeC(v, hm, x, 0, z, 0.06f, 0.035f, 0.06f, i % 5 == 0 ? Colors.shade(c1, 0.3f) : c1);
				}
				ps.popPose();
			}
			case CROWN -> {
				float r = 0.27f;
				// обод
				Voxel.cube(v, m, -r, top, -r, r, top + 0.08f, -r + p, c1);
				Voxel.cube(v, m, -r, top, r - p, r, top + 0.08f, r, c1);
				Voxel.cube(v, m, -r, top, -r, -r + p, top + 0.08f, r, c1);
				Voxel.cube(v, m, r - p, top, -r, r, top + 0.08f, r, c1);
				// зубцы и камни
				float[] xs = {-r, -0.06f, r - 0.1f};
				for (float x : xs) {
					Voxel.cube(v, m, x, top + 0.08f, -r, x + 0.1f, top + 0.18f, -r + p, c1);
					Voxel.cube(v, m, x, top + 0.08f, r - p, x + 0.1f, top + 0.18f, r, c1);
					Voxel.cube(v, m, -r, top + 0.08f, x, -r + p, top + 0.18f, x + 0.1f, c1);
					Voxel.cube(v, m, r - p, top + 0.08f, x, r, top + 0.18f, x + 0.1f, c1);
				}
				Voxel.cubeC(v, m, 0, top + 0.04f, -r - 0.005f, 0.07f, 0.05f, 0.02f, c2);
				Voxel.cubeC(v, m, 0, top + 0.04f, r + 0.005f, 0.07f, 0.05f, 0.02f, c2);
			}
			case CAT_EARS -> {
				for (int side = -1; side <= 1; side += 2) {
					float x = side * 0.17f;
					Voxel.cubeC(v, m, x, top + 0.04f, 0.02f, 0.14f, 0.08f, 0.05f, c1);
					Voxel.cubeC(v, m, x, top + 0.11f, 0.02f, 0.09f, 0.07f, 0.05f, c1);
					Voxel.cubeC(v, m, x, top + 0.16f, 0.02f, 0.04f, 0.05f, 0.05f, c1);
					Voxel.cubeC(v, m, x, top + 0.07f, 0.05f, 0.06f, 0.08f, 0.01f, c2);
				}
			}
			case BUNNY_EARS -> {
				float wob = (float) Math.sin(t * 2.5f) * 6;
				for (int side = -1; side <= 1; side += 2) {
					ps.pushPose();
					ps.translate(side * 0.12f, top, 0);
					ps.mulPose(Axis.ZP.rotationDegrees(side * (10 + wob)));
					Matrix4f em = ps.last().pose();
					Voxel.cube(v, em, -0.05f, 0, -0.025f, 0.05f, 0.42f, 0.025f, c1);
					Voxel.cube(v, em, -0.03f, 0.04f, 0.025f, 0.03f, 0.36f, 0.035f, c2);
					ps.popPose();
				}
			}
			case HORNS -> {
				for (int side = -1; side <= 1; side += 2) {
					float x = side * 0.18f;
					Voxel.cubeC(v, m, x, top + 0.03f, 0.05f, 0.09f, 0.08f, 0.09f, c1);
					Voxel.cubeC(v, m, x + side * 0.03f, top + 0.1f, 0.03f, 0.07f, 0.08f, 0.07f, c1);
					Voxel.cubeC(v, m, x + side * 0.07f, top + 0.17f, 0.0f, 0.05f, 0.07f, 0.05f, Colors.lerp(c1, c2, 0.5f));
					Voxel.cubeC(v, m, x + side * 0.1f, top + 0.23f, -0.03f, 0.035f, 0.06f, 0.035f, c2);
				}
			}
			case TOP_HAT -> {
				Voxel.cube(v, m, -0.36f, top, -0.36f, 0.36f, top + 0.04f, 0.36f, c1);
				Voxel.cube(v, m, -0.22f, top + 0.04f, -0.22f, 0.22f, top + 0.42f, 0.22f, c1);
				Voxel.cube(v, m, -0.225f, top + 0.06f, -0.225f, 0.225f, top + 0.13f, 0.225f, c2);
			}
			case WITCH_HAT -> {
				Voxel.cube(v, m, -0.42f, top, -0.42f, 0.42f, top + 0.035f, 0.42f, c1);
				float y = top + 0.035f;
				float[] sizes = {0.27f, 0.22f, 0.17f, 0.12f, 0.08f, 0.05f};
				for (int i = 0; i < sizes.length; i++) {
					float off = i * 0.025f;
					Voxel.cubeC(v, m, 0, y + 0.06f, -off, sizes[i] * 2, 0.12f, sizes[i] * 2, c1);
					y += 0.11f;
				}
				Voxel.cube(v, m, -0.275f, top + 0.035f, -0.275f, 0.275f, top + 0.09f, 0.275f, c2);
			}
			case HEADPHONES -> {
				float r = 0.29f;
				Voxel.cube(v, m, -r, top + 0.02f, -0.04f, r, top + 0.07f, 0.04f, c2);
				Voxel.cube(v, m, -r, top - 0.2f, -0.04f, -r + 0.05f, top + 0.07f, 0.04f, c2);
				Voxel.cube(v, m, r - 0.05f, top - 0.2f, -0.04f, r, top + 0.07f, 0.04f, c2);
				Voxel.cubeC(v, m, -r - 0.01f, top - 0.27f, 0, 0.09f, 0.16f, 0.16f, c1);
				Voxel.cubeC(v, m, r + 0.01f, top - 0.27f, 0, 0.09f, 0.16f, 0.16f, c1);
			}
			case PROPELLER -> {
				Voxel.cube(v, m, -0.27f, top, -0.27f, 0.27f, top + 0.09f, 0.27f, c1);
				Voxel.cube(v, m, -0.2f, top, 0.27f, 0.2f, top + 0.03f, 0.42f, c1);
				Voxel.cubeC(v, m, 0, top + 0.14f, 0, 0.03f, 0.1f, 0.03f, 0xFF888888);
				ps.pushPose();
				ps.translate(0, top + 0.2f, 0);
				ps.mulPose(Axis.YP.rotationDegrees(t * 720));
				Matrix4f pm = ps.last().pose();
				Voxel.cubeC(v, pm, 0, 0, 0, 0.5f, 0.015f, 0.06f, c2);
				Voxel.cubeC(v, pm, 0, 0, 0, 0.06f, 0.015f, 0.5f, Colors.shade(c2, -0.2f));
				ps.popPose();
			}
			default -> {
			}
		}
	}

	// ---------------- спина ----------------

	private static void drawBack(VertexConsumer v, PoseStack ps, CosmeticsSettings s, float t, float drop, float z, LocalPlayer p) {
		int c1 = s.backColor.c(), c2 = s.backColor2.c();
		switch (s.back.e()) {
			case FOX_TAIL, CAT_TAIL -> {
				boolean fox = s.back.is(CosmeticsSettings.Back.FOX_TAIL);
				Matrix4f m = ps.last().pose();
				// цепочка кубиков: от поясницы назад (-Z), с изгибом вверх, кончик виляет вбок (±X)
				int n = fox ? 9 : 12;
				float baseY = 0.74f - drop;
				for (int i = 0; i < n; i++) {
					float k = i / (float) (n - 1);
					float back = 0.02f + k * (fox ? 0.48f : 0.42f);
					float up = fox ? (float) Math.sin(k * 1.4f) * 0.32f - 0.05f : k * k * 0.55f - 0.06f * k;
					float wag = (float) Math.sin(t * (fox ? 2.5f : 4f) - k * 1.8f) * k * (fox ? 0.12f : 0.16f);
					float size;
					int c;
					if (fox) {
						size = 0.09f + (float) Math.sin(k * Math.PI) * 0.1f;
						c = k > 0.78f ? c2 : c1;
					} else {
						size = 0.055f;
						c = k > 0.85f ? c2 : c1;
					}
					Voxel.cubeC(v, m, wag, baseY + up, z - back, size, size, size, c);
				}
			}
			case BACKPACK -> {
				Matrix4f m = ps.last().pose();
				float y = 0.8f - drop;
				Voxel.cube(v, m, -0.2f, y, z - 0.18f, 0.2f, y + 0.5f, z, c1);
				Voxel.cube(v, m, -0.16f, y + 0.05f, z - 0.24f, 0.16f, y + 0.25f, z - 0.18f, Colors.shade(c1, -0.15f));
				Voxel.cube(v, m, -0.21f, y + 0.38f, z - 0.19f, 0.21f, y + 0.42f, z + 0.005f, c2);
				Voxel.cube(v, m, -0.03f, y + 0.18f, z - 0.25f, 0.03f, y + 0.23f, z - 0.235f, c2);
			}
			case JETPACK -> {
				Matrix4f m = ps.last().pose();
				float y = 0.85f - drop;
				for (int side = -1; side <= 1; side += 2) {
					float x = side * 0.11f;
					Voxel.cubeC(v, m, x, y + 0.22f, z - 0.1f, 0.16f, 0.42f, 0.16f, c1);
					Voxel.cubeC(v, m, x, y + 0.45f, z - 0.1f, 0.12f, 0.05f, 0.12f, c2);
					Voxel.cubeC(v, m, x, y - 0.03f, z - 0.1f, 0.12f, 0.06f, 0.12f, 0xFF333333);
					boolean flying = !p.onGround();
					if (flying) {
						float flick = 0.12f + (float) Math.abs(Math.sin(t * 30 + side)) * 0.12f;
						Voxel.cubeC(v, m, x, y - 0.06f - flick / 2, z - 0.1f, 0.08f, flick, 0.08f, 0xFFFF9F43);
						Voxel.cubeC(v, m, x, y - 0.06f - flick / 4, z - 0.1f, 0.05f, flick / 2, 0.05f, 0xFFFFF2B0);
					}
				}
			}
			default -> {
			}
		}
	}

	// ---------------- орбиты ----------------

	private static void drawOrbit(VertexConsumer v, PoseStack ps, CosmeticsSettings s, float t, float height) {
		int c = s.orbitColor.c();
		float sp = s.orbitSpeed.f();
		Matrix4f m = ps.last().pose();
		switch (s.orbit.e()) {
			case CRYSTALS -> {
				for (int i = 0; i < 3; i++) {
					double a = t * 1.2 * sp + i * Math.PI * 2 / 3;
					float x = (float) Math.cos(a) * 0.85f, z = (float) Math.sin(a) * 0.85f;
					float y = height * 0.6f + (float) Math.sin(t * 2 + i) * 0.15f;
					ps.pushPose();
					ps.translate(x, y, z);
					ps.mulPose(Axis.YP.rotationDegrees(t * 90));
					ps.mulPose(Axis.ZP.rotationDegrees(45));
					Matrix4f cm = ps.last().pose();
					Voxel.cubeC(v, cm, 0, 0, 0, 0.12f, 0.12f, 0.12f, c);
					Voxel.cubeC(v, cm, 0, 0, 0, 0.07f, 0.07f, 0.16f, Colors.shade(c, 0.4f));
					ps.popPose();
				}
			}
			case CUBES -> {
				int[] cols = {c, Colors.hsv(0.55f, 0.6f, 1f) | 0xFF000000, Colors.hsv(0.12f, 0.6f, 1f) | 0xFF000000, Colors.hsv(0.9f, 0.5f, 1f) | 0xFF000000};
				for (int i = 0; i < 4; i++) {
					double a = -t * 1.6 * sp + i * Math.PI / 2;
					float x = (float) Math.cos(a) * 0.7f, z = (float) Math.sin(a) * 0.7f;
					ps.pushPose();
					ps.translate(x, height * 0.45f + (float) Math.sin(t * 3 + i * 1.5) * 0.1f, z);
					ps.mulPose(Axis.YP.rotationDegrees(t * 120 + i * 30));
					ps.mulPose(Axis.XP.rotationDegrees(t * 80));
					Voxel.cubeC(v, ps.last().pose(), 0, 0, 0, 0.1f, 0.1f, 0.1f, cols[i]);
					ps.popPose();
				}
			}
			case RING -> {
				int n = 28;
				for (int i = 0; i < n; i++) {
					double a = t * 0.8 * sp + i * Math.PI * 2 / n;
					float x = (float) Math.cos(a) * 0.65f, z = (float) Math.sin(a) * 0.65f;
					float bob = (float) Math.sin(t * 3 + i * 0.6) * 0.02f;
					int cc = i % 2 == 0 ? c : Colors.shade(c, 0.35f);
					Voxel.cubeC(v, m, x, 0.06f + bob, z, 0.05f, 0.03f, 0.05f, cc);
				}
			}
			case PLANETS -> {
				float[] radii = {0.55f, 0.8f, 1.05f};
				float[] sizes = {0.08f, 0.12f, 0.1f};
				int[] cols = {0xFFFFB86B, c, 0xFF8EC5FF};
				for (int i = 0; i < 3; i++) {
					double a = t * sp * (1.6 - i * 0.4) + i * 2;
					float x = (float) Math.cos(a) * radii[i], z = (float) Math.sin(a) * radii[i];
					Voxel.cubeC(v, m, x, height * 0.55f, z, sizes[i], sizes[i], sizes[i], cols[i]);
					if (i == 1) Voxel.cubeC(v, m, x, height * 0.55f, z, sizes[i] * 2.2f, 0.01f, sizes[i] * 2.2f, Colors.withAlpha(Colors.shade(c, 0.4f), 170));
				}
			}
			default -> {
			}
		}
	}
}
