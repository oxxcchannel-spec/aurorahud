package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;

/** Дуги вокруг прицела, показывающие, откуда прилетел урон. Дуга «доворачивается», если повернуть камеру. */
public class DamageDirectionModule extends HudModule {
	public enum Look implements Labeled {
		ARC("Дуга"), ARROW("Стрелка"), BOTH("Дуга и стрелка");
		private final String l;
		Look(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Look> look = add(new EnumSetting<>("look", "Вид", Look.ARC));
	final IntSetting radius = add(new IntSetting("radius", "Радиус", 30, 10, 120).suffix("px"));
	final IntSetting thick = add(new IntSetting("thick", "Толщина", 3, 1, 8).suffix("px"));
	final IntSetting arc = add(new IntSetting("arc", "Ширина дуги", 50, 15, 140).suffix("°"));
	final FloatSetting duration = add(new FloatSetting("duration", "Длительность", 1.5f, 0.3f, 5f, 0.1f).suffix(" сек"));
	final ColorSetting color = add(new ColorSetting("color", "Цвет", Theme.Slot.BAD));

	private record Hit(float worldAngle, float time, float strength) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private int lastHurtTime;
	private float lastHealth = -1;

	public DamageDirectionModule() {
		super("damage_dir", "Направление урона", "Показывает, с какой стороны тебя ударили.",
				true, Anchor.CENTER, 0, 0);
	}

	@Override
	public int width(HudContext ctx) {
		return (radius.i() + 8) * 2;
	}

	@Override
	public int height(HudContext ctx) {
		return (radius.i() + 8) * 2;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !hits.isEmpty();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		int ht = ctx.player.hurtTime;
		float hp = ctx.player.getHealth();
		if (ht > lastHurtTime && lastHealth >= 0 && hp < lastHealth + 0.01f) {
			// getHurtDir: угол источника относительно взгляда в момент удара (+90° = спереди по ванильной формуле)
			float rel = ctx.player.getHurtDir() - 90f;
			float world = rel + ctx.player.getYRot();
			float dmg = Math.max(0, lastHealth - hp);
			hits.add(new Hit(world, ctx.time, Math.min(1f, 0.4f + dmg / 8f)));
			if (hits.size() > 8) hits.remove(0);
		}
		lastHurtTime = ht;
		lastHealth = hp;
		hits.removeIf(h -> ctx.time - h.time > duration.f());
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		float c = radius.i() + 8;
		List<Hit> list = hits;
		if (ctx.editing && hits.isEmpty()) {
			list = List.of(new Hit(ctx.player.getYRot() + 60, ctx.time, 1f), new Hit(ctx.player.getYRot() - 150, ctx.time, 0.6f));
		}
		for (Hit h : list) {
			float age = ctx.editing ? 0.2f : ctx.time - h.time;
			float k = 1f - age / duration.f();
			if (k <= 0) continue;
			float rel = h.worldAngle - ctx.player.getYRot();
			rel = ((rel % 360) + 360) % 360; // 0..360, по часовой от «вперёд»
			float frac = rel / 360f;
			float a = Math.min(1f, k * 1.5f) * h.strength;
			int col = Colors.mulAlpha(color.c(), a);
			float span = arc.i() / 360f;
			if (!look.is(Look.ARROW)) {
				Draw.ring(g, c, c, radius.i(), thick.i(), frac - span / 2, span, col);
				Draw.ring(g, c, c, radius.i() + 2, 1, frac - span / 4, span / 2, Colors.mulAlpha(col, 0.5f));
			}
			if (!look.is(Look.ARC)) {
				double ang = frac * Math.PI * 2;
				float r = radius.i() + (look.is(Look.BOTH) ? 4 : 0);
				for (int i = 0; i < 5; i++) {
					float rr = r + i;
					float w = (4 - i);
					float px = c + (float) Math.sin(ang) * rr, py = c - (float) Math.cos(ang) * rr;
					float tx = (float) Math.cos(ang), ty = (float) Math.sin(ang);
					for (float s = -w; s <= w; s += 0.5f) {
						int x = Math.round(px + tx * s), y = Math.round(py + ty * s);
						Draw.rect(g, x, y, x + 1, y + 1, col);
					}
				}
			}
		}
	}
}
