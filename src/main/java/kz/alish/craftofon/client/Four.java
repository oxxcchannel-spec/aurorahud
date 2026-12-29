package kz.alish.craftofon.client;

/** «Четыре в ряд»: поле 7×6. Вся партия — строка номеров столбцов, первый ход у красных. Только правила и соперник-компьютер. */
public final class Four {
	public static final int W = 7, H = 6;

	private Four() {
	}

	/** 0 — пусто, 1 — красные, 2 — жёлтые; строка 0 внизу. null — такой партии не бывает. */
	public static int[] board(String moves) {
		int[] b = new int[W * H];
		for (int i = 0; i < moves.length(); i++) {
			int c = moves.charAt(i) - '0', y = 0;
			if (c < 0 || c >= W || i > 0 && line(b) != null) return null;
			while (y < H && b[y * W + c] != 0) y++;
			if (y == H) return null;
			b[y * W + c] = i % 2 + 1;
		}
		return b;
	}

	/** Клетки выигравшей четвёрки или null. */
	public static int[] line(int[] b) {
		int[][] d = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) if (b[y * W + x] != 0) for (int[] k : d) {
			int ex = x + k[0] * 3, ey = y + k[1] * 3, v = b[y * W + x];
			if (ex >= W || ey < 0 || ey >= H) continue;
			boolean ok = true;
			for (int i = 1; i < 4; i++) ok &= b[(y + k[1] * i) * W + x + k[0] * i] == v;
			if (ok) return new int[]{y * W + x, (y + k[1]) * W + x + k[0], (y + 2 * k[1]) * W + x + 2 * k[0], ey * W + ex};
		}
		return null;
	}

	private static int rate(int[] b, int me) {
		int s = 0;
		int[][] d = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
		for (int y = 0; y < H; y++) {
			if (b[y * W + 3] == me) s += 3;
			for (int x = 0; x < W; x++) for (int[] k : d) {
				if (x + k[0] * 3 >= W || y + k[1] * 3 >= H || y + k[1] * 3 < 0) continue;
				int a = 0, o = 0;
				for (int i = 0; i < 4; i++) {
					int v = b[(y + k[1] * i) * W + x + k[0] * i];
					if (v == me) a++;
					else if (v != 0) o++;
				}
				if (o == 0) s += a == 3 ? 12 : a == 2 ? 3 : 0;
				if (a == 0) s -= o == 3 ? 12 : o == 2 ? 3 : 0;
			}
		}
		return s;
	}

	private static int search(int[] b, int me, int depth, int lo, int hi) {
		if (line(b) != null) return -10_000 - depth;
		if (depth == 0) return rate(b, me);
		int best = Integer.MIN_VALUE;
		for (int c : new int[]{3, 2, 4, 1, 5, 0, 6}) {
			int y = 0;
			while (y < H && b[y * W + c] != 0) y++;
			if (y == H) continue;
			b[y * W + c] = me;
			int v = -search(b, 3 - me, depth - 1, -hi, -lo);
			b[y * W + c] = 0;
			if (v > best) best = v;
			lo = Math.max(lo, v);
			if (lo >= hi) break;
		}
		return best == Integer.MIN_VALUE ? 0 : best;
	}

	/** Ход компьютера. depth — насколько далеко он думает. */
	public static int think(String moves, int depth) {
		int[] b = board(moves);
		int me = moves.length() % 2 + 1, best = Integer.MIN_VALUE, at = -1;
		for (int c : new int[]{3, 2, 4, 1, 5, 0, 6}) {
			int y = 0;
			while (y < H && b[y * W + c] != 0) y++;
			if (y == H) continue;
			b[y * W + c] = me;
			int v = -search(b, 3 - me, depth, -100_000, 100_000);
			b[y * W + c] = 0;
			if (v > best) {
				best = v;
				at = c;
			}
		}
		return at;
	}
}
