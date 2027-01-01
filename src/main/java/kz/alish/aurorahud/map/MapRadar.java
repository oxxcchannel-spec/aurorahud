package kz.alish.aurorahud.map;

import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;

/** Радар как в Xaero: головы игроков, точки мобов по типам. */
public final class MapRadar {
	private MapRadar() {
	}

	/**
	 * (sx, sy) — экранная точка мировой (wx, wz); scale — пикселей на блок; [x1..x2]×[y1..y2] — видимая область.
	 * Возвращает игрока под курсором (для подписи), если передан курсор.
	 */
	public static Player draw(GuiGraphicsExtractor g, float sx, float sy, double wx, double wz, float scale,
							  int x1, int y1, int x2, int y2, boolean bigMap, double mouseX, double mouseY) {
		MapSettings s = MapScanner.settings;
		Minecraft mc = Minecraft.getInstance();
		if (s == null || mc.level == null || mc.player == null) return null;
		Player hovered = null;
		int range = s.radarRange.i();
		double maxSq = (double) range * range;

		if (s.mobs.on() || s.animals.on()) {
			for (Entity e : mc.level.entitiesForRendering()) {
				if (!(e instanceof LivingEntity) || e instanceof Player || !e.isAlive()) continue;
				if (e.distanceToSqr(mc.player) > maxSq) continue;
				int color;
				if (e instanceof Enemy) {
					if (!s.mobs.on()) continue;
					color = 0xFFFF4D5E;
				} else if (e instanceof Animal || e instanceof Npc) {
					if (!s.animals.on()) continue;
					color = e instanceof Npc ? 0xFF6FA8FF : 0xFF7CF29C;
				} else {
					if (!s.animals.on()) continue;
					color = 0xFFFFE066;
				}
				float px = sx + (float) ((e.getX() - wx) * scale), pz = sy + (float) ((e.getZ() - wz) * scale);
				if (px < x1 || px > x2 || pz < y1 || pz > y2) continue;
				int r = bigMap ? 2 : 1;
				int xi = Math.round(px), zi = Math.round(pz);
				Draw.rect(g, xi - r - 1, zi - r - 1, xi + r + 2, zi + r + 2, 0xAA000000);
				Draw.rect(g, xi - r, zi - r, xi + r + 1, zi + r + 1, color);
			}
		}
		if (s.players.on()) {
			for (Player o : mc.level.players()) {
				if (o == mc.player) continue;
				if (o.distanceToSqr(mc.player) > maxSq) continue;
				float px = sx + (float) ((o.getX() - wx) * scale), pz = sy + (float) ((o.getZ() - wz) * scale);
				if (px < x1 || px > x2 || pz < y1 || pz > y2) continue;
				int size = bigMap ? 8 : 6;
				head(g, o, px - size / 2f, pz - size / 2f, size);
				if (bigMap && Math.abs(mouseX - px) < 6 && Math.abs(mouseY - pz) < 6) hovered = o;
				if (s.playerNames.on() && (bigMap || scale >= 1f)) {
					Draw.textScaled(g, o.getName().getString(), px, pz + size / 2f + 1, bigMap ? 0.7f : 0.5f, 0xFFFFFFFF, true);
				}
			}
		}
		return hovered;
	}

	/** Лицо игрока из скина (+ второй слой). */
	public static void head(GuiGraphicsExtractor g, Player p, float x, float y, int size) {
		Identifier tex = null;
		if (p instanceof AbstractClientPlayer acp) {
			try {
				tex = acp.getSkin().body().texturePath();
			} catch (Throwable ignored) {
			}
		}
		head(g, tex, x, y, size);
	}

	/** Лицо из готовой текстуры скина; null — просто квадрат. */
	static void head(GuiGraphicsExtractor g, Identifier tex, float x, float y, int size) {
		Draw.rect(g, Math.round(x) - 1, Math.round(y) - 1, Math.round(x) + size + 1, Math.round(y) + size + 1, 0xFF000000);
		if (tex == null) {
			Draw.rect(g, Math.round(x), Math.round(y), Math.round(x) + size, Math.round(y) + size, 0xFF55FFFF);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 8f, size / 8f);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 8f, 8f, 8, 8, 64, 64);
		g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 40f, 8f, 8, 8, 64, 64);
		g.pose().popMatrix();
	}
}
