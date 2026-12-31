package kz.alish.craftofon.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.HashMap;
import java.util.Map;

/** Пиксельные значки телефона: X — точка, строки через «/». */
public final class Icon {
	private static final Map<String, String[]> ALL = new HashMap<>();

	private static void add(String n, String s) {
		ALL.put(n, s.split("/"));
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
		add("bell", "....XXX..../...XXXXX.../..XXXXXXX../..XXXXXXX../..XXXXXXX../.XXXXXXXXX./XXXXXXXXXXX/.........../....XXX....");
		add("paint", "...XXXXX.../.XXXXXXXXX./XX..XX..XXX/XX..XX..XXX/XXXXXXXXXXX/XX..XXXXXX./XX..XX...../XXXXXX.XX../.XXXXXXXX../...XXXXX...");
		add("size", "XXXX...XXXX/XX.......XX/X.........X/X....X....X/....XXX..../X....X....X/X.........X/XX.......XX/XXXX...XXXX");
		add("ok", "........XX/.......XXX/......XXX./XX...XXX../XXX.XXX.../.XXXXX..../..XXX...../...X......");
	}

	private Icon() {
	}

	private static void put(GuiGraphicsExtractor g, String[] r, int x, int y, int k, int c) {
		for (int j = 0; j < r.length; j++) {
			String s = r[j];
			for (int i = 0; i < s.length(); ) {
				if (s.charAt(i) != 'X') {
					i++;
					continue;
				}
				int e = i;
				while (e < s.length() && s.charAt(e) == 'X') e++;
				g.fill(x + i * k, y + j * k, x + e * k, y + (j + 1) * k, c);
				i = e;
			}
		}
	}

	/** Значок серединой в (cx, cy), k — во сколько раз крупнее, с тенью, как у шрифта игры. */
	public static void draw(GuiGraphicsExtractor g, String name, int cx, int cy, int k, int color) {
		String[] r = ALL.get(name);
		int w = 0;
		for (String s : r) w = Math.max(w, s.length());
		int x = cx - w * k / 2, y = cy - r.length * k / 2;
		put(g, r, x + k, y + k, k, 0x60000000);
		put(g, r, x, y, k, color);
	}

	/** Перечёркнутый значок: выключено. */
	public static void off(GuiGraphicsExtractor g, String name, int cx, int cy, int color) {
		draw(g, name, cx, cy, 1, color);
		for (int i = -6; i <= 6; i++) {
			g.fill(cx + i, cy + i, cx + i + 2, cy + i + 1, 0xFF000000);
			g.fill(cx + i, cy + i - 1, cx + i + 2, cy + i, 0xFFFF5555);
		}
	}
}
