package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Авиационный HUD для полёта на элитрах: шкала тангажа, скорость, высота, вертикальная скорость, «PULL UP». */
public class FlightModule extends HudModule {
	final IntSetting size = add(new IntSetting("size", "Размер", 120, 60, 300).suffix("px"));
	final BoolSetting ladder = add(new BoolSetting("ladder", "Шкала тангажа", true));
	final BoolSetting stats = add(new BoolSetting("stats", "Скорость и высота", true));
	final BoolSetting pullUp = add(new BoolSetting("pull_up", "Предупреждение «PULL UP»", true));
	final IntSetting pullUpTime = add(new IntSetting("pull_up_time", "Предупреждать за", 3, 1, 8).suffix(" сек до земли"));
	final BoolSetting elytra = add(new BoolSetting("elytra", "Прочность элитр", true));
	final ColorSetting color = add(new ColorSetting("color", "Цвет", Theme.Slot.GOOD));

	private double lastX, lastY, lastZ;
	private boolean has;
	private float speed, vspeed, groundDist = 999;

	public FlightModule() {
		super("flight", "Полёт на элитрах", "Как в истребителе: тангаж, скорость, высота, предупреждение о земле.",
				true, Anchor.CENTER, 0, 0);
		pullUpTime.showIf(pullUp::on);
	}

	@Override
	public int width(HudContext ctx) {
		return size.i() + 90;
	}

	@Override
	public int height(HudContext ctx) {
		return size.i();
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.player.isFallFlying();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		var p = ctx.player;
		if (has) {
			double dx = p.getX() - lastX, dy = p.getY() - lastY, dz = p.getZ() - lastZ;
			float s = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * 20f;
			speed = speed * 0.7f + s * 0.3f;
			vspeed = vspeed * 0.7f + (float) dy * 20f * 0.3f;
		}
		lastX = p.getX();
		lastY = p.getY();
		lastZ = p.getZ();
		has = true;
		if (p.isFallFlying()) {
			Level lvl = p.level();
			BlockPos bp = p.blockPosition();
			groundDist = 999;
			for (int i = 1; i <= 64; i++) {
				if (!lvl.getBlockState(bp.below(i)).isAir()) {
					groundDist = i;
					break;
				}
			}
		}
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int s = size.i();
		int cx = 45 + s / 2, cy = s / 2;
		int c = color.c();
		float pitch = ctx.player.getXRot();
		float k = s / 60f; // пикселей на градус

		if (ladder.on()) {
			g.enableScissor(45, 0, 45 + s, s);
			for (int e = -90; e <= 90; e += 10) {
				float y = cy - (e + pitch) * k;
				if (y < -2 || y > s + 2) continue;
				int yi = Math.round(y);
				int half = e == 0 ? s / 2 - 4 : s / 5;
				int col = Colors.mulAlpha(c, e == 0 ? 0.9f : 0.55f);
				if (e == 0) {
					Draw.rect(g, cx - half, yi, cx - 8, yi + 1, col);
					Draw.rect(g, cx + 8, yi, cx + half, yi + 1, col);
				} else {
					// пунктир ниже горизонта, сплошная выше
					for (int x = cx - half; x < cx - 8; x += e < 0 ? 3 : 1) Draw.rect(g, x, yi, x + (e < 0 ? 2 : 1), yi + 1, col);
					for (int x = cx + 8; x < cx + half; x += e < 0 ? 3 : 1) Draw.rect(g, x, yi, x + (e < 0 ? 2 : 1), yi + 1, col);
					int tick = e > 0 ? 2 : -2;
					Draw.rect(g, cx - half, Math.min(yi, yi + tick), cx - half + 1, Math.max(yi, yi + tick) + 1, col);
					Draw.rect(g, cx + half - 1, Math.min(yi, yi + tick), cx + half, Math.max(yi, yi + tick) + 1, col);
					Draw.textScaled(g, Integer.toString(Math.abs(e)), cx + half + 3, yi - 2, 0.6f, col, false);
				}
			}
			g.disableScissor();
			// «самолётик» в центре
			Draw.rect(g, cx - 7, cy, cx - 2, cy + 1, c);
			Draw.rect(g, cx + 3, cy, cx + 8, cy + 1, c);
			Draw.rect(g, cx, cy - 1, cx + 1, cy + 2, c);
		}

		if (stats.on()) {
			float sp = ctx.editing && !isActive(ctx) ? 31.4f : speed;
			float vs = ctx.editing && !isActive(ctx) ? -4.2f : vspeed;
			int alt = ctx.player.getBlockY();
			// слева — скорость
			Draw.panel(g, 0, cy - 8, 40, cy + 8);
			Draw.textRight(g, Draw.num(sp), 37, cy - 4, c);
			Draw.textScaled(g, "бл/с", 20, cy + 9, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), true);
			// справа — высота и вертикальная скорость
			int rx = 45 + s + 5;
			Draw.panel(g, rx, cy - 8, rx + 40, cy + 8);
			Draw.text(g, Integer.toString(alt), rx + 3, cy - 4, c);
			Draw.textScaled(g, "высота", rx + 20, cy + 9, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), true);
			int vc = vs < -10 ? Theme.get(Theme.Slot.BAD) : vs < 0 ? Theme.get(Theme.Slot.WARN) : c;
			Draw.textScaled(g, (vs >= 0 ? "▲ " : "▼ ") + Draw.num(Math.abs(vs)), rx + 20, cy - 18, 0.75f, vc, true);
		}

		if (elytra.on()) {
			ItemStack el = ctx.player.getItemBySlot(EquipmentSlot.CHEST);
			if (el.isDamageableItem()) {
				float frac = 1f - el.getDamageValue() / (float) Math.max(1, el.getMaxDamage());
				int ec = frac < 0.1f ? Theme.get(Theme.Slot.BAD) : frac < 0.3f ? Theme.get(Theme.Slot.WARN) : c;
				int bw = s / 2;
				Draw.rect(g, cx - bw / 2, s - 4, cx + bw / 2, s - 2, 0x66000000);
				Draw.rect(g, cx - bw / 2, s - 4, cx - bw / 2 + Math.round(bw * frac), s - 2, ec);
			}
		}

		if (pullUp.on() && !ctx.editing && vspeed < -1f) {
			float secondsToGround = groundDist / Math.max(0.01f, -vspeed);
			if (secondsToGround < pullUpTime.i()) {
				boolean on = ((int) (ctx.time * 5)) % 2 == 0;
				if (on) {
					Draw.textScaled(g, "PULL UP", cx, cy + 14, 1.5f, Theme.get(Theme.Slot.BAD), true);
				}
			}
		}
	}
}
