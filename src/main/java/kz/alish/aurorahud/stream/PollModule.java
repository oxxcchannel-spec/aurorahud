package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.config.FloatSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;

/** Идущий опрос в углу экрана: видно, как голосуют, не открывая окно. */
public class PollModule extends HudModule {
	private static final Polls.View DEMO = new Polls.View("Во что играем дальше?", List.of("Выживание", "PvP", "Бедварс"), new int[]{12, 7, 4}, 42, false, true);
	private final IntSetting wide = add(new IntSetting("width", "Ширина", 130, 90, 260).suffix("px"));
	private final FloatSetting back = add(new FloatSetting("back", "Плотность фона", 0.6f, 0f, 1f, 0.05f).percent());

	public PollModule() {
		super("stream_poll", "Опрос на экране", "Идущий опрос: вопрос, голоса и время. Запустить опрос — клавиша Б (запятая).", true, Anchor.CENTER_LEFT, 4, 0);
	}

	private Polls.View view(HudContext ctx) {
		Polls.View v = Polls.view();
		return v == null && ctx.editing ? DEMO : v;
	}

	@Override
	public boolean isActive(HudContext ctx) {
		return view(ctx) != null;
	}

	@Override
	public int width(HudContext ctx) {
		return wide.i();
	}

	@Override
	public int height(HudContext ctx) {
		Polls.View v = view(ctx);
		return 18 + (v == null ? 3 : v.o().size()) * 18;
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		Polls.View v = view(ctx);
		if (v == null) return;
		int w = width(ctx);
		if (back.f() > 0.01f) Draw.round(g, 0, 0, w, height(ctx), 6, Colors.withAlpha(0x120A1E, Math.round(back.f() * 255)));
		String t = v.end() ? "Итог" : PollScreen.time(v.left());
		int tw = Draw.width(t);
		Draw.text(g, t, w - 5 - tw, 5, !v.end() && v.left() <= 10 ? 0xFFFF6B6B : 0xFFFFD98A);
		Draw.text(g, Draw.fit(v.q(), w - tw - 16), 6, 5, 0xFFFFFFFF);
		PollScreen.bars(g, v, 4, 17, w - 8, 14, null);
	}
}
