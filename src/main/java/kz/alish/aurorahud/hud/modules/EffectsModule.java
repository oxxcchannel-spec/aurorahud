package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EffectsModule extends HudModule {
	public enum Layout implements Labeled {
		ROW("В ряд"), COLUMN("Столбиком с названиями"), GRID("Сеткой");
		private final String l;
		Layout(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Look implements Labeled {
		RING("Кольцо-таймер"), BAR("Полоска-таймер"), PLAIN("Только иконка");
		private final String l;
		Look(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	public enum Sort implements Labeled {
		DURATION("По времени"), TYPE("Сначала полезные"), NONE("Как в игре");
		private final String l;
		Sort(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Layout> layout = add(new EnumSetting<>("layout", "Расположение", Layout.ROW));
	final EnumSetting<Look> look = add(new EnumSetting<>("look", "Вид", Look.RING));
	final IntSetting size = add(new IntSetting("size", "Размер", 20, 12, 40).suffix("px"));
	final IntSetting spacing = add(new IntSetting("spacing", "Промежуток", 3, 0, 12).suffix("px"));
	final IntSetting perRow = add(new IntSetting("per_row", "В строке (сетка)", 4, 1, 12));
	final BoolSetting time = add(new BoolSetting("time", "Оставшееся время", true));
	final BoolSetting level = add(new BoolSetting("level", "Уровень эффекта", true));
	final BoolSetting background = add(new BoolSetting("background", "Фон под иконкой", true));
	final IntSetting blinkBelow = add(new IntSetting("blink_below", "Мигать, если осталось меньше", 10, 0, 60).suffix(" сек"));
	final BoolSetting hideAmbient = add(new BoolSetting("hide_ambient", "Скрывать эффекты маяка", false));
	final EnumSetting<Sort> sort = add(new EnumSetting<>("sort", "Сортировка", Sort.DURATION));
	final ColorSetting goodColor = add(new ColorSetting("good_color", "Цвет полезных", Theme.Slot.GOOD));
	final ColorSetting badColor = add(new ColorSetting("bad_color", "Цвет вредных", Theme.Slot.BAD));
	final BoolSetting effectColor = add(new BoolSetting("effect_color", "Цвет самого эффекта вместо этих", false));

	private final Map<Holder<MobEffect>, Integer> maxDur = new HashMap<>();
	private int lastCount;

	public EffectsModule() {
		super("effects", "Эффекты", "Активные эффекты с таймерами-кольцами, мигание перед концом.",
				true, Anchor.TOP_RIGHT, -4, 4);
		replaces(VanillaHudElements.STATUS_EFFECTS);
		perRow.showIf(() -> layout.is(Layout.GRID));
		goodColor.showIf(() -> !effectColor.on());
		badColor.showIf(() -> !effectColor.on());
	}

	private List<MobEffectInstance> list(HudContext ctx) {
		List<MobEffectInstance> l = new ArrayList<>();
		for (MobEffectInstance e : ctx.player.getActiveEffects()) {
			if (!e.showIcon()) continue;
			if (hideAmbient.on() && e.isAmbient()) continue;
			l.add(e);
		}
		if (l.isEmpty() && ctx.editing) {
			l.add(new MobEffectInstance(MobEffects.SPEED, 1800, 1));
			l.add(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
			l.add(new MobEffectInstance(MobEffects.POISON, 300, 0));
		}
		switch (sort.e()) {
			case DURATION -> l.sort(Comparator.comparingInt(e -> e.isInfiniteDuration() ? Integer.MAX_VALUE : e.getDuration()));
			case TYPE -> l.sort(Comparator.comparingInt(e -> e.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL ? 0 : 1));
			default -> {
			}
		}
		return l;
	}

	private int cellW() {
		return layout.is(Layout.COLUMN) ? size.i() + 4 + 90 : size.i();
	}

	private int cellH() {
		return size.i() + (time.on() && !layout.is(Layout.COLUMN) ? 9 : 0);
	}

	private int[] grid(int n) {
		n = Math.max(1, n);
		return switch (layout.e()) {
			case ROW -> new int[]{n, 1};
			case COLUMN -> new int[]{1, n};
			case GRID -> new int[]{Math.min(n, perRow.i()), (n + perRow.i() - 1) / perRow.i()};
		};
	}

	@Override
	public int width(HudContext ctx) {
		int[] gr = grid(list(ctx).size());
		return gr[0] * cellW() + (gr[0] - 1) * spacing.i();
	}

	@Override
	public int height(HudContext ctx) {
		int[] gr = grid(list(ctx).size());
		return gr[1] * cellH() + (gr[1] - 1) * spacing.i();
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return !list(ctx).isEmpty();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		int n = 0;
		for (MobEffectInstance e : ctx.player.getActiveEffects()) {
			n++;
			Integer m = maxDur.get(e.getEffect());
			if (m == null || e.getDuration() > m) maxDur.put(e.getEffect(), e.getDuration());
		}
		maxDur.keySet().removeIf(h -> !ctx.player.hasEffect(h));
		if (n != lastCount) changed(ctx);
		lastCount = n;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		List<MobEffectInstance> l = list(ctx);
		int[] gr = grid(l.size());
		boolean rightAligned = anchor.e().fx > 0.6f; // у правого края заполняем справа налево
		for (int i = 0; i < l.size(); i++) {
			int col = i % gr[0], row = i / gr[0];
			if (rightAligned && !layout.is(Layout.COLUMN)) col = gr[0] - 1 - col;
			int x = col * (cellW() + spacing.i());
			int y = row * (cellH() + spacing.i());
			drawEffect(g, ctx, l.get(i), x, y);
		}
	}

	private void drawEffect(GuiGraphicsExtractor g, HudContext ctx, MobEffectInstance e, int x, int y) {
		Holder<MobEffect> h = e.getEffect();
		boolean good = h.value().getCategory() != MobEffectCategory.HARMFUL;
		int accent = effectColor.on() ? (0xFF000000 | h.value().getColor()) : (good ? goodColor.c() : badColor.c());
		int s = size.i();
		int max = Math.max(1, maxDur.getOrDefault(h, Math.max(e.getDuration(), 1)));
		float frac = e.isInfiniteDuration() ? 1f : Math.min(1f, e.getDuration() / (float) max);

		float oldAlpha = Draw.alpha;
		if (!e.isInfiniteDuration() && blinkBelow.i() > 0 && e.getDuration() < blinkBelow.i() * 20) {
			float speed = e.getDuration() < 60 ? 8 : 4;
			Draw.alpha = oldAlpha * (0.45f + 0.55f * (0.5f + 0.5f * (float) Math.cos(ctx.time * speed)));
		}

		if (background.on()) {
			if (look.is(Look.RING)) Draw.disc(g, x + s / 2f, y + s / 2f, s / 2f, Theme.get(Theme.Slot.PANEL));
			else Draw.panel(g, x, y, x + s, y + s);
		}
		switch (look.e()) {
			case RING -> {
				Draw.ring(g, x + s / 2f, y + s / 2f, s / 2f, 1.5f, 0, 1, Colors.mulAlpha(accent, 0.25f));
				Draw.ring(g, x + s / 2f, y + s / 2f, s / 2f, 1.5f, 0, frac, accent);
			}
			case BAR -> {
				Draw.rect(g, x + 1, y + s - 2, x + s - 1, y + s - 1, 0x66000000);
				Draw.rect(g, x + 1, y + s - 2, x + 1 + Math.round((s - 2) * frac), y + s - 1, accent);
			}
			default -> {
			}
		}

		int is = Math.max(8, s - 6);
		Identifier spr = sprite(h);
		if (spr != null) Draw.sprite(g, spr, x + (s - is) / 2, y + (s - is) / 2, is, is);

		if (level.on() && e.getAmplifier() > 0) {
			String lv = roman(e.getAmplifier() + 1);
			g.pose().pushMatrix();
			g.pose().translate(x + s - 1, y + s - 6);
			g.pose().scale(0.6f, 0.6f);
			Draw.textRight(g, lv, 0, 0, Theme.get(Theme.Slot.TEXT));
			g.pose().popMatrix();
		}

		String t = e.isInfiniteDuration() ? "∞" : Draw.time(e.getDuration());
		if (layout.is(Layout.COLUMN)) {
			String name = h.value().getDisplayName().getString();
			if (level.on() && e.getAmplifier() > 0) name += " " + roman(e.getAmplifier() + 1);
			Draw.text(g, name, x + s + 4, y + (s - 17) / 2 + 1, accent);
			if (time.on()) Draw.text(g, t, x + s + 4, y + (s - 17) / 2 + 10, Theme.get(Theme.Slot.TEXT_DIM));
		} else if (time.on()) {
			g.pose().pushMatrix();
			g.pose().translate(x + s / 2f, y + s + 1);
			g.pose().scale(0.75f, 0.75f);
			Draw.textCentered(g, t, 0, 0, Theme.get(Theme.Slot.TEXT));
			g.pose().popMatrix();
		}
		Draw.alpha = oldAlpha;
	}

	private static Identifier sprite(Holder<MobEffect> h) {
		return h.unwrapKey().map(k -> k.identifier().withPrefix("mob_effect/")).orElse(null);
	}

	static String roman(int n) {
		String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
		return n >= 0 && n < r.length ? r[n] : Integer.toString(n);
	}
}
