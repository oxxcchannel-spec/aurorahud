package kz.alish.aurorahud.menu;

import kz.alish.aurorahud.hud.HudManager;
import kz.alish.aurorahud.render.Colors;
import kz.alish.aurorahud.render.Draw;
import kz.alish.aurorahud.render.Theme;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
			if (settings.leftLayout.on()) layoutTitle(widgets, w, h);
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
		return mc.screen instanceof TitleScreen && on() && settings.customTitle.on();
	}

	private static void logo(GuiGraphics g, Screen s) {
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

	/** Вызывается из mixin'а в конце Screen.renderBackground — поверх панорамы, под кнопками. */
	public static void screenBackground(Screen s, GuiGraphics g) {
		if (!on() || !kz.alish.aurorahud.ui.UiStyle.backgrounds()) return;
		if (s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) return;
		if (s instanceof kz.alish.aurorahud.gui.UiScreen || s instanceof net.minecraft.client.gui.screens.ChatScreen) return;
		boolean inWorld = Minecraft.getInstance().level != null;
		if (s instanceof PauseScreen && !settings.pause.on()) return;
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
	private static void background(GuiGraphics g, int w, int h, boolean pause) {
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

	private static void card(GuiGraphics g, Screen s) {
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
