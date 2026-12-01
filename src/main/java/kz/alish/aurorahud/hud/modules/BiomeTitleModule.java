package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.EnumSetting;
import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.config.Labeled;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Красивая карточка с названием биома/измерения при входе — как названия локаций в souls-играх. */
public class BiomeTitleModule extends HudModule {
	public enum Look implements Labeled {
		CINEMATIC("Кинематографичный"), BANNER("Баннер на панели"), SIMPLE("Просто текст");
		private final String l;
		Look(String l) { this.l = l; }
		@Override public String label() { return l; }
	}

	final EnumSetting<Look> look = add(new EnumSetting<>("look", "Вид", Look.CINEMATIC));
	final FloatSetting duration = add(new FloatSetting("duration", "Длительность", 3.5f, 1f, 10f, 0.5f).suffix(" сек"));
	final FloatSetting textScale = add(new FloatSetting("text_scale", "Размер названия", 2f, 1f, 4f, 0.25f).suffix("×"));
	final IntSetting letterSpacing = add(new IntSetting("letter_spacing", "Разрядка букв", 1, 0, 6).suffix("px"));
	final BoolSetting onlyNew = add(new BoolSetting("only_new", "Только новые биомы", false)
			.hint("Показывать карточку только при первом посещении биома в этом мире."));
	final BoolSetting markNew = add(new BoolSetting("mark_new", "Подпись «впервые открыто»", true));
	final BoolSetting dimensions = add(new BoolSetting("dimensions", "Титулы измерений", true));
	final IntSetting stableTicks = add(new IntSetting("stable_ticks", "Защита от мигания на границе", 15, 0, 80).suffix(" тиков")
			.hint("Сколько тиков нужно пробыть в новом биоме, чтобы показать титул."));
	final ColorSetting titleColor = add(new ColorSetting("title_color", "Цвет названия", Theme.Slot.SATURATION));
	final ColorSetting subColor = add(new ColorSetting("sub_color", "Цвет подписи", Theme.Slot.TEXT_DIM));

	private String currentBiome, candidate, currentDim, worldId;
	private int candidateTicks;
	private boolean skipBiome;
	private String title, subtitle;
	private float shownAt = -99;
	private final Set<String> discovered = new HashSet<>();

	public BiomeTitleModule() {
		super("biome_title", "Титул биома", "Название биома или измерения крупным шрифтом при входе.",
				true, Anchor.CENTER, 0, -64);
	}

	@Override
	public int width(HudContext ctx) {
		return 260;
	}

	@Override
	public int height(HudContext ctx) {
		return Math.round(9 * textScale.f()) + 20;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return title != null && ctx.time - shownAt < duration.f();
	}

	@Override
	public void tick(Minecraft mc, HudContext ctx) {
		if (mc.level == null) return;
		String wid = worldId(mc);
		if (!wid.equals(worldId)) {
			worldId = wid;
			loadDiscovered();
			currentBiome = null;
			currentDim = null;
		}

		String dim = mc.level.dimension().identifier().toString();
		if (!dim.equals(currentDim)) {
			boolean first = currentDim == null;
			currentDim = dim;
			currentBiome = null;
			if (!first && dimensions.on()) {
				show(dimensionName(mc.level.dimension().identifier()), "Измерение", ctx);
				skipBiome = true;
			}
		}

		var key = mc.level.getBiome(ctx.player.blockPosition()).unwrapKey();
		if (key.isEmpty()) return;
		Identifier id = key.get().identifier();
		String b = id.toString();
		if (b.equals(currentBiome)) {
			candidate = null;
			return;
		}
		if (!b.equals(candidate)) {
			candidate = b;
			candidateTicks = 0;
		}
		if (++candidateTicks < stableTicks.i() && currentBiome != null) return;
		boolean firstLoad = currentBiome == null && ctx.time - shownAt > 1 && title == null;
		currentBiome = b;
		candidate = null;
		boolean isNew = discovered.add(dim + "|" + b);
		if (isNew) saveDiscovered();
		if (skipBiome) {
			skipBiome = false;
			return;
		}
		if (onlyNew.on() && !isNew) return;
		String name = Component.translatable("biome." + id.getNamespace() + "." + id.getPath()).getString();
		show(name, isNew && markNew.on() && !firstLoad ? "впервые открыто" : null, ctx);
	}

	private void show(String t, String sub, HudContext ctx) {
		title = t;
		subtitle = sub;
		shownAt = ctx.time;
		changed(ctx);
	}

	private static String dimensionName(Identifier id) {
		return switch (id.toString()) {
			case "minecraft:overworld" -> "Верхний мир";
			case "minecraft:the_nether" -> "Незер";
			case "minecraft:the_end" -> "Энд";
			default -> id.getPath().replace('_', ' ');
		};
	}

	@Override
	public void render(GuiGraphics g, HudContext ctx) {
		String t = title, sub = subtitle;
		float age = ctx.time - shownAt;
		float life = duration.f();
		if (ctx.editing && !isActive(ctx)) {
			t = "Вишнёвая роща";
			sub = "впервые открыто";
			age = life * 0.5f;
		}
		if (t == null) return;
		float in = Anim.easeOutCubic(age / 0.6f);
		float out = age > life - 0.8f ? Math.max(0, (life - age) / 0.8f) : 1f;
		float a = Math.min(in, out);
		float old = Draw.alpha;
		Draw.alpha = old * a;

		int w = width(ctx);
		float sc = textScale.f();
		int ls = letterSpacing.i();
		int textW = spacedWidth(t, ls);
		float cx = w / 2f;
		float ty = 4;

		if (look.is(Look.BANNER)) {
			int bw = Math.round(textW * sc) + 24;
			Draw.panel(g, Math.round(cx - bw / 2f), 0, Math.round(cx + bw / 2f), height(ctx));
		}

		// название с разрядкой
		g.pose().pushMatrix();
		g.pose().translate(cx - textW * sc / 2f, ty);
		g.pose().scale(sc, sc);
		int x = 0;
		for (int i = 0; i < t.length(); ) {
			int cp = t.codePointAt(i);
			String ch = new String(Character.toChars(cp));
			Draw.text(g, ch, x, 0, titleColor.c());
			x += Draw.width(ch) + ls;
			i += Character.charCount(cp);
		}
		g.pose().popMatrix();

		float lineY = ty + 9 * sc + 3;
		if (look.is(Look.CINEMATIC)) {
			// линии, расходящиеся от центра
			float span = (textW * sc / 2f + 30) * in;
			int lc = titleColor.c();
			Draw.gradientH(g, Math.round(cx - span), Math.round(lineY), Math.round(cx), Math.round(lineY) + 1, Colors.withAlpha(lc, 0), lc);
			Draw.gradientH(g, Math.round(cx), Math.round(lineY), Math.round(cx + span), Math.round(lineY) + 1, lc, Colors.withAlpha(lc, 0));
			Draw.rect(g, Math.round(cx) - 1, Math.round(lineY) - 1, Math.round(cx) + 2, Math.round(lineY) + 2, lc);
		}
		if (sub != null) {
			Draw.textScaled(g, sub, cx, lineY + 4, 0.85f, subColor.c(), true);
		}
		Draw.alpha = old;
	}

	private static int spacedWidth(String s, int ls) {
		int w = 0;
		for (int i = 0; i < s.length(); ) {
			int cp = s.codePointAt(i);
			w += Draw.width(new String(Character.toChars(cp))) + ls;
			i += Character.charCount(cp);
		}
		return Math.max(0, w - ls);
	}

	// ---- открытые биомы по мирам ----

	private static String worldId(Minecraft mc) {
		String raw;
		if (mc.getSingleplayerServer() != null) raw = "sp_" + mc.getSingleplayerServer().getWorldData().getLevelName();
		else if (mc.getCurrentServer() != null) raw = "mp_" + mc.getCurrentServer().ip;
		else raw = "unknown";
		return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
	}

	private Path file() {
		return HudManager.get().dataDir().resolve("discovered").resolve(worldId + ".txt");
	}

	private void loadDiscovered() {
		discovered.clear();
		try {
			Path f = file();
			if (Files.exists(f)) discovered.addAll(Files.readAllLines(f, StandardCharsets.UTF_8));
		} catch (Exception ignored) {
		}
	}

	private void saveDiscovered() {
		try {
			Path f = file();
			Files.createDirectories(f.getParent());
			Files.write(f, discovered, StandardCharsets.UTF_8);
		} catch (Exception ignored) {
		}
	}
}
