package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public class CrosshairModule extends kz.alish.aurorahud.hud.HudModule {
	public enum Shape implements Labeled {
		CROSS("Крест"), CROSS_DOT("Крест с точкой"), DOT("Точка"), CIRCLE("Круг"), T_SHAPE("Буква T"),
		CHEVRON("Шеврон"), BRACKETS("Скобки"), PLUS_THICK("Жирный плюс");
		private final String l;
		Shape(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Cooldown implements Labeled {
		NONE("Нет"), RING("Кольцо"), BAR("Полоска снизу"), ARCS("Дуги по бокам");
		private final String l;
		Cooldown(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Shape> shape = add(new EnumSetting<>("shape", "Форма", Shape.CROSS_DOT));
	final IntSetting size = add(new IntSetting("size", "Длина линий", 4, 1, 20).suffix("px"));
	final IntSetting gap = add(new IntSetting("gap", "Зазор в центре", 2, 0, 12).suffix("px"));
	final IntSetting thick = add(new IntSetting("thick", "Толщина", 1, 1, 4).suffix("px"));
	final ColorSetting color = add(new ColorSetting("color", "Цвет", 0xFFFFFFFF));
	final BoolSetting outline = add(new BoolSetting("outline", "Обводка", true));
	final ColorSetting outlineColor = add(new ColorSetting("outline_color", "Цвет обводки", 0xAA000000));
	final BoolSetting entityTint = add(new BoolSetting("entity_tint", "Менять цвет на существе", true));
	final ColorSetting entityColor = add(new ColorSetting("entity_color", "Цвет на враге", Theme.Slot.BAD));
	final BoolSetting healthTint = add(new BoolSetting("health_tint", "Краснеть при малом здоровье", false));
	final BoolSetting dynamic = add(new BoolSetting("dynamic", "Раскрываться при движении", true)
			.hint("Зазор растёт при беге, прыжке и полёте — чисто визуально."));
	final EnumSetting<Cooldown> cooldown = add(new EnumSetting<>("cooldown", "Индикатор силы удара", Cooldown.RING));
	final ColorSetting cooldownColor = add(new ColorSetting("cooldown_color", "Цвет индикатора удара", Theme.Slot.ACCENT));
	final BoolSetting hitMarker = add(new BoolSetting("hit_marker", "Хитмаркер при попадании", true));
	final ColorSetting hitColor = add(new ColorSetting("hit_color", "Цвет хитмаркера", 0xFFFFFFFF));
	final BoolSetting breakRing = add(new BoolSetting("break_ring", "Кольцо прогресса ломания блока", true));
	final BoolSetting firstPersonOnly = add(new BoolSetting("first_person_only", "Только от первого лица", true));

	private float spread;
	private static float hitAt = -99;
	private static boolean hitKill;

	public CrosshairModule() {
		super("crosshair", "Прицел", "Форма, цвет, раскрытие при движении, индикатор силы удара и хитмаркер.",
				true, Anchor.CENTER, 0, 0);
		replaces(VanillaHudElements.CROSSHAIR);
		outlineColor.showIf(outline::on);
		entityColor.showIf(entityTint::on);
		cooldownColor.showIf(() -> !cooldown.is(Cooldown.NONE));
		hitColor.showIf(hitMarker::on);
	}

	/** Вызывается модулем цели, когда цель потеряла здоровье. */
	public static void hit(HudContext ctx, boolean kill) {
		hitAt = ctx.time;
		hitKill = kill;
	}

	private int half() {
		return size.i() + gap.i() + 11;
	}

	@Override
	public int width(HudContext ctx) {
		return half() * 2 + 1;
	}

	@Override
	public int height(HudContext ctx) {
		return half() * 2 + 1;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		if (ctx.player.isSpectator()) return false;
		return !firstPersonOnly.on() || ctx.mc.options.getCameraType().isFirstPerson();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int c0 = half();
		Entity target = ctx.mc.crosshairPickEntity;
		int col = color.c();
		if (healthTint.on()) {
			float hp = ctx.player.getHealth() / Math.max(1f, ctx.player.getMaxHealth());
			if (hp < 0.5f) col = Colors.lerp(Theme.get(Theme.Slot.BAD), col, hp * 2);
		}
		if (entityTint.on() && target instanceof LivingEntity && target.isAlive()) col = entityColor.c();

		float targetSpread = 0;
		if (dynamic.on() && !ctx.editing) {
			Vec3 v = ctx.player.getDeltaMovement();
			double hs = Math.sqrt(v.x * v.x + v.z * v.z);
			targetSpread = (float) Math.min(4, hs * 12);
			if (!ctx.player.onGround()) targetSpread += 2;
			if (ctx.player.isSprinting()) targetSpread += 1;
		}
		spread = Anim.approach(spread, targetSpread, 12f * ctx.animSpeed, ctx.dt);
		int gp = gap.i() + Math.round(spread);
		int len = size.i(), t = thick.i();
		int lo = -(t / 2), hi = lo + t; // толщина вокруг центра

		if (outline.on()) drawShape(g, c0, gp, len, lo - 1, hi + 1, true, outlineColor.c());
		drawShape(g, c0, gp, len, lo, hi, false, col);

		// сила удара
		float str = ctx.editing ? 0.65f : ctx.player.getAttackStrengthScale(0f);
		if (str < 1f && !cooldown.is(Cooldown.NONE)) {
			int cc = cooldownColor.c();
			switch (cooldown.e()) {
				case RING -> {
					float r = gp + len + 3;
					Draw.ring(g, c0 + 0.5f, c0 + 0.5f, r, 1.2f, 0, 1, 0x40000000);
					Draw.ring(g, c0 + 0.5f, c0 + 0.5f, r, 1.2f, 0, str, cc);
				}
				case BAR -> {
					int bw = 16, by = c0 + gp + len + 4;
					Draw.rect(g, c0 - bw / 2, by, c0 + bw / 2 + 1, by + 2, 0x66000000);
					Draw.rect(g, c0 - bw / 2, by, c0 - bw / 2 + Math.round((bw + 1) * str), by + 2, cc);
				}
				case ARCS -> {
					float r = gp + len + 3;
					Draw.ring(g, c0 + 0.5f, c0 + 0.5f, r, 1.5f, 0.625f, 0.25f * str, cc);
					Draw.ring(g, c0 + 0.5f, c0 + 0.5f, r, 1.5f, 0.375f - 0.25f * str, 0.25f * str, cc);
				}
				default -> {
				}
			}
		}

		// прогресс ломания блока
		if (breakRing.on()) {
			float bp = ctx.editing ? -1 : kz.alish.aurorahud.compat.Access.breakProgress();
			if (bp > 0) {
				float r = gp + len + 6;
				int bc = Colors.lerp(cooldownColor.c(), Theme.get(Theme.Slot.BAD), bp);
				Draw.ring(g, c0 + 0.5f, c0 + 0.5f, r, 1.5f, 0, 1, 0x40000000);
				Draw.ring(g, c0 + 0.5f, c0 + 0.5f, r, 1.5f, 0, Math.min(1f, bp), bc);
			}
		}

		// хитмаркер
		float age = ctx.time - hitAt;
		if (hitMarker.on() && age < 0.35f) {
			float k = 1 - age / 0.35f;
			int hc = Colors.mulAlpha(hitKill ? Theme.get(Theme.Slot.BAD) : hitColor.c(), k);
			int d0 = gp + 2, d1 = gp + 2 + Math.round(3 + 3 * k);
			for (int i = d0; i < d1; i++) {
				Draw.rect(g, c0 - i, c0 - i, c0 - i + 1, c0 - i + 1, hc);
				Draw.rect(g, c0 + i, c0 - i, c0 + i + 1, c0 - i + 1, hc);
				Draw.rect(g, c0 - i, c0 + i, c0 - i + 1, c0 + i + 1, hc);
				Draw.rect(g, c0 + i, c0 + i, c0 + i + 1, c0 + i + 1, hc);
			}
		}
	}

	private void drawShape(GuiGraphicsExtractor g, int c, int gp, int len, int lo, int hi, boolean isOutline, int col) {
		int e = isOutline ? 1 : 0; // обводка длиннее на 1px
		switch (shape.e()) {
			case CROSS, CROSS_DOT, PLUS_THICK, T_SHAPE -> {
				int l2 = shape.is(Shape.PLUS_THICK) ? Math.max(len, 2) : len;
				int lo2 = shape.is(Shape.PLUS_THICK) ? lo - 1 : lo, hi2 = shape.is(Shape.PLUS_THICK) ? hi + 1 : hi;
				if (!shape.is(Shape.T_SHAPE)) Draw.rect(g, c + lo2, c - gp - l2 - e, c + hi2, c - gp + e, col); // верх
				Draw.rect(g, c + lo2, c + gp + 1 - e, c + hi2, c + gp + 1 + l2 + e, col); // низ
				Draw.rect(g, c - gp - l2 - e, c + lo2, c - gp + e, c + hi2, col); // лево
				Draw.rect(g, c + gp + 1 - e, c + lo2, c + gp + 1 + l2 + e, c + hi2, col); // право
				if (shape.is(Shape.CROSS_DOT)) Draw.rect(g, c + lo - e, c + lo - e, c + hi + e, c + hi + e, col);
			}
			case DOT -> {
				int r = Math.max(1, (hi - lo) + (len > 4 ? 1 : 0));
				Draw.rect(g, c - r / 2 - e, c - r / 2 - e, c - r / 2 + r + e, c - r / 2 + r + e, col);
			}
			case CIRCLE -> {
				float r = gp + len / 2f + 1;
				Draw.ring(g, c + 0.5f, c + 0.5f, r + e, (hi - lo) + 2 * e, 0, 1, col);
				Draw.rect(g, c - e, c - e, c + 1 + e, c + 1 + e, col);
			}
			case CHEVRON -> {
				for (int i = 0; i <= len; i++) {
					Draw.rect(g, c - i - e, c + gp + i - e, c - i + 1 + e, c + gp + i + (hi - lo) + e, col);
					Draw.rect(g, c + i - e, c + gp + i - e, c + i + 1 + e, c + gp + i + (hi - lo) + e, col);
				}
				Draw.rect(g, c - e, c - e, c + 1 + e, c + 1 + e, col);
			}
			case BRACKETS -> {
				int s = gp + len;
				int k = Math.max(2, len / 2 + 1);
				// левая скобка
				Draw.rect(g, c - s - e, c - k - e, c - s + (hi - lo) + e, c + k + 1 + e, col);
				Draw.rect(g, c - s - e, c - k - e, c - s + k + e, c - k + (hi - lo) + e, col);
				Draw.rect(g, c - s - e, c + k + 1 - (hi - lo) - e, c - s + k + e, c + k + 1 + e, col);
				// правая скобка
				Draw.rect(g, c + s + 1 - (hi - lo) - e, c - k - e, c + s + 1 + e, c + k + 1 + e, col);
				Draw.rect(g, c + s + 1 - k - e, c - k - e, c + s + 1 + e, c - k + (hi - lo) + e, col);
				Draw.rect(g, c + s + 1 - k - e, c + k + 1 - (hi - lo) - e, c + s + 1 + e, c + k + 1 + e, col);
				Draw.rect(g, c - e, c - e, c + 1 + e, c + 1 + e, col);
			}
		}
	}
}
