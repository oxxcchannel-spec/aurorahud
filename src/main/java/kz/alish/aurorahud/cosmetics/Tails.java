package kz.alish.aurorahud.cosmetics;

import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.render.Colors;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Хвост с физикой: цепочка точек в мировых координатах, каждая тянется пружиной к своей «позе покоя»
 * и тормозится. Основание жёсткое, кончик мягкий — поэтому хвост сам отстаёт при беге, плавно заносится
 * на поворотах и покачивается после остановки. Объём — пушистые клочья вокруг каждого звена.
 */
final class Tails {
	static final class Sim {
		double[] px, py, pz, vx, vy, vz;
		long lastNs;
	}

	private Tails() {
	}

	/** Поза тела (плавание/элитры) — задаётся из CosmeticsRender перед отрисовкой. */
	static float poseAngle;
	static boolean poseShift;

	static void draw(VertexConsumer v, Matrix4f m, Vec3 origin, float bodyYaw, Look l, float t, float drop, float backZ, Player p,
					 CosmeticsRender.Anim a, boolean fox) {
		float live = l.liveliness;
		int c1, c2;
		if (l.skinColors) {
			int[] sc = SkinColors.of(p);
			c1 = sc[0];
			c2 = fox ? 0xFFF4F1EA : Colors.lerp(sc[0], 0xFFFFFFFF, 0.55f);
		} else {
			c1 = l.backColor;
			c2 = l.backColor2;
		}
		int n = fox ? 12 : 16;
		float seg = fox ? 0.05f : 0.034f;
		boolean sneak = p.isCrouching();
		float walk = Math.max(0, Math.min(1, Math.abs(a.speed) / 3.2f));
		float sprint = Math.max(0, Math.min(1, (Math.abs(a.speed) - 4.0f) / 1.6f));
		float air = Math.max(-1, Math.min(1, -a.vspeed / 8f));
		float hurt = a.wagBoost;
		double yr = Math.toRadians(bodyYaw), cos = Math.cos(yr), sin = Math.sin(yr);
		float wagSpeed = (fox ? 1.8f : 2.6f) + walk * 0.8f + hurt * 4f;
		float wagAmp = (fox ? 0.09f : 0.12f) * live * (1 + hurt * 1.4f) * (1 - sprint * 0.5f);

		// позы покоя звеньев в мировых координатах
		double[] rx = new double[n], ry = new double[n], rz = new double[n];
		for (int i = 0; i < n; i++) {
			float k = i / (float) (n - 1);
			float back, up;
			if (fox) {
				back = 0.02f + k * 0.5f;
				up = (float) Math.sin(k * 1.4f) * 0.3f * (1 - sprint * 0.4f) - 0.05f;
			} else {
				back = 0.02f + k * 0.44f;
				up = (k * k * 0.55f - 0.06f * k) * (1 - sprint * 0.45f);
			}
			if (sneak) up = up * 0.25f - k * 0.12f;
			up += air * k * k * 0.15f;
			float side = (float) Math.sin(t * wagSpeed - k * 1.6f) * k * wagAmp;
			double lx = side, ly = 0.72f - drop + up, lz = backZ + 0.02f - back;
			if (poseAngle != 0f) {
				if (poseShift) {
					ly -= 1.0;
					lz -= 0.3;
				}
				double ar = Math.toRadians(poseAngle), ca = Math.cos(ar), sa = Math.sin(ar);
				double ny = ly * ca - lz * sa, nz = ly * sa + lz * ca;
				ly = ny;
				lz = nz;
			}
			rx[i] = origin.x + lx * cos - lz * sin;
			ry[i] = origin.y + ly;
			rz[i] = origin.z + lx * sin + lz * cos;
		}

		Sim s = a.tail;
		if (s == null || s.px.length != n || Math.abs(s.px[0] - rx[0]) + Math.abs(s.pz[0] - rz[0]) + Math.abs(s.py[0] - ry[0]) > 3) {
			s = new Sim();
			s.px = rx.clone();
			s.py = ry.clone();
			s.pz = rz.clone();
			s.vx = new double[n];
			s.vy = new double[n];
			s.vz = new double[n];
			a.tail = s;
		}
		long now = System.nanoTime();
		double dt = s.lastNs == 0 ? 0.016 : Math.min(0.05, (now - s.lastNs) / 1e9);
		s.lastNs = now;
		int steps = 3;
		double h = dt / steps;
		for (int st = 0; st < steps; st++) {
			s.px[0] = rx[0];
			s.py[0] = ry[0];
			s.pz[0] = rz[0];
			for (int i = 1; i < n; i++) {
				float k = i / (float) (n - 1);
				double stiff = (fox ? 90 : 130) * (1 - k) + (fox ? 14 : 20) * k;
				double damp = 8.5;
				double ax = (rx[i] - s.px[i]) * stiff - s.vx[i] * damp;
				double ay = (ry[i] - s.py[i]) * stiff - s.vy[i] * damp - 1.2 * k;
				double az = (rz[i] - s.pz[i]) * stiff - s.vz[i] * damp;
				s.vx[i] += ax * h;
				s.vy[i] += ay * h;
				s.vz[i] += az * h;
				s.px[i] += s.vx[i] * h;
				s.py[i] += s.vy[i] * h;
				s.pz[i] += s.vz[i] * h;
			}
			// длина звеньев: хвост не растягивается и не сжимается
			for (int i = 1; i < n; i++) {
				double dx = s.px[i] - s.px[i - 1], dy = s.py[i] - s.py[i - 1], dz = s.pz[i] - s.pz[i - 1];
				double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
				if (len < 1e-6) continue;
				double want = Math.max(seg * 0.8, Math.min(seg * 1.2, len));
				double f = want / len;
				s.px[i] = s.px[i - 1] + dx * f;
				s.py[i] = s.py[i - 1] + dy * f;
				s.pz[i] = s.pz[i - 1] + dz * f;
			}
		}

		// отрисовка: звено + промежуточная точка для гладкости, клочья шерсти вокруг
		for (int i = 0; i < n; i++) {
			float k = i / (float) (n - 1);
			float x = (float) (s.px[i] - origin.x), y = (float) (s.py[i] - origin.y), z = (float) (s.pz[i] - origin.z);
			float size;
			int col;
			if (fox) {
				size = 0.1f + (float) Math.sin(k * Math.PI * 0.92 + 0.1) * 0.12f;
				col = k > 0.76f ? c2 : Colors.lerp(c1, Colors.shade(c1, 0.07f), k);
			} else {
				boolean tip = k > 0.82f;
				size = (0.074f - k * 0.012f) * (tip ? 1.22f : 1f);
				col = tip ? c2 : (i % 5 == 3 ? Colors.shade(c1, -0.1f) : c1);
			}
			Voxel.cubeC(v, m, x, y, z, size, size, size, col);
			if (i + 1 < n) {
				float x2 = (float) (s.px[i + 1] - origin.x), y2 = (float) (s.py[i + 1] - origin.y), z2 = (float) (s.pz[i + 1] - origin.z);
				Voxel.cubeC(v, m, (x + x2) / 2, (y + y2) / 2, (z + z2) / 2, size * 0.96f, size * 0.96f, size * 0.96f, col);
			}
			// пушистость: клочья шерсти, слегка колышутся
			int fur = Colors.shade(col, 0.1f);
			int tufts = fox ? 4 : (k > 0.82f ? 4 : 2);
			for (int f = 0; f < tufts; f++) {
				double ang = f * Math.PI * 2 / tufts + i * 0.9;
				float r = size * (fox ? 0.48f : 0.42f);
				float wob = (float) Math.sin(t * 2.6f + i * 0.7f + f) * size * 0.06f;
				float fx = x + (float) Math.cos(ang) * r + wob, fy = y + (float) Math.sin(ang) * r * 0.8f, fz = z + (float) Math.sin(ang * 1.7) * r * 0.5f;
				float fs = size * (fox ? 0.5f : 0.42f);
				Voxel.cubeC(v, m, fx, fy, fz, fs, fs, fs, fur);
			}
		}
	}
}
