package kz.alish.aurorahud.stream;

import com.mojang.blaze3d.vertex.VertexConsumer;
import kz.alish.aurorahud.map.Projector;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.WorldDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Таблички в мире: настоящие плоскости, стоят и смотрят туда, где их поставили. Можно взять прицелом и перенести. */
public final class WorldPanels {
	private enum Act { MOVE, REMOVE, ANSWER }

	public static final class Panel {
		/** Вопрос или null, если это подарок. */
		public final Questions.Question question;
		TwitchChat.Msg msg;
		String text;
		/** Середина таблички, куда повёрнута и сколько блоков в одной её точке. */
		Vec3 pos;
		float yaw;
		double u = 0.02;
		long born = System.currentTimeMillis(), touched = born, closing;
		int w, h;
		/** Расстояние от камеры. */
		double depth;
		/** Насколько проявились ручка и кнопки (0…1). */
		float open;

		Panel(Questions.Question q, TwitchChat.Msg m) {
			question = q;
			msg = m;
			text = m.text();
		}

		public float yaw() {
			return yaw;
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
	private static float heldYaw;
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

	/** Поставить перед игроком на свободное место. Дальше табличка сама не двигается. */
	private static void place(Minecraft mc, Panel p) {
		if (mc.player == null) return;
		Vec3 eye = mc.player.getEyePosition();
		double d = settings.distance.f();
		measure(p);
		// считаем в точках экрана: при широком обзоре углы и блоки обманывают
		float yaw = mc.player.getYRot();
		Vec3 fwd = Vec3.directionFromRotation(0, yaw), rt = right(yaw);
		double w = mc.getWindow().getGuiScaledWidth() / 2.0, h = mc.getWindow().getGuiScaledHeight() / 2.0, f = h / Math.tan(Math.toRadians(mc.options.fov().get() / 2.0));
		double k = settings.size.f(), pw = p.w * k / 2, ph = p.h * k / 2;
		double start = Math.tan(Math.toRadians(settings.spot.e().yaw)) * f, maxX = Math.max(1, w - pw - 6), maxUp = Math.max(ph + 15, h - ph - 4);
		double low = Mth.clamp(ph + 14 + (settings.height.f() - 0.7) * f / d, -maxUp, maxUp), cost = 1e9, bx = 0, by = low;
		for (double up = low; up <= maxUp; up += 8) for (double x = -maxX; x <= maxX; x += 8) {
			// ближе к середине — лучше; справа внизу чат, туда в последнюю очередь
			double off = x - Mth.clamp(start, -maxX, maxX), c = Math.abs(off) * (off > 0 ? 2.2 : 1) + (up - low);
			if (c >= cost) continue;
			for (Panel o : ALL) if (o != p && o.closing == 0 && o.pos != null) {
				Vec3 to = o.pos.subtract(eye);
				double z = to.dot(fwd);
				if (z < 0.3) continue;
				double ok = o.u * f / z;
				double dx = (o.w * ok / 2 + pw + 5) - Math.abs(to.dot(rt) / z * f - x), dy = (o.h * ok / 2 + ph - 12) - Math.abs(to.y / z * f - up);
				if (dx > 0 && dy > 0) c += 1000 + dx * dy;   // места нет совсем — туда, где закрывает меньше всего
			}
			if (c >= cost) continue;
			cost = c;
			bx = x;
			by = up;
		}
		Vec3 to = fwd.add(rt.scale(bx / f)).add(0, by / f, 0);
		// рядом стена — ставим ближе, чтобы табличка не ушла в блоки; на вид размер тот же
		double t = 1;
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			Vec3 end = eye.add(to.add(rt.scale(i * pw / f)).add(0, j * ph / f, 0).scale(d + 0.2));
			var hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
			if (hit.getType() != HitResult.Type.MISS) t = Math.min(t, Math.max(0.35, eye.distanceTo(hit.getLocation()) / eye.distanceTo(end) - 0.04));
		}
		p.pos = eye.add(to.scale(d * t));
		p.yaw = yaw;
		p.u = k * d * t / f;
	}

	/** Позвать таблички к себе: сколько помещается, остальные вернутся в очередь. */
	public static void recall(Minecraft mc) {
		base = null;
		List<Panel> l = ALL.stream().filter(p -> p.closing == 0).toList();
		for (Panel p : l) p.pos = null;
		int n = 0;
		for (Panel p : l) {
			if (p.question != null && ++n > settings.max.i()) ALL.remove(p);
			else place(mc, p);
		}
	}

	/** Показать вопрос перед собой. */
	public static void show(Questions.Question q) {
		Minecraft mc = Minecraft.getInstance();
		Panel p = of(q);
		if (p == null) add(new Panel(q, q.msg));
		else {
			p.pos = null;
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
		for (Panel p : ALL) if (p.question != null && p.closing == 0 && p.pos != null) {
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
			else if (settings.leash.i() > 0 && held != p && p.pos != null && p.pos.distanceTo(mc.player.getEyePosition()) > settings.leash.i()) {
				p.pos = null;
				place(mc, p);
			}
		}
		ALL.removeIf(p -> p.closing != 0 && now - p.closing > 220);
		if (!on || !settings.questions.on()) return;
		if (settings.life.i() > 0) for (Panel p : List.copyOf(ALL)) if (p.question != null && p.closing == 0 && p.question.answer == null && held != p && now - p.born > settings.life.i() * 1000L) remove(p);
		int n = 0;
		for (Panel p : ALL) if (p.question != null && p.closing == 0 && (p.pos == null || p.pos.distanceTo(mc.player.getEyePosition()) < 24)) n++;   // оставленные далеко не мешают новым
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
			for (Panel p : ALL) if (p.pos != null && p != held) {
				Vec3 to = p.pos.subtract(eye);
				float side = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - look);
				if (Math.abs(side) > 50 || to.length() > settings.distance.f() + 4) {
					p.pos = null;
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
			if (p == held || p.pos == null) continue;
			p.pos = spin(p.pos.add(d), now, cos, sin);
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
		heldDist = Mth.clamp(l[2], 1, 30);
		heldYaw = Mth.wrapDegrees(p.yaw - yaw(proj.look()));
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
		return p.pos.add(side(p).scale(dx * p.u)).add(0, -dy * p.u, 0);
	}

	/** Сколько пар панелей закрывают друг друга (для проверок). */
	public static int overlaps() {
		int n = 0;
		for (Panel a : ALL) for (Panel b : ALL) if (a != b && a.pos != null && b.pos != null) {
			double[] m = proj.project(a.pos.x, a.pos.y, a.pos.z), o = proj.project(b.pos.x, b.pos.y, b.pos.z);
			double k = a.u * proj.focal() / m[2], q = b.u * proj.focal() / o[2];
			if (Math.abs(m[0] - o[0]) < (a.w * k + b.w * q) / 2 && Math.abs(m[1] - o[1]) < ((a.h - BAR - FOOT) * k + (b.h - BAR - FOOT) * q) / 2) n++;
		}
		return n / 2;
	}

	/** Панель, которую сейчас тащат (для проверок). */
	public static Panel held() {
		return held;
	}

	// ---- отрисовка ----

	private static final Projector proj = new Projector();

	private static Vec3 cam() {
		return new Vec3(proj.camX, proj.camY, proj.camZ);
	}

	private static float yaw(Vec3 look) {
		return (float) Math.toDegrees(Math.atan2(-look.x, look.z));
	}

	private static Vec3 right(float yaw) {
		double r = Math.toRadians(yaw);
		return new Vec3(-Math.cos(r), 0, -Math.sin(r));
	}

	/** Лицевая сторона — откуда смотрит игрок: сзади надпись тоже читается, а не зеркалится. */
	private static boolean back(Panel p) {
		return cam().subtract(p.pos).dot(Vec3.directionFromRotation(0, p.yaw)) > 0;
	}

	private static Vec3 side(Panel p) {
		return right(back(p) ? p.yaw + 180 : p.yaw);
	}

	/** Куда на табличке попадает прицел: x, y от середины и расстояние; null — мимо плоскости. */
	private static double[] local(Panel p) {
		if (p.pos == null) return null;
		Vec3 look = proj.look(), n = Vec3.directionFromRotation(0, p.yaw), to = p.pos.subtract(cam());
		double c = look.dot(n);
		if (Math.abs(c) < 0.02) return null;
		double t = to.dot(n) / c;
		if (t < 0.05) return null;
		Vec3 q = look.scale(t).subtract(to);
		return new double[]{q.dot(side(p)) / p.u, -q.y / p.u, t};
	}

	public static void renderWorld(WorldDraw ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (settings == null || mc.player == null || mc.level == null) return;
		proj.setup(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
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
		if (!TwitchChat.settings.chat.on() || ALL.isEmpty() || level != mc.level || mc.gui.hud.isHidden()) return;
		follow(mc, dt);
		if (held != null) {   // несём в руках: поворачивается вместе со мной, отпустил — застыла
			Vec3 look = proj.look();
			held.yaw = yaw(look) + heldYaw;
			held.pos = cam().add(look.scale(heldDist));
			held.pos = held.pos.subtract(side(held).scale(heldX * held.u)).add(0, heldY * held.u, 0);
		}
		List<Panel> order = new ArrayList<>(ALL);
		order.removeIf(p -> p.pos == null);
		for (Panel p : order) {
			measure(p);
			p.depth = p.pos.distanceTo(cam());
		}
		order.sort(Comparator.comparingDouble((Panel p) -> -p.depth));
		Panel aim = held;
		if (held == null) {
			hot = null;
			for (int i = order.size() - 1; i >= 0; i--) {   // ближняя табличка закрывает дальнюю
				Panel p = order.get(i);
				double[] l = p.closing != 0 ? null : local(p);
				if (l == null || l[2] > 20) continue;
				double x = l[0] + p.w / 2.0, y = l[1] + p.h / 2.0;
				if (x < -3 || y < -3 || x > p.w + 3 || y > p.h + 3) continue;
				Vec3 end = cam().add(proj.look().scale(l[2] - 0.05));
				if (mc.level.clip(new ClipContext(cam(), end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS) continue;   // за блоком
				aim = p;
				Act a = y < BAR + 2 && x < p.w * 0.62 ? Act.MOVE : y > p.h - FOOT ? hasAnswer(p) && x > p.w / 2.0 ? Act.ANSWER : Act.REMOVE : null;
				if (a != null) {
					hot = p;
					hotAct = a;
				}
				break;
			}
		}
		int waiting = Questions.LIST.size() - (int) ALL.stream().filter(p -> p.question != null && p.closing == 0).count(), layer = 1;
		for (Panel p : order) {
			// ручка и кнопки видны, только когда смотришь на табличку
			p.open = Mth.clamp(p.open + (p == aim ? dt : -dt) * 7, 0, 1);
			new Sheet(ctx, p, layer).draw(now, Math.max(0, waiting));
			layer += 5;
		}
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

	/** Рисование на плоскости таблички: x вправо, y вниз от левого верхнего угла. */
	private static final class Sheet {
		private final WorldDraw ctx;
		private final Panel p;
		private final int layer;
		private final Vec3 r, n, o;
		private final double lift;
		private float alpha = 1;

		Sheet(WorldDraw ctx, Panel p, int layer) {
			this.ctx = ctx;
			this.p = p;
			this.layer = layer;
			r = side(p);
			n = new Vec3(-r.z, 0, r.x);
			o = p.pos.subtract(cam()).subtract(r.scale(p.w / 2.0 * p.u)).add(0, p.h / 2.0 * p.u, 0);
			lift = 0.0012 * Math.max(1, p.depth);   // слои чуть ближе друг друга, чтобы не мерцали
		}

		private void dot(double x, double y, int z, int c) {
			// каждый слой рисуется отдельно: внутри одного игра сама переставляет куски
			VertexConsumer v = ctx.getBuffer(RenderTypes.debugQuads(), layer + z);
			v.addVertex((float) (o.x + r.x * x * p.u + n.x * lift * z), (float) (o.y - y * p.u), (float) (o.z + r.z * x * p.u + n.z * lift * z)).setColor(Colors.mulAlpha(c, alpha));
		}

		private static double[][] path(double x1, double y1, double x2, double y2, double rad) {
			rad = Math.min(rad, Math.min(x2 - x1, y2 - y1) / 2);
			double[][] a = new double[29][];
			for (int i = 0; i < 28; i++) {
				int q = i / 7;
				double t = Math.PI / 2 * (q + i % 7 / 6.0);
				a[i] = new double[]{(q == 0 || q == 3 ? x2 - rad : x1 + rad) + Math.cos(t) * rad, (q < 2 ? y2 - rad : y1 + rad) + Math.sin(t) * rad};
			}
			a[28] = a[0];
			return a;
		}

		private void fill(double x1, double y1, double x2, double y2, double rad, int z, int c) {
			double[][] a = path(x1, y1, x2, y2, rad);
			double cx = (x1 + x2) / 2, cy = (y1 + y2) / 2;
			for (int i = 0; i < 28; i++) {
				dot(cx, cy, z, c);
				dot(cx, cy, z, c);
				dot(a[i][0], a[i][1], z, c);
				dot(a[i + 1][0], a[i + 1][1], z, c);
			}
		}

		/** Кайма: от линии наружу на out точек, цвет меняется от c к c2. */
		private void ring(double x1, double y1, double x2, double y2, double rad, double out, int z, int c, int c2) {
			double[][] a = path(x1, y1, x2, y2, rad), b = path(x1 - out, y1 - out, x2 + out, y2 + out, rad + out);
			for (int i = 0; i < 28; i++) {
				dot(a[i][0], a[i][1], z, c);
				dot(b[i][0], b[i][1], z, c2);
				dot(b[i + 1][0], b[i + 1][1], z, c2);
				dot(a[i + 1][0], a[i + 1][1], z, c);
			}
		}

		private void text(FormattedCharSequence t, double x, double y, float k) {
			int a = Math.round(255 * alpha);
			if (a < 8) return;
			double q = lift * 4;
			Matrix4f m = new Matrix4f((float) r.x, 0, (float) r.z, 0, 0, 1, 0, 0, (float) n.x, 0, (float) n.z, 0,
					(float) (o.x + r.x * x * p.u + n.x * q), (float) (o.y - y * p.u), (float) (o.z + r.z * x * p.u + n.z * q), 1).scale((float) p.u * k, (float) -p.u * k, (float) p.u * k);
			ctx.text(m, t, 0, 0, a << 24 | 0xFFFFFF, false, 0xF000F0, layer + 4);
		}

		private static Component word(String s, int c) {
			return Draw.ui(s).copy().withColor(c & 0xFFFFFF);
		}

		private void button(double x1, double y, double x2, String t, boolean on, int c, boolean grip) {
			fill(x1, y, x2, y + 15, 6, 2, on ? c : 0xF02A2140);
			int tc = on ? 0xFF140C22 : 0xFFEDE6FA, tw = Draw.width(t) + (grip ? 11 : 0);
			double x = (x1 + x2 - tw) / 2;
			if (grip) {
				for (int i = 0; i < 6; i++) fill(x + i % 2 * 3.5, y + 3.5 + i / 2 * 3, x + i % 2 * 3.5 + 1.7, y + 5.2 + i / 2 * 3, 0.8, 3, tc);
				x += 11;
			}
			text(word(t, tc).getVisualOrderText(), x, y + 4, 1);
		}

		void draw(long now, int waiting) {
			float in = Math.min(1f, (now - p.born) / 260f), out = p.closing == 0 ? 1f : Math.max(0f, 1f - (now - p.closing) / 200f);
			// подошёл вплотную — тает и не закрывает обзор
			float a = alpha = in * out * (p == held ? 1f : Mth.clamp((float) (p.depth - 0.5) / 0.5f, 0f, 1f));
			if (a < 0.03f) return;
			boolean gift = p.question == null, answered = !gift && p.question.answer != null, my = p == hot;
			int w = p.w, top = BAR, bot = p.h - FOOT, c = gift ? settings.giftColor.c() : answered ? 0xFF6DF08C : settings.questionColor.c();
			ring(0, top, w, bot, 7, 5, 0, 0x50000000, 0);
			fill(0, top, w, bot, 7, 1, Colors.withAlpha(0x17102A, Math.round(settings.opacity.f() * 255)));
			int line = Colors.withAlpha(c, p == held ? 0xFF : Math.round(0x70 + 0x80 * p.open));
			ring(1, top + 1, w - 1, bot - 1, 6, 1, 2, line, line);
			// кто пишет
			double y = top + 6;
			if (gift) text(ChatText.comp("🎁", c).getVisualOrderText(), 7, y, 1);
			else {
				fill(7, y - 1, 17, y + 9, 5, 2, c);
				text(word("?", 0x17102A).getVisualOrderText(), 12 - Draw.width("?") / 2.0, y, 1);
			}
			String s = !gift && waiting > 0 ? "ещё " + waiting : p.msg.src().label;
			double sw = Draw.width(s) * 0.75;
			text(word(s, !gift && waiting > 0 ? c : p.msg.src().color).getVisualOrderText(), w - 8 - sw, y + 1, 0.75f);
			text(ChatText.one(p.msg.nick(), p.msg.color(), w - 32 - (int) Math.round(sw)), 21, y, 1);
			y += 14;
			for (FormattedCharSequence l : lines(p)) {
				text(l, 9, y, 1);
				y += 10;
			}
			List<FormattedCharSequence> ans = answer(p);
			if (!ans.isEmpty()) {
				y += 4;
				fill(9, y - 1, 11, y + ans.size() * 10 - 2, 1, 2, 0xFF6DF08C);
				for (FormattedCharSequence l : ans) {
					text(l, 16, y, 1);
					y += 10;
				}
			}
			if (p.open > 0.02f) {
				alpha = a * p.open;
				String grip = p == held ? "Отпусти — останется тут" : "Перетащить";
				button(0, 0, Math.min(w, Draw.width(grip) + 24), grip, my && hotAct == Act.MOVE, c, true);
				boolean two = hasAnswer(p);
				double mid = two ? w / 2.0 : w;
				button(0, bot + 3, mid - (two ? 1 : 0), "Убрать", my && hotAct == Act.REMOVE, 0xFFFF6B7A, false);
				if (two) button(mid + 1, bot + 3, w, answered ? "Изменить" : "Ответить", my && hotAct == Act.ANSWER, 0xFF6DF08C, false);
			}
		}
	}
}
