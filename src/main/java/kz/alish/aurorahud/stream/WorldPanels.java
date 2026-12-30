package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Icons;
import kz.alish.aurorahud.render.Shapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Парящие панели: стоят в мире на своём месте, их можно взять прицелом и перенести. */
public final class WorldPanels {
	private enum Act { MOVE, REMOVE, ANSWER }

	public static final class Panel {
		/** Вопрос или null, если это подарок. */
		public final Questions.Question question;
		TwitchChat.Msg msg;
		String text;
		Vec3 pos, target;
		float yaw;
		long born = System.currentTimeMillis(), touched = born, closing;
		final double phase = Math.random() * 6.28;
		// заполняется при отрисовке
		int w, h;
		double depth;
		Matrix3x2f back;

		Panel(Questions.Question q, TwitchChat.Msg m) {
			question = q;
			msg = m;
			text = m.text();
		}

		public Vec3 pos() {
			return pos;
		}
	}

	/** Блоков в одной точке панели. */
	private static final double UNIT = 0.0105;
	private static final int BAR = 15, FOOT = 20;
	public static PanelSettings settings;
	public static final List<Panel> ALL = new ArrayList<>();
	private static Object level;

	private static Panel hot, held;
	private static Act hotAct;
	private static long hotAt;
	private static double heldDist, heldX, heldY;
	/** Кнопка мыши, начатая на панели, до отпускания не ломает блоки. */
	private static boolean eaten;
	private static long lastFrame;

	private WorldPanels() {
	}

	// ---- появление ----

	static void gift(TwitchChat.Msg m) {
		if (!settings.gifts.on()) return;
		for (Panel p : ALL) if (p.question == null && p.closing == 0 && p.msg.user().equals(m.user())) {   // тот же зритель — обновляем его панель
			p.msg = m;
			p.text = m.text();
			p.touched = System.currentTimeMillis();
			return;
		}
		List<Panel> g = ALL.stream().filter(p -> p.question == null && p.closing == 0).toList();
		if (g.size() >= 3) close(g.getFirst());
		add(new Panel(null, m));
	}

	private static void add(Panel p) {
		ALL.add(p);
		place(Minecraft.getInstance(), p);
	}

	/** Поставить перед игроком на свободное место. */
	private static void place(Minecraft mc, Panel p) {
		if (mc.player == null) return;
		Vec3 eye = mc.player.getEyePosition();
		double d = settings.distance.f();
		float base = mc.player.getYRot() + settings.spot.e().yaw;
		Vec3 best = null;
		float bestYaw = base;
		measure(p);
		for (int n = 0; n < 21 * 12; n++) {   // от центра в стороны, не дальше края экрана; нет места — ряд выше
			int i = n % 21, row = n / 21;
			float yaw = base + (i % 2 == 0 ? -1 : 1) * ((i + 1) / 2) * 4;
			double r = Math.toRadians(yaw);
			Vec3 at = eye.add(-Math.sin(r) * d, settings.height.f() + row * 0.2 * settings.size.f(), Math.cos(r) * d);
			boolean free = true;
			for (Panel o : ALL) if (o != p && o.closing == 0 && o.target != null
					&& Math.hypot(o.target.x - at.x, o.target.z - at.z) < (o.w + p.w) / 2.0 * unit() + 0.12 && Math.abs(o.target.y - at.y) < (o.h + p.h) / 2.0 * unit() + 0.1) free = false;
			if (best == null || free) {
				best = at;
				bestYaw = yaw;
			}
			if (free) break;
		}
		p.target = best;
		if (p.pos == null) p.pos = best.add(0, -0.35, 0);
		p.yaw = bestYaw;
	}

	/** Позвать все панели к себе. */
	public static void recall(Minecraft mc) {
		base = null;
		for (Panel p : ALL) p.target = null;
		for (Panel p : ALL) place(mc, p);
	}

	/** Показать вопрос перед собой. */
	public static void show(Questions.Question q) {
		Minecraft mc = Minecraft.getInstance();
		Panel p = of(q);
		if (p == null) add(new Panel(q, q.msg));
		else {
			p.target = null;
			place(mc, p);
		}
	}

	public static Panel of(Questions.Question q) {
		for (Panel p : ALL) if (p.question == q && p.closing == 0) return p;
		return null;
	}

	private static void close(Panel p) {
		if (p.closing == 0) p.closing = System.currentTimeMillis();
		if (held == p) held = null;
	}

	private static void remove(Panel p) {
		if (p.question != null) Questions.remove(p.question);
		close(p);
	}

	/** Вопрос, на который смотришь, а если не смотришь ни на какой — ближайший к прицелу. */
	public static Questions.Question focus() {
		if (fresh() && hot.question != null) return hot.question;
		Projector pr = proj;
		Panel best = null;
		double bs = -2;
		for (Panel p : ALL) if (p.question != null && p.closing == 0 && p.pos != null && pr != null) {
			double s = p.pos.subtract(pr.camX, pr.camY, pr.camZ).normalize().dot(pr.look());
			if (s > bs) {
				bs = s;
				best = p;
			}
		}
		return best != null ? best.question : Questions.LIST.isEmpty() ? null : Questions.LIST.getFirst();
	}

	static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (mc.player == null || mc.level == null) {
			held = null;
			hot = null;
			level = null;
			return;
		}
		if (level != mc.level) {   // другой мир или измерение
			level = mc.level;
			base = null;
			for (Panel p : ALL) p.pos = null;
			recall(mc);
		}
		boolean on = TwitchChat.settings.chat.on();
		for (Panel p : ALL) {
			if (p.closing != 0) continue;
			boolean gone = !on || (p.question == null ? !settings.gifts.on() || now - p.touched > settings.giftSeconds.i() * 1000L && held != p : !settings.questions.on() || !Questions.LIST.contains(p.question));
			if (gone) close(p);
			else if (settings.leash.i() > 0 && held != p && p.target != null && p.target.distanceTo(mc.player.getEyePosition()) > settings.leash.i()) {
				p.target = null;
				p.pos = null;
				place(mc, p);
			}
		}
		ALL.removeIf(p -> p.closing != 0 && now - p.closing > 220);
		if (!on || !settings.questions.on()) return;
		if (settings.life.i() > 0) for (Panel p : List.copyOf(ALL)) if (p.question != null && p.closing == 0 && p.question.answer == null && held != p && now - p.born > settings.life.i() * 1000L) remove(p);
		int n = 0;
		for (Panel p : ALL) if (p.question != null && p.closing == 0) n++;
		for (Questions.Question q : Questions.LIST) {
			if (n >= settings.max.i()) break;
			if (of(q) != null) continue;
			add(new Panel(q, q.msg));
			n++;
		}
	}

	// ---- следование ----

	private static Vec3 base;
	private static float baseYaw;
	private static boolean catching;

	/** Летят ли панели сейчас за игроком. */
	public static boolean following(Minecraft mc) {
		var p = mc.player;
		return p != null && switch (settings.follow.e()) {
			case STAY -> false;
			case ALWAYS -> true;
			case AUTO -> p.isPassenger() || p.isFallFlying() || p.getAbilities().flying;
		};
	}

	/** Переключить режим клавишей. */
	static void nextFollow(Minecraft mc) {
		var v = PanelSettings.Follow.values();
		settings.follow.set(v[(settings.follow.e().ordinal() + 1) % v.length]);
		mc.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal("Панели: " + settings.follow.e().label().toLowerCase(java.util.Locale.ROOT)), false);
		kz.alish.aurorahud.hud.HudManager.get().save();
	}

	private static Vec3 spin(Vec3 v, Vec3 c, double cos, double sin) {
		double x = v.x - c.x, z = v.z - c.z;
		return new Vec3(c.x + x * cos - z * sin, v.y, c.z + x * sin + z * cos);
	}

	/** Сдвигаем панели вместе с игроком каждый кадр; отвернулся сильно — плавно доворачиваем их следом. */
	private static void follow(Minecraft mc, float dt) {
		if (!following(mc)) {
			base = null;
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 now = mc.player.getPosition(pt);
		float look = mc.player.getViewYRot(pt);
		if (base == null) {
			// панели остались сбоку, сзади или далеко — собираем их перед собой, остальных не трогаем
			Vec3 eye = mc.player.getEyePosition(pt);
			for (Panel p : ALL) if (p.target != null && p != held) {
				Vec3 to = p.target.subtract(eye);
				float side = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - look);
				if (Math.abs(side) > 50 || to.length() > settings.distance.f() + 4) {
					p.target = null;
					place(mc, p);
				}
			}
			catching = false;
			base = now;
			baseYaw = look;
			return;
		}
		Vec3 d = now.subtract(base);
		base = now;
		float turn = 0, off = Mth.wrapDegrees(look - baseYaw);
		// отвернулся сильно — панели едут следом, пока не встанут прямо перед глазами
		if (Math.abs(off) > 50) catching = true;
		if (Math.abs(off) < 3 || held != null) catching = false;
		if (catching) turn = off * (float) (1 - Math.exp(-dt * 5));
		baseYaw += turn;
		double cos = Math.cos(Math.toRadians(turn)), sin = Math.sin(Math.toRadians(turn));
		for (Panel p : ALL) {
			if (p.pos != null) p.pos = spin(p.pos.add(d), now, cos, sin);
			if (p.target != null) p.target = spin(p.target.add(d), now, cos, sin);
			p.yaw += turn;
		}
	}

	// ---- мышь ----

	private static boolean fresh() {
		return hot != null && hot.closing == 0 && System.currentTimeMillis() - hotAt < 250;
	}

	private static boolean down(Minecraft mc) {
		return mc.options.keyAttack.isDown() || mc.options.keyUse.isDown();
	}

	/** @return true — нажатие съела панель, удара и установки блока не будет. */
	public static boolean press(Minecraft mc, boolean click) {
		if (held != null || eaten && down(mc)) return true;
		if (!click || !fresh()) return false;
		eaten = true;
		switch (hotAct) {
			case MOVE -> grab(hot);
			case REMOVE -> {
				remove(hot);
				click(mc, 0.9f);
			}
			case ANSWER -> Questions.ask(mc, hot.question, null);
		}
		return true;
	}

	private static void click(Minecraft mc, float pitch) {
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.35f));
	}

	private static void grab(Panel p) {
		double[] l = local(p);
		if (l == null) return;
		held = p;
		heldX = l[0];
		heldY = l[1];
		double[] r = right(p.yaw);
		heldDist = Mth.clamp(new Vec3(p.pos.x + r[0] * heldX * unit() - proj.camX, p.pos.y - heldY * unit() - proj.camY, p.pos.z + r[1] * heldX * unit() - proj.camZ).length(), 1, 30);
		click(Minecraft.getInstance(), 1.3f);
	}

	/** @return true — колёсико двигает панель. */
	public static boolean scroll(double v) {
		if (held == null || v == 0) return false;
		heldDist = Mth.clamp(heldDist * (v > 0 ? 1.1 : 1 / 1.1), 1, 30);
		return true;
	}

	/** Точка панели под прицелом от левого верхнего угла (для проверок). */
	public static String under(Panel p) {
		double[] l = local(p);
		return l == null ? "нет" : String.format("%.0f %.0f из %d %d, прицел %s", l[0] + p.w / 2.0, l[1] + p.h / 2.0, p.w, p.h, hot == p ? hotAct : "мимо");
	}

	/** Место в мире у точки панели (x, y от левого верхнего угла); для проверок. */
	public static Vec3 point(Panel p, double x, double y) {
		double[] r = right(p.yaw);
		double dx = (x < 0 ? p.w + x : x) - p.w / 2.0, dy = (y < 0 ? p.h + y : y) - p.h / 2.0;
		return p.pos.add(r[0] * dx * unit(), -dy * unit(), r[1] * dx * unit());
	}

	/** Панель, которую сейчас тащат (для проверок). */
	public static Panel held() {
		return held;
	}

	// ---- отрисовка ----

	private static Projector proj;

	private static double unit() {
		return UNIT * settings.size.f();
	}

	private static double[] right(float yaw) {
		double r = Math.toRadians(yaw);
		return new double[]{-Math.cos(r), -Math.sin(r)};
	}

	/** Точка под прицелом в координатах панели (от её середины). */
	private static double[] local(Panel p) {
		if (p.back == null) return null;
		float cx = proj.w / 2f, cy = proj.h / 2f;
		Matrix3x2f b = p.back;
		return new double[]{b.m00 * cx + b.m10 * cy + b.m20, b.m01 * cx + b.m11 * cy + b.m21};
	}

	static void render(GuiGraphicsExtractor g, Projector pr, Minecraft mc) {
		proj = pr;
		long now = System.currentTimeMillis();
		float dt = Math.min(0.1f, (now - lastFrame) / 1000f);
		lastFrame = now;
		if (!down(mc) || mc.gui.screen() != null) {
			if (held != null) click(mc, 1.05f);
			held = null;
			eaten = false;
		}
		hot = held;
		hotAct = Act.MOVE;
		hotAt = now;
		if (!TwitchChat.settings.chat.on() || ALL.isEmpty() || level != mc.level) return;
		follow(mc, dt);
		Vec3 cam = new Vec3(pr.camX, pr.camY, pr.camZ), look = pr.look();
		if (held != null) {
			// лицом к игроку и точно под прицелом той точкой, за которую взяли
			held.yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
			double[] r = right(held.yaw);
			held.target = cam.add(look.scale(heldDist)).add(-r[0] * heldX * unit(), heldY * unit(), -r[1] * heldX * unit());
		}
		List<Panel> order = new ArrayList<>(ALL);
		order.removeIf(p -> p.pos == null || p.target == null);
		for (Panel p : order) {
			p.pos = p.pos.lerp(p.target, 1 - Math.exp(-dt * (p == held ? 26 : 9)));
			if (p != held && settings.turn.on()) {
				float want = (float) Math.toDegrees(Math.atan2(-(p.pos.x - cam.x), p.pos.z - cam.z));
				p.yaw += Mth.wrapDegrees(want - p.yaw) * (float) (1 - Math.exp(-dt * 7));
			}
			measure(p);
			matrix(p, pr, now);
		}
		order.sort(Comparator.comparingDouble((Panel p) -> -p.depth));
		if (held == null) {
			hot = null;
			for (int i = order.size() - 1; i >= 0; i--) {   // ближняя панель закрывает дальнюю
				Panel p = order.get(i);
				double[] l = p.closing != 0 || p.depth > 14 || p.depth < 0.9 ? null : local(p);
				if (l == null) continue;
				double x = l[0] + p.w / 2.0, y = l[1] + p.h / 2.0;
				if (x < -3 || y < -3 || x > p.w + 3 || y > p.h + 3) continue;
				Act a = y < BAR + 2 && x < p.w * 0.62 ? Act.MOVE : y > p.h - FOOT ? hasAnswer(p) && x > p.w / 2.0 ? Act.ANSWER : Act.REMOVE : null;
				if (a != null) {
					hot = p;
					hotAct = a;
				}
				break;
			}
		}
		int waiting = Questions.LIST.size() - (int) ALL.stream().filter(p -> p.question != null && p.closing == 0).count();
		boolean over = false;
		for (Panel p : order) if (p.back != null) {
			draw(g, p, now, waiting);
			double[] l = local(p);
			over |= p.closing == 0 && Math.abs(l[0]) < p.w / 2.0 && Math.abs(l[1]) < p.h / 2.0;
		}
		if (over && held == null) {   // панель закрывает прицел — рисуем его поверх
			Draw.disc(g, pr.w / 2f, pr.h / 2f, 2.6f, 0xC0140C22);
			Draw.disc(g, pr.w / 2f, pr.h / 2f, 1.6f, 0xFFFFFFFF);
		}
		Draw.alpha = 1f;
	}

	private static boolean hasAnswer(Panel p) {
		return p.question != null && settings.answerButton.on();
	}

	private static List<String> lines(Panel p) {
		return ChatBubbles.wrap(p.text, 180, 11);
	}

	private static List<String> answer(Panel p) {
		return p.question == null || p.question.answer == null ? List.of() : ChatBubbles.wrap(p.question.answer, 168, 6);
	}

	private static void measure(Panel p) {
		int w = Math.max(132, Draw.width(p.msg.nick()) + 34);
		for (String l : lines(p)) w = Math.max(w, Draw.width(l) + 18);
		List<String> a = answer(p);
		for (String l : a) w = Math.max(w, Draw.width(l) + 28);
		p.w = Math.min(w, 200);
		p.h = BAR + 17 + lines(p).size() * 10 + (a.isEmpty() ? 0 : a.size() * 10 + 8) + 5 + FOOT;
	}

	/** Плоскость панели на экране: наклон и размер — как у настоящей вещи в мире. */
	private static void matrix(Panel p, Projector pr, long now) {
		p.back = null;
		double t = now / 1000.0, lv = p == held ? 0 : settings.levitate.f();
		Vec3 c = p.pos.add(0, Math.sin(t * 1.5 + p.phase) * 0.045 * lv, 0);
		double[] r = right(p.yaw + (float) (Math.sin(t * 0.9 + p.phase) * 2.2 * lv));
		double sway = Math.sin(t * 1.1 + p.phase) * 0.012 * lv;
		double u = unit() * 40;
		double[] m = pr.project(c.x, c.y, c.z).clone();
		p.depth = m[2];
		if (m[2] < 0.4) return;
		double[] a = pr.project(c.x - r[0] * u, c.y - sway * u, c.z - r[1] * u).clone(), b = pr.project(c.x + r[0] * u, c.y + sway * u, c.z + r[1] * u).clone();
		double[] d = pr.project(c.x + r[0] * sway * u, c.y - u, c.z + r[1] * sway * u).clone(), e = pr.project(c.x - r[0] * sway * u, c.y + u, c.z - r[1] * sway * u).clone();
		if (Math.min(Math.min(a[2], b[2]), Math.min(d[2], e[2])) < 0.2) return;
		Matrix3x2f f = new Matrix3x2f((float) ((b[0] - a[0]) / 80), (float) ((b[1] - a[1]) / 80), (float) ((d[0] - e[0]) / 80), (float) ((d[1] - e[1]) / 80), (float) m[0], (float) m[1]);
		if (Math.abs(f.determinant()) < 1e-3) return;   // видна с ребра
		p.back = f.invert(new Matrix3x2f());
	}

	private static void draw(GuiGraphicsExtractor g, Panel p, long now, int waiting) {
		float in = Math.min(1f, (now - p.born) / 260f), out = p.closing == 0 ? 1f : Math.max(0f, 1f - (now - p.closing) / 200f);
		// подошёл вплотную — панель тает и не закрывает обзор
		float a = in * out * (p == held ? 1f : Mth.clamp((float) (p.depth - 0.7) / 0.7f, 0f, 1f));
		if (a < 0.03f) return;
		g.pose().pushMatrix();
		g.pose().mul(p.back.invert(new Matrix3x2f()));
		float k = 0.8f + 0.2f * a;
		g.pose().scale(k, k);
		g.pose().translate(-p.w / 2f, -p.h / 2f);
		Draw.alpha = a;
		boolean gift = p.question == null, answered = !gift && p.question.answer != null, my = p == hot;
		int w = p.w, h = p.h, c = gift ? settings.giftColor.c() : answered ? 0xFF6DF08C : settings.questionColor.c();
		int bg = Math.round(settings.opacity.f() * 255);
		Shapes.glow(g, 6, 8, w - 6, h - 4, 12, Colors.withAlpha(c, p == held ? 90 : 44));
		Draw.round(g, 0, 0, w, h, 8, Colors.withAlpha(0x140C22, bg));
		Draw.outline(g, 0, 0, w, h, 8, Colors.withAlpha(c, p == held ? 0xFF : 0xC0));
		// ручка
		boolean mv = my && hotAct == Act.MOVE;
		String grip = p == held ? "Отпусти — останется тут" : "Перетащить";
		int gw = Math.round(Draw.width(grip) * 0.8f) + 21;
		Draw.round(g, 4, 3, 4 + gw, BAR + 1, 6, mv ? Colors.withAlpha(c, 0xFF) : 0x26FFFFFF);
		int gc = mv ? 0xFF140C22 : 0xFFD9D0EA;
		Icons.draw(g, "move", 8, 5, 9, gc);
		Draw.textScaled(g, grip, 20, 6, 0.8f, gc, false);
		if (p != held) {
			String side = !gift && waiting > 0 ? "ещё " + waiting : p.msg.src().label;
			Draw.textScaled(g, side, w - 7 - Draw.width(side) * 0.75f, 6, 0.75f, 0xFF9C90B4, false);
		}
		int y = BAR + 5;
		if (gift) Icons.draw(g, "gift", 7, y - 1, 10, c);
		else {
			Draw.disc(g, 12, y + 4, 4.5f, c);
			Draw.textCentered(g, "?", 12, y, 0xFF140C22);
		}
		Draw.text(g, Draw.fit(p.msg.nick(), w - 30), 21, y, p.msg.color());
		y += 13;
		for (String l : lines(p)) {
			Draw.text(g, l, 9, y, 0xFFFFFFFF);
			y += 10;
		}
		List<String> ans = answer(p);
		if (!ans.isEmpty()) {
			Draw.rect(g, 9, y + 2, w - 9, y + 3, 0x30FFFFFF);
			y += 6;
			Draw.round(g, 9, y, 11, y + ans.size() * 10 - 1, 1, 0xFF6DF08C);
			for (String l : ans) {
				Draw.text(g, l, 17, y, 0xFFB6FFC8);
				y += 10;
			}
		}
		boolean two = hasAnswer(p);
		int mid = two ? w / 2 : w - 5;
		button(g, 6, h - FOOT, mid - (two ? 2 : 1), "Убрать", "close", my && hotAct == Act.REMOVE, 0xFFFF6B7A);
		if (two) button(g, mid + 2, h - FOOT, w - 6, answered ? "Изменить" : "Ответить", "lyrics", my && hotAct == Act.ANSWER, 0xFF6DF08C);
		g.pose().popMatrix();
		Draw.alpha = 1f;
	}

	private static void button(GuiGraphicsExtractor g, int x1, int y, int x2, String t, String icon, boolean on, int c) {
		Draw.round(g, x1, y, x2, y + 15, 6, on ? c : 0x22FFFFFF);
		int tc = on ? 0xFF140C22 : 0xFFEDE6FA, tw = Draw.width(t) + 11, x = (x1 + x2 - tw) / 2;
		Icons.draw(g, icon, x, y + 3.5f, 8, tc);
		Draw.text(g, t, x + 11, y + 4, tc);
	}
}
