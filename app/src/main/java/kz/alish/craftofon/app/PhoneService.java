package kz.alish.craftofon.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import com.google.gson.JsonObject;

import static kz.alish.craftofon.Pkt.s;

/** Держит связь, когда приложение свёрнуто: звонит, показывает уведомления и не даёт разговору прерваться. */
public class PhoneService extends Service implements Phone.Watcher {
	private static final int LINE = 1, CALL = 2, OTHER = 3;
	static final String DECLINE = "decline", ANSWER = "answer";
	private static boolean running;
	private Phone phone;
	private NotificationManager nm;
	private PowerManager.WakeLock wake;
	private MediaPlayer ring;
	private ToneGenerator tone;
	private int types = -1;
	private String lineText = "";

	static void start(Context c) {
		if (running) return;
		try {
			c.startForegroundService(new Intent(c, PhoneService.class));
		} catch (RuntimeException e) {
			// Android не разрешает запуск из фона: связь остаётся, пока открыт экран
			Log.w(Phone.TAG, "служба", e);
		}
	}

	static void stop(Context c) {
		c.stopService(new Intent(c, PhoneService.class));
	}

	@Override
	public IBinder onBind(Intent i) {
		return null;
	}

	@Override
	public void onCreate() {
		running = true;
		phone = Phone.get(this);
		nm = getSystemService(NotificationManager.class);
		channel("line", "Связь", NotificationManager.IMPORTANCE_LOW);
		channel("calls", "Звонки", NotificationManager.IMPORTANCE_HIGH);
		channel("msgs", "Сообщения", NotificationManager.IMPORTANCE_DEFAULT);
		wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "craftofon:line");
		wake.setReferenceCounted(false);
		phone.watch(this);
		phone.start();
		refresh();
	}

	private void channel(String id, String name, int level) {
		NotificationChannel c = new NotificationChannel(id, name, level);
		if (id.equals("calls")) c.setSound(null, null);   // звонит сама служба
		c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
		nm.createNotificationChannel(c);
	}

	@Override
	public int onStartCommand(Intent i, int f, int id) {
		types = -1;
		refresh();
		if (i != null && DECLINE.equals(i.getAction())) phone.tell(n -> n.hangup());
		return START_STICKY;
	}

	@Override
	public void onDestroy() {
		running = false;
		phone.unwatch(this);
		quiet();
		wake.release();
		nm.cancel(CALL);
	}

	private boolean may(String p) {
		return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
	}

	private PendingIntent open(String action, String peer, int code) {
		return PendingIntent.getActivity(this, code, new Intent(this, MainActivity.class).setAction(action).putExtra("peer", peer).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
	}

	/** Привести уведомления, звук и права службы в соответствие с тем, что происходит. */
	private void refresh() {
		boolean in = phone.call != null, incoming = phone.incoming(), talk = in && !incoming;
		int t = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC;
		if (Build.VERSION.SDK_INT >= 30 && talk) {
			if (may(Manifest.permission.RECORD_AUDIO)) t |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
			if (may(Manifest.permission.CAMERA)) t |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
		}
		String text = talk ? (phone.talking() ? "Идёт разговор: " : "Звоню: ") + phone.nameOf(phone.call.main) : phone.online ? "На связи, жду звонков" : "Нет сети, подключаюсь…";
		if (t != types || !text.equals(lineText)) {
			Notification.Builder b = new Notification.Builder(this, "line").setSmallIcon(R.drawable.note).setContentTitle("Крафтофон").setContentText(text).setOngoing(true).setColor(0xFF3CA03C).setContentIntent(open("open", null, 1));
			if (talk) b.addAction(new Notification.Action.Builder(null, "Завершить", decline()).build());
			try {
				if (Build.VERSION.SDK_INT >= 29) startForeground(LINE, b.build(), t);
				else startForeground(LINE, b.build());
				types = t;
				lineText = text;
			} catch (RuntimeException e) {
				Log.w(Phone.TAG, "уведомление службы", e);
			}
		}
		if (in || phone.background()) wake.acquire();
		else wake.release();
		if (incoming) ringing();
		else {
			nm.cancel(CALL);
			if (ring != null) quiet();
		}
		boolean dial = talk && phone.call.started == 0 && phone.call.ringing && !phone.call.linking;
		if (dial && tone == null) try {
			tone = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, 60);
			tone.startTone(ToneGenerator.TONE_SUP_RINGTONE);
		} catch (RuntimeException ignored) {
		}
		if (!dial && tone != null) {
			tone.release();
			tone = null;
		}
	}

	private PendingIntent decline() {
		return PendingIntent.getService(this, 3, new Intent(this, PhoneService.class).setAction(DECLINE), PendingIntent.FLAG_IMMUTABLE);
	}

	private void ringing() {
		if (ring != null) return;
		String who = phone.nameOf(phone.call.main);
		// приложение открыто — экран звонка и так перед глазами
		if (!MainActivity.visible) nm.notify(CALL, new Notification.Builder(this, "calls").setSmallIcon(R.drawable.note).setContentTitle(who).setContentText(phone.call.video ? "Видеозвонок из Майнкрафта" : "Звонок из Майнкрафта")
				.setCategory(Notification.CATEGORY_CALL).setOngoing(true).setColor(0xFF3CA03C).setFullScreenIntent(open("ring", null, 2), true).setContentIntent(open("ring", null, 2))
				.addAction(new Notification.Action.Builder(null, "Отклонить", decline()).build())
				.addAction(new Notification.Action.Builder(null, "Ответить", open(ANSWER, null, 4)).build()).build());
		ring = new MediaPlayer();
		AudioManager am = getSystemService(AudioManager.class);
		try {
			if (am.getRingerMode() == AudioManager.RINGER_MODE_NORMAL) {
				ring.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
				ring.setDataSource(this, RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE));
				ring.setLooping(true);
				ring.prepare();
				ring.start();
			}
		} catch (Exception e) {
			Log.w(Phone.TAG, "мелодия", e);
		}
		if (am.getRingerMode() != AudioManager.RINGER_MODE_SILENT) getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 900}, 0));
	}

	private void quiet() {
		if (ring != null) ring.release();
		ring = null;
		if (tone != null) tone.release();
		tone = null;
		getSystemService(Vibrator.class).cancel();
	}

	private void show(int id, String title, String text, String peer) {
		nm.notify(peer == null ? title : peer, id, new Notification.Builder(this, "msgs").setSmallIcon(R.drawable.note).setContentTitle(title).setContentText(text).setAutoCancel(true).setColor(0xFF3CA03C).setContentIntent(open("open", peer, peer == null ? 5 : 100 + peer.hashCode() % 10000)).build());
	}

	@Override
	public void changed(String op, JsonObject o, byte[] data) {
		switch (op) {
			case "net", "callstate", "nocall" -> refresh();
			case "msg" -> {
				String peer = s(o, "peer"), type = s(o, "type"), text = s(o, "text");
				if (s(o, "from").equals(phone.me) || peer.equals(phone.watching) || type.equals("call") && !text.startsWith("missed")) return;
				show(OTHER, phone.nameOf(peer), Look.preview(type, text), peer);
			}
			case "toast" -> {
				if (phone.watching == null && !MainActivity.visible) show(OTHER, s(o, "title"), s(o, "text"), null);
			}
			default -> {
			}
		}
	}
}
