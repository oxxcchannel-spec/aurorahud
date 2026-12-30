package kz.alish.aurorahud.hud.modules;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.ColorSetting;
import kz.alish.aurorahud.config.IntSetting;
import kz.alish.aurorahud.hud.Anchor;
import kz.alish.aurorahud.hud.HudContext;
import kz.alish.aurorahud.hud.HudModule;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayDeque;
import java.util.Deque;

/** Нажатые клавиши WASD, пробел, мышь и CPS — для стримов и PvP. */
public class KeystrokesModule extends HudModule {
	final IntSetting key = add(new IntSetting("key", "Размер клавиши", 20, 12, 36).suffix("px"));
	final IntSetting gap = add(new IntSetting("gap", "Промежуток", 2, 0, 6).suffix("px"));
	final BoolSetting mouse = add(new BoolSetting("mouse", "Кнопки мыши", true));
	final BoolSetting cps = add(new BoolSetting("cps", "Клики в секунду (CPS)", true));
	final BoolSetting space = add(new BoolSetting("space", "Пробел", true));
	final BoolSetting shift = add(new BoolSetting("shift", "Shift (присед)", false));
	final ColorSetting pressed = add(new ColorSetting("pressed", "Цвет нажатой", Theme.Slot.ACCENT));
	final ColorSetting idleColor = add(new ColorSetting("idle", "Цвет отпущенной", Theme.Slot.PANEL));
	final BoolSetting realNames = add(new BoolSetting("real_names", "Показывать назначенные клавиши", false)
			.hint("Если управление перенастроено (например, ЦФЫВ), подписи возьмутся из настроек."));

	private final float[] glow = new float[8];
	private final Deque<Long> lClicks = new ArrayDeque<>(), rClicks = new ArrayDeque<>();
	private boolean lastL, lastR;

	public KeystrokesModule() {
		super("keystrokes", "Нажатия клавиш", "WASD, пробел, кнопки мыши и CPS на экране.",
				false, Anchor.BOTTOM_LEFT, 4, -4);
	}

	private int rows() {
		return 2 + (mouse.on() ? 1 : 0) + (space.on() || shift.on() ? 1 : 0);
	}

	@Override
	public int width(HudContext ctx) {
		return key.i() * 3 + gap.i() * 2;
	}

	@Override
	public int height(HudContext ctx) {
		int k = key.i(), small = Math.max(8, k / 2);
		int h = k * 2 + gap.i();
		if (mouse.on()) h += gap.i() + k;
		if (space.on() || shift.on()) h += gap.i() + small;
		return h;
	}

	private int cpsOf(Deque<Long> q) {
		long now = System.currentTimeMillis();
		while (!q.isEmpty() && now - q.peekFirst() > 1000) q.pollFirst();
		return q.size();
	}

	@Override
	public void render(GuiGraphicsExtractor g, HudContext ctx) {
		var o = ctx.mc.options;
		boolean l = o.keyAttack.isDown(), r = o.keyUse.isDown();
		if (l && !lastL) lClicks.add(System.currentTimeMillis());
		if (r && !lastR) rClicks.add(System.currentTimeMillis());
		lastL = l;
		lastR = r;

		int k = key.i(), gp = gap.i();
		KeyMapping[] keys = {o.keyUp, o.keyLeft, o.keyDown, o.keyRight};
		String[] names = {"W", "A", "S", "D"};
		int[][] pos = {{k + gp, 0}, {0, k + gp}, {k + gp, k + gp}, {2 * (k + gp), k + gp}};
		for (int i = 0; i < 4; i++) {
			String n = realNames.on() ? keys[i].getTranslatedKeyMessage().getString() : names[i];
			cell(g, ctx, i, pos[i][0], pos[i][1], k, k, n, null, keys[i].isDown());
		}
		int y = 2 * (k + gp);
		if (mouse.on()) {
			int half = (3 * k + gp) / 2;
			cell(g, ctx, 4, 0, y, half, k, "ЛКМ", cps.on() ? cpsOf(lClicks) + " CPS" : null, l);
			cell(g, ctx, 5, half + gp, y, 3 * k + 2 * gp - half - gp, k, "ПКМ", cps.on() ? cpsOf(rClicks) + " CPS" : null, r);
			y += k + gp;
		}
		int small = Math.max(8, k / 2);
		if (space.on() && shift.on()) {
			int half = (3 * k + gp) / 2;
			cell(g, ctx, 6, 0, y, half, small, "▬▬", null, o.keyJump.isDown());
			cell(g, ctx, 7, half + gp, y, 3 * k + 2 * gp - half - gp, small, "⇧", null, o.keyShift.isDown());
		} else if (space.on()) {
			cell(g, ctx, 6, 0, y, 3 * k + 2 * gp, small, "▬▬▬", null, o.keyJump.isDown());
		} else if (shift.on()) {
			cell(g, ctx, 7, 0, y, 3 * k + 2 * gp, small, "⇧ Shift", null, o.keyShift.isDown());
		}
	}

	private void cell(GuiGraphicsExtractor g, HudContext ctx, int i, int x, int y, int w, int h, String label, String sub, boolean down) {
		glow[i] = Anim.approach(glow[i], down ? 1f : 0f, 18f * ctx.animSpeed, ctx.dt);
		int bg = Colors.lerp(idleColor.c(), Colors.withAlpha(pressed.c(), 200), glow[i]);
		Draw.round(g, x, y, x + w, y + h, Draw.radius, bg);
		Draw.outline(g, x, y, x + w, y + h, Draw.radius, Colors.lerp(Theme.get(Theme.Slot.BORDER), pressed.c(), glow[i]));
		int tc = Colors.lerp(Theme.get(Theme.Slot.TEXT), 0xFF101010, glow[i] * 0.8f);
		if (sub != null && h >= 16) {
			Draw.textCentered(g, label, x + w / 2, y + h / 2 - 8, tc);
			Draw.textScaled(g, sub, x + w / 2f, y + h / 2f + 2, 0.65f, tc, true);
		} else {
			Draw.textCentered(g, label, x + w / 2, y + (h - 8) / 2 + 1, tc);
		}
	}
}
