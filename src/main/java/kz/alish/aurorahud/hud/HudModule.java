package kz.alish.aurorahud.hud;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Элемент HUD. Каждый модуль рисует себя в локальных координатах (0,0)…(width,height);
 * позицию, масштаб, прозрачность и видимость за него решает {@link HudManager}.
 */
public abstract class HudModule extends SettingsGroup {
	public final BoolSetting enabled;
	public final EnumSetting<Visibility> visibility;
	public final FloatSetting scale;
	public final FloatSetting opacity;
	public final EnumSetting<Anchor> anchor;
	public final IntSetting offX, offY;
	/** null, если модуль не заменяет ванильный элемент. */
	public BoolSetting hideVanilla;
	private Identifier[] replaces = new Identifier[0];

	// ---- состояние во время игры ----
	/** Текущая анимированная видимость 0..1. */
	public float shown;
	/** Экранные координаты левого верхнего угла (уже с масштабом). */
	public float screenX, screenY;
	/** Время (ctx.time) последнего значимого изменения — для режима «при изменениях». */
	public float lastChange = -999;

	protected HudModule(String id, String title, String description, boolean on, Anchor a, int x, int y) {
		super(id, title, description);
		enabled = add(new BoolSetting("enabled", "Включён", on));
		visibility = add(new EnumSetting<>("visibility", "Когда показывать", Visibility.ALWAYS)
				.hint("«В покое» — тускнеет, когда ничего не происходит. «При изменениях» — появляется, когда значение меняется."));
		scale = add(new FloatSetting("scale", "Масштаб", 1f, 0.5f, 3f, 0.05f).suffix("×"));
		opacity = add(new FloatSetting("opacity", "Непрозрачность", 1f, 0.05f, 1f, 0.05f).percent());
		anchor = add(new EnumSetting<>("anchor", "Привязка к экрану", a)
				.hint("Позиция считается от этой точки, поэтому раскладка не съезжает при смене размера окна."));
		offX = add(new IntSetting("x", "Сдвиг X", x, -2000, 2000).suffix("px"));
		offY = add(new IntSetting("y", "Сдвиг Y", y, -2000, 2000).suffix("px"));
	}

	/** Объявить, какие ванильные элементы заменяет модуль (добавляет переключатель). */
	protected void replaces(Identifier... ids) {
		this.replaces = ids;
		this.hideVanilla = add(new BoolSetting("hide_vanilla", "Скрывать ванильный элемент", true)
				.hint("Выключи, если хочешь видеть и ванильный вариант, и этот одновременно."));
	}

	public Identifier[] replacedVanilla() {
		return replaces;
	}

	/** Прятать ли конкретный ванильный элемент (по умолчанию — все объявленные). */
	public boolean suppressesVanilla(Identifier id) {
		return suppressesVanilla();
	}

	/** Нужно ли сейчас прятать ванильный аналог. */
	public boolean suppressesVanilla() {
		return hideVanilla != null && hideVanilla.on() && enabled.on() && HudManager.get().masterOn();
	}

	/** Ширина/высота без учёта масштаба. */
	public abstract int width(HudContext ctx);

	public abstract int height(HudContext ctx);

	/** Есть ли что показывать прямо сейчас (в редакторе показывается всегда). */
	public boolean isActive(HudContext ctx) {
		return true;
	}

	/** Рисовать в локальных координатах. В ctx.editing надо показывать правдоподобное превью. */
	public abstract void render(GuiGraphicsExtractor g, HudContext ctx);

	/** 20 раз в секунду. */
	public void tick(Minecraft mc, HudContext ctx) {
	}

	/** Можно ли таскать модуль мышью (экранные эффекты — нельзя). */
	public boolean positionable() {
		return true;
	}

	protected void changed(HudContext ctx) {
		lastChange = ctx.time;
		HudManager.get().activity(ctx);
	}

	/** Масштаб модуля с учётом общего масштаба HUD. */
	public float effScale() {
		return scale.f() * HudManager.get().general.globalScale.f();
	}

	public float scaledW(HudContext ctx) {
		return width(ctx) * effScale();
	}

	public float scaledH(HudContext ctx) {
		return height(ctx) * effScale();
	}

	/** Пересчитать screenX/screenY из якоря и сдвига. */
	public void layout(HudContext ctx) {
		float w = scaledW(ctx), h = scaledH(ctx);
		Anchor a = anchor.e();
		screenX = a.fx * ctx.screenW - a.fx * w + offX.i();
		screenY = a.fy * ctx.screenH - a.fy * h + offY.i();
	}

	/** Поставить модуль так, чтобы левый верхний угол оказался в (x, y); якорь подбирается сам. */
	public void moveTo(float x, float y, HudContext ctx) {
		float w = scaledW(ctx), h = scaledH(ctx);
		Anchor a = Anchor.nearest(x + w / 2, y + h / 2, ctx.screenW, ctx.screenH);
		anchor.set(a);
		offX.set(Math.round(x - a.fx * ctx.screenW + a.fx * w));
		offY.set(Math.round(y - a.fy * ctx.screenH + a.fy * h));
	}
}
