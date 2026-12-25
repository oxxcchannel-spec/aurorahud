package kz.alish.aurorahud.perf;

import kz.alish.aurorahud.config.BoolSetting;
import kz.alish.aurorahud.config.Setting;
import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.hud.SettingsGroup;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Честная проверка FPS: по очереди выключает функции и смотрит, насколько быстрее рисуется кадр.
 * До и после каждой функции меряется обычное состояние, чтобы случайные скачки не выдать за результат.
 */
public final class FpsCheck {
	private static final long SETTLE = 400, SAMPLE = 1500;

	/** Что проверяем. off/on — временно выключить и вернуть, disable — выключить насовсем (null — нельзя одной кнопкой). */
	public record Feature(String name, Runnable off, Runnable on, Runnable disable, String advice) {
	}

	/** gain — сколько FPS прибавится; sure — разница больше обычных скачков. */
	public record Result(Feature f, float msSaved, int gain, boolean sure) {
	}

	public static final List<Result> results = new ArrayList<>();
	public static final List<String> tips = new ArrayList<>();
	public static int baseFps;
	public static String failed;
	private static final List<Feature> features = new ArrayList<>();
	private static final List<Float> base = new ArrayList<>(), with = new ArrayList<>();
	private static float[] frames = new float[4096];
	private static int n, step = -1;
	private static long stepAt, lastFrame;
	private static boolean vsync, off;
	/** Модули HUD не рисуются: идёт их проверка. */
	public static boolean hideHud;

	private FpsCheck() {
	}

	public static boolean running() {
		return step >= 0;
	}

	private static SettingsGroup group(String id) {
		for (SettingsGroup g : HudManager.get().groups()) if (g.id.equals(id)) return g;
		return null;
	}

	private static BoolSetting bool(String group, String key) {
		SettingsGroup g = group(group);
		if (g != null) for (Setting<?> s : g.settings) if (s.key.equals(key) && s instanceof BoolSetting b) return b;
		return null;
	}

	private static void toggle(String name, String group, String key, String advice) {
		BoolSetting b = bool(group, key);
		if (b == null || !b.on()) return;
		features.add(new Feature(name, () -> b.set(false), () -> b.set(true), () -> {
			b.set(false);
			HudManager.get().save();
		}, advice));
	}

	public static void start(Minecraft mc) {
		if (running() || mc.level == null) return;
		HudManager hud = HudManager.get();
		features.clear();
		base.clear();
		with.clear();
		results.clear();
		tips.clear();
		failed = null;
		if (hud.masterOn()) features.add(new Feature("Весь Aurora HUD", () -> hud.general.master.set(false), () -> hud.general.master.set(true), null, "для сравнения"));
		features.add(new Feature("Элементы HUD на экране", () -> hideHud = true, () -> hideHud = false, PerfFx.settings.ecoHud.on() ? null : () -> {
			PerfFx.settings.ecoHud.set(true);
			hud.save();
		}, PerfFx.settings.ecoHud.on() ? "экономный режим уже включён" : "кнопка включит экономный режим"));
		toggle("Миникарта", "minimap", "enabled", null);
		toggle("Живой мир", "ambient", "enabled", null);
		toggle("Караоке в мире", "music", "karaoke", null);
		toggle("Косметика", "cosmetics", "enabled", null);
		toggle("Метки в мире", "markers", "enabled", null);
		toggle("Запись карты", "map", "enabled", "карта перестанет дописываться");
		var clouds = mc.options.cloudStatus();
		CloudStatus cs = clouds.get();
		if (cs != CloudStatus.OFF) features.add(new Feature("Облака", () -> clouds.set(CloudStatus.OFF), () -> clouds.set(cs), () -> {
			clouds.set(CloudStatus.OFF);
			mc.options.save();
		}, null));
		var shadows = mc.options.entityShadows();
		if (shadows.get()) features.add(new Feature("Тени под мобами", () -> shadows.set(false), () -> shadows.set(true), () -> {
			shadows.set(false);
			mc.options.save();
		}, null));
		vsync = mc.options.enableVsync().get();
		if (vsync) mc.options.enableVsync().set(false);
		tips(mc);
		step = 0;
		begin();
	}

	private static void tips(Minecraft mc) {
		if (shaders()) tips.add("Включён шейдер-пак. На встроенной графике он съедает больше всего остального: выключается в игре клавишей Iris.");
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("distanthorizons"))
			tips.add("Стоит Distant Horizons. Он рисует мир далеко за прорисовкой: проверь FPS без него, это его кнопка в настройках графики.");
		int rd = mc.options.renderDistance().get();
		if (rd > 10) tips.add("Прорисовка " + rd + ". Попробуй 8: чанков станет почти вдвое меньше.");
	}

	private static boolean shaders() {
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			Object i = api.getMethod("getInstance").invoke(null);
			return (boolean) api.getMethod("isShaderPackInUse").invoke(i);
		} catch (Throwable t) {
			return false;
		}
	}

	private static void begin() {
		n = 0;
		lastFrame = 0;
		stepAt = System.currentTimeMillis();
		// чётный шаг — обычное состояние, нечётный — без одной функции
		if (step % 2 == 1) {
			features.get(step / 2).off.run();
			off = true;
		}
	}

	private static void restore() {
		if (!off) return;
		features.get(step / 2).on.run();
		off = false;
	}

	private static void finish() {
		restore();
		hideHud = false;
		step = -1;
		if (vsync) Minecraft.getInstance().options.enableVsync().set(true);
	}

	public static void cancel(String why) {
		if (!running()) return;
		finish();
		failed = why;
	}

	public static void tick(Minecraft mc) {
		if (!running()) return;
		String why = mc.level == null || mc.player == null ? "вышел из мира" : mc.screen != null ? "открылось меню"
				: mc.options.hideGui ? "интерфейс скрыт (F1)" : !mc.isWindowActive() && !TEST ? "окно игры не активно" : null;
		if (why != null) {
			cancel(why);
			if (mc.level != null && mc.screen == null) mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.literal("Проверка FPS прервана: " + why), false);
		}
	}

	/** В тестовой игре окно не бывает активным. */
	public static boolean TEST;

	/** Каждый кадр. */
	public static void frame() {
		if (!running()) return;
		long now = System.nanoTime(), ms = System.currentTimeMillis() - stepAt;
		if (ms > SETTLE && lastFrame != 0 && n < frames.length) frames[n++] = (now - lastFrame) / 1e6f;
		lastFrame = now;
		if (ms < SETTLE + SAMPLE || n < 5) return;
		(step % 2 == 0 ? base : with).add(average());
		restore();
		step++;
		if (step > features.size() * 2) {
			finish();
			report();
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> mc.setScreen(new FpsScreen()));
		} else begin();
	}

	/** Среднее без 5% самых долгих кадров: подгрузка чанка не должна портить замер. */
	private static float average() {
		float[] a = Arrays.copyOf(frames, n);
		Arrays.sort(a);
		int m = Math.max(1, n - n / 20);
		float s = 0;
		for (int i = 0; i < m; i++) s += a[i];
		return s / m;
	}

	private static void report() {
		float sum = 0, noise = 0;
		for (float b : base) sum += b;
		float avg = sum / base.size();
		for (int i = 1; i < base.size(); i++) noise += Math.abs(base.get(i) - base.get(i - 1));
		noise /= Math.max(1, base.size() - 1);
		baseFps = Math.round(1000 / avg);
		for (int i = 0; i < features.size(); i++) {
			float b = (base.get(i) + base.get(i + 1)) / 2, w = with.get(i), d = b - w;
			// выигрыш считаем от общего среднего, чтобы строки можно было сравнивать
			float now = 1000 / avg, then = 1000 / Math.max(0.2f, avg - d);
			results.add(new Result(features.get(i), d, Math.round(then - now), d > Math.max(noise, avg * 0.02f)));
		}
		results.sort((x, y) -> Float.compare(y.msSaved, x.msSaved));
		for (Result r : results) kz.alish.aurorahud.AuroraHud.LOGGER.info("Проверка FPS: {} {} мс, +{} FPS{}", r.f.name, r.msSaved, r.gain, r.sure ? "" : " (в пределах скачков)");
	}

	public static void overlay(GuiGraphics g) {
		if (!running()) return;
		int total = features.size() * 2 + 1, w = 190, x = (g.guiWidth() - w) / 2, y = g.guiHeight() - 92;
		String t = "Стой и не двигай мышь · " + Math.round((total - step) * (SETTLE + SAMPLE) / 1000f) + " с";
		Draw.alpha = 1;
		Draw.panel(g, x, y, x + w, y + 32);
		Draw.textCentered(g, "Проверка FPS", x + w / 2, y + 5, Theme.get(Theme.Slot.ACCENT));
		Draw.textScaled(g, t, x + w / 2f, y + 16, 0.75f, Theme.get(Theme.Slot.TEXT), true);
		Draw.rect(g, x + 8, y + 26, x + w - 8, y + 28, 0x40FFFFFF);
		Draw.rect(g, x + 8, y + 26, x + 8 + (w - 16) * step / total, y + 28, Theme.get(Theme.Slot.ACCENT));
	}
}
