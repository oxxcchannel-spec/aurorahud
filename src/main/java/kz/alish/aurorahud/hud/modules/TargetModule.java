package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;

import java.util.ArrayList;
import java.util.List;

/** Панель существа под прицелом: имя, здоровье со следом урона, всплывающие цифры урона. */
public class TargetModule extends BarModule {
	final BoolSetting showName = add(new BoolSetting("show_name", "Имя существа", true));
	final BoolSetting showDistance = add(new BoolSetting("show_distance", "Расстояние", false));
	final FloatSetting linger = add(new FloatSetting("linger", "Держать после отвода взгляда", 3f, 0f, 15f, 0.5f).suffix(" сек"));
	final BoolSetting damageNumbers = add(new BoolSetting("damage_numbers", "Всплывающие цифры урона", true));
	final ColorSetting numberColor = add(new ColorSetting("number_color", "Цвет цифр урона", Theme.Slot.WARN));
	final BoolSetting hostileTint = add(new BoolSetting("hostile_tint", "Враги — красное имя", true));

	private LivingEntity target;
	private float lastSeen = -99, lastHp = -1, deathAt = -1;
	private final List<float[]> numbers = new ArrayList<>(); // {amount, time, xOffset}

	public TargetModule() {
		super("target", "Кто под прицелом", "Имя, здоровье и урон того, на кого смотришь.",
				true, Anchor.TOP_CENTER, 0, 34, Theme.Slot.HEALTH, 120, 6, Style.LIQUID, TextMode.VALUE_MAX);
		textPos.set(TextPos.RIGHT);
		icon.set(false);
		numberColor.showIf(damageNumbers::on);
	}

	private int nameSpace() {
		return showName.on() ? 11 : 0;
	}

	@Override
	public int width(HudContext ctx) {
		return Math.max(super.width(ctx), 60);
	}

	@Override
	public int height(HudContext ctx) {
		return super.height(ctx) + nameSpace();
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return target != null;
	}

	@Override
	protected float value(HudContext ctx) {
		return target == null ? 0 : Math.max(0, target.getHealth());
	}

	@Override
	protected float max(HudContext ctx) {
		return target == null ? 20 : target.getMaxHealth();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		Entity pick = mc.crosshairPickEntity;
		if (pick instanceof LivingEntity le && le != ctx.player && le.isAlive()) {
			if (le != target) {
				target = le;
				lastHp = le.getHealth();
				deathAt = -1;
				resetAnim();
			}
			lastSeen = ctx.time;
		}
		if (target != null) {
			float hp = Math.max(0, target.getHealth());
			if (lastHp >= 0 && hp < lastHp - 0.01f) {
				float dmg = lastHp - hp;
				boolean kill = hp <= 0 || !target.isAlive();
				if (damageNumbers.on()) numbers.add(new float[]{dmg, ctx.time, (float) (Math.random() * 30 - 15)});
				CrosshairModule.hit(ctx, kill);
				ComboModule.hit(ctx, dmg);
				SessionStatsModule.dealt(dmg);
				if (kill) SessionStatsModule.kill();
				HudManager.get().combat(ctx);
				holdGhost(ctx);
				changed(ctx);
			}
			lastHp = hp;
			if ((!target.isAlive() || target.isRemoved()) && deathAt < 0) deathAt = ctx.time;
			boolean gone = deathAt >= 0 ? ctx.time - deathAt > 1.2f : ctx.time - lastSeen > linger.f();
			if (gone) target = null;
		}
		numbers.removeIf(n -> ctx.time - n[1] > 1.1f);
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		int ns = nameSpace();
		if (showName.on()) {
			String name;
			int col = Theme.get(Theme.Slot.TEXT);
			if (target != null) {
				name = target.getDisplayName().getString();
				if (hostileTint.on() && target instanceof Enemy) col = Theme.get(Theme.Slot.BAD);
				if (showDistance.on()) name += "  " + Draw.num(target.distanceTo(ctx.player)) + "м";
			} else {
				name = "Зомби";
				if (hostileTint.on()) col = Theme.get(Theme.Slot.BAD);
			}
			if (deathAt >= 0) name = "✖ " + name;
			Draw.text(g, name, frame.on() ? 3 : 0, 0, col);
		}
		g.pose().pushMatrix();
		g.pose().translate(0, ns);
		super.extractRenderState(g, ctx);
		g.pose().popMatrix();

		// цифры урона
		List<float[]> list = numbers;
		if (ctx.editing && numbers.isEmpty()) list = List.of(new float[]{6.5f, ctx.time - 0.3f, 10});
		for (float[] n : list) {
			float age = ctx.time - n[1];
			float k = age / 1.1f;
			if (k > 1) continue;
			float rise = 14 * (1 - (1 - k) * (1 - k));
			float sc = 1f + Math.min(1f, n[0] / 10f) * 0.6f;
			if (age < 0.12f) sc *= 1.4f - age / 0.12f * 0.4f;
			float a = k < 0.7f ? 1 : 1 - (k - 0.7f) / 0.3f;
			int col = Colors.mulAlpha(numberColor.c(), a);
			Draw.textScaled(g, "-" + Draw.num(n[0]), width(ctx) / 2f + n[2], ns - 2 - rise, sc, col, true);
		}
	}
}
