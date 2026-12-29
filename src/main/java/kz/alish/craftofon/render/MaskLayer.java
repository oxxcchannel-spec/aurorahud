package kz.alish.craftofon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kz.alish.craftofon.client.Cam;
import kz.alish.craftofon.client.Fx;
import kz.alish.craftofon.client.Holding;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Маски: объёмные, держатся на голове и поворачиваются вместе с ней. Видны только камере телефона. */
public final class MaskLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final int L = Phone3D.BRIGHT, WHITE = 0xFFFFFFFF, RED = 0xFFF0283C;
	private static final String[] HEART = {".XX.XX.", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."};
	private PoseStack ps;
	private SubmitNodeCollector n;
	private int light;

	public MaskLayer(RenderLayerParent<AvatarRenderState, PlayerModel> p) {
		super(p);
	}

	/** Кубик из блока: середина, размеры и наклон в градусах. Точка — 1/16 блока, лицо смотрит на +Z, голова занимает y от 0 до 8. */
	private void cube(String tex, int color, int l, float x, float y, float z, float w, float h, float d, float rx, float ry, float rz) {
		ps.pushPose();
		ps.translate(x, y, z);
		if (rz != 0) ps.mulPose(Axis.ZP.rotationDegrees(rz));
		if (ry != 0) ps.mulPose(Axis.YP.rotationDegrees(ry));
		if (rx != 0) ps.mulPose(Axis.XP.rotationDegrees(rx));
		float u = Math.min(1, w / 8), v = Math.min(1, h / 8);
		n.submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(Phone3D.block(tex)), (p, c) -> Phone3D.box(c, p, -w / 2, -h / 2, -d / 2, w / 2, h / 2, d / 2, 0, 0, u, v, color, l));
		ps.popPose();
	}

	private void cube(String tex, int color, float x, float y, float z, float w, float h, float d) {
		cube(tex, color, light, x, y, z, w, h, d, 0, 0, 0);
	}

	/** Одинаковые детали слева и справа. */
	private void pair(String tex, int color, float x, float y, float z, float w, float h, float d, float rx, float rz) {
		cube(tex, color, light, x, y, z, w, h, d, rx, 0, -rz);
		cube(tex, color, light, -x, y, z, w, h, d, rx, 0, rz);
	}

	private void heart(float x, float y, float z, float k, int color) {
		ps.pushPose();
		ps.translate(x, y, z);
		ps.scale(k, k, k);
		n.submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(Phone3D.block("white_concrete")), (p, c) -> {
			for (int j = 0; j < HEART.length; j++) for (int i = 0; i < 7; i++) if (HEART[j].charAt(i) == 'X') Phone3D.box(c, p, i - 3.5f, 2 - j, -0.6f, i - 2.5f, 3 - j, 0.6f, 0, 0, 0.2f, 0.2f, color, L);
		});
		ps.popPose();
	}

	@Override
	public void submit(PoseStack ps, SubmitNodeCollector n, int light, AvatarRenderState s, float yaw, float pitch) {
		if (!Cam.selfie || s.isInvisible || Fx.mask == 0 && Fx.pose != 3 || !Holding.mine(s.id)) return;
		this.ps = ps;
		this.n = n;
		this.light = light;
		float t = System.currentTimeMillis() % 1_000_000 / 1000f;
		PlayerModel m = getParentModel();
		if (Fx.pose == 3) {
			// сердце в руках, бьётся
			ps.pushPose();
			m.root().translateAndRotate(ps);
			ps.scale(1 / 16f, -1 / 16f, -1 / 16f);
			heart(0, -2.5f, 11.5f, 0.62f + 0.07f * (float) Math.abs(Math.sin(t * 4)), RED);
			ps.popPose();
		}
		if (Fx.mask == 0) return;
		ps.pushPose();
		m.root().translateAndRotate(ps);
		m.head.translateAndRotate(ps);
		ps.scale(1 / 16f, -1 / 16f, -1 / 16f);
		float sway = (float) Math.sin(t * 3) * 4;
		switch (Fx.mask) {
			case 1 -> {
				pair("brown_wool", 0xFFE8C8A0, 5, 6, 0.5f, 1.4f, 5.5f, 3.4f, 0, -14 + sway);
				pair("brown_terracotta", WHITE, 4.6f, 8.3f, 0.5f, 2.4f, 1.2f, 3.4f, 0, 18);
				cube("white_wool", WHITE, 0, 2.1f, 4.9f, 4.4f, 2.6f, 1.6f);
				cube("black_concrete", WHITE, 0, 3.4f, 5.9f, 2, 1.3f, 1);
				float lick = 1.6f + 1.1f * (float) Math.max(0, Math.sin(t * 2.4));
				cube("pink_wool", 0xFFFF8A9A, 0.3f, 1 - lick / 2, 5.4f, 1.7f, lick, 0.5f);
			}
			case 2 -> {
				pair("orange_wool", WHITE, 2.9f, 9, 0, 2.6f, 2.2f, 1.2f, 0, 10);
				pair("orange_wool", WHITE, 3.1f, 10.4f, 0, 1.4f, 1.2f, 1.2f, 0, 10);
				pair("pink_wool", WHITE, 2.9f, 8.9f, 0.5f, 1.4f, 1.5f, 0.6f, 0, 10);
				cube("pink_concrete", WHITE, 0, 2.9f, 4.5f, 1.2f, 0.8f, 0.8f);
				for (int i = 0; i < 3; i++) pair("white_concrete", WHITE, 4, 3.2f - i * 0.9f, 4.4f, 4, 0.25f, 0.25f, 0, -8 + i * 9);
			}
			case 3 -> {
				pair("white_wool", WHITE, 2.2f, 11.5f, 0, 2.3f, 7.5f, 1.3f, 0, 6 + sway / 2);
				pair("pink_wool", 0xFFFFC0CC, 2.2f, 11.5f, 0.55f, 1.1f, 5.6f, 0.5f, 0, 6 + sway / 2);
				cube("pink_concrete", WHITE, 0, 3, 4.5f, 1.3f, 0.9f, 0.8f);
				pair("white_wool", WHITE, 1.1f, 2, 4.6f, 2, 1.5f, 1, 0, 0);
				cube("white_concrete", WHITE, 0, 0.9f, 4.5f, 1.5f, 1.5f, 0.6f);
			}
			case 4 -> {
				for (int i = 0; i < 4; i++) {
					ps.pushPose();
					ps.mulPose(Axis.YP.rotationDegrees(i * 90));
					cube("gold_block", WHITE, 0, 8.9f, 4.5f, 10, 2, 1);
					for (int k = -1; k <= 1; k++) cube("gold_block", WHITE, k * 3.4f, 10.7f + (k == 0 ? 0.5f : 0), 4.5f, 1.6f, 2 + (k == 0 ? 1 : 0), 1);
					cube(i % 2 == 0 ? "redstone_block" : "diamond_block", WHITE, L, 0, 9, 5, 1.6f, 1.2f, 0.7f, 0, 0, 45);
					ps.popPose();
				}
			}
			case 5 -> {
				cube("black_concrete", WHITE, 0, 4.9f, 4.5f, 8.8f, 0.8f, 0.7f);
				pair("black_concrete", WHITE, 2.2f, 4, 4.5f, 3.4f, 2.2f, 0.7f, 0, 0);
				pair("white_concrete", WHITE, 1.6f, 4.5f, 4.9f, 0.7f, 0.7f, 0.1f, 0, 0);
				pair("black_concrete", WHITE, 4.4f, 4.9f, 0.8f, 0.5f, 0.8f, 7.4f, 0, 0);
				// цепь на шее
				for (int i = -2; i <= 2; i++) cube("gold_block", WHITE, i * 1.5f, -1.6f + Math.abs(i) * 0.7f, 2.9f, 1.2f, 1.2f, 0.7f);
			}
			case 6 -> {
				pair("red_nether_bricks", 0xFFFF6A5A, 2.6f, 9, 2, 1.7f, 2.4f, 1.7f, 0, 16);
				pair("red_nether_bricks", 0xFFFF6A5A, 3.5f, 11, 2, 1.1f, 2.2f, 1.1f, 0, -10);
				pair("shroomlight", 0xFFFF7A3A, 2, 4, 4.15f, 2, 1, 0.3f, 0, 0);
				for (int i = 0; i < 6; i++) {
					double a = t * 1.4 + i * Math.PI / 3;
					cube("orange_concrete", 0xFFFFD080, L, (float) Math.cos(a) * 7, 4 + 3 * (float) Math.sin(a * 2 + i), (float) Math.sin(a) * 7, 0.9f, 0.9f, 0.9f, 40 * t, 60 * t, 0);
				}
			}
			case 7 -> {
				for (int i = 0; i < 12; i++) {
					double a = i * Math.PI / 6 + t * 0.4;
					cube("white_concrete", 0xFFFFE870, L, (float) Math.cos(a) * 4.2f, 11.5f + 0.3f * (float) Math.sin(t * 2), (float) Math.sin(a) * 4.2f, 2.4f, 0.8f, 0.8f, 0, (float) Math.toDegrees(-a) + 90, 0);
				}
				float flap = 14 + 10 * (float) Math.sin(t * 2.6);
				for (int i = 0; i < 4; i++) pair("white_wool", WHITE, 6 + i * 2.4f, -1.5f + i * 1.3f, -4.4f, 2.6f, 8 - i * 1.5f, 0.8f, 0, flap);
			}
			case 8 -> {
				heart(-2.1f, 4.2f, 4.7f, 0.5f + 0.07f * (float) Math.sin(t * 6), RED);
				heart(2.1f, 4.2f, 4.7f, 0.5f + 0.07f * (float) Math.sin(t * 6), RED);
				for (int i = 0; i < 7; i++) {
					float q = (t * 0.35f + i / 7f) % 1;
					double a = i * 2.4;
					heart((float) Math.cos(a) * (6 + q * 3), 2 + q * 13, (float) Math.sin(a) * 4, 0.5f * (float) Math.sin(q * Math.PI) + 0.05f, i % 2 == 0 ? RED : 0xFFFF80B0);
				}
			}
			case 9 -> {
				String[] f = {"pink_wool", "yellow_wool", "white_wool", "light_blue_wool", "magenta_wool"};
				for (int i = 0; i < 16; i++) {
					int side = i / 4;
					float o = -3.6f + i % 4 * 2.4f;
					ps.pushPose();
					ps.mulPose(Axis.YP.rotationDegrees(side * 90));
					cube("oak_leaves", 0xFF58B03A, o, 7.6f, 4.5f, 2.4f, 1.4f, 1);
					cube(f[i % 5], WHITE, light, o, 8 + i % 2 * 0.5f, 5.1f, 1.8f, 1.8f, 0.7f, 0, 0, 20 * i);
					cube("gold_block", WHITE, o, 8 + i % 2 * 0.5f, 5.6f, 0.7f, 0.7f, 0.4f);
					ps.popPose();
				}
			}
			case 10 -> {
				String[] f = {"red_concrete", "orange_concrete", "yellow_concrete", "lime_concrete", "light_blue_concrete", "purple_concrete"};
				for (int i = 0; i < 6; i++) for (int k = 0; k < 7; k++) {
					float w = 0.25f * (float) Math.sin(t * 7 - k);
					cube(f[i], WHITE, L, 1.5f - i * 0.6f, 1.4f - k * 1.1f + w, 4.4f + (float) Math.sin(Math.min(1.6, k * 0.5)) * 2, 0.6f, 1.2f, 0.8f, 0, 0, 0);
				}
				for (int i = 0; i < 5; i++) {
					double a = i * 1.26 + t;
					cube("sea_lantern", WHITE, L, (float) Math.cos(a) * 6.5f, 7 + 2 * (float) Math.sin(a * 2), (float) Math.sin(a) * 5, 0.7f, 0.7f, 0.7f, 80 * t, 80 * t, 0);
				}
			}
			case 11 -> {
				cube("white_concrete", RED, 0, 3, 5.1f, 2.4f, 2.2f, 2.2f);
				String[] f = {"red_wool", "blue_wool", "yellow_wool"};
				for (int i = 0; i < 3; i++) {
					pair(f[i], WHITE, 5.2f, 7.5f - i * 2.2f, -0.5f, 3.2f, 2.4f, 5, 0, 0);
				}
				cube("lime_wool", WHITE, 0, 9, 0, 4.6f, 2, 4.6f);
				cube("lime_wool", WHITE, 0, 10.8f, 0, 3, 2, 3);
				cube("yellow_wool", WHITE, 0, 12.4f, 0, 1.6f, 1.6f, 1.6f);
				pair("white_concrete", RED, 1.4f, 1, 4.15f, 2.4f, 0.7f, 0.3f, 0, -18);
			}
			case 13 -> {
				pair("black_wool", 0xFF3A2A20, 1.3f, 1.9f, 4.6f, 2.6f, 1.2f, 0.9f, 0, 14);
				pair("black_wool", 0xFF3A2A20, 3, 2.4f, 4.6f, 1.4f, 0.8f, 0.8f, 0, -30);
				cube("black_concrete", WHITE, 0, 8.4f, 0, 12, 0.8f, 12);
				cube("black_concrete", WHITE, 0, 11.6f, 0, 7.6f, 6, 7.6f);
				cube("red_concrete", WHITE, 0, 9.6f, 0, 8, 1.4f, 8);
				// монокль
				cube("gold_block", WHITE, 2.1f, 4, 4.4f, 2.8f, 0.4f, 0.4f);
				cube("gold_block", WHITE, 2.1f, 6, 4.4f, 2.8f, 0.4f, 0.4f);
				cube("gold_block", WHITE, 0.9f, 5, 4.4f, 0.4f, 2.4f, 0.4f);
				cube("gold_block", WHITE, 3.3f, 3.4f, 4.4f, 0.4f, 5.6f, 0.4f);
			}
			default -> {
			}
		}
		ps.popPose();
	}
}
