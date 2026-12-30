package kz.alish.craftofon.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.google.gson.JsonObject;

import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import kz.alish.craftofon.net.Keys;
import kz.alish.craftofon.net.PhoneNet;

import static kz.alish.craftofon.Pkt.l;
import static kz.alish.craftofon.Pkt.s;
import static kz.alish.craftofon.app.Look.*;

/** Все экраны приложения. */
public class MainActivity extends Activity implements Phone.Watcher {
	static boolean visible;
	private static final int PICK = 7;
	private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

	private Phone phone;
	private FrameLayout root;
	/** Что открыто: main, contact, chat, call, hello. */
	private String screen = "";
	private String peer;
	private int tab;
	private final Map<Long, Bitmap> photos = new HashMap<>();
	private long playing;

	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		Look.init(this);
		phone = Phone.get(this);
		root = new FrameLayout(this);
		root.setBackground(wall());
		setContentView(root);
		phone.watch(this);
		phone.start();
		if (phone.name().isEmpty()) hello();
		else {
			PhoneService.start(this);
			main();
			// повторно созданный экран не должен заново отвечать на старый звонок
			if (b == null) intent(getIntent());
			if (phone.call != null) call();
		}
	}

	@Override
	protected void onNewIntent(Intent i) {
		super.onNewIntent(i);
		intent(i);
	}

	private void intent(Intent i) {
		if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) phone.audio.fake |= i.getBooleanExtra("fake", false);   // проверка без микрофона
		if (phone.name().isEmpty()) return;
		if (PhoneService.ANSWER.equals(i.getAction()) && phone.incoming()) accept(phone.call.video);
		else if (phone.call != null) call();
		else if (i.getStringExtra("peer") != null) chat(i.getStringExtra("peer"));
	}

	@Override
	protected void onStart() {
		super.onStart();
		visible = true;
		if (screen.equals("chat")) {
			phone.watching = peer;
			phone.read(peer);
		}
		if (screen.equals("call")) camera();
	}

	@Override
	protected void onStop() {
		visible = false;
		phone.watching = null;
		phone.audio.memoStop();
		stopCam();
		super.onStop();
	}

	@Override
	protected void onDestroy() {
		phone.unwatch(this);
		stopCam();
		near(false);
		super.onDestroy();
	}

	@Override
	public void onBackPressed() {
		switch (screen) {
			case "chat", "contact" -> main();
			case "call" -> main();
			default -> {
				if (tab != 0 && screen.equals("main")) {
					tab = 0;
					main();
				} else moveTaskToBack(true);
			}
		}
	}

	// ---------- события ----------

	@Override
	public void changed(String op, JsonObject o, byte[] data) {
		switch (op) {
			case "frame" -> {
				ImageView v = views.get(s(o, "from"));
				if (v == null || !screen.equals("call")) return;
				Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length);
				if (b != null) v.setImageBitmap(b);
				got++;
			}
			case "photo" -> {
				long id = l(o, "id");
				if (playing == -id) {
					playing = id;
					phone.audio.memo(data, () -> phone.main.post(() -> {
						if (playing == id) playing = 0;
						if (screen.equals("chat")) fillChat();
					}));
					if (screen.equals("chat")) fillChat();
					return;
				}
				BitmapFactory.Options q = new BitmapFactory.Options();
				q.inJustDecodeBounds = true;
				BitmapFactory.decodeByteArray(data, 0, data.length, q);
				if (q.outWidth < 1 || q.outWidth > 4000 || q.outHeight > 4000) return;
				Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length);
				if (b == null) return;
				photos.put(id, b);
				if (screen.equals("chat")) fillChat();
			}
			case "callstate" -> {
				if (screen.equals("call")) fillCall();
				else if (visible && (callId == null || !callId.equals(phone.call.id))) call();
				else if (screen.equals("main")) main();
			}
			case "ended" -> {
				String why = s(o, "why");
				boolean mine = kz.alish.craftofon.Pkt.z(o, "mine");
				if (visible) toast(switch (why) {
					case "busy" -> "Занято";
					case "nonet" -> "Нет интернета";
					case "away" -> "Не в сети: он не в игре";
					case "noanswer" -> mine ? "Не отвечает" : "Пропущенный звонок";
					case "nolink" -> "Не получилось соединиться";
					case "declined" -> "Звонок отклонён";
					default -> "Звонок завершён";
				});
			}
			case "nocall" -> {
				callId = null;
				views.clear();
				stopCam();
				near(false);
				showLocked(false);
				getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
				if (screen.equals("call")) main();
			}
			case "note" -> toast(s(o, "text"));
			case "clock" -> toast("Проверь время на телефоне: часы сбиты");
			case "toast" -> toast(s(o, "title") + ": " + s(o, "text"));
			case "msg", "ack", "read", "chat" -> {
				if (screen.equals("chat") && s(o, "peer").equals(peer)) fillChat();
				else if (screen.equals("main")) main();
			}
			case "people", "contact", "groups", "net" -> {
				if (screen.equals("main")) main();
				else if (screen.equals("contact")) {
					if (phone.contacts.containsKey(peer)) contact(peer);
					else main();
				} else if (screen.equals("chat") && op.equals("contact")) chatHead();
			}
			default -> {
			}
		}
	}

	private void toast(String t) {
		Toast.makeText(this, t, Toast.LENGTH_SHORT).show();
	}

	private void show(String name, View v) {
		boolean same = screen.equals(name);
		if (screen.equals("call") && !name.equals("call")) stopCam();
		if (!name.equals("chat")) {
			phone.watching = null;
			if (screen.equals("chat")) {
				getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
				phone.audio.memoStop();
			}
		}
		screen = name;
		root.removeAllViews();
		root.addView(v, new FrameLayout.LayoutParams(MATCH, MATCH));
		if (!same) {
			v.setAlpha(0.3f);
			v.animate().alpha(1).setDuration(140);
		}
	}

	// ---------- первый запуск ----------

	private EditText field(String hint, String value, int max) {
		EditText e = new EditText(this);
		e.setHint(hint);
		e.setText(value);
		e.setTextColor(TEXT);
		e.setHintTextColor(0xFF70707A);
		e.setTextSize(18);
		e.setBackground(panel(0xFF0C0C0E, LINE));
		e.setPadding(px(12), px(11), px(12), px(11));
		e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});
		return e;
	}

	private void hello() {
		LinearLayout c = col(this);
		c.setGravity(Gravity.CENTER);
		c.setPadding(px(26), px(20), px(26), px(20));
		TextView t = title(this, "Крафтофон", 40, 0xFF6FE06F);
		c.addView(t, lp(WRAP, WRAP, 0));
		TextView a = text(this, "Звони друзьям прямо в Майнкрафт. У них должен стоять мод «Крафтофон».", 16, DIM);
		a.setGravity(Gravity.CENTER);
		c.addView(a, lp(MATCH, WRAP, 0, 0, 10, 0, 26));
		c.addView(title(this, "Как тебя зовут?", 20, TEXT), lp(MATCH, WRAP, 0, 0, 0, 0, 8));
		EditText e = field("например finioxx_tel", "", 16);
		e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		e.setContentDescription("Имя");
		c.addView(e, lp(MATCH, WRAP, 0));
		c.addView(text(this, "Латиница, цифры и _. Не бери точно такой же ник, как в игре: друзья увидят два одинаковых контакта.", 14, DIM), lp(MATCH, WRAP, 0, 0, 8, 0, 20));
		c.addView(button(this, "Начать", GREEN, v -> {
			String n = e.getText().toString().trim();
			if (!good(n)) return;
			phone.prefs.edit().putString("name", n).apply();
			phone.renamed();
			PhoneService.start(this);
			getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
			List<String> p = new ArrayList<>(List.of(Manifest.permission.RECORD_AUDIO));
			if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS);
			requestPermissions(p.toArray(new String[0]), 1);
			main();
		}), lp(MATCH, WRAP, 0));
		ScrollView sv = new ScrollView(this);
		sv.setFillViewport(true);
		sv.addView(c);
		show("hello", sv);
	}

	private boolean good(String n) {
		if (n.matches("[A-Za-z0-9_]{2,16}")) return true;
		toast("Имя: 2–16 символов, только латиница, цифры и _");
		return false;
	}

	// ---------- главный экран ----------

	private int scrollY;

	private void main() {
		if (screen.equals("main") && root.getChildCount() > 0) {
			ScrollView o = root.findViewWithTag("scroll");
			if (o != null) scrollY = o.getScrollY();
		} else scrollY = 0;
		LinearLayout c = col(this);
		LinearLayout head = row(this);
		head.setPadding(px(16), px(12), px(16), px(8));
		head.addView(title(this, "Крафтофон", 26, TEXT), lp(0, WRAP, 1));
		TextView net = title(this, phone.online ? "на связи" : "нет сети", 15, phone.online ? 0xFF6FE06F : 0xFFFF7A6A);
		head.addView(net);
		c.addView(head);
		if (phone.call != null) c.addView(button(this, "Вернуться к звонку: " + phone.nameOf(phone.call.main), GREEN, v -> call()), lp(MATCH, WRAP, 0, 12, 0, 12, 8));
		ScrollView sv = new ScrollView(this);
		sv.setTag("scroll");
		LinearLayout l = col(this);
		l.setPadding(px(12), px(2), px(12), px(16));
		switch (tab) {
			case 0 -> book(l);
			case 1 -> recent(l);
			default -> options(l);
		}
		sv.addView(l);
		c.addView(sv, lp(MATCH, 0, 1));
		int keep = scrollY;
		sv.post(() -> sv.scrollTo(0, keep));
		LinearLayout bar = row(this);
		bar.setBackground(panel(0xFF202026, 0xFF000000));
		bar.setPadding(px(6), px(6), px(6), px(6));
		String[] n = {"Книжка", "Недавние", "Опции"};
		int unread = 0;
		for (Phone.Chat x : phone.chats.values()) unread += x.unread(phone.me);
		for (int i = 0; i < 3; i++) {
			int k = i;
			TextView b = button(this, n[i] + (i == 1 && unread > 0 ? " " + unread : ""), tab == i ? GREEN : GRAY, v -> {
				tab = k;
				screen = "";
				main();
			});
			b.setPadding(px(4), px(12), px(4), px(12));
			b.setTextSize(13);
			one(b);
			bar.addView(b, lp(0, WRAP, 1, 3, 0, 3, 0));
		}
		c.addView(bar);
		show("main", c);
	}

	private void section(LinearLayout l, String s) {
		l.addView(title(this, s, 15, DIM), lp(MATCH, WRAP, 0, 4, 14, 0, 6));
	}

	private void hint(LinearLayout l, String s) {
		l.addView(text(this, s, 15, DIM), lp(MATCH, WRAP, 0, 4, 2, 4, 6));
	}

	private IconView act(String icon, int color, String about, Runnable r) {
		IconView v = new IconView(this, icon, color, about);
		v.setOnClickListener(x -> r.run());
		return v;
	}

	private LinearLayout person(String id, String name, String tex, String sub, int color) {
		LinearLayout r = row(this);
		r.setBackground(panel(PANEL, 0xFF000000));
		r.setPadding(px(9), px(9), px(9), px(9));
		Face f = new Face(this);
		f.set(name, tex);
		r.addView(f, lp(44, 44, 0, 0, 0, 11, 0));
		LinearLayout t = col(this);
		t.addView(one(title(this, name, 19, TEXT)));
		t.addView(one(text(this, sub, 14, color)));
		r.addView(t, lp(0, WRAP, 1));
		return r;
	}

	private void book(LinearLayout l) {
		l.addView(button(this, "+ Добавить друга", GREEN, v -> addFriend()), lp(MATCH, WRAP, 0, 0, 4, 0, 4));
		if (!phone.requests.isEmpty()) section(l, "ХОТЯТ В КНИЖКУ");
		for (Phone.Request q : phone.requests) {
			LinearLayout r = person(q.id(), q.name(), "", Keys.pretty(q.id()), DIM);
			r.addView(act("ok", GREEN, "Принять " + q.name(), () -> phone.tell(n -> n.allow(q.pub(), true))), lp(44, 44, 0, 6, 0, 0, 0));
			r.addView(act("x", RED, "Отклонить " + q.name(), () -> phone.tell(n -> n.allow(q.pub(), false))), lp(44, 44, 0, 6, 0, 0, 0));
			l.addView(r, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		}
		if (!phone.asks.isEmpty()) section(l, "ЖДУ ОТВЕТА");
		for (String a : phone.asks) {
			LinearLayout r = person("", a.matches("\\d{12}") ? Keys.pretty(a) : a, "", "увидит просьбу, когда зайдёт в игру", DIM);
			r.addView(act("x", GRAY, "Отменить " + a, () -> phone.tell(n -> n.unask(a))), lp(44, 44, 0, 6, 0, 0, 0));
			l.addView(r, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		}
		List<Phone.Contact> f = new ArrayList<>();
		for (Phone.Contact c : phone.contacts.values()) if (!c.id.equals(PhoneNet.HELPER)) f.add(c);
		f.sort((a, b) -> a.online != b.online ? a.online ? -1 : 1 : a.name.compareToIgnoreCase(b.name));
		section(l, "ДРУЗЬЯ");
		if (f.isEmpty()) hint(l, "Пока никого. Нажми «Добавить друга» и впиши ник друга из игры. Он увидит просьбу в своём Крафтофоне и примет её, после этого можно звонить.");
		for (Phone.Contact c : f) {
			LinearLayout r = person(c.id, c.name, c.tex, c.online ? "в игре" : c.saved && c.theirs ? "не в игре" : c.saved ? "ещё не сохранил тебя" : "не в книжке", c.online ? 0xFF6FE06F : DIM);
			r.setOnClickListener(v -> contact(c.id));
			callButtons(r, c.id, c.name);
			l.addView(r, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		}
		if (!phone.groups.isEmpty()) section(l, "ГРУППЫ");
		for (Phone.Group g : phone.groups.values()) {
			LinearLayout r = person(g.id(), g.name(), "", g.members().size() + " чел.", DIM);
			r.setOnClickListener(v -> chat(g.id()));
			callButtons(r, g.id(), g.name());
			l.addView(r, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		}
		section(l, "ПРОВЕРКА");
		LinearLayout r = person(PhoneNet.HELPER, "Проверка связи", "", "повторит твой голос", DIM);
		callButtons(r, PhoneNet.HELPER, "Проверка связи");
		l.addView(r, lp(MATCH, WRAP, 0));
	}

	private void callButtons(LinearLayout r, String id, String name) {
		if (!id.equals(PhoneNet.HELPER)) r.addView(act("chat", BLUE, "Чат " + name, () -> chat(id)), lp(44, 44, 0, 6, 0, 0, 0));
		r.addView(act("video", PURPLE, "Видео " + name, () -> dial(id, true)), lp(44, 44, 0, 6, 0, 0, 0));
		r.addView(act("phone", GREEN, "Звонок " + name, () -> dial(id, false)), lp(44, 44, 0, 6, 0, 0, 0));
	}

	private void addFriend() {
		EditText e = field("ник или номер", "", 20);
		e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		dialog("Добавить друга", "Ник друга в игре или его номер из 12 цифр. Он увидит просьбу, когда будет в игре.", e, "Отправить", () -> phone.tell(n -> n.add(e.getText().toString())));
	}

	private void dialog(String title, String about, View extra, String yes, Runnable r) {
		LinearLayout c = col(this);
		c.setPadding(px(18), px(16), px(18), px(16));
		c.setBackground(panel(0xFF24242A, 0xFF000000));
		c.addView(title(this, title, 22, TEXT));
		c.addView(text(this, about, 15, DIM), lp(MATCH, WRAP, 0, 0, 8, 0, 12));
		if (extra != null) c.addView(extra, lp(MATCH, WRAP, 0, 0, 0, 0, 14));
		AlertDialog d = new AlertDialog.Builder(this).setView(c).create();
		LinearLayout b = row(this);
		b.addView(button(this, "Отмена", GRAY, v -> d.dismiss()), lp(0, WRAP, 1, 0, 0, 8, 0));
		b.addView(button(this, yes, GREEN, v -> {
			d.dismiss();
			r.run();
		}), lp(0, WRAP, 1));
		c.addView(b);
		if (d.getWindow() != null) d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
		d.show();
	}

	private static String when(long t) {
		Date d = new Date(t);
		boolean today = new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(d).equals(new SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(new Date()));
		return new SimpleDateFormat(today ? "HH:mm" : "d MMM", new Locale("ru")).format(d);
	}

	private void recent(LinearLayout l) {
		List<Map.Entry<String, Phone.Chat>> a = new ArrayList<>(phone.chats.entrySet());
		a.removeIf(e -> e.getValue().msgs.isEmpty() || e.getKey().equals(PhoneNet.HELPER));
		a.sort((x, y) -> Long.compare(last(y.getValue()).time, last(x.getValue()).time));
		section(l, "ЗВОНКИ И СООБЩЕНИЯ");
		if (a.isEmpty()) hint(l, "Пока пусто.");
		for (Map.Entry<String, Phone.Chat> e : a) {
			Phone.Msg m = last(e.getValue());
			int n = e.getValue().unread(phone.me);
			Phone.Contact c = phone.contacts.get(e.getKey());
			LinearLayout r = person(e.getKey(), phone.nameOf(e.getKey()), c == null ? "" : c.tex, when(m.time) + " · " + preview(m.type, m.text), m.type.equals("call") && m.text.startsWith("missed") ? 0xFFFF7A6A : n > 0 ? TEXT : DIM);
			if (n > 0) {
				TextView t = title(this, "" + n, 16, 0xFFFFFFFF);
				t.setBackground(bevel(RED, false));
				t.setPadding(px(9), px(4), px(9), px(4));
				r.addView(t, lp(WRAP, WRAP, 0, 6, 0, 0, 0));
			}
			r.addView(act("phone", GREEN, "Перезвонить " + phone.nameOf(e.getKey()), () -> dial(e.getKey(), false)), lp(44, 44, 0, 6, 0, 0, 0));
			r.setOnClickListener(v -> chat(e.getKey()));
			l.addView(r, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		}
	}

	private static Phone.Msg last(Phone.Chat c) {
		return c.msgs.get(c.msgs.size() - 1);
	}

	private void toggle(LinearLayout l, String name, String about, boolean on, java.util.function.Consumer<Boolean> r) {
		LinearLayout k = row(this);
		k.setBackground(panel(PANEL, 0xFF000000));
		k.setPadding(px(12), px(10), px(10), px(10));
		LinearLayout t = col(this);
		t.addView(title(this, name, 17, TEXT));
		t.addView(text(this, about, 14, DIM));
		k.addView(t, lp(0, WRAP, 1, 0, 0, 8, 0));
		@SuppressLint("UseSwitchCompatOrMaterialCode") Switch s = new Switch(this);
		s.setChecked(on);
		s.setOnCheckedChangeListener((v, x) -> r.accept(x));
		k.addView(s);
		l.addView(k, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
	}

	@SuppressLint("BatteryLife")
	private void options(LinearLayout l) {
		section(l, "МОЙ НОМЕР");
		LinearLayout r = person(phone.me, phone.name(), "", phone.me.isEmpty() ? "…" : Keys.pretty(phone.me), 0xFF6FE06F);
		r.addView(act("copy", BLUE, "Скопировать номер", () -> {
			getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("номер", Keys.pretty(phone.me)));
			toast("Номер скопирован");
		}), lp(44, 44, 0, 6, 0, 0, 0));
		l.addView(r, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		hint(l, "Друг может сам добавить тебя: в моде «Друзья» → «Добавить друга» → твоё имя или этот номер.");
		l.addView(button(this, "Сменить имя", GRAY, v -> {
			EditText e = field("имя", phone.name(), 16);
			dialog("Сменить имя", "Латиница, цифры и _.", e, "Сохранить", () -> {
				String n = e.getText().toString().trim();
				if (!good(n)) return;
				phone.prefs.edit().putString("name", n).apply();
				phone.renamed();
				main();
			});
		}), lp(MATCH, WRAP, 0, 0, 2, 0, 6));
		section(l, "ЗВОНКИ");
		toggle(l, "Ждать звонков в фоне", "Приложение звонит, даже когда закрыто. Немного тратит батарею.", phone.background(), x -> {
			phone.prefs.edit().putBoolean("background", x).apply();
			PhoneService.stop(this);
			phone.main.postDelayed(() -> PhoneService.start(this), 300);
		});
		toggle(l, "Меня можно найти по имени", "Если выключить, добавить тебя можно только по номеру.", phone.findable(), x -> {
			phone.prefs.edit().putBoolean("findable", x).apply();
			phone.renamed();
		});
		if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) l.addView(button(this, "Разрешить работу в фоне", GOLD, v -> {
			try {
				startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
			} catch (RuntimeException e) {
				appSettings();
			}
		}), lp(MATCH, WRAP, 0, 0, 2, 0, 6));
		if (Build.MANUFACTURER.toLowerCase(Locale.ROOT).matches("xiaomi|redmi|poco")) {
			l.addView(button(this, "Включить автозапуск (Redmi)", GOLD, v -> {
				try {
					startActivity(new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"));
				} catch (RuntimeException e) {
					appSettings();
				}
			}), lp(MATCH, WRAP, 0, 0, 2, 0, 6));
			l.addView(button(this, "Показ на экране блокировки", GOLD, v -> {
				try {
					startActivity(new Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", getPackageName()));
				} catch (RuntimeException e) {
					appSettings();
				}
			}), lp(MATCH, WRAP, 0, 0, 2, 0, 6));
			hint(l, "На Redmi без автозапуска система закрывает приложение, и звонки не приходят.");
		}
		if (!phone.blocked.isEmpty()) section(l, "ЗАБЛОКИРОВАНЫ");
		for (Phone.Request b : phone.blocked) {
			LinearLayout k = person(b.id(), b.name(), "", Keys.pretty(b.id()), DIM);
			k.addView(act("ok", GREEN, "Разблокировать " + b.name(), () -> phone.tell(n -> n.unblock(b.pub()))), lp(44, 44, 0, 6, 0, 0, 0));
			l.addView(k, lp(MATCH, WRAP, 0, 0, 0, 0, 6));
		}
		hint(l, "Крафтофон для Android 1.0");
	}

	private void appSettings() {
		startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
	}

	// ---------- человек ----------

	private LinearLayout bar(String name) {
		LinearLayout h = row(this);
		h.setPadding(px(8), px(8), px(8), px(8));
		h.setBackgroundColor(0xFF202026);
		h.addView(act("back", GRAY, "Назад", this::onBackPressed), lp(44, 44, 0, 0, 0, 10, 0));
		h.addView(one(title(this, name, 21, TEXT)), lp(0, WRAP, 1));
		return h;
	}

	private void contact(String id) {
		Phone.Contact c = phone.contacts.get(id);
		if (c == null) return;
		peer = id;
		LinearLayout l = col(this);
		l.addView(bar(c.name));
		LinearLayout in = col(this);
		in.setGravity(Gravity.CENTER_HORIZONTAL);
		in.setPadding(px(16), px(22), px(16), px(16));
		Face f = new Face(this);
		f.set(c.name, c.tex);
		in.addView(f, lp(120, 120, 0));
		in.addView(title(this, c.name, 30, TEXT), lp(WRAP, WRAP, 0, 0, 12, 0, 0));
		in.addView(text(this, c.online ? "в игре" : "не в игре", 17, c.online ? 0xFF6FE06F : DIM));
		in.addView(text(this, Keys.pretty(id), 15, DIM), lp(WRAP, WRAP, 0, 0, 2, 0, 16));
		if (c.twin) in.addView(text(this, "Под этим ником есть ещё один телефон. Проверь номер, прежде чем доверять.", 14, 0xFFFFC94D), lp(MATCH, WRAP, 0, 0, 0, 0, 12));
		LinearLayout b = row(this);
		b.setGravity(Gravity.CENTER);
		b.addView(act("phone", GREEN, "Звонок", () -> dial(id, false)), lp(68, 68, 0, 8, 0, 8, 0));
		b.addView(act("video", PURPLE, "Видео", () -> dial(id, true)), lp(68, 68, 0, 8, 0, 8, 0));
		b.addView(act("chat", BLUE, "Чат", () -> chat(id)), lp(68, 68, 0, 8, 0, 8, 0));
		in.addView(b, lp(MATCH, WRAP, 0, 0, 0, 0, 20));
		if (!(c.saved && c.theirs)) in.addView(text(this, c.saved ? "Он ещё не сохранил тебя. Звонить можно, когда сохраните друг друга." : "Его нет в твоей книжке.", 15, DIM), lp(MATCH, WRAP, 0, 0, 0, 0, 10));
		if (!c.saved) in.addView(button(this, "Сохранить в книжку", GREEN, v -> phone.tell(n -> n.keep(id, true))), lp(MATCH, WRAP, 0, 0, 0, 0, 8));
		toggle(in, "Быстрая связь", "Меньше задержка, видео чётче. Должны включить оба. Друг сможет узнать твой IP, поэтому только для своих.", c.direct, x -> phone.tell(n -> n.direct(id, x)));
		LinearLayout d = row(this);
		d.addView(button(this, "Удалить", GRAY, v -> dialog("Удалить " + c.name + "?", "Переписка тоже удалится.", null, "Удалить", () -> {
			main();
			phone.tell(n -> n.remove(id));
		})), lp(0, WRAP, 1, 0, 0, 6, 0));
		d.addView(button(this, "Блок", RED, v -> dialog("Заблокировать " + c.name + "?", "Он не сможет звонить и писать.", null, "Блок", () -> {
			main();
			phone.tell(n -> n.block(id));
		})), lp(0, WRAP, 1));
		in.addView(d, lp(MATCH, WRAP, 0, 0, 8, 0, 0));
		ScrollView s = new ScrollView(this);
		s.addView(in);
		l.addView(s, lp(MATCH, 0, 1));
		show("contact", l);
	}

	// ---------- переписка ----------

	private LinearLayout list, chatBar;
	private ScrollView chatScroll;

	private void chat(String id) {
		peer = id;
		LinearLayout l = col(this);
		chatBar = row(this);
		l.addView(chatBar);
		chatScroll = new ScrollView(this);
		list = col(this);
		list.setPadding(px(10), px(10), px(10), px(10));
		chatScroll.addView(list);
		l.addView(chatScroll, lp(MATCH, 0, 1));
		LinearLayout b = row(this);
		b.setBackgroundColor(0xFF202026);
		b.setPadding(px(8), px(8), px(8), px(8));
		b.addView(act("picture", BLUE, "Отправить фото", () -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), PICK)), lp(46, 46, 0, 0, 0, 7, 0));
		EditText e = field("Сообщение", "", 256);
		e.setMaxLines(4);
		e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
		e.setImeOptions(EditorInfo.IME_ACTION_SEND);
		b.addView(e, lp(0, WRAP, 1, 0, 0, 7, 0));
		Runnable send = () -> {
			String t = e.getText().toString().trim();
			if (t.isEmpty()) return;
			phone.tell(n -> n.text(id, t));
			e.setText("");
		};
		e.setOnEditorActionListener((v, a, k) -> {
			if (a != EditorInfo.IME_ACTION_SEND) return false;
			send.run();
			return true;
		});
		b.addView(act("send", GREEN, "Отправить", send), lp(46, 46, 0));
		l.addView(b);
		show("chat", l);
		chatHead();
		if (visible) {
			phone.watching = id;
			phone.read(id);
		}
		fillChat();
	}

	private void chatHead() {
		chatBar.removeAllViews();
		LinearLayout h = bar(phone.nameOf(peer));
		h.addView(act("video", PURPLE, "Видео", () -> dial(peer, true)), lp(44, 44, 0, 6, 0, 0, 0));
		h.addView(act("phone", GREEN, "Звонок", () -> dial(peer, false)), lp(44, 44, 0, 6, 0, 0, 0));
		chatBar.addView(h, lp(MATCH, WRAP, 1));
	}

	private void fillChat() {
		list.removeAllViews();
		Phone.Chat c = phone.chats.get(peer);
		if (c == null || c.msgs.isEmpty()) {
			hint(list, "Напиши первым. Сообщение придёт прямо в игру.");
			return;
		}
		for (Phone.Msg m : c.msgs) {
			boolean my = m.from.equals(phone.me);
			LinearLayout b = tight(this);
			b.setPadding(px(11), px(8), px(11), px(7));
			boolean call = m.type.equals("call");
			b.setBackground(panel(call ? 0xFF202026 : my ? 0xFF2D6B2D : PANEL, 0xFF000000));
			if (!my && phone.groups.containsKey(peer)) b.addView(title(this, phone.nameOf(m.from), 14, 0xFF7FD3FF));
			switch (m.type) {
				case "photo" -> {
					Bitmap p = photos.get(m.id);
					if (p == null) {
						b.addView(text(this, "Фото…", 16, DIM));
						phone.tell(n -> n.loadPhoto(m.id));
						photos.put(m.id, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888));
					} else if (p.getWidth() > 1) {
						ImageView v = new ImageView(this);
						v.setImageBitmap(p);
						v.setAdjustViewBounds(true);
						b.addView(v, lp(220, WRAP, 0));
						v.setOnClickListener(x -> big(p));
					} else b.addView(text(this, "Фото…", 16, DIM));
				}
				case "voice" -> {
					LinearLayout r = row(this);
					r.addView(act(playing == m.id ? "stop" : "play", GREEN, "Слушать", () -> {
						if (playing == m.id) {
							phone.audio.memoStop();
							playing = 0;
							fillChat();
						} else {
							playing = -m.id;
							phone.tell(n -> n.loadPhoto(m.id));
						}
					}), lp(42, 42, 0, 0, 0, 10, 0));
					r.addView(text(this, "Голосовое, " + m.text + " с", 16, TEXT));
					b.addView(r);
				}
				case "clip" -> b.addView(text(this, "Кружок, " + m.text + " с. Смотри в игре", 16, TEXT));
				default -> {
					TextView t = text(this, call || !m.type.equals("text") ? preview(m.type, m.text) : m.text, 17, call && m.text.startsWith("missed") ? 0xFFFF7A6A : TEXT);
					t.setTextIsSelectable(!call);
					b.addView(t);
				}
			}
			TextView t = text(this, when(m.time) + (my && !call ? !m.ok ? " · ждёт" : m.id <= c.peerRead ? " · прочитано" : " · дошло" : ""), 12, 0xFFC0C0C8);
			b.addView(t, lp(WRAP, WRAP, 0, 0, 3, 0, 0));
			LinearLayout.LayoutParams p = lp(WRAP, WRAP, 0, my ? 46 : 0, 0, my ? 0 : 46, 7);
			p.gravity = my ? Gravity.END : Gravity.START;
			list.addView(b, p);
		}
		chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
	}

	private void big(Bitmap p) {
		ImageView v = new ImageView(this);
		v.setImageBitmap(p);
		v.setAdjustViewBounds(true);
		AlertDialog d = new AlertDialog.Builder(this).setView(v).create();
		v.setOnClickListener(x -> d.dismiss());
		if (d.getWindow() != null) d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
		d.show();
		if (d.getWindow() != null) d.getWindow().setLayout(MATCH, WRAP);
	}

	@Override
	protected void onActivityResult(int code, int res, Intent i) {
		super.onActivityResult(code, res, i);
		if (code != PICK || res != RESULT_OK || i == null || i.getData() == null || peer == null) return;
		String to = peer;
		Uri u = i.getData();
		new Thread(() -> {
			try {
				Bitmap b;
				if (Build.VERSION.SDK_INT >= 28) b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), u), (d, info, s) -> {
					float k = Math.min(1, 900f / Math.max(info.getSize().getWidth(), info.getSize().getHeight()));
					d.setTargetSize(Math.max(1, Math.round(info.getSize().getWidth() * k)), Math.max(1, Math.round(info.getSize().getHeight() * k)));
					d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
				});
				else try (var in = getContentResolver().openInputStream(u)) {
					BitmapFactory.Options o = new BitmapFactory.Options();
					o.inSampleSize = 4;
					b = BitmapFactory.decodeStream(in, null, o);
				}
				// мод принимает до 60 КБ
				for (int size = 900; b != null && size > 200; size = size * 3 / 4) {
					float k = Math.min(1, (float) size / Math.max(b.getWidth(), b.getHeight()));
					Bitmap s = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
					for (int q = 80; q >= 35; q -= 15) {
						ByteArrayOutputStream o = new ByteArrayOutputStream();
						s.compress(Bitmap.CompressFormat.JPEG, q, o);
						if (o.size() < 58_000) {
							phone.tell(n -> n.photo(to, o.toByteArray()));
							return;
						}
					}
				}
			} catch (Exception e) {
				Log.w(Phone.TAG, "фото", e);
			}
			phone.main.post(() -> toast("Не получилось открыть это фото"));
		}).start();
	}

	// ---------- звонок ----------

	private final Map<String, ImageView> views = new HashMap<>();
	private String callId;
	private Cam cam;
	private ImageView self;
	private FrameLayout stage;
	private TextView callState;
	private LinearLayout callBar;
	private String layout = "";
	private int got;
	private Runnable after;
	private PowerManager.WakeLock near;

	private boolean may(String p) {
		return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
	}

	/** Сделать, когда разрешены микрофон (и камера для видео). Без камеры звонок идёт голосом. */
	private void permit(boolean video, Runnable r) {
		List<String> p = new ArrayList<>();
		if (!may(Manifest.permission.RECORD_AUDIO)) p.add(Manifest.permission.RECORD_AUDIO);
		if (video && !may(Manifest.permission.CAMERA)) p.add(Manifest.permission.CAMERA);
		if (p.isEmpty()) r.run();
		else {
			after = r;
			requestPermissions(p.toArray(new String[0]), 2);
		}
	}

	@Override
	public void onRequestPermissionsResult(int code, String[] p, int[] g) {
		super.onRequestPermissionsResult(code, p, g);
		if (code != 2 || after == null) return;
		Runnable r = after;
		after = null;
		if (may(Manifest.permission.RECORD_AUDIO)) r.run();
		else {
			toast("Без микрофона тебя не услышат. Разреши его в настройках");
			appSettings();
		}
	}

	private void dial(String id, boolean video) {
		if (phone.call != null) {
			call();
			return;
		}
		permit(video, () -> {
			boolean v = video && may(Manifest.permission.CAMERA);
			phone.audio.loud(v);
			phone.tell(n -> n.dial(id, v));
		});
	}

	private void accept(boolean video) {
		permit(video, () -> {
			boolean v = video && may(Manifest.permission.CAMERA);
			phone.audio.loud(v);
			phone.tell(n -> n.accept(v));
			call();
		});
	}

	private void showLocked(boolean on) {
		if (Build.VERSION.SDK_INT >= 27) {
			setShowWhenLocked(on);
			setTurnScreenOn(on);
		} else if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
		else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
	}

	/** Гасить экран у уха во время обычного разговора. */
	private void near(boolean on) {
		if (near == null) {
			PowerManager pm = getSystemService(PowerManager.class);
			if (!on || !pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return;
			near = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "craftofon:near");
			near.setReferenceCounted(false);
		}
		if (on && !near.isHeld()) near.acquire(4 * 3600_000L);
		if (!on && near.isHeld()) near.release();
	}

	private void call() {
		if (phone.call == null) return;
		callId = phone.call.id;
		showLocked(true);
		getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		LinearLayout l = col(this);
		LinearLayout h = row(this);
		h.setPadding(px(8), px(8), px(8), px(6));
		h.addView(act("down", GRAY, "Свернуть", this::onBackPressed), lp(44, 44, 0, 0, 0, 10, 0));
		LinearLayout t = col(this);
		t.addView(one(title(this, phone.nameOf(phone.call.main), 23, TEXT)));
		callState = text(this, "", 15, DIM);
		t.addView(callState);
		h.addView(t, lp(0, WRAP, 1));
		l.addView(h);
		stage = new FrameLayout(this);
		l.addView(stage, lp(MATCH, 0, 1));
		callBar = row(this);
		callBar.setGravity(Gravity.CENTER);
		callBar.setPadding(px(4), px(14), px(4), px(22));
		l.addView(callBar);
		layout = "";
		show("call", l);
		fillCall();
		clock();
	}

	private void clock() {
		if (!screen.equals("call") || phone.call == null || callState == null) return;
		Phone.Call c = phone.call;
		String s;
		if (phone.incoming()) s = c.video ? "Видеозвонок" : "Звонит тебе";
		else if (c.started != 0) {
			long t = (System.currentTimeMillis() - c.started) / 1000;
			s = String.format(Locale.ROOT, "%d:%02d", t / 60, t % 60) + (c.mode == 1 ? " · напрямую" : c.mode == 2 ? " · запасной путь" : " · восстанавливаю связь…");
			if (phone.audio.error != null) s += " · " + phone.audio.error;
		} else s = c.linking ? "Соединяю…" : c.ringing ? "Звоню, у него звонит" : "Звоню…";
		callState.setText(s);
		for (Map.Entry<String, View> e : names.entrySet()) e.getValue().setAlpha(phone.audio.talking(e.getKey(), e.getKey().equals(phone.me)) ? 1f : 0.65f);
		callState.removeCallbacks(tick);
		callState.postDelayed(tick, 300);
	}

	private final Runnable tick = this::clock;
	private final Map<String, View> names = new HashMap<>();

	private void fillCall() {
		Phone.Call c = phone.call;
		if (c == null) return;
		Phone.Member me = phone.mine();
		StringBuilder key = new StringBuilder(phone.incoming() + "|" + me.video + me.muted + phone.audio.loud());
		for (Phone.Member m : c.members) key.append(m.id).append(m.in).append(m.video).append(m.muted);
		if (key.toString().equals(layout)) return;
		layout = key.toString();
		near(!phone.incoming() && me.video == 0 && !phone.audio.loud());
		stage.removeAllViews();
		names.clear();
		Map<String, ImageView> old = new HashMap<>(views);
		views.clear();
		List<Phone.Member> o = new ArrayList<>(c.members);
		o.remove(me);
		LinearLayout grid = col(this);
		int cols = o.size() > 2 ? 2 : 1;
		LinearLayout r = null;
		for (int i = 0; i < o.size(); i++) {
			if (i % cols == 0) grid.addView(r = row(this), lp(MATCH, 0, 1));
			Phone.Member m = o.get(i);
			FrameLayout f = new FrameLayout(this);
			f.setBackground(panel(0xFF1B1B20, 0xFF000000));
			f.setPadding(px(2), px(2), px(2), px(2));
			if (m.video != 0 && m.in && !phone.incoming()) {
				ImageView v = new ImageView(this);
				v.setScaleType(ImageView.ScaleType.FIT_CENTER);
				if (old.get(m.id) != null) v.setImageDrawable(old.get(m.id).getDrawable());
				views.put(m.id, v);
				f.addView(v, new FrameLayout.LayoutParams(MATCH, MATCH));
			} else {
				Face face = new Face(this);
				Phone.Contact k = phone.contacts.get(m.id);
				face.set(m.name, k == null ? "" : k.tex);
				int z = px(o.size() > 1 ? 84 : 150);
				f.addView(face, new FrameLayout.LayoutParams(z, z, Gravity.CENTER));
			}
			TextView n = title(this, m.name + (m.muted ? " · без звука" : "") + (!m.in ? " · ещё не ответил" : ""), 16, 0xFFFFFFFF);
			n.setBackgroundColor(0xB0000000);
			n.setPadding(px(8), px(4), px(8), px(4));
			if (!phone.incoming()) f.addView(n, new FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM | Gravity.START));
			names.put(m.id, n);
			r.addView(f, lp(0, MATCH, 1, 4, 4, 4, 4));
		}
		stage.addView(grid, new FrameLayout.LayoutParams(MATCH, MATCH));
		self = null;
		if (me.video != 0) {
			self = new ImageView(this);
			self.setBackground(panel(0xFF000000, 0xFF6FE06F));
			self.setPadding(px(2), px(2), px(2), px(2));
			FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(99), px(131), Gravity.BOTTOM | Gravity.END);
			p.setMargins(0, 0, px(12), px(12));
			stage.addView(self, p);
			self.setOnClickListener(v -> {
				if (cam != null) cam.flip();
			});
		}
		callBar.removeAllViews();
		if (phone.incoming()) {
			big("hang", RED, "Отклонить", () -> phone.tell(n -> n.hangup()));
			if (c.video) big("video", PURPLE, "С видео", () -> accept(true));
			big("phone", GREEN, "Ответить", () -> accept(false));
		} else {
			big("mic", me.muted ? RED : GRAY, me.muted ? "Без звука" : "Микрофон", () -> phone.tell(n -> n.state(me.video, !me.muted)));
			big("speaker", phone.audio.loud() ? GREEN : GRAY, "Динамик", () -> {
				phone.audio.loud(!phone.audio.loud());
				layout = "";
				fillCall();
			});
			big("video", me.video != 0 ? GREEN : GRAY, "Камера", () -> permit(true, () -> {
				if (!may(Manifest.permission.CAMERA)) return;
				if (me.video == 0) phone.audio.loud(true);
				phone.tell(n -> n.state(me.video == 0 ? 1 : 0, me.muted));
			}));
			if (me.video != 0) big("flip", GRAY, "Повернуть", () -> {
				if (cam != null) cam.flip();
			});
			big("hang", RED, "Завершить", () -> phone.tell(n -> n.hangup()));
		}
		camera();
	}

	private void big(String icon, int color, String name, Runnable r) {
		LinearLayout c = col(this);
		c.setGravity(Gravity.CENTER);
		c.addView(act(icon, color, name, r), lp(58, 58, 0));
		TextView t = one(text(this, name, 12, DIM));
		t.setGravity(Gravity.CENTER);
		t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		c.addView(t, lp(MATCH, WRAP, 0, 0, 5, 0, 0));
		callBar.addView(c, lp(0, WRAP, 1));
	}

	private void camera() {
		Phone.Member me = phone.mine();
		boolean want = visible && screen.equals("call") && me != null && me.in && me.video != 0 && may(Manifest.permission.CAMERA);
		if (!want) stopCam();
		else if (cam == null) cam = new Cam(phone, b -> phone.main.post(() -> {
			if (self == null || cam == null) return;
			self.setScaleX(cam.front() ? -1 : 1);
			self.setImageBitmap(b);
		}));
	}

	private void stopCam() {
		if (cam == null) return;
		Log.i(Phone.TAG, "видео: отправлено " + cam.sent + ", принято " + got);
		cam.close();
		cam = null;
	}
}
