package kz.alish.aurorahud.stream;

import kz.alish.aurorahud.AuroraHud;
import kz.alish.aurorahud.render.Draw;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Текст зрителей: цветные смайлы вместо квадратиков и обычные буквы вместо «красивых» (𝚝𝚝𝙺 → ttK). */
public final class ChatText {
	private static final Style EMOJI = Style.EMPTY.withFont(new FontDescription.Resource(AuroraHud.id("emoji"))).withColor(0xFFFFFF).withoutShadow();
	private static final Map<String, Character> MAP = new HashMap<>();
	private static int longest = 1;
	/** Стикеры, которые TikTok присылает словом в скобках. */
	private static final String[] CODES = ("smile 🙂 happy 😄 angry 😠 cry 😢 embarrassed 😳 surprised 😮 wronged 🥺 shout 😫 flushed 😳 yummy 😋 complacent 😌 drool 🤤 scream 😱 weep 😭 speechless 😶 "
			+ "funnyface 🤪 laughwithtears 😂 wicked 😈 facewithrollingeyes 🙄 sulk 😤 thinking 🤔 lovely 🥰 greedy 🤑 wow 😍 joyful 😆 hehe 😁 slap 🤦 tears 😿 stun 😵 cute 🥹 blink 😉 disdain 😒 "
			+ "astonish 😲 rage 😡 cool 😎 excited 🤩 proud 😏 smileface 😊 evil 👿 angel 😇 laugh 😄 pride 😌 nap 😴 loveface 😍 awkward 😅 shock 😨 heart ❤ rose 🌹").split(" ");

	private static final LinkedHashMap<String, String> DONE = new LinkedHashMap<>(256, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, String> e) {
			return size() > 800;
		}
	};

	private ChatText() {
	}

	private static void load() {
		if (!MAP.isEmpty()) return;
		MAP.put("", ' ');
		try (InputStream in = ChatText.class.getResourceAsStream("/assets/aurorahud/emoji.txt")) {
			String[] l = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n");
			for (int i = 0; i < l.length; i++) {
				MAP.put(l[i], (char) (0xE000 + i));
				longest = Math.max(longest, l[i].length());
			}
		} catch (Exception e) {
			AuroraHud.LOGGER.warn("Смайлы не загрузились: {}", e.toString());
		}
	}

	private static boolean mark(int c) {
		return c >= 0x300 && c <= 0x36F || c >= 0x483 && c <= 0x489 || c >= 0x1AB0 && c <= 0x1AFF || c >= 0x1DC0 && c <= 0x1DFF || c >= 0x20D0 && c <= 0x20FF;
	}

	private static boolean fancy(int c) {
		return c >= 0x1D400 && c <= 0x1D7FF || c >= 0xFF01 && c <= 0xFF5E || c >= 0x2460 && c <= 0x24FF || c >= 0x210A && c <= 0x2139 && c != 0x2116 && c != 0x2122;
	}

	/** Смайлы становятся знаками из шрифта emoji (E000…), остальное — читаемыми буквами. */
	public static synchronized String clean(String raw) {
		return DONE.computeIfAbsent(raw, ChatText::make);
	}

	private static String make(String raw) {
		load();
		String s = raw;
		if (s.indexOf('[') >= 0) for (int i = 0; i < CODES.length; i += 2) s = s.replace("[" + CODES[i] + "]", CODES[i + 1]);
		StringBuilder plain = new StringBuilder();
		// чужие знаки из нашего диапазона, выбор вида смайла и оттенки кожи не нужны
		s.codePoints().filter(c -> c != 0xFE0F && c != 0xFE0E && !(c >= 0x1F3FB && c <= 0x1F3FF) && !(c >= 0xE000 && c <= 0xF8FF)).forEach(plain::appendCodePoint);
		s = Normalizer.normalize(plain, Normalizer.Form.NFC);
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < s.length(); ) {
			int c = s.codePointAt(i), n = Character.charCount(c);
			char e = 0;
			if (c > 0xA8 || i + 1 < s.length() && s.charAt(i + 1) == 0x20E3) for (int k = Math.min(longest, s.length() - i); k > 0; k--) {
				Character m = MAP.get(s.substring(i, i + k));
				if (m != null) {
					e = m;
					n = k;
					break;
				}
			}
			if (e != 0) b.append(e);
			else if (fancy(c)) b.append(Normalizer.normalize(s.substring(i, i + n), Normalizer.Form.NFKC));
			else if (c >= 0x1F130 && c <= 0x1F189) b.append((char) ('A' + (c - 0x1F130) % 32 % 26));
			else if (!mark(c) && Character.getType(c) != Character.FORMAT && !Character.isISOControl(c) && c != 0x3164 && !(c >= 0x0F00 && c <= 0x0FFF) && !(c >= 0xA980 && c <= 0xA9DF)) b.appendCodePoint(c);
			i += n;
		}
		return b.toString().strip();
	}

	private static boolean emoji(char c) {
		return c >= 0xE000 && c <= 0xF8FF;
	}

	/** Готовый кусок текста: смайлы в своих цветах, буквы — в заданном. */
	public static MutableComponent comp(String raw, int color) {
		String s = clean(raw);
		MutableComponent out = Component.empty();
		for (int i = 0, k; i < s.length(); i = k) {
			boolean e = emoji(s.charAt(i));
			for (k = i + 1; k < s.length() && emoji(s.charAt(k)) == e; k++) ;
			String t = s.substring(i, k);
			out.append(e ? Component.literal(t).withStyle(EMOJI) : Draw.ui(t).copy().withColor(color & 0xFFFFFF));
		}
		return out;
	}

	/** Разбить на строки; лишнее заменяется на «…». */
	public static List<FormattedCharSequence> lines(Component c, int width, int max) {
		List<FormattedCharSequence> l = Draw.font().split(c, width);
		if (l.size() <= max) return l;
		l = new java.util.ArrayList<>(l.subList(0, max));
		l.set(max - 1, FormattedCharSequence.composite(l.get(max - 1), Draw.ui("…").getVisualOrderText()));
		return l;
	}

	/** Одна строка, обрезанная по ширине. */
	public static FormattedCharSequence one(String raw, int color, int width) {
		Component c = comp(raw, color);
		if (Draw.font().width(c) <= width) return c.getVisualOrderText();
		return lines(c, width - 6, 1).getFirst();
	}

	public static void draw(GuiGraphicsExtractor g, FormattedCharSequence s, int x, int y) {
		int c = Draw.col(0xFFFFFFFF);
		if (c >>> 24 > 3) g.text(Draw.font(), s, x, y, c, false);
	}
}
