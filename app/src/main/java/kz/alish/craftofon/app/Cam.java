package kz.alish.craftofon.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.graphics.YuvImage;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.function.Consumer;

/** Камера телефона для видеозвонка: вертикальные кадры 3:4 в JPEG, такие же, какие шлёт мод. Работает со старым Camera API: он есть на всех телефонах. */
@SuppressWarnings("deprecation")
final class Cam {
	private static final int LIMIT = 55_000, SMALL = 4400;
	private final Phone phone;
	private final Consumer<Bitmap> preview;
	private final HandlerThread th = new HandlerThread("craftofon-cam");
	private final Handler h;
	private Camera cam;
	private SurfaceTexture tex;
	private volatile boolean closed;
	private boolean front = true;
	private int turn;
	private long last;
	volatile int sent;

	Cam(Phone p, Consumer<Bitmap> preview) {
		phone = p;
		this.preview = preview;
		th.start();
		h = new Handler(th.getLooper());
		h.post(this::open);
	}

	void flip() {
		h.post(() -> {
			front = !front;
			release();
			open();
		});
	}

	void close() {
		closed = true;
		h.post(() -> {
			release();
			th.quitSafely();
		});
	}

	private void release() {
		if (cam == null) return;
		cam.setPreviewCallbackWithBuffer(null);
		cam.stopPreview();
		cam.release();
		cam = null;
		tex.release();
	}

	private void open() {
		if (closed) return;
		try {
			int n = Camera.getNumberOfCameras(), pick = -1;
			Camera.CameraInfo ci = new Camera.CameraInfo();
			for (int i = 0; i < n; i++) {
				Camera.getCameraInfo(i, ci);
				if (pick < 0 && (ci.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) == front) pick = i;
			}
			if (pick < 0) {
				if (n == 0) return;
				pick = 0;
			}
			Camera.getCameraInfo(pick, ci);
			front = ci.facing == Camera.CameraInfo.CAMERA_FACING_FRONT;
			turn = ci.orientation;
			cam = Camera.open(pick);
			Camera.Parameters p = cam.getParameters();
			Camera.Size best = null;
			for (Camera.Size s : p.getSupportedPreviewSizes()) if (best == null || score(s) < score(best)) best = s;
			p.setPreviewSize(best.width, best.height);
			p.setPreviewFormat(ImageFormat.NV21);
			List<String> f = p.getSupportedFocusModes();
			if (f != null && f.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
			cam.setParameters(p);
			tex = new SurfaceTexture(10);
			cam.setPreviewTexture(tex);
			int w = best.width, hh = best.height;
			for (int i = 0; i < 3; i++) cam.addCallbackBuffer(new byte[w * hh * 3 / 2]);
			cam.setPreviewCallbackWithBuffer((d, c) -> {
				try {
					long now = System.currentTimeMillis();
					if (now - last >= 66) {
						last = now;
						frame(d, w, hh);
					}
				} catch (RuntimeException e) {
					Log.w(Phone.TAG, "кадр", e);
				}
				if (cam == c) c.addCallbackBuffer(d);
			});
			cam.startPreview();
		} catch (Exception e) {
			Log.w(Phone.TAG, "камера", e);
			phone.audio.error = "Камера занята или недоступна";
			if (cam != null) release();
		}
	}

	private static int score(Camera.Size s) {
		return Math.abs(s.width - 640) + Math.abs(s.height - 480) * 2 + (s.height < 360 ? 5000 : 0);
	}

	private void frame(byte[] nv21, int w, int hh) {
		ByteArrayOutputStream o = new ByteArrayOutputStream(60000);
		new YuvImage(nv21, ImageFormat.NV21, w, hh, null).compressToJpeg(new Rect(0, 0, w, hh), 85, o);
		Bitmap b = BitmapFactory.decodeByteArray(o.toByteArray(), 0, o.size());
		if (b == null) return;
		Bitmap big = fit(b, 360, 480);
		b.recycle();
		preview.accept(big);
		byte[] a = squeeze(big, 70, LIMIT);
		Bitmap tiny = fit2(big, 150, 200);
		byte[] s = squeeze(tiny, 45, SMALL);
		tiny.recycle();
		phone.tell(n -> {
			int ways = n.ways();
			if (n.frame((ways & 1) != 0 ? a : null, (ways & 2) != 0 ? s : null)) sent++;
		});
	}

	/** Повернуть, обрезать до 3:4 и уменьшить. Зеркалим только картинку для себя — собеседник видит как есть. */
	private Bitmap fit(Bitmap b, int w, int hh) {
		Bitmap r = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888);
		boolean side = turn % 180 != 0;
		float bw = side ? b.getHeight() : b.getWidth(), bh = side ? b.getWidth() : b.getHeight(), k = Math.max(w / bw, hh / bh);
		Matrix m = new Matrix();
		m.postTranslate(-b.getWidth() / 2f, -b.getHeight() / 2f);
		m.postRotate(turn);
		m.postScale(k, k);
		m.postTranslate(w / 2f, hh / 2f);
		new Canvas(r).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
		return r;
	}

	private static Bitmap fit2(Bitmap b, int w, int hh) {
		return Bitmap.createScaledBitmap(b, w, hh, true);
	}

	private static byte[] squeeze(Bitmap b, int q, int limit) {
		ByteArrayOutputStream o = new ByteArrayOutputStream(limit);
		while (true) {
			o.reset();
			b.compress(Bitmap.CompressFormat.JPEG, q, o);
			if (o.size() <= limit) return o.toByteArray();
			if (q <= 8) return null;
			q = Math.max(8, q - 12);
		}
	}

	boolean front() {
		return front;
	}
}
