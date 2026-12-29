package kz.alish.craftofon.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Игра «Блоки»: поле 8×8, три фигуры на выбор, полные ряды и столбцы исчезают. Только правила, без рисования. */
public final class Blocks {
	public static final int N = 8;
	/** Из чего сделаны фигуры. */
	public static final String[] TEX = {"diamond_block", "gold_block", "emerald_block", "redstone_block", "lapis_block", "amethyst_block", "copper_block", "iron_block"};
	/** Фигуры строками: X — клетка, / — новый ряд. */
	private static final String[] SHAPES = {"X", "XX", "X/X", "XXX", "X/X/X", "XXXX", "X/X/X/X", "XXXXX", "X/X/X/X/X", "XX/XX", "XX/XX", "XXX/XXX", "XX/XX/XX", "XXX/XXX/XXX", "XX/X.", "XX/.X", "X./XX", ".X/XX",
			"XXX/X../X..", "XXX/..X/..X", "X../X../XXX", "..X/..X/XXX", "XXX/.X.", ".X./XXX", "X./XX/X.", ".X/XX/.X", "XX./.XX", ".XX/XX.", "X./XX/.X", ".X/XX/X.", "X./X./XX", ".X/.X/XX", "XXX/X..", "XXX/..X", "X../XXX", "..X/XXX"};

	public record Piece(int shape, int color, int w, int h, boolean[] on) {
		public boolean at(int x, int y) {
			return on[y * w + x];
		}
	}

	/** 0 — пусто, иначе номер материала + 1. */
	public final int[] cells = new int[N * N];
	public final Piece[] hand = new Piece[3];
	public int score, combo;
	public boolean over;
	private final Random rnd;

	public Blocks(Random r) {
		rnd = r;
		deal();
	}

	static Piece piece(int shape, int color) {
		String[] rows = SHAPES[shape].split("/");
		int w = rows[0].length(), h = rows.length;
		boolean[] on = new boolean[w * h];
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) on[y * w + x] = rows[y].charAt(x) == 'X';
		return new Piece(shape, color, w, h, on);
	}

	public boolean fits(Piece p, int px, int py) {
		if (px < 0 || py < 0 || px + p.w > N || py + p.h > N) return false;
		for (int y = 0; y < p.h; y++) for (int x = 0; x < p.w; x++) if (p.at(x, y) && cells[(py + y) * N + px + x] != 0) return false;
		return true;
	}

	public boolean anywhere(Piece p) {
		for (int y = 0; y <= N - p.h; y++) for (int x = 0; x <= N - p.w; x++) if (fits(p, x, y)) return true;
		return false;
	}

	/** Три новые фигуры; хотя бы одна из них сейчас помещается, если это вообще возможно. */
	private void deal() {
		for (int t = 0; t < 40; t++) {
			boolean ok = false;
			for (int i = 0; i < 3; i++) {
				hand[i] = piece(rnd.nextInt(SHAPES.length), rnd.nextInt(TEX.length));
				ok |= anywhere(hand[i]);
			}
			if (ok) return;
		}
		hand[0] = piece(0, rnd.nextInt(TEX.length));
	}

	/** Поставить фигуру i. Возвращает исчезнувшие клетки (может быть пусто) или null, если не помещается. */
	public List<int[]> put(int i, int px, int py) {
		Piece p = hand[i];
		if (over || p == null || !fits(p, px, py)) return null;
		int n = 0;
		for (int y = 0; y < p.h; y++) for (int x = 0; x < p.w; x++) if (p.at(x, y)) {
			cells[(py + y) * N + px + x] = p.color + 1;
			n++;
		}
		score += n;
		hand[i] = null;
		boolean[] row = new boolean[N], col = new boolean[N];
		int lines = 0;
		for (int a = 0; a < N; a++) {
			row[a] = col[a] = true;
			for (int b = 0; b < N; b++) {
				row[a] &= cells[a * N + b] != 0;
				col[a] &= cells[b * N + a] != 0;
			}
			lines += (row[a] ? 1 : 0) + (col[a] ? 1 : 0);
		}
		List<int[]> gone = new ArrayList<>();
		for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) if (row[y] || col[x]) {
			gone.add(new int[]{x, y, cells[y * N + x] - 1});
			cells[y * N + x] = 0;
		}
		if (lines > 0) {
			combo++;
			score += 10 * lines * lines + 10 * (combo - 1);
		} else combo = 0;
		if (hand[0] == null && hand[1] == null && hand[2] == null) deal();
		over = true;
		for (Piece q : hand) if (q != null && anywhere(q)) over = false;
		return gone;
	}

	/** Сохранение одной строкой: счёт, серия, поле, фигуры. */
	public String save() {
		StringBuilder b = new StringBuilder(score + " " + combo + " ");
		for (int c : cells) b.append(c);
		for (Piece p : hand) b.append(' ').append(p == null ? "-" : p.shape + ":" + p.color);
		return b.toString();
	}

	public static Blocks load(String s, Random r) {
		Blocks g = new Blocks(r);
		try {
			String[] a = s.split(" ");
			if (a.length != 6 || a[2].length() != N * N) return g;
			int[] c = new int[N * N];
			for (int i = 0; i < c.length; i++) if ((c[i] = a[2].charAt(i) - '0') < 0 || c[i] > TEX.length) return g;
			Piece[] h = new Piece[3];
			boolean any = false;
			for (int i = 0; i < 3; i++) if (!a[3 + i].equals("-")) {
				String[] q = a[3 + i].split(":");
				h[i] = piece(Integer.parseInt(q[0]), Math.floorMod(Integer.parseInt(q[1]), TEX.length));
				any = true;
			}
			if (!any) return g;
			g.score = Integer.parseInt(a[0]);
			g.combo = Integer.parseInt(a[1]);
			System.arraycopy(c, 0, g.cells, 0, c.length);
			System.arraycopy(h, 0, g.hand, 0, 3);
			g.over = true;
			for (Piece p : h) if (p != null && g.anywhere(p)) g.over = false;
			return g;
		} catch (RuntimeException e) {
			return new Blocks(r);
		}
	}
}
