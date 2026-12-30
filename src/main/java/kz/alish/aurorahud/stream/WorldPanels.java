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
import net.minecraft.util.FormattedCharSequence;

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
		long born = System.currentTimeMillis(), touched = born, closing;
		final double phase = Math.random() * 6.28;
		// заполняется при отрисовке
		int w, h;
		double depth;
		/** Середина на экране и размер; seen — видна ли. */
		float sx, sy, k = 1;
		boolean seen;
		/** Насколько проявились ручка и кнопки (0…1). */
		float open;

		Panel(Questions.Question q, TwitchChat.Msg m) {
			question = q;
			msg = m;
			text = m.text();
		}

		public Vec3 pos() {
			return pos;
		}
	}

	private static final int BAR = 17, FOOT = 20;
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
		measure(p);
		// считаем в точках экрана: при широком обзоре углы и блоки обманывают
		double r = Math.toRadians(mc.player.getYRot()), fx = -Math.sin(r), fz = Math.cos(r), rx = -fz, rz = fx;
		double w = mc.getWindow().getGuiScaledWidth() / 2.0, h = mc.getWindow().getGuiScaledHeight() / 2.0, f = h / Math.tan(Math.toRadians(mc.options.fov().get() / 2.0));
		double k = scale(d), pw = p.w * k / 2, ph = p.h * k / 2;
		double start = Math.tan(Math.toRadians(settings.spot.e().yaw)) * f, maxX = Math.max(1, w - pw - 6), maxUp = Math.max(ph + 15, h - ph - 4);
		double low = Mth.clamp(ph + 14 + (settings.height.f() - 0.7) * f / d, -maxUp, maxUp), cost = 1e9;
		Vec3 best = null;
		for (double up = low; up <= maxUp; up += 8) for (double x = -maxX; x <= maxX; x += 8) {
			// ближе к середине — лучше; справа внизу чат, туда в последнюю очередь
			double off = x - Mth.clamp(start, -maxX, maxX), c = Math.abs(off) * (off > 0 ? 2.2 : 1) + (up - low);
			if (c >= cost) continue;
			for (Panel o : ALL) if (o != p && o.closing == 0 && o.target != null) {
				double ox = o.target.x - eye.x, oz = o.target.z - eye.z, z = ox * fx + oz * fz;
				if (z < 0.3) continue;
				double ok = scale(o.target.distanceTo(eye));
				double dx = (o.w * ok / 2 + pw + 5) - Math.abs((ox * rx + oz * rz) / z * f - x), dy = (o.h * ok / 2 + ph - 12) - Math.abs((o.target.y - eye.y) / z * f - up);
				if (dx > 0 && dy > 0) c += 1000 + dx * dy;   // места нет совсем — туда, где закрывает меньше всего
			}
			if (c >= cost) continue;
			cost = c;
			double z = d / Math.sqrt(1 + x * x / f / f);
			best = eye.add((fx + rx * x / f) * z, up / f * z, (fz + rz * x / f) * z);
		}
		p.target = best;
		if (p.pos == null) p.pos = best.add(0, -0.35, 0);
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
		heldDist = Mth.clamp(p.depth, 1, 30);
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
		double dx = (x < 0 ? p.w + x : x) - p.w / 2.0, dy = (y < 0 ? p.h + y : y) - p.h / 2.0;
		return proj.at(p.sx + dx * p.k - proj.w / 2.0, p.sy + dy * p.k - proj.h / 2.0, p.depth);
	}

	/** Сколько пар панелей закрывают друг друга (для проверок). */
	public static int overlaps() {
		int n = 0;
		for (Panel a : ALL) for (Panel b : ALL) if (a != b && a.seen && b.seen && Math.abs(a.sx - b.sx) < (a.w + b.w) / 2f * a.k && Math.abs(a.sy - b.sy) < ((a.h + b.h) / 2f - BAR - FOOT) * a.k) n++;
		return n / 2;
	}

	/** Панель, которую сейчас тащат (для проверок). */
	public static Panel held() {
		return held;
	}

	// ---- отрисовка ----

	private static Projector proj;

	/** Размер панели на расстоянии d. От угла обзора не зависит: текст всегда читается. */
	private static float scale(double d) {
		float k = (float) Mth.clamp(3.2 / Math.max(0.1, d), 0.7, 1.15);
		if (Math.abs(k - 1) < 0.12f) k = 1;   // ровно один к одному — буквы чёткие
		return k * settings.size.f();
	}

	/** Точка под прицелом в координатах панели (от её середины). */
	private static double[] local(Panel p) {
		return p.seen ? new double[]{(proj.w / 2.0 - p.sx) / p.k, (proj.h / 2.0 - p.sy) / p.k} : null;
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
				if (held != null) {
			// под прицелом остаётся та точка, за которую взяли
			held.target = pr.at(-heldX * scale(heldDist), -heldY * scale(heldDist), heldDist);
		}
		List<Panel> order = new ArrayList<>(ALL);
		order.removeIf(p -> p.pos == null || p.target == null);
		for (Panel p : order) {
			p.pos = p.pos.lerp(p.target, 1 - Math.exp(-dt * (p == held ? 26 : 9)));
			measure(p);
			put(p, pr, mc, now);
		}
		order.sort(Comparator.comparingDouble((Panel p) -> -p.depth));
		if (held == null) {
			hot = null;
			for (int i = order.size() - 1; i >= 0; i--) {   // ближняя панель закрывает дальнюю
				Panel p = order.get(i);
				double[] l = p.closing != 0 || p.depth > 20 || p.depth < 0.9 ? null : local(p);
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
		for (Panel p : order) if (p.seen) {
			double[] l = local(p);
			// ручка и кнопки видны, только когда смотришь на панель
			boolean aim = p == held || held == null && Math.abs(l[0]) < p.w / 2.0 + 4 && Math.abs(l[1]) < p.h / 2.0 + 4;
			p.open = Mth.clamp(p.open + (aim ? dt : -dt) * 7, 0, 1);
			draw(g, p, now, waiting);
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

	private static final int TEXT_W = 158;

	private static List<FormattedCharSequence> lines(Panel p) {
		return ChatText.lines(ChatText.comp(p.text, 0xFFFFFF), TEXT_W, 8);
	}

	private static List<FormattedCharSequence> answer(Panel p) {
		return p.question == null || p.question.answer == null ? List.of() : ChatText.lines(ChatText.comp(p.question.answer, 0xB6FFC8), TEXT_W - 8, 5);
	}

	private static void measure(Panel p) {
		int w = Math.max(hasAnswer(p) ? 128 : 96, Draw.font().width(ChatText.comp(p.msg.nick(), 0)) + 60);
		for (FormattedCharSequence l : lines(p)) w = Math.max(w, Draw.font().width(l) + 18);
		List<FormattedCharSequence> a = answer(p);
		for (FormattedCharSequence l : a) w = Math.max(w, Draw.font().width(l) + 26);
		p.w = Math.min(w, TEXT_W + 22);
		p.h = BAR + 21 + lines(p).size() * 10 + (a.isEmpty() ? 0 : a.size() * 10 + 7) + 5 + FOOT;
	}

	/** Место на экране. Панель всегда смотрит прямо на игрока, поэтому не перекашивается при повороте. */
	private static void put(Panel p, Projector pr, Minecraft mc, long now) {
		double lv = p == held ? 0 : settings.levitate.f();
		double[] m = pr.project(p.pos.x, p.pos.y + Math.sin(now / 1000.0 * 1.5 + p.phase) * 0.04 * lv, p.pos.z);
		p.depth = m[2];
		p.seen = m[2] > 0.4;
		// размер — по настоящему расстоянию, а не по глубине: у края экрана панель не растёт
		p.k = scale(p == held ? heldDist : p.pos.distanceTo(new Vec3(pr.camX, pr.camY, pr.camZ)));
		double gs = mc.getWindow().getGuiScale();
		p.sx = (float) m[0];
		p.sy = (float) m[1];
		// левый верхний угол — ровно на точку экрана, иначе буквы мутные
		p.sx += (float) (Math.round((p.sx - p.w / 2f * p.k) * gs) / gs - (p.sx - p.w / 2f * p.k));
		p.sy += (float) (Math.round((p.sy - p.h / 2f * p.k) * gs) / gs - (p.sy - p.h / 2f * p.k));
	}

	private static void draw(GuiGraphicsExtractor g, Panel p, long now, int waiting) {
		float in = Math.min(1f, (now - p.born) / 260f), out = p.closing == 0 ? 1f : Math.max(0f, 1f - (now - p.closing) / 200f);
		// подошёл вплотную — панель тает и не закрывает обзор
		float a = in * out * (p == held ? 1f : Mth.clamp((float) (p.depth - 0.7) / 0.7f, 0f, 1f));
		if (a < 0.03f) return;
		g.pose().pushMatrix();
		g.pose().translate(p.sx - p.w / 2f * p.k, p.sy - p.h / 2f * p.k + (1 - in) * 8);
		g.pose().scale(p.k, p.k);
		Draw.alpha = a;
		boolean gift = p.question == null, answered = !gift && p.question.answer != null, my = p == hot;
		int w = p.w, top = BAR, bot = p.h - FOOT, c = gift ? settings.giftColor.c() : answered ? 0xFF6DF08C : settings.questionColor.c();
		int bg = Math.round(settings.opacity.f() * 255);
		Shapes.glow(g, 4, top + 5, w - 4, bot + 1, 9, Colors.withAlpha(0x000000, 90));
		Draw.round(g, 0, top, w, bot, 7, Colors.withAlpha(0x17102A, bg));
		Draw.outline(g, 0, top, w, bot, 7, Colors.withAlpha(c, p == held ? 0xFF : Math.round(0x58 + 0x90 * p.open)));
		// кто пишет
		int y = top + 6;
		Draw.disc(g, 12, y + 4, 5, c);
		if (gift) Icons.center(g, "gift", 12, y + 4, 7, 0xFF17102A);
		else Draw.textCentered(g, "?", 12, y, 0xFF17102A);
		String side = !gift && waiting > 0 ? "ещё " + waiting : p.msg.src().label;
		float sw = Draw.width(side) * 0.75f;
		Draw.textScaled(g, side, w - 8 - sw, y + 1, 0.75f, !gift && waiting > 0 ? c : p.msg.src().color, false);
		ChatText.draw(g, ChatText.one(p.msg.nick(), p.msg.color(), w - 32 - Math.round(sw)), 21, y);
		y += 14;
		for (FormattedCharSequence l : lines(p)) {
			ChatText.draw(g, l, 9, y);
			y += 10;
		}
		List<FormattedCharSequence> ans = answer(p);
		if (!ans.isEmpty()) {
			y += 4;
			Draw.round(g, 9, y - 1, 11, y + ans.size() * 10 - 2, 1, 0xFF6DF08C);
			for (FormattedCharSequence l : ans) {
				ChatText.draw(g, l, 16, y);
				y += 10;
			}
		}
		if (p.open > 0.02f) {
			Draw.alpha = a * p.open;
			String grip = p == held ? "Отпусти — останется тут" : "Перетащить";
			button(g, 0, 0, Math.min(w, Draw.width(grip) + 24), grip, "move", my && hotAct == Act.MOVE, c);
			boolean two = hasAnswer(p);
			int mid = two ? w / 2 : w;
			button(g, 0, bot + 3, mid - (two ? 1 : 0), "Убрать", "close", my && hotAct == Act.REMOVE, 0xFFFF6B7A);
			if (two) button(g, mid + 2, bot + 3, w, answered ? "Изменить" : "Ответить", "lyrics", my && hotAct == Act.ANSWER, 0xFF6DF08C);
		}
		g.pose().popMatrix();
		Draw.alpha = 1f;
	}

	private static void button(GuiGraphicsExtractor g, int x1, int y, int x2, String t, String icon, boolean on, int c) {
		Draw.round(g, x1, y, x2, y + 15, 6, on ? c : 0xE62A2140);
		int tc = on ? 0xFF140C22 : 0xFFEDE6FA, tw = Draw.width(t) + 11, x = (x1 + x2 - tw) / 2;
		Icons.draw(g, icon, x, y + 3.5f, 8, tc);
		Draw.text(g, t, x + 11, y + 4, tc);
	}
}
