package kz.alish.aurorahud.menu;

import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.gui.screen().v1.ScreenEvents;
import net.fabricmc.fabric.api.client.gui.screen().v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class MenuFx {
	public static MenuSettings settings;
	private static final long START = System.nanoTime();

	private MenuFx() {
	}

	private static boolean on() {
		return settings != null && settings.enabled.on() && HudManager.get().masterOn();
	}

	public static void register() {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> {
			ServerData d = client.getCurrentServer();
			if (d != null && settings != null) {
				settings.lastName.set(d.name);
				settings.lastIp.set(d.ip);
				HudManager.get().save();
			}
		}));

		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (!(screen instanceof TitleScreen) || !on()) return;
			var widgets = Screens.getButtons(screen);
			if (settings.quickJoin.on() && !settings.lastIp.s().isBlank()) {
				String name = settings.lastName.s().isBlank() ? settings.lastIp.s() : settings.lastName.s();
				Button b = Button.builder(Component.literal("▶ Продолжить: " + trim(name, 22)), btn -> join(client, screen))
						.bounds(10, -1000, 190, 20).build();
				widgets.add(b);
			}
			// другие моды (CineReplay, Mod Menu) добавляют кнопки позже нас — раскладываем на каждом кадре
			ScreenEvents.beforeRender(screen).register((s, g, mx, my, td) -> {
				if (on() && settings.leftLayout.on()) layoutTitle(Screens.getButtons(s), s.width, s.height);
			});
			ScreenEvents.afterRender(screen).register((s, g, mx, my, td) -> {
				if (!on()) return;
				if (settings.customTitle.on()) logo(g, s);
				if (settings.card.on()) card(g, s);
			});
		});
	}

	private static int colX = 24, colTop = 100;

	/** Кнопки главного меню — одной колонкой слева; маленькие (язык, доступность) — строкой под ней. */
	private static void layoutTitle(java.util.List<net.minecraft.client.gui.components.AbstractWidget> widgets, int w, int h) {
		java.util.List<net.minecraft.client.gui.components.AbstractWidget> big = new java.util.ArrayList<>(), small = new java.util.ArrayList<>();
		for (var wd : widgets) {
			if (!wd.visible) continue;
			if (wd.getWidth() >= 60 && wd.getHeight() >= 18) big.add(wd);
			else if (wd.getWidth() <= 24 && wd.getHeight() <= 24) small.add(wd);
		}
		if (big.isEmpty()) return;
		big.sort((a, b) -> a.getY() != b.getY() ? Integer.compare(a.getY(), b.getY()) : Integer.compare(a.getX(), b.getX()));
		int bw = Math.min(200, Math.max(150, w / 4));
		int gap = 4, total = big.size() * (20 + gap) + (small.isEmpty() ? 0 : 26);
		colX = Math.max(16, w / 20);
		colTop = Math.max(78, Math.min(h - total - 16, (h - total) / 2 + 24));
		int y = colTop;
		for (var wd : big) {
			wd.setX(colX);
			wd.setY(y);
			wd.setWidth(bw);
			y += 20 + gap;
		}
		int x = colX;
		y += 2;
		for (var wd : small) {
			wd.setX(x);
			wd.setY(y);
			x += wd.getWidth() + 4;
		}
	}

	public static boolean ownTitle() {
		Minecraft mc = Minecraft.getInstance();
		return mc.gui.screen() instanceof TitleScreen && on() && settings.customTitle.on();
	}

	private static void logo(GuiGraphicsExtractor g, Screen s) {
		int x = settings.leftLayout.on() ? colX : s.width / 2 - 90;
		int y = settings.leftLayout.on() ? colTop - 56 : 30;
		float t = time();
		int acc = Theme.get(Theme.Slot.ACCENT), good = Theme.get(Theme.Slot.GOOD);
		String word = "MINECRAFT";
		float sc = 3f;
		float cx = x;
		// буквы с переливом акцент → бирюза, лёгкое покачивание
		for (int i = 0; i < word.length(); i++) {
			String ch = String.valueOf(word.charAt(i));
			float k = 0.5f + 0.5f * (float) Math.sin(t * 1.4f + i * 0.55f);
			int c = mixColor(acc, good, k);
			float dy = (float) Math.sin(t * 2f + i * 0.6f) * 1.2f;
			Draw.textScaled(g, ch, cx, y + dy, sc, c, false);
			cx += Draw.width(ch) * sc + 1;
		}
		float lineW = cx - x;
		Draw.gradientH(g, x, Math.round(y + 9 * sc + 4), Math.round(x + lineW), Math.round(y + 9 * sc + 5), Colors.withAlpha(acc, 255), Colors.withAlpha(good, 0));
		Draw.textScaled(g, "Java Edition  ·  Aurora", x, y + 9 * sc + 9, 1f, Theme.get(Theme.Slot.TEXT_DIM), false);
	}

	private static int mixColor(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int gg = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
		return 0xFF000000 | r << 16 | gg << 8 | bl;
	}

	/** Вызывается вместо панорамы. true — нарисовали свою сцену. */
	public static boolean replacePanorama(GuiGraphicsExtractor g, int w, int h) {
		if (!on() || !kz.alish.aurorahud.ui.UiStyle.backgrounds()) return false;
		switch (settings.titleBg.e()) {
			case SCENE -> {
				scene(g, w, h);
				return true;
			}
			case PANORAMA -> {
				return false;
			}
			default -> {
				return false;
			}
		}
	}

	/** После ванильной панорамы — сияние и звёзды поверх (режим «Панорама + сияние»). */
	public static void afterPanorama(GuiGraphicsExtractor g, int w, int h) {
		if (!on() || !kz.alish.aurorahud.ui.UiStyle.backgrounds()) return;
		if (settings.titleBg.e() == MenuSettings.TitleBg.PANORAMA) background(g, w, h, false);
	}

	/** Вызывается из mixin'а в конце Screen.renderBackground — поверх панорамы, под кнопками. */
	public static void screenBackground(Screen s, GuiGraphicsExtractor g) {
		if (!on() || !kz.alish.aurorahud.ui.UiStyle.backgrounds()) return;
		if (s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) return;
		if (s instanceof kz.alish.aurorahud.gui.UiScreen || s instanceof net.minecraft.client.gui.screens.ChatScreen) return;
		boolean inWorld = Minecraft.getInstance().level != null;
		if (s instanceof PauseScreen && !settings.pause.on()) return;
		// до входа в мир фон рисуется вместе с панорамой (replacePanorama / afterPanorama)
		if (!inWorld) return;
		background(g, s.width, s.height, inWorld);
	}

	private static String trim(String s, int n) {
		return s.length() > n ? s.substring(0, n - 1) + "…" : s;
	}

	private static void join(Minecraft mc, Screen parent) {
		String ip = settings.lastIp.s();
		ServerData data = new ServerData(settings.lastName.s().isBlank() ? ip : settings.lastName.s(), ip, ServerData.Type.OTHER);
		ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(ip), data, false, null);
	}

	private static float time() {
		return (System.nanoTime() - START) / 1e9f;
	}

	/** Сияние, звёзды и затемнение. Рисуется под кнопками. */
	private static void background(GuiGraphicsExtractor g, int w, int h, boolean pause) {
		Draw.alpha = 1f;
		float t = time();
		int base = Theme.get(Theme.Slot.PANEL);
		int tintA = Math.round(255 * settings.tint.f() * (pause ? 0.6f : 1f));
		Draw.gradientV(g, 0, 0, w, h, Colors.withAlpha(base, tintA / 3), Colors.withAlpha(Colors.shade(base, -0.3f), tintA));

		if (settings.stars.on()) {
			for (int i = 0; i < 90; i++) {
				float sx = hash(i * 3 + 1) * w, sy = hash(i * 7 + 2) * h * 0.7f;
				float tw = 0.5f + 0.5f * (float) Math.sin(t * (1 + hash(i) * 2) + i);
				int a = Math.round(40 + 180 * tw * hash(i * 11 + 4));
				int s = hash(i * 13 + 5) > 0.85f ? 2 : 1;
				Draw.rect(g, Math.round(sx), Math.round(sy), Math.round(sx) + s, Math.round(sy) + s, Colors.withAlpha(0xFFFFFF, a));
			}
		}
		if (settings.aurora.on()) {
			int[] cols = {Theme.get(Theme.Slot.ACCENT), Theme.get(Theme.Slot.GOOD), Theme.get(Theme.Slot.XP)};
			for (int band = 0; band < 3; band++) {
				int c = cols[band];
				float baseY = h * (0.12f + band * 0.07f);
				float amp = h * (0.05f + band * 0.015f);
				float speed = 0.25f + band * 0.12f;
				int bandH = Math.round(h * (0.22f - band * 0.04f));
				for (int x = 0; x < w; x += 3) {
					float y = baseY + (float) Math.sin(x * 0.006f + t * speed + band * 1.7f) * amp
							+ (float) Math.sin(x * 0.017f - t * speed * 1.3f) * amp * 0.35f;
					float fade = 0.55f + 0.45f * (float) Math.sin(x * 0.01f + t * 0.4f + band);
					int a = Math.round((pause ? 40 : 70) * fade);
					Draw.gradientV(g, x, Math.round(y), x + 3, Math.round(y) + bandH, Colors.withAlpha(c, a), Colors.withAlpha(c, 0));
				}
			}
		}
	}

	/** Своя сцена для главного меню: ночное небо, луна, звёзды, падающие звёзды, сияние и слои гор. */
	private static void scene(GuiGraphicsExtractor g, int w, int h) {
		float t = time();
		int acc = Theme.get(Theme.Slot.ACCENT), good = Theme.get(Theme.Slot.GOOD), xp = Theme.get(Theme.Slot.XP);
		// небо: глубокий градиент в цвет темы
		int top = mixColor(0xFF05030C, acc, 0.06f), mid = mixColor(0xFF0B0820, acc, 0.16f), low = mixColor(0xFF1A1038, acc, 0.28f);
		Draw.gradientV(g, 0, 0, w, h / 2, top, mid);
		Draw.gradientV(g, 0, h / 2, w, h, mid, low);
		// звёзды
		for (int i = 0; i < 220; i++) {
			float sx = hash(i * 3 + 1) * w, sy = hash(i * 7 + 2) * h * 0.75f;
			float tw = 0.5f + 0.5f * (float) Math.sin(t * (0.6f + hash(i) * 2.2f) + i);
			int a = Math.round(30 + 200 * tw * hash(i * 11 + 4));
			int sz = hash(i * 13 + 5) > 0.93f ? 2 : 1;
			Draw.rect(g, Math.round(sx), Math.round(sy), Math.round(sx) + sz, Math.round(sy) + sz, Colors.withAlpha(0xFFFFFF, a));
		}
		// падающая звезда раз в несколько секунд
		float cyc = t % 7f;
		if (cyc < 0.9f) {
			int k = (int) (t / 7f);
			float sx = hash(k * 17 + 3) * w * 0.7f + w * 0.2f, sy = hash(k * 19 + 1) * h * 0.25f;
			float p = cyc / 0.9f;
			for (int j = 0; j < 22; j++) {
				float q = p - j * 0.012f;
				if (q < 0) break;
				int px = Math.round(sx - q * w * 0.25f), py = Math.round(sy + q * h * 0.12f);
				Draw.rect(g, px, py, px + 2, py + 1, Colors.withAlpha(0xFFFFFF, Math.round(220 * (1 - j / 22f) * (1 - p))));
			}
		}
		// луна с ореолом
		float mx = w * 0.78f, my = h * 0.2f;
		for (int i = 5; i >= 1; i--) Draw.disc(g, mx, my, 14 + i * 7, Colors.withAlpha(acc, 10));
		Draw.disc(g, mx, my, 15, 0xFFEDE7FF);
		Draw.disc(g, mx + 5, my - 3, 13, Colors.withAlpha(mixColor(0xFFEDE7FF, acc, 0.25f), 255));
		Draw.disc(g, mx - 4, my + 4, 2.5f, 0x30000000);
		Draw.disc(g, mx + 3, my + 6, 1.6f, 0x26000000);
		// сияние
		int[] cols = {acc, good, xp};
		for (int band = 0; band < 3; band++) {
			int c = cols[band];
			float baseY = h * (0.16f + band * 0.07f);
			float amp = h * (0.05f + band * 0.02f);
			float speed = 0.22f + band * 0.1f;
			int bandH = Math.round(h * (0.26f - band * 0.05f));
			for (int x = 0; x < w; x += 3) {
				float y = baseY + (float) Math.sin(x * 0.005f + t * speed + band * 1.7f) * amp
						+ (float) Math.sin(x * 0.015f - t * speed * 1.3f) * amp * 0.35f;
				float fade = 0.5f + 0.5f * (float) Math.sin(x * 0.008f + t * 0.35f + band);
				int a = Math.round(85 * fade);
				Draw.gradientV(g, x, Math.round(y), x + 3, Math.round(y) + bandH, Colors.withAlpha(c, a), Colors.withAlpha(c, 0));
			}
		}
		// горы: три слоя с параллаксом, ближние темнее
		int[] layerCol = {mixColor(0xFF1C1336, acc, 0.22f), mixColor(0xFF120C26, acc, 0.12f), 0xFF07050F};
		float[] base = {0.62f, 0.72f, 0.84f}, height = {0.20f, 0.17f, 0.13f}, drift = {3f, 6f, 11f};
		for (int L = 0; L < 3; L++) {
			float off = t * drift[L];
			for (int x = 0; x < w; x += 2) {
				float fx = (x + off) * (0.004f + L * 0.0015f);
				float n = (float) (Math.sin(fx) * 0.5 + Math.sin(fx * 2.3 + L * 3) * 0.3 + Math.sin(fx * 5.1 + L) * 0.12);
				int y = Math.round(h * (base[L] - height[L] * (0.5f + 0.5f * n)));
				Draw.rect(g, x, y, x + 2, h, layerCol[L]);
				if (L == 0) Draw.rect(g, x, y, x + 2, y + 1, Colors.withAlpha(acc, 70));
			}
		}
		// туман внизу и виньетка для читаемости кнопок слева
		Draw.gradientV(g, 0, Math.round(h * 0.75f), w, h, Colors.withAlpha(acc, 0), Colors.withAlpha(acc, 40));
		Draw.gradientH(g, 0, 0, Math.round(w * 0.45f), h, 0x90000000, 0x00000000);
	}

	private static void card(GuiGraphicsExtractor g, Screen s) {
		Minecraft mc = Minecraft.getInstance();
		LocalDateTime now = LocalDateTime.now();
		int hour = now.getHour();
		String greet = hour < 6 ? "Доброй ночи" : hour < 12 ? "Доброе утро" : hour < 18 ? "Добрый день" : "Добрый вечер";
		String name = mc.getUser().getName();
		String clock = now.format(DateTimeFormatter.ofPattern("HH:mm"));
		String date = now.format(DateTimeFormatter.ofPattern("d MMMM, EEEE", new Locale("ru")));
		int w = 190, h = 48;
		int x = s.width - w - 10, y = 10;
		Draw.panel(g, x, y, x + w, y + h);
		Draw.rect(g, x + 4, y + 5, x + 6, y + h - 5, Theme.get(Theme.Slot.ACCENT));
		Draw.text(g, greet + ", " + name + "!", x + 11, y + 6, Theme.get(Theme.Slot.TEXT));
		Draw.textScaled(g, clock, x + 11, y + 18, 1.6f, Theme.get(Theme.Slot.ACCENT), false);
		Draw.textScaled(g, date, x + 60, y + 21, 0.75f, Theme.get(Theme.Slot.TEXT_DIM), false);
		Draw.textScaled(g, "Aurora HUD", x + w - 6 - Draw.width("Aurora HUD") * 0.6f, y + h - 9, 0.6f, Theme.get(Theme.Slot.TEXT_DIM), false);
	}

	private static float hash(int n) {
		n = (n << 13) ^ n;
		return ((n * (n * n * 15731 + 789221) + 1376312589) & 0x7fffffff) / (float) 0x7fffffff;
	}
}
