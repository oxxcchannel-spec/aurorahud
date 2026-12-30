package kz.alish.aurorahud.music;

import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.render.Anim;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.TextBatch;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Текст песни, нарисованный прямо в мире: караоке перед игроком, слова на блоках и буквы в небе. */
public final class LyricWorld {
	private static final int FULL_BRIGHT = 15728880;

	/** Слово, разложенное по буквам. */
	private record Glyphs(FormattedCharSequence all, FormattedCharSequence[] ch, int[] x, int width) {
	}

	private record Row(List<Integer> words, List<Integer> xs, int width) {
	}

	private record Layout(Lyrics.Line line, List<Row> rows) {
	}

	private record Stamp(Glyphs g, Vec3 at, Vec3 r, Vec3 u, Vec3 n, float scale, long start, long end, long born, long[] cut) {
	}

	private static final Map<String, Glyphs> GLYPHS = new HashMap<>();
	private static final Map<Lyrics.Line, Layout> LAYOUTS = new HashMap<>();
	private static MusicSettings.LyricFont lastFont;
	private static boolean lastUpper;
	private static Lyrics.Song lastSong;
	private static Style style = Style.EMPTY;

	private static float kYaw = Float.NaN, kPitch, kDist = -1, scroll, shown;
	private static float sYaw = Float.NaN;
	private static int kLine = -2, gLine = -2;
	private static long lastNs, lastMs;
	private static final List<Stamp> STAMPS = new ArrayList<>();
	private static boolean failed;
	/** Боковые слои рисуются раньше лицевых, чтобы края букв смешивались правильно. */
	private static final TextBatch SIDE = new TextBatch(), FRONT = new TextBatch();

	private LyricWorld() {
	}

	public static boolean failed() {
		return failed;
	}

	private static MusicSettings s() {
		return Music.settings;
	}

	public static void render(WorldRenderContext ctx) {
		if (failed || !Music.on() || !s().anyWorld()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) return;
		try {
			draw(ctx, mc);
		} catch (Throwable t) {
			failed = true;
			AuroraHud.LOGGER.error("Текст песни в мире отключён из-за ошибки", t);
		}
	}

	private static void draw(WorldRenderContext ctx, Minecraft mc) {
		long ns = System.nanoTime();
		float dt = Math.min(0.1f, (ns - lastNs) / 1e9f);
		lastNs = ns;
		Lyrics.Song song = Lyrics.song();
		if (s().font.e() != lastFont || s().translit.on() != lastUpper || song != lastSong) {
			lastFont = s().font.e();
			lastUpper = s().translit.on();
			lastSong = song;
			style = lastFont.id == null ? Style.EMPTY : Style.EMPTY.withFont(new FontDescription.Resource(AuroraHud.id(lastFont.id)));
			GLYPHS.clear();
			LAYOUTS.clear();
			SKY.clear();
			kLine = gLine = -2;
			STAMPS.clear();
			SIDE.reset();
			FRONT.reset();
		}
		boolean has = song != null && !song.lines().isEmpty() && Music.track() != null;
		shown = Anim.approach(shown, has && Music.playing() ? 1 : has ? 0.45f : 0, 5, dt);
		if (!has || shown < 0.02f) return;
		long now = Lyrics.time();
		if (Math.abs(now - lastMs) > 1500) {
			// перемотка: старые слова на блоках больше не к месту
			STAMPS.clear();
			gLine = -2;
		}
		lastMs = now;
		int cur = song.at(now);
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.worldState().cameraRenderState.pos;
		MultiBufferSource buf = FRONT;
		if (s().sky.on()) sky(mc, buf, cam, song, cur, now, pt, dt);
		flush();
		if (s().ground.on()) ground(mc, buf, cam, song, cur, now, pt);
		flush();
		if (s().karaoke.on()) karaoke(mc, buf, cam, song, cur, now, pt, dt);
		flush();
	}

	private static void flush() {
		SIDE.flush();
		FRONT.flush();
	}

	// ------------------------------------------------------------------ буквы

	private static FormattedCharSequence seq(String t) {
		return Component.literal(t).withStyle(style).getVisualOrderText();
	}

	private static Glyphs glyphs(String w) {
		String k = lastUpper ? w.toUpperCase(Locale.ROOT) : w;
		return GLYPHS.computeIfAbsent(k, t -> {
			Font f = Minecraft.getInstance().font;
			int[] cps = t.codePoints().toArray();
			FormattedCharSequence[] ch = new FormattedCharSequence[cps.length];
			int[] x = new int[cps.length];
			int at = 0;
			for (int i = 0; i < cps.length; i++) {
				ch[i] = seq(new String(Character.toChars(cps[i])));
				x[i] = at;
				at += f.width(ch[i]);
			}
			return new Glyphs(seq(t), ch, x, at);
		});
	}

	private static Layout layout(Lyrics.Line l, int max) {
		return LAYOUTS.computeIfAbsent(l, k -> {
			List<Row> rows = new ArrayList<>();
			List<Integer> ws = new ArrayList<>(), xs = new ArrayList<>();
			int x = 0;
			for (int i = 0; i < l.words().size(); i++) {
				int w = glyphs(l.words().get(i).text()).width;
				if (x > 0 && x + w > max) {
					rows.add(new Row(ws, xs, x - 4));
					ws = new ArrayList<>();
					xs = new ArrayList<>();
					x = 0;
				}
				ws.add(i);
				xs.add(x);
				x += w + 4;
			}
			if (!ws.isEmpty()) rows.add(new Row(ws, xs, x - 4));
			return new Layout(l, rows);
		});
	}

	private static Matrix4f basis(Vec3 p, Vec3 r, Vec3 u, Vec3 n, float s) {
		return new Matrix4f((float) r.x, (float) r.y, (float) r.z, 0, (float) u.x, (float) u.y, (float) u.z, 0,
				(float) n.x, (float) n.y, (float) n.z, 0, (float) p.x, (float) p.y, (float) p.z, 1).scale(s, -s, s);
	}

	private static void text(MultiBufferSource buf, Matrix4f m, FormattedCharSequence t, float x, float y, int c, boolean through) {
		if (Colors.a(c) < 6) return;
		Minecraft.getInstance().font.drawInBatch(t, x, y, c, false, m, buf, through ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0, FULL_BRIGHT);
	}

	/** Слово с объёмом: несколько тёмных слоёв сзади и цветной спереди; спетая часть залита цветом. */
	private static void word(MultiBufferSource buf, Matrix4f base, Glyphs g, float x, float y, float fill, int sung, int rest, float alpha, float scale, boolean through) {
		Matrix4f m = base;
		if (scale != 1f) {
			m = new Matrix4f(base).translate(x + g.width / 2f, y + 4, 0).scale(scale, scale, 1).translate(-(x + g.width / 2f), -(y + 4), 0);
		}
		float depth = s().depth.f();
		int front = fill >= 1 ? sung : fill <= 0 ? rest : 0;
		if (depth > 0.01f && alpha > 0.5f) {
			int side = Colors.mulAlpha(Colors.shade(fill > 0 ? sung : 0xFF3A3150, fill > 0 ? -0.62f : -0.2f), alpha);
			Matrix4f bm = new Matrix4f(m);
			for (int i = 2; i >= 1; i--) {
				Matrix4f lm = bm.translate(0, 0, -depth * 0.65f * i, new Matrix4f());
				text(SIDE, lm, g.all, x + depth * 0.33f * i, y + depth * 0.33f * i, side, through);
			}
		}
		if (front != 0) {
			text(buf, m, g.all, x, y, Colors.mulAlpha(front, alpha), through);
			return;
		}
		float edge = fill * g.ch.length;
		for (int i = 0; i < g.ch.length; i++) {
			float k = Math.max(0, Math.min(1, edge - i));
			float lift = (float) Math.sin(Math.PI * Math.min(1, Math.max(0, (edge - i + 0.6f) / 2.2f))) * 0.9f;
			text(buf, m, g.ch[i], x + g.x[i], y - lift, Colors.mulAlpha(Colors.lerp(rest, sung, k), alpha), through);
		}
	}

	private static float fill(Lyrics.Word w, long now) {
		if (now <= w.start()) return 0;
		if (now >= w.end()) return 1;
		return (now - w.start()) / (float) (w.end() - w.start());
	}

	private static float rows(MultiBufferSource buf, Matrix4f m, Layout l, float top, long now, int sung, int rest, float alpha, boolean through, boolean pop) {
		float y = top;
		for (Row r : l.rows) {
			for (int i = 0; i < r.words.size(); i++) {
				Lyrics.Word w = l.line.words().get(r.words.get(i));
				float f = fill(w, now);
				float sc = 1f;
				if (pop && f > 0) {
					float since = (now - w.start()) / 260f;
					sc = 1f + 0.14f * (float) Math.max(0, Math.sin(Math.PI * Math.min(1, since))) + (f < 1 ? 0.04f : 0);
				}
				word(buf, m, glyphs(w.text()), r.xs.get(i) - r.width / 2f, y, f, sung, rest, alpha, sc, through);
			}
			y += 11;
		}
		return y - top;
	}

	// ------------------------------------------------------------------ караоке

	private static void karaoke(Minecraft mc, MultiBufferSource buf, Vec3 cam, Lyrics.Song song, int cur, long now, float pt, float dt) {
		var p = mc.player;
		float yaw = p.getViewYRot(pt), pitch = p.getViewXRot(pt);
		boolean mirror = mc.options.getCameraType().isMirrored();
		if (mirror) yaw += 180;
		if (Float.isNaN(kYaw)) {
			kYaw = yaw;
			kPitch = 0;
		}
		float speed = 14f - 12.3f * s().kLag.f();
		float k = 1 - (float) Math.exp(-speed * dt);
		kYaw += Mth.wrapDegrees(yaw - kYaw) * k;
		kPitch += ((mirror ? 0 : pitch) * 0.55f - kPitch) * k;
		double yr = Math.toRadians(kYaw), pr = Math.toRadians(kPitch);
		Vec3 dir = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
		Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
		Vec3 up = right.cross(dir);
		boolean first = mc.options.getCameraType().isFirstPerson();
		Vec3 eye = first ? cam : p.getEyePosition(pt);
		float want = s().kDist.f();
		Vec3 off = up.scale(s().kHeight.f() + (first ? 0 : 1.1f)).add(right.scale(s().kSide.f()));
		if (!s().kThrough.on()) {
			// у стены текст подплывает ближе, а не прячется в блоках
			float full = want;
			for (int i = -1; i <= 1; i++) {
				Vec3 end = eye.add(dir.scale(full + 0.5)).add(off).add(right.scale(i * full * 0.42));
				BlockHitResult h = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
				if (h.getType() != HitResult.Type.MISS) want = (float) Math.min(want, Math.max(0.7, full * eye.distanceTo(h.getLocation()) / eye.distanceTo(end) - 0.3));
			}
		}
		kDist = kDist < 0 ? want : Anim.approach(kDist, want, want < kDist ? 16 : 4, dt);
		float ratio = kDist / s().kDist.f();
		Vec3 at = eye.add(dir.scale(kDist)).add(off.scale(ratio)).subtract(cam);
		float scale = 0.0085f * s().kSize.f() * (first ? kDist : (float) at.length() * 0.85f) * (1 + Beat.pulse() * 0.035f);
		Matrix4f m = basis(at, right, up, dir.scale(-1), scale);

		int max = 170;
		if (cur != kLine) {
			if (kLine >= 0 && cur == kLine + 1) scroll += height(layout(song.lines().get(kLine), max));
			else if (kLine != -2) scroll += cur > kLine ? 12 : -12;
			kLine = cur;
		}
		scroll = Anim.approach(scroll, 0, 9, dt);
		int col = Music.color(), rest = 0xFFF4F0FF;
		float op = shown * s().opacity.f();
		boolean th = s().kThrough.on();
		float y = scroll;
		// пауза в пении: точки отсчёта до следующей строки
		long ended = cur >= 0 ? song.lines().get(cur).end() : 0;
		long next = cur + 1 < song.lines().size() ? song.lines().get(cur + 1).start() : -1;
		boolean gap = next > 0 && next - ended > 3500 && now > ended + 600 || cur < 0;
		if (gap && next > 0) {
			float left = (next - now) / (float) Math.max(1000, next - ended);
			for (int i = 0; i < 3; i++) {
				float a = Math.max(0.25f, Math.min(1, (1 - left) * 3.3f - i));
				word(buf, m, glyphs("•"), -14 + i * 11, y, a >= 0.99f ? 1 : 0, col, rest, op * a, 1.4f, th);
			}
			y += 12;
		} else if (cur >= 0) {
			y += rows(buf, m, layout(song.lines().get(cur), max), y, now, col, rest, op, th, true) + 2;
		}
		float ny = y;
		for (int i = 1; i <= s().kLines.i() && cur + i < song.lines().size(); i++) {
			ny += rows(buf, m, layout(song.lines().get(cur + i), max), ny, now, col, rest, op * (0.42f / i), th, false) + 2;
		}
		float py = scroll;
		int from = gap && cur >= 0 ? 0 : 1;
		for (int i = from; i < s().kLines.i() + from && cur - i >= 0; i++) {
			Layout l = layout(song.lines().get(cur - i), max);
			py -= height(l);
			rows(buf, m, l, py, Long.MAX_VALUE, Colors.lerp(col, 0xFFB9B0CC, 0.5f), rest, op * (0.32f / Math.max(1, i)), th, false);
		}
	}

	private static float height(Layout l) {
		return l.rows.size() * 11 + 2;
	}

	// ------------------------------------------------------------------ на блоках

	private static void ground(Minecraft mc, MultiBufferSource buf, Vec3 cam, Lyrics.Song song, int cur, long now, float pt) {
		if (cur != gLine) {
			gLine = cur;
			if (cur >= 0 && now < song.lines().get(cur).end()) {
				int old = STAMPS.size();
				place(mc, song.lines().get(cur), pt);
				// новая строка легла поверх прежней (игрок стоит на месте) — прежняя тает
				List<Stamp> fresh = STAMPS.subList(Math.min(old, STAMPS.size()), STAMPS.size());
				for (int i = 0; i < Math.min(old, STAMPS.size()); i++) {
					Stamp o = STAMPS.get(i);
					if (o.cut[0] > 0) continue;
					for (Stamp n : fresh) {
						double far = (o.g.width * o.scale + n.g.width * n.scale) * 0.5 + 0.2;
						Vec3 d = o.at.subtract(n.at);
						if (Math.abs(d.dot(n.r)) < far && Math.abs(d.dot(n.u)) < 11 * n.scale && Math.abs(d.dot(n.n)) < 0.6) {
							o.cut[0] = System.currentTimeMillis();
							break;
						}
					}
				}
			}
		}
		int col = Music.color();
		long real = System.currentTimeMillis(), life = s().gLife.i() * 1000L;
		Iterator<Stamp> it = STAMPS.iterator();
		while (it.hasNext()) {
			Stamp t = it.next();
			long age = real - t.born;
			if (age > life + 9000 || now > t.start + life) {
				it.remove();
				continue;
			}
			if (now < t.start) continue;
			float in = Math.min(1, (now - t.start) / 320f);
			float out = Math.min(1, (t.start + life - now) / 900f);
			if (t.cut[0] > 0) out = Math.min(out, 1 - (real - t.cut[0]) / 450f);
			if (out <= 0) {
				if (t.cut[0] > 0) it.remove();
				continue;
			}
			float sc = t.scale * (0.35f + 0.65f * Anim.easeOutBack(in));
			float f = now >= t.end ? 1 : (now - t.start) / (float) Math.max(1, t.end - t.start);
			Vec3 at = t.at.add(t.n.scale(0.03 + (1 - in) * 0.35)).subtract(cam);
			Matrix4f m = basis(at, t.r, t.u, t.n, sc);
			float fresh = Math.max(0, 1 - (now - t.start) / 1400f);
			int c = Colors.lerp(col, 0xFFFFFFFF, fresh * 0.55f);
			word(buf, m, t.g, -t.g.width / 2f, -4, Math.max(0.01f, f), c, 0xFFF4F0FF, shown * s().opacity.f() * in * out, 1, false);
		}
	}

	private static void place(Minecraft mc, Lyrics.Line line, float pt) {
		var p = mc.player;
		float yaw = p.getViewYRot(pt);
		double yr = Math.toRadians(yaw);
		Vec3 f = new Vec3(-Math.sin(yr), 0, Math.cos(yr)), right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
		Vec3 feet = p.getPosition(pt), eye = p.getEyePosition(pt);
		float scale = 0.062f * s().gSize.f();
		Layout l = rowsFor(line, Math.round(6.2f / scale));
		long born = System.currentTimeMillis();
		// стена прямо перед игроком — пишем на ней
		if (s().gWalls.on()) {
			BlockHitResult h = mc.level.clip(new ClipContext(eye, eye.add(f.scale(6.5)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
			if (h.getType() == HitResult.Type.BLOCK && h.getDirection().getAxis() != Direction.Axis.Y && eye.distanceTo(h.getLocation()) > 1.4) {
				Direction d = h.getDirection();
				Vec3 n = new Vec3(d.getStepX(), 0, d.getStepZ()), u = new Vec3(0, 1, 0), r = u.cross(n);
				float dist = (float) eye.distanceTo(h.getLocation());
				float ws = scale * Math.max(0.45f, Math.min(1, dist / 5f));
				double y0 = 0.35 + (l.rows.size() - 1) * ws * 5.5;
				for (int i = 0; i < l.rows.size(); i++) {
					Row row = l.rows.get(i);
					for (int k = 0; k < row.words.size(); k++) {
						Lyrics.Word w = line.words().get(row.words.get(k));
						Glyphs g = glyphs(w.text());
						double x = (row.xs.get(k) + g.width / 2f - row.width / 2f) * ws;
						Vec3 at = h.getLocation().add(r.scale(x)).add(0, y0 - i * ws * 11, 0);
						STAMPS.add(new Stamp(g, at, r, u, n, ws, w.start(), w.end(), born, new long[1]));
					}
				}
				return;
			}
		}
		// по дороге: дальняя строка первой, чтобы читалось сверху вниз
		Vec3 mv = p.getDeltaMovement();
		double lead = Math.min(6, Math.max(0, mv.x * f.x + mv.z * f.z) * 14);
		for (int i = 0; i < l.rows.size(); i++) {
			Row row = l.rows.get(i);
			double fwd = s().gDist.f() + lead + (l.rows.size() - 1 - i) * scale * 12.5;
			for (int k = 0; k < row.words.size(); k++) {
				Lyrics.Word w = line.words().get(row.words.get(k));
				Glyphs g = glyphs(w.text());
				double x = (row.xs.get(k) + g.width / 2f - row.width / 2f) * scale;
				Vec3 at = new Vec3(feet.x, feet.y, feet.z).add(f.scale(fwd)).add(right.scale(x));
				Vec3 from = new Vec3(at.x, eye.y + 0.6, at.z);
				BlockHitResult h = mc.level.clip(new ClipContext(from, from.add(0, -9, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.ANY, p));
				double y = h.getType() == HitResult.Type.BLOCK ? h.getLocation().y : feet.y - 0.4;
				STAMPS.add(new Stamp(g, new Vec3(at.x, y, at.z), right, f, new Vec3(0, 1, 0), scale, w.start(), w.end(), born, new long[1]));
			}
		}
		while (STAMPS.size() > 160) STAMPS.remove(0);
	}

	/** Раскладка строки под другую ширину (мимо кеша караоке). */
	private static Layout rowsFor(Lyrics.Line l, int max) {
		Layout old = LAYOUTS.remove(l);
		Layout r = layout(l, max);
		LAYOUTS.remove(l);
		if (old != null) LAYOUTS.put(l, old);
		return r;
	}

	// ------------------------------------------------------------------ в небе

	private static final Map<Lyrics.Line, Layout> SKY = new HashMap<>();

	private static void sky(Minecraft mc, MultiBufferSource buf, Vec3 cam, Lyrics.Song song, int cur, long now, float pt, float dt) {
		float yaw = mc.player.getViewYRot(pt);
		if (Float.isNaN(sYaw)) sYaw = yaw;
		// буквы висят на месте и догоняют взгляд, только если ты сильно отвернулся
		float d = Mth.wrapDegrees(yaw - sYaw);
		if (Math.abs(d) > 38) sYaw += (d - Math.signum(d) * 38) * (1 - (float) Math.exp(-2.2f * dt));
		if (cur < 0) return;
		Lyrics.Line line = song.lines().get(cur);
		if (SKY.size() > 60) SKY.clear();
		Layout l = SKY.computeIfAbsent(line, k -> rowsFor(line, 160));
		float dist = Math.max(38, Math.min(84, mc.options.getEffectiveRenderDistance() * 16 * 0.55f));
		int w = 1;
		for (Row r : l.rows) w = Math.max(w, r.width);
		float scale = Math.min(dist * 0.011f, dist * 1.25f / w) * s().sSize.f() * (1 + Beat.pulse() * 0.03f);
		double yr = Math.toRadians(sYaw), pr = Math.toRadians(-s().sHeight.i());
		Vec3 dir = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
		Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
		Vec3 up = right.cross(dir);
		Matrix4f m = basis(dir.scale(dist), right, up, dir.scale(-1), scale);
		float in = Math.min(1, (now - line.start()) / 400f);
		long next = cur + 1 < song.lines().size() ? song.lines().get(cur + 1).start() : line.end() + 4000;
		long until = Math.min(next, line.end() + 3500);
		float out = Math.max(0, Math.min(1, (until - now) / 350f));
		rows(buf, m, l, -l.rows.size() * 5.5f, now, Music.color(), 0xFFF4F0FF, shown * s().opacity.f() * in * out, false, false);
	}
}
