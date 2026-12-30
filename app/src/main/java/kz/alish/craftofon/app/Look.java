package kz.alish.craftofon.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Внешний вид: кнопки и панели как в Майнкрафте, пиксельные значки и лица. */
final class Look {
	static final int BG = 0xFF17171B, PANEL = 0xFF2A2A31, LINE = 0xFF3C3C46, TEXT = 0xFFF2F2F2, DIM = 0xFFA0A0AA, GREEN = 0xFF3CA03C, RED = 0xFFC83C3C, BLUE = 0xFF3C6EC8, GRAY = 0xFF5A5A66, GOLD = 0xFFD98A24, PURPLE = 0xFF7C4DD0;
	private static final Map<String, String[]> ICONS = new HashMap<>();
	private static Typeface pixel;
	static float dp = 3;

	private static void add(String n, String s) {
		ICONS.put(n, s.split("/"));
	}

	static {
		add("phone", ".XX......../XXXX......./XXXX......./XXX......../XXX......../.XXX......./..XXX..XX../...XXXXXXX./....XXXXXXX/.....XXXXX./.......XX..");
		add("hang", "...XXXXX.../.XXXXXXXXX./XXXXXXXXXXX/XXXX...XXXX/XXX.....XXX");
		add("video", "XXXXXXX...X/XXXXXXXX.XX/XXXXXXXXXXX/XXXXXXXXXXX/XXXXXXXXXXX/XXXXXXXX.XX/XXXXXXX...X");
		add("mic", "....XXX..../....XXX..../....XXX..../..X.XXX.X../..X.XXX.X../..X.XXX.X../..XX...XX../...XXXXX.../.....X...../...XXXXX...");
		add("chat", ".XXXXXXXXX./XXXXXXXXXXX/XXXXXXXXXXX/XX..XX..XXX/XXXXXXXXXXX/XXXXXXXXXXX/.XXXXXXXXX./..XXX....../..XX......./..X........");
		add("camera", "....XXX..../.XXXXXXXXX./XXXXXXXXXXX/XXXX...XXXX/XXX..X..XXX/XXX.XXX.XXX/XXX..X..XXX/XXXX...XXXX/.XXXXXXXXX.");
		add("flip", "...XXXXX.X./..XX...XXX./.XX...XXXX./.X........../.........../..........X./.XXXX...XX./.XXX...XX../.X.XXXXX...");
		add("bolt", "......XX.../.....XX..../....XXX..../...XXX...../..XXXXXXX../.....XXX.../....XXX..../....XX...../...XX......");
		add("people", "...XX...XX./..XXXX.XXXX/..XXXX.XXXX/...XX...XX./.........../.XXXXXX.XXX/XXXXXXXX.XX/XXXXXXXX.XX/XXXXXXXX.XX");
		add("person", "...XXXXX.../...XXXXX.../...XXXXX.../....XXX..../.........../..XXXXXXX../.XXXXXXXXX./.XXXXXXXXX./.XXXXXXXXX.");
		add("invite", "..XXXX...../..XXXX...X./..XXXX..XXX/...XX....X./.........../.XXXXXX..../XXXXXXXX.../XXXXXXXX.../XXXXXXXX...");
		add("plus", "...XXX.../...XXX.../...XXX.../XXXXXXXXX/XXXXXXXXX/XXXXXXXXX/...XXX.../...XXX.../...XXX...");
		add("back", "....XX/...XX./..XX../.XX.../XX..../.XX.../..XX../...XX./....XX");
		add("home", "..XXXXX../.XXXXXXX./XXX...XXX/XX.....XX/XX.....XX/XX.....XX/XXX...XXX/.XXXXXXX./..XXXXX..");
		add("send", "XX......./XXXXX..../.XXXXXX../..XXXXXXX/.XXXXXX../XXXXX..../XX.......");
		add("down", "XX.......XX/XXX.....XXX/.XXX...XXX./..XXX.XXX../...XXXXX.../....XXX..../.....X.....");
		add("picture", "XXXXXXXXXXX/X.........X/X.XX......X/X.XX...X..X/X.....XXX.X/X..X.XXXXXX/X.XXXXXXXXX/XXXXXXXXXXX/XXXXXXXXXXX");
		add("blocks", "XXXX......./XXXX......./XXXX......./XXXX......./.........../XXXX.XXXX../XXXX.XXXX../XXXX.XXXX../XXXX.XXXX..");
		add("gear", "....XXX..../.XX.XXX.XX./.XXXXXXXXX./..XXX.XXX../XXXX...XXXX/XXX.....XXX/XXXX...XXXX/..XXX.XXX../.XXXXXXXXX./.XX.XXX.XX./....XXX....");
		add("circle", "...XXXXX.../.XXX...XXX./.X.......X./XX...X...XX/X....XX...X/X....XXX..X/X....XX...X/XX...X...XX/.X.......X./.XXX...XXX./...XXXXX...");
		add("mask", "XX.......XX/XXX.....XXX/XXXXXXXXXXX/XXXXXXXXXXX/XX..XXX..XX/XX..XXX..XX/XXXXX.XXXXX/.XXXX.XXXX./.XX.....XX./..XX...XX../...XXXXX...");
		add("filter", ".....X...../.....X..X../..X..X...../...X...XXX./.........../XXX......../.....XX..../..X.XXXX.../.X..XXXXX../....XXXXXX./.....XXXXXX");
		add("games", "..XX...XX../.XXXXXXXXX./XXXXXXXXXXX/XX.XXXXX.XX/X...XXX.XXX/XX.XXXXX.XX/XXXXXXXXXXX/XXXX...XXXX/XXX.....XXX/.X.......X.");
		add("pin", "...XXXXX.../..XXXXXXX../..XX...XX../..XX...XX../..XXXXXXX../...XXXXX.../....XXX..../.....X...../.....X.....");
		add("world", "...XXXXX.../.XX.XXX.XX./X..XX.XX..X/XXXXXXXXXXX/X..X...X..X/XXXXXXXXXXX/X..XX.XX..X/.XX.XXX.XX./...XXXXX...");
		add("out", "..XXXXX/....XXX/...XX.X/..XX..X/.XX..../XX.....");
		add("in", "....XX/...XX./X.XX../XXX.../XX..../XXXXX.");
		add("star", ".....X...../....XXX..../....XXX..../XXXXXXXXXXX/.XXXXXXXXX./...XXXXX.../..XXXXXXX../..XXX.XXX../.XX.....XX.");
		add("trash", "...XXX.../XXXXXXXXX/........./.XXXXXXX./.X.X.X.X./.X.X.X.X./.X.X.X.X./.X.X.X.X./.XXXXXXX.");
		add("play", "XX......./XXXX...../XXXXXX.../XXXXXXXX./XXXXXX.../XXXX...../XX.......");
		add("stop", "XXXXXXX/XXXXXXX/XXXXXXX/XXXXXXX/XXXXXXX/XXXXXXX/XXXXXXX");
		add("x", "XX.....XX/XXX...XXX/.XXX.XXX./..XXXXX../...XXX.../..XXXXX../.XXX.XXX./XXX...XXX/XX.....XX");
		add("ok", "........XX/.......XXX/......XXX./XX...XXX../XXX.XXX.../.XXXXX..../..XXX...../...X......");
		add("speaker", "....XX...../...XXX..X../XXXXXX...X./XXXXXX.X.X./XXXXXX.X.X./XXXXXX.X.X./XXXXXX...X./...XXX..X../....XX.....");
		add("copy", "XXXXXXX../X.....X../X.XXXXXXX/X.X.....X/X.X.....X/X.X.....X/XXX.....X/..X.....X/..XXXXXXX");
	}

	private Look() {
	}

	static void init(Context c) {
		dp = c.getResources().getDisplayMetrics().density;
		if (pixel == null) pixel = c.getResources().getFont(R.font.pixel);
	}

	static int px(float v) {
		return Math.round(v * dp);
	}

	static int mix(int a, int b, float k) {
		return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k));
	}

	/** Своя картинка без лишних обязательств. */
	abstract static class Pic extends Drawable {
		final Paint p = new Paint();

		@Override
		public void setAlpha(int a) {
		}

		@Override
		public void setColorFilter(ColorFilter f) {
		}

		@Override
		public int getOpacity() {
			return PixelFormat.TRANSLUCENT;
		}

		void box(Canvas c, float l, float t, float r, float b, int color) {
			p.setColor(color);
			c.drawRect(l, t, r, b, p);
		}
	}

	/** Выпуклая кнопка: чёрная рамка, светлый верх, тёмный низ. */
	static Drawable bevel(int color, boolean down) {
		return new Pic() {
			@Override
			public void draw(Canvas c) {
				Rect b = getBounds();
				int e = px(2);
				box(c, b.left, b.top, b.right, b.bottom, 0xFF000000);
				box(c, b.left + e, b.top + e, b.right - e, b.bottom - e, mix(color, down ? 0xFF000000 : 0xFFFFFFFF, 0.35f));
				box(c, b.left + 2 * e, b.top + 2 * e, b.right - e, b.bottom - e, mix(color, down ? 0xFFFFFFFF : 0xFF000000, down ? 0.15f : 0.4f));
				box(c, b.left + 2 * e, b.top + 2 * e, b.right - 2 * e, b.bottom - 2 * e, down ? mix(color, 0xFF000000, 0.2f) : color);
			}
		};
	}

	static Drawable press(int color) {
		StateListDrawable s = new StateListDrawable();
		s.addState(new int[]{android.R.attr.state_pressed}, bevel(color, true));
		s.addState(new int[0], bevel(color, false));
		return s;
	}

	/** Плоская панель с рамкой. */
	static Drawable panel(int color, int border) {
		return new Pic() {
			@Override
			public void draw(Canvas c) {
				Rect b = getBounds();
				int e = px(2);
				box(c, b.left, b.top, b.right, b.bottom, border);
				box(c, b.left + e, b.top + e, b.right - e, b.bottom - e, color);
			}
		};
	}

	/** Тёмная кирпичная стена. */
	static Drawable wall() {
		return new Pic() {
			@Override
			public void draw(Canvas c) {
				Rect b = getBounds();
				int w = px(56), h = px(28), e = px(3);
				c.drawColor(0xFF111114);
				for (int j = 0; j * h < b.bottom; j++) for (int i = -1; i * w < b.right; i++) {
					int x = i * w + (j % 2) * w / 2, y = j * h, k = 0x1D + ((i * 7 + j * 13) & 3) * 2;
					box(c, x + e, y + e, x + w, y + h, Color.rgb(k + 6, k + 6, k + 10));
					box(c, x + e + e / 2, y + e + e / 2, x + w, y + h, Color.rgb(k, k, k + 3));
				}
			}
		};
	}

	static void icon(Canvas c, Paint p, String name, float cx, float cy, float k, int color) {
		String[] r = ICONS.get(name);
		if (r == null) return;
		int w = 0;
		for (String s : r) w = Math.max(w, s.length());
		k = Math.max(1, Math.round(k));
		float x = Math.round(cx - w * k / 2), y = Math.round(cy - r.length * k / 2);
		for (int pass = 0; pass < 2; pass++) {
			p.setColor(pass == 0 ? 0x70000000 : color);
			float d = pass == 0 ? k : 0;
			for (int j = 0; j < r.length; j++) for (int i = 0; i < r[j].length(); i++) if (r[j].charAt(i) == 'X') c.drawRect(x + i * k + d, y + j * k + d, x + (i + 1) * k + d, y + (j + 1) * k + d, p);
		}
	}

	/** Квадратная кнопка со значком. */
	static final class IconView extends View {
		String name;
		int color = 0xFFFFFFFF;
		private final Paint p = new Paint();

		IconView(Context c, String name, int back, String about) {
			super(c);
			this.name = name;
			if (back != 0) setBackground(press(back));
			setContentDescription(about);
		}

		void set(String n, int back, String about) {
			name = n;
			setBackground(press(back));
			setContentDescription(about);
			invalidate();
		}

		@Override
		protected void onDraw(Canvas c) {
			icon(c, p, name, getWidth() / 2f, getHeight() / 2f, getWidth() / 20f, color);
		}
	}

	static TextView text(Context c, String s, float size, int color) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setTextSize(size);
		t.setTextColor(color);
		return t;
	}

	static TextView title(Context c, String s, float size, int color) {
		TextView t = text(c, s, size, color);
		t.setTypeface(pixel);
		t.setTextSize(size * 0.86f);
		t.setShadowLayer(0.01f, px(1.5f), px(1.5f), 0xFF000000);
		return t;
	}

	static TextView button(Context c, String s, int color, View.OnClickListener l) {
		TextView t = title(c, s, 17, 0xFFFFFFFF);
		t.setGravity(Gravity.CENTER);
		t.setBackground(press(color));
		t.setPadding(px(14), px(11), px(14), px(11));
		t.setOnClickListener(l);
		return t;
	}

	static TextView one(TextView t) {
		t.setSingleLine(true);
		t.setEllipsize(TextUtils.TruncateAt.END);
		return t;
	}

	static LinearLayout row(Context c) {
		LinearLayout l = new LinearLayout(c);
		l.setGravity(Gravity.CENTER_VERTICAL);
		return l;
	}

	/** Столбик, который занимает не больше места, чем его содержимое. */
	static LinearLayout tight(Context c) {
		LinearLayout l = new LinearLayout(c) {
			@Override
			protected LayoutParams generateDefaultLayoutParams() {
				return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
			}
		};
		l.setOrientation(LinearLayout.VERTICAL);
		return l;
	}

	static LinearLayout col(Context c) {
		LinearLayout l = new LinearLayout(c);
		l.setOrientation(LinearLayout.VERTICAL);
		return l;
	}

	static LinearLayout.LayoutParams lp(float w, float h, float weight, float... m) {
		LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w < 0 ? (int) w : px(w), h < 0 ? (int) h : px(h), weight);
		if (m.length == 4) p.setMargins(px(m[0]), px(m[1]), px(m[2]), px(m[3]));
		return p;
	}

	static String preview(String type, String text) {
		return switch (type) {
			case "photo" -> "Фото";
			case "voice" -> "Голосовое, " + text + " с";
			case "clip" -> "Кружок, " + text + " с";
			case "place" -> "Место в мире: " + text;
			case "server" -> "Зовёт на сервер " + text.substring(0, Math.max(0, text.indexOf('|')));
			case "call" -> call(text);
			default -> text;
		};
	}

	static String call(String t) {
		String v = t.endsWith(" video") ? "Видеозвонок" : "Звонок", a = t.replace(" video", "");
		if (a.equals("missed")) return v.equals("Звонок") ? "Пропущенный звонок" : "Пропущенный видеозвонок";
		if (a.equals("declined")) return v + " отклонён";
		try {
			int s = Integer.parseInt(a);
			return v + String.format(java.util.Locale.ROOT, ", %d:%02d", s / 60, s % 60);
		} catch (NumberFormatException e) {
			return v;
		}
	}

	// ---------- лица ----------

	private static final Map<String, Bitmap> FACES = new HashMap<>();
	private static final ExecutorService NET = Executors.newFixedThreadPool(2);

	/** Голова из скина; пока грузится или скина нет — цветной блок с буквой. */
	static final class Face extends View {
		private final Paint p = new Paint();
		private String name = "?", tex = "";
		private Bitmap face;

		Face(Context c) {
			super(c);
		}

		void set(String name, String tex) {
			this.name = name.isEmpty() ? "?" : name;
			invalidate();
			if (tex.equals(this.tex)) return;
			this.tex = tex;
			face = FACES.get(tex);
			if (face != null || tex.isEmpty()) return;
			NET.execute(() -> {
				Bitmap b = load(tex);
				if (b != null) new Handler(Looper.getMainLooper()).post(() -> {
					FACES.put(tex, b);
					if (tex.equals(this.tex)) face = b;
					invalidate();
				});
			});
		}

		@Override
		protected void onDraw(Canvas c) {
			int w = getWidth(), h = getHeight(), e = px(2);
			p.setColor(0xFF000000);
			c.drawRect(0, 0, w, h, p);
			Rect r = new Rect(e, e, w - e, h - e);
			if (face != null) {
				p.setFilterBitmap(false);
				c.drawBitmap(face, null, r, p);
				return;
			}
			p.setColor(Color.HSVToColor(new float[]{Math.floorMod(name.hashCode(), 360), 0.45f, 0.5f}));
			c.drawRect(r, p);
			p.setColor(0xFFFFFFFF);
			p.setTypeface(pixel);
			p.setTextSize(h * 0.55f);
			p.setTextAlign(Paint.Align.CENTER);
			c.drawText(name.substring(0, 1).toUpperCase(), w / 2f, h * 0.69f, p);
		}

		private static Bitmap load(String tex) {
			try {
				String u = JsonParser.parseString(new String(Base64.decode(tex, Base64.DEFAULT), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
				URL url = new URL(u.replaceFirst("^http:", "https:"));
				// адрес прислал собеседник: ходим только на сервер скинов Mojang
				if (!url.getProtocol().equals("https") || !url.getHost().equals("textures.minecraft.net")) return null;
				HttpURLConnection c = (HttpURLConnection) url.openConnection();
				c.setInstanceFollowRedirects(false);
				c.setConnectTimeout(8000);
				c.setReadTimeout(8000);
				ByteArrayOutputStream o = new ByteArrayOutputStream();
				try (InputStream in = c.getInputStream()) {
					byte[] b = new byte[4096];
					for (int n; (n = in.read(b)) > 0 && o.size() < 100_000; ) o.write(b, 0, n);
				}
				BitmapFactory.Options op = new BitmapFactory.Options();
				op.inScaled = false;
				Bitmap s = BitmapFactory.decodeByteArray(o.toByteArray(), 0, o.size(), op);
				if (s == null || s.getWidth() != 64 || s.getHeight() < 32) return null;
				Bitmap f = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
				Canvas k = new Canvas(f);
				k.drawBitmap(s, new Rect(8, 8, 16, 16), new Rect(0, 0, 8, 8), null);
				k.drawBitmap(s, new Rect(40, 8, 48, 16), new Rect(0, 0, 8, 8), null);
				return f;
			} catch (Exception e) {
				return null;
			}
		}
	}
}
