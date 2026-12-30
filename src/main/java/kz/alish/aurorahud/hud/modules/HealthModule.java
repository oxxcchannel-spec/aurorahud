package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

public class HealthModule extends BarModule {
	final IntSetting lowBelow = add(new IntSetting("low_below", "«Мало здоровья» ниже", 30, 0, 80).suffix("%"));
	final ColorSetting lowColor = add(new ColorSetting("low_color", "Цвет при малом здоровье", Theme.Slot.HEALTH_LOW));
	final BoolSetting effectTint = add(new BoolSetting("effect_tint", "Цвет от отравления/иссушения/холода", true));
	final BoolSetting hearts = add(new BoolSetting("hearts_units", "Считать в сердцах, как в игре", true)
			.hint("10 сердец вместо 20 очков, с половинками. Выключи — будут очки здоровья (HP)."));
	final BoolSetting absorption = add(new BoolSetting("absorption", "Показывать поглощение", true));
	final ColorSetting absorbColor = add(new ColorSetting("absorb_color", "Цвет поглощения", Theme.Slot.ABSORB));
	final BoolSetting regenShine = add(new BoolSetting("regen_shine", "Блик при регенерации", true));

	public HealthModule() {
		super("health", "Здоровье", "Полоска здоровья: жидкость с волной, след урона, поглощение, пульс при малом HP.",
				true, Anchor.BOTTOM_CENTER, -68, -38, Theme.Slot.HEALTH, 80, 7, Style.LIQUID, TextMode.VALUE);
		replaces(VanillaHudElements.HEALTH_BAR);
		textPos.set(TextPos.LEFT);
		lowColor.showIf(() -> lowBelow.i() > 0);
		absorbColor.showIf(absorption::on);
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return ctx.survivalLike() && !ctx.player.isSpectator();
	}

	@Override
	protected float value(HudContext ctx) {
		// игра округляет здоровье вверх до половинки сердца — показываем так же
		float hp = ctx.player.getHealth();
		return hp > 0 ? (float) Math.ceil(hp) : 0f;
	}

	@Override
	protected String format(float v) {
		return hearts.on() ? Draw.num(v / 2f) : Draw.num(v);
	}

	@Override
	protected float max(HudContext ctx) {
		return ctx.player.getMaxHealth();
	}

	@Override
	protected void onDecrease(HudContext ctx, float amount) {
		HudManager.get().combat(ctx);
		ScreenFxModule.damageFlash(ctx, amount / Math.max(1f, max(ctx)));
	}

	@Override
	protected Identifier iconSprite(HudContext ctx) {
		Player p = ctx.player;
		if (effectTint.on()) {
			if (p.hasEffect(MobEffects.WITHER)) return Identifier.withDefaultNamespace("hud/heart/withered_full");
			if (p.hasEffect(MobEffects.POISON)) return Identifier.withDefaultNamespace("hud/heart/poisoned_full");
			if (p.isFullyFrozen()) return Identifier.withDefaultNamespace("hud/heart/frozen_full");
		}
		return Identifier.withDefaultNamespace("hud/heart/full");
	}

	@Override
	protected int fillColor(HudContext ctx, float frac) {
		Player p = ctx.player;
		int c = fill.c();
		if (effectTint.on()) {
			if (p.hasEffect(MobEffects.WITHER)) c = 0xFF2B2B2B;
			else if (p.hasEffect(MobEffects.POISON)) c = 0xFF8DA82B;
			else if (p.isFullyFrozen()) c = 0xFF9BD7F2;
		}
		if (lowBelow.i() > 0 && frac * 100 < lowBelow.i() && !ctx.editing) {
			// сердцебиение: два быстрых удара и пауза
			float beat = (ctx.time * 1.4f) % 1f;
			float pulse = beat < 0.12f ? beat / 0.12f : beat < 0.24f ? 1 - (beat - 0.12f) / 0.12f
					: beat < 0.36f ? (beat - 0.24f) / 0.12f * 0.7f : beat < 0.5f ? 0.7f * (1 - (beat - 0.36f) / 0.14f) : 0;
			c = Colors.lerp(c, lowColor.c(), 0.4f + 0.6f * pulse);
		}
		return c;
	}

	@Override
	protected void overlay(GuiGraphicsExtractor g, HudContext ctx, int x, int y, int w, int h, float frac) {
		Player p = ctx.player;
		if (absorption.on()) {
			float abs = ctx.editing && !isActive(ctx) ? 4 : p.getAbsorptionAmount();
			if (abs > 0) {
				float af = Math.min(1f, abs / Math.max(1f, max(ctx)));
				int aw = Math.round(w * af);
				int ah = Math.max(1, h / 3);
				if (reverse.on()) Draw.rect(g, x + w - aw, y, x + w, y + ah, absorbColor.c());
				else Draw.rect(g, x, y, x + aw, y + ah, absorbColor.c());
			}
		}
		if (regenShine.on() && p.hasEffect(MobEffects.REGENERATION)) {
			float t = (ctx.time * 0.8f) % 1f;
			int sx = x + Math.round(t * w * frac);
			for (int i = 0; i < 4; i++) {
				Draw.rect(g, sx - i, y, sx - i + 1, y + h, Colors.withAlpha(0xFFFFFF, 110 - i * 25));
			}
		}
	}

	@Override
	protected String extraText(HudContext ctx) {
		if (!absorption.on()) return "";
		float abs = ctx.player.getAbsorptionAmount();
		if (abs <= 0) return "";
		float a = (float) Math.ceil(abs);
		return " +" + (hearts.on() ? Draw.num(a / 2f) : Draw.num(a));
	}
}
