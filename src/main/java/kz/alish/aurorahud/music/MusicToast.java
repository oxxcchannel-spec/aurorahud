package kz.alish.aurorahud.music;

import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Shapes;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Крупная плашка с названием при смене трека. */
public final class MusicToast {
	private static final long LIFE = 4200;
	private static float shown;

	private MusicToast() {
	}

	public static void render(GuiGraphicsExtractor g, float dt) {
		Music.Track t = Music.track();
		boolean want = !MusicModule.shownOnHud() && Music.on() && Music.settings.toast.on() && t != null && Music.playing() && Music.trackAge() > 350 && Music.trackAge() < LIFE;
		shown = Anim.approach(shown, want ? 1 : 0, 7, dt);
		if (shown < 0.02f || t == null) return;
		int acc = Music.color();
		int tw = Math.min(190, Math.max((int) Math.ceil(Draw.boldWidth(t.title()) * 1.3f) + 2, Draw.width(t.artist())));
		int w = 46 + tw + 12, h = 40, x = (g.guiWidth() - w) / 2;
		int y = Math.round(-h + (h + 34) * Anim.easeOutBack(shown));
		Draw.alpha = Math.min(1, shown * 1.4f);
		Shapes.glow(g, x + 4, y + 4, x + w - 4, y + h - 4, 16, Colors.withAlpha(acc, 90));
		Draw.round(g, x, y, x + w, y + h, 10, Colors.withAlpha(Theme.get(Theme.Slot.PANEL), 0xD8));
		Draw.outline(g, x, y, x + w, y + h, 10, Colors.withAlpha(acc, 110));
		MusicModule.coverArt(g, x + 5, y + 5, 30, acc);
		String title = t.title();
		while (Draw.boldWidth(title) * 1.3f > tw && title.length() > 2) title = title.substring(0, title.length() - 2).stripTrailing() + "…";
		Draw.bold(g, title, x + 42, y + 8, 1.3f, 0xFFFFFFFF, false);
		Draw.text(g, Draw.fit(t.artist().isEmpty() ? t.appName() : t.artist(), tw), x + 42, y + 24, Colors.lerp(acc, 0xFFFFFFFF, 0.35f));
		Draw.alpha = 1f;
	}
}
