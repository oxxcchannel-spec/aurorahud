package kz.alish.craftofon.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.item.ItemStack;

/** Как игрок держит телефон и позирует. Одинаково для тела и для брони на нём. */
public final class Poses {
	private Poses() {
	}

	public static void apply(HumanoidModel<?> m, AvatarRenderState s) {
		int how = Holding.of(s.id);
		if (how == 0) return;
		ModelPart a = m.leftArm;
		float breath = 0.03f * (float) Math.sin(s.ageInTicks * 0.09f);
		a.xRot = (how == 1 ? -1.15f : -1.4f) + m.head.xRot * 0.8f + breath;
		a.yRot = m.head.yRot + (how == 1 ? 0.35f : 0.12f);
		a.zRot = 0;
		if (Cam.selfie && Holding.mine(s.id)) {
			if (Fx.mask == Fx.BIG) m.head.xScale = m.head.yScale = m.head.zScale = 1.75f;
			// шлем закрыл бы маску, а меч — лицо
			if (Fx.mask != 0) s.headEquipment = ItemStack.EMPTY;
			if (how > 2) {
				s.rightHandItemState.clear();
				s.leftHandItemState.clear();
			}
		}
		if (how > 2) pose(m, how - 2, System.currentTimeMillis() % 1_000_000 / 1000f);
	}

	private static void arm(ModelPart a, float x, float y, float z) {
		a.xRot = x;
		a.yRot = y;
		a.zRot = z;
	}

	/** Позы для фото. Со стороны левая рука держит телефон, а на самом снимке она свободна. */
	private static void pose(HumanoidModel<?> m, int pose, float t) {
		ModelPart r = m.rightArm, l = m.leftArm;
		float lx = l.xRot, ly = l.yRot, lz = l.zRot, sin = (float) Math.sin(t * 7);
		switch (pose) {
			case 1 -> arm(r, 0, 0, 2.6f + 0.25f * sin);
			case 2 -> {
				arm(r, 0, 0, 2.9f);
				arm(l, 0, 0, -2.9f);
			}
			case 3 -> {
				arm(r, -1.45f, -0.45f, 0);
				arm(l, -1.45f, 0.45f, 0);
			}
			case 4 -> {
				arm(r, -1.9f, -0.95f, 0);
				arm(l, 0, 0, -2.05f);
				m.head.xRot += 0.45f;
				m.head.yRot += 0.5f;
			}
			case 5 -> {
				arm(r, -2.75f, 0, 0.1f);
				arm(l, 0.25f, 0, -0.65f);
				m.rightLeg.xRot = -0.45f;
				m.leftLeg.xRot = 0.35f;
			}
			case 6 -> {
				arm(r, -0.95f, -0.85f, 0);
				arm(l, -1.1f, 0.85f, 0);
				m.head.zRot = 0.08f;
			}
			case 7 -> {
				arm(r, -2.05f, -0.5f, 0);
				arm(l, -0.85f, 0.9f, 0);
				m.head.zRot = 0.16f;
				m.head.xRot -= 0.12f;
			}
			case 8 -> {
				float k = 0.14f * (float) Math.sin(t * 3);
				arm(r, 0, 0, 1.57f + k);
				arm(l, 0, 0, -1.57f + k);
				m.head.zRot = k;
				m.rightLeg.xRot = 0.9f;
			}
			case 9 -> {
				arm(r, -2.25f, -0.28f, 0);
				arm(l, -2.25f, 0.28f, 0);
				m.head.zRot = 0.05f * (float) Math.sin(t * 20);
			}
			case 10 -> {
				arm(r, -1.6f + 0.9f * sin, 0, 0.5f);
				arm(l, -1.6f - 0.9f * sin, 0, -0.5f);
				m.rightLeg.xRot = 0.45f * sin;
				m.leftLeg.xRot = -0.45f * sin;
				m.head.zRot = 0.18f * sin;
				m.root().y += Math.abs(sin) * -1.5f;
			}
			case 11 -> {
				m.root().y += 10;
				arm(r, -0.7f, 0, 0.12f);
				arm(l, -0.7f, 0, -0.12f);
				arm(m.rightLeg, -1.45f, 0.3f, 0);
				arm(m.leftLeg, -1.45f, -0.3f, 0);
			}
			case 12 -> {
				arm(r, -1.5f + m.head.xRot, m.head.yRot - 0.12f, 0);
				arm(l, 0.2f, 0, -0.55f);
			}
			default -> {
				arm(r, -0.35f, 0, 3.05f);
				arm(l, -0.35f, 0, -3.05f);
				arm(m.rightLeg, -0.6f, 0.9f, 0.5f);
			}
		}
		if (!Cam.selfie) arm(l, lx, ly, lz);
	}
}
