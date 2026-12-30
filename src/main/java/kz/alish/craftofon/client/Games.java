package kz.alish.craftofon.client;

import com.mojang.blaze3d.platform.InputConstants;
import kz.alish.craftofon.net.Keys;
import kz.alish.craftofon.render.Mc;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Маленькие игры телефона. Поле — 164 точки в ширину и 188 в высоту, начало в левом верхнем углу. */
public final class Games {
	static final int W = 164, H = 188;
	private static final Random RND = new Random();

	private Games() {
	}

	public abstract static class Game {
		public int score;
		public boolean over, won;
		/** Игра ждёт первого нажатия. */
		public boolean ready = true;

		abstract void draw(GuiGraphicsExtractor g, int mx, int my);

		void press(int x, int y, boolean right) {
		}

		/** Мышь отпустили: dx, dy — куда провели. */
		void swipe(int dx, int dy) {
		}

		boolean key(int k) {
			return false;
		}

		String help() {
			return "";
		}

		void lose() {
			over = true;
			Snd.raw("entity.generic.explode", 0.35f, 1.4f);
		}
	}

	/** 0 — вверх, 1 — вправо, 2 — вниз, 3 — влево, −1 — другая клавиша. */
	private static int dir(int k) {
		return switch (k) {
			case InputConstants.KEY_UP, InputConstants.KEY_W -> 0;
			case InputConstants.KEY_RIGHT, InputConstants.KEY_D -> 1;
			case InputConstants.KEY_DOWN, InputConstants.KEY_S -> 2;
			case InputConstants.KEY_LEFT, InputConstants.KEY_A -> 3;
			default -> -1;
		};
	}

	private static int dir(int dx, int dy) {
		return Math.abs(dx) > Math.abs(dy) ? dx > 0 ? 1 : 3 : dy > 0 ? 2 : 0;
	}

	private static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};

	/** Змейка из блоков: ест яблоки, а каждое пятое — золотое. */
	public static final class Snake extends Game {
		static final int S = 12, CW = 13, CH = 15, OX = 4, OY = 4;
		final ArrayDeque<int[]> body = new ArrayDeque<>();
		private final ArrayDeque<Integer> turns = new ArrayDeque<>();
		int dir = 1, ax, ay, eaten;
		private long next;

		public Snake() {
			for (int i = 0; i < 4; i++) body.addLast(new int[]{6 - i, 7});
			apple();
		}

		private boolean on(int x, int y) {
			return body.stream().anyMatch(p -> p[0] == x && p[1] == y);
		}

		private void apple() {
			do {
				ax = RND.nextInt(CW);
				ay = RND.nextInt(CH);
			} while (on(ax, ay));
		}

		private void turn(int d) {
			if (d < 0) return;
			ready = false;
			int last = turns.isEmpty() ? dir : turns.peekLast();
			if (d != last && d != (last + 2) % 4 && turns.size() < 3) turns.add(d);
		}

		/** Один шаг. */
		void step() {
			if (!turns.isEmpty()) dir = turns.poll();
			int x = body.peekFirst()[0] + DX[dir], y = body.peekFirst()[1] + DY[dir];
			boolean eat = x == ax && y == ay;
			int[] tail = eat ? null : body.pollLast();
			if (x < 0 || y < 0 || x >= CW || y >= CH || on(x, y)) {
				if (tail != null) body.addLast(tail);
				lose();
				return;
			}
			body.addFirst(new int[]{x, y});
			if (!eat) return;
			score += eaten % 5 == 4 ? 50 : 10;
			eaten++;
			Snd.raw("entity.generic.eat", 0.5f, 1.1f);
			if (body.size() < CW * CH) apple();
			else over = won = true;
		}

		@Override
		void draw(GuiGraphicsExtractor g, int mx, int my) {
			long now = System.currentTimeMillis();
			if (ready) next = now;
			for (int i = 0; i < 3 && !over && !ready && now >= next; i++) {
				step();
				next = Math.max(next, now - 200) + Math.max(75, 165 - eaten * 3);
			}
			g.fill(OX - 2, OY - 2, OX + CW * S + 2, OY + CH * S + 2, 0xFF3A2A18);
			for (int y = 0; y < CH; y++) for (int x = 0; x < CW; x++) g.fill(OX + x * S, OY + y * S, OX + x * S + S, OY + y * S + S, (x + y) % 2 == 0 ? 0xFF6FA84A : 0xFF669E43);
			g.pose().pushMatrix();
			g.pose().translate(OX + ax * S - 1, OY + ay * S - 1);
			g.pose().scale(S / 14f, S / 14f);
			Mc.item(g, eaten % 5 == 4 ? "golden_apple" : "apple", 0, 0);
			g.pose().popMatrix();
			int i = 0;
			for (int[] p : body) {
				int x = OX + p[0] * S, y = OY + p[1] * S;
				Mc.block(g, i % 2 == 0 ? "yellow_wool" : "orange_wool", x, y, S, over ? 0xFFFF9090 : 0xFFFFFFFF);
				if (i++ == 0) {
					g.fill(x, y, x + S, y + S, 0x40FFFFFF);
					int a = dir % 2 == 0 ? 1 : 0;
					int ex = x + 5 + DX[dir] * 3, ey = y + 5 + DY[dir] * 3;
					g.fill(ex - 3 * a, ey - 3 * (1 - a), ex + 2 - 3 * a, ey + 2 - 3 * (1 - a), 0xFF000000);
					g.fill(ex + 3 * a, ey + 3 * (1 - a), ex + 2 + 3 * a, ey + 2 + 3 * (1 - a), 0xFF000000);
				}
			}
		}

		@Override
		boolean key(int k) {
			turn(dir(k));
			return dir(k) >= 0;
		}

		@Override
		void press(int x, int y, boolean right) {
			int[] h = body.peekFirst();
			int dx = x - OX - h[0] * S - S / 2, dy = y - OY - h[1] * S - S / 2;
			// едем вбок — нажатие выбирает вверх или вниз, и наоборот
			turn(dir % 2 == 1 ? dy < 0 ? 0 : 2 : dx > 0 ? 1 : 3);
		}

		@Override
		String help() {
			return "Стрелки, WASD или мышь";
		}
	}

	/** «2048» из блоков: одинаковые соединяются в более ценный. */
	public static final class Merge extends Game {
		private static final String[] TEX = {"oak_planks", "cobblestone", "coal_block", "copper_block", "iron_block", "lapis_block", "redstone_block", "gold_block", "emerald_block", "diamond_block", "netherite_block", "obsidian", "crying_obsidian", "sea_lantern", "amethyst_block", "end_stone"};
		final int[] c = new int[16];
		private final int[] from = new int[16];
		private final boolean[] pop = new boolean[16];
		private int fresh = -1;
		private long moved;

		public Merge() {
			add();
			add();
			ready = false;
		}

		private void add() {
			List<Integer> l = new ArrayList<>();
			for (int i = 0; i < 16; i++) if (c[i] == 0) l.add(i);
			if (l.isEmpty()) return;
			fresh = l.get(RND.nextInt(l.size()));
			c[fresh] = RND.nextInt(10) == 0 ? 2 : 1;
		}

		/** Сдвинуть всё в сторону; false — ничего не сдвинулось. */
		boolean slide(int d) {
			if (over || d < 0) return false;
			boolean any = false;
			int gain = 0;
			Arrays.fill(from, -1);
			Arrays.fill(pop, false);
			for (int a = 0; a < 4; a++) {
				int to = 0, lastAt = -1;
				for (int b = 0; b < 4; b++) {
					int i = at(d, a, b), v = c[i];
					if (v == 0) continue;
					if (lastAt >= 0 && c[lastAt] == v && !pop[lastAt]) {
						c[lastAt]++;
						pop[lastAt] = true;
						gain += 1 << v + 1;
						c[i] = 0;
						any = true;
						continue;
					}
					int j = at(d, a, to++);
					if (j != i) {
						c[j] = v;
						c[i] = 0;
						any = true;
					}
					from[j] = i;
					lastAt = j;
				}
			}
			if (!any) return false;
			score += gain;
			moved = System.currentTimeMillis();
			add();
			Snd.raw(gain > 0 ? "block.amethyst_block.hit" : "block.wood.step", 0.6f, gain > 0 ? Math.min(2, 0.8f + Integer.numberOfTrailingZeros(Integer.highestOneBit(gain)) * 0.1f) : 1);
			if (stuck()) {
				over = true;
				Snd.play("busy", 0.5f);
			}
			return true;
		}

		private static int at(int d, int a, int b) {
			return switch (d) {
				case 0 -> b * 4 + a;
				case 1 -> a * 4 + 3 - b;
				case 2 -> (3 - b) * 4 + a;
				default -> a * 4 + b;
			};
		}

		boolean stuck() {
			for (int i = 0; i < 16; i++) if (c[i] == 0 || i % 4 < 3 && c[i] == c[i + 1] || i < 12 && c[i] == c[i + 4]) return false;
			return true;
		}

		@Override
		void draw(GuiGraphicsExtractor g, int mx, int my) {
			int s = 38, ox = 6, oy = 14;
			g.fill(ox - 3, oy - 3, ox + s * 4 + 3, oy + s * 4 + 3, 0xFF2A1E12);
			for (int i = 0; i < 16; i++) g.fill(ox + i % 4 * s + 1, oy + i / 4 * s + 1, ox + i % 4 * s + s - 1, oy + i / 4 * s + s - 1, 0xFF4A3826);
			float t = Math.min(1, (System.currentTimeMillis() - moved) / 110f);
			for (int i = 0; i < 16; i++) {
				if (c[i] == 0) continue;
				int f = from[i] < 0 ? i : from[i];
				float x = ox + (f % 4 + (i % 4 - f % 4) * t) * s, y = oy + (f / 4 + (i / 4 - f / 4) * t) * s, k = i == fresh ? t : pop[i] ? 1 + 0.14f * (float) Math.sin(t * Math.PI) : 1;
				g.pose().pushMatrix();
				g.pose().translate(x + s / 2f, y + s / 2f);
				g.pose().scale(k, k);
				Mc.block(g, TEX[Math.min(TEX.length, c[i]) - 1], -18, -18, 36, 0xFFFFFFFF);
				Mc.frame(g, -18, -18, 18, 18, 0x60000000);
				String n = "" + (1 << c[i]);
				int w = Mc.width(n) + 6;
				g.fill(-w / 2, -6, w - w / 2, 7, 0xB0000000);
				Mc.white(g, n, 1, -4, 1);
				g.pose().popMatrix();
			}
		}

		@Override
		boolean key(int k) {
			slide(dir(k));
			return dir(k) >= 0;
		}

		@Override
		void swipe(int dx, int dy) {
			if (dx * dx + dy * dy > 100) slide(dir(dx, dy));
		}

		@Override
		String help() {
			return "Стрелки или потяни мышкой";
		}
	}

	/** Курица летит между стволами. */
	public static final class Chicken extends Game {
		private static final String[] BIRD = {"...WWWW...", "...WWKW...", "...WWWWOO.", "...WWWWOO.", ".WWWWWRR..", "WWGGGWWW..", "WGGGGWWW..", ".WGGWWW...", "..WWWWW...", "...Y.Y....", "...YY.YY.."};
		float y = 80, v;
		final List<float[]> trunks = new ArrayList<>();
		private long last;
		private float way, flap;

		void flap() {
			if (over) return;
			ready = false;
			v = -88;
			flap = 1;
			Snd.raw("entity.bat.takeoff", 0.12f, 1.6f);
		}

		/** Прошло dt секунд. */
		void move(float dt) {
			float speed = 48 + Math.min(34, score * 1.2f);
			v += 250 * dt;
			y += v * dt;
			way += speed * dt;
			flap = Math.max(0, flap - dt * 4);
			if (trunks.isEmpty() || trunks.getLast()[0] < W - 74) trunks.add(new float[]{W + 4, 26 + RND.nextInt(80), 0});
			for (float[] p : trunks) {
				p[0] -= speed * dt;
				if (p[2] == 0 && p[0] + 20 < 34) {
					p[2] = 1;
					score++;
					Snd.raw("entity.experience_orb.pickup", 0.25f, 1.2f);
				}
				if (p[0] < 50 && p[0] + 20 > 37 && (y + 2 < p[1] || y + 13 > p[1] + 52)) lose();
			}
			trunks.removeIf(p -> p[0] < -24);
			if (!over && (y > H - 30 || y < -20)) lose();
		}

		@Override
		void draw(GuiGraphicsExtractor g, int mx, int my) {
			long now = System.nanoTime();
			float dt = Math.min(0.1f, (now - last) / 1e9f);
			last = now;
			if (!ready && !over) for (int i = 0; i < 4 && !over; i++) move(dt / 4);
			else if (ready) y = 80 + 4 * (float) Math.sin(now / 3e8);
			g.fill(0, 0, W, H, 0xFF7AB6F0);
			for (int i = 0; i < 4; i++) {
				float x = 200 - (way * 0.3f + i * 62) % 248;
				g.pose().pushMatrix();
				g.pose().translate(x - 30, 0);
				g.fill(0, 18 + i * 17 % 40, 34, 26 + i * 17 % 40, 0xB0FFFFFF);
				g.fill(8, 12 + i * 17 % 40, 26, 18 + i * 17 % 40, 0xB0FFFFFF);
				g.pose().popMatrix();
			}
			for (float[] p : trunks) {
				g.pose().pushMatrix();
				g.pose().translate(p[0], 0);
				int a = Math.round(p[1]), b = a + 52;
				g.enableScissor(-1, 0, 21, a);
				for (int k = a - 20; k > -20; k -= 20) Mc.block(g, "oak_log", 0, k, 20, 0xFFFFFFFF);
				g.disableScissor();
				g.enableScissor(-1, b, 21, H - 16);
				for (int k = b; k < H - 16; k += 20) Mc.block(g, "oak_log", 0, k, 20, 0xFFFFFFFF);
				g.disableScissor();
				g.fill(-2, a - 5, 22, a, 0xFF3F7A2C);
				g.fill(-2, b, 22, b + 5, 0xFF3F7A2C);
				g.pose().popMatrix();
			}
			g.pose().pushMatrix();
			g.pose().translate(-(way % 16), 0);
			for (int x = 0; x < W + 16; x += 16) Mc.block(g, "grass_block_side", x, H - 16, 16, 0xFFFFFFFF);
			g.pose().popMatrix();
			g.pose().pushMatrix();
			g.pose().translate(44, y + 8);
			g.pose().rotate(Math.max(-0.4f, Math.min(1.1f, v * 0.006f)));
			g.pose().scale(1.4f, 1.4f);
			for (int j = 0; j < BIRD.length; j++) for (int i = 0; i < BIRD[j].length(); i++) {
				char ch = BIRD[j].charAt(i);
				if (ch == '.') continue;
				int up = ch == 'G' && flap > 0.4f ? -3 : 0;
				g.fill(i - 5, j - 6 + up, i - 4, j - 5 + up, switch (ch) {
					case 'K' -> 0xFF101010;
					case 'O', 'Y' -> 0xFFF0B030;
					case 'R' -> 0xFFD02020;
					case 'G' -> 0xFFD0D0D8;
					default -> 0xFFFFFFFF;
				});
			}
			g.pose().popMatrix();
			if (!ready) Mc.big(g, "" + score, W / 2, 8, 2, 0xFFFFFFFF);
		}

		@Override
		boolean key(int k) {
			if (k != InputConstants.KEY_SPACE && dir(k) != 0) return false;
			flap();
			return true;
		}

		@Override
		void press(int x, int y, boolean right) {
			flap();
		}

		@Override
		String help() {
			return "Пробел или мышь — взмах";
		}
	}

	/** Сапёр: под камнем спрятан динамит. */
	public static final class Mines extends Game {
		static final int CW = 9, CH = 10, S = 17, OX = 5, OY = 4, BOMBS = 14;
		final boolean[] bomb = new boolean[CW * CH], open = new boolean[CW * CH], flag = new boolean[CW * CH];
		private long began, ended;
		private boolean flagging;

		private void lay(int safe) {
			for (int n = 0; n < BOMBS; ) {
				int i = RND.nextInt(CW * CH);
				if (bomb[i] || Math.abs(i % CW - safe % CW) < 2 && Math.abs(i / CW - safe / CW) < 2) continue;
				bomb[i] = true;
				n++;
			}
			ready = false;
			began = System.currentTimeMillis();
		}

		private int near(int i) {
			int n = 0;
			for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) {
				int a = i % CW + x, b = i / CW + y;
				if (a >= 0 && b >= 0 && a < CW && b < CH && bomb[b * CW + a]) n++;
			}
			return n;
		}

		void dig(int start) {
			if (over || flag[start] || open[start]) return;
			if (ready) lay(start);
			if (bomb[start]) {
				open[start] = true;
				ended = System.currentTimeMillis();
				lose();
				return;
			}
			ArrayDeque<Integer> q = new ArrayDeque<>(List.of(start));
			while (!q.isEmpty()) {
				int i = q.poll();
				if (open[i] || flag[i]) continue;
				open[i] = true;
				if (near(i) != 0) continue;
				for (int y = -1; y < 2; y++) for (int x = -1; x < 2; x++) {
					int a = i % CW + x, b = i / CW + y;
					if (a >= 0 && b >= 0 && a < CW && b < CH && !open[b * CW + a]) q.add(b * CW + a);
				}
			}
			Snd.raw("block.stone.break", 0.5f, 1);
			for (int i = 0; i < open.length; i++) if (!open[i] && !bomb[i]) return;
			over = won = true;
			ended = System.currentTimeMillis();
			score = (int) Math.max(10, 1000 - (ended - began) / 250);
			Snd.raw("entity.player.levelup", 0.5f, 1);
		}

		@Override
		void press(int x, int y, boolean right) {
			if (over) return;
			if (y >= OY + CH * S) {
				if (x < W / 2) flagging = !flagging;
				return;
			}
			int a = (x - OX) / S, b = (y - OY) / S;
			if (x < OX || y < OY || a >= CW || b >= CH) return;
			int i = b * CW + a;
			if (right != flagging) {
				if (!open[i]) {
					flag[i] = !flag[i];
					Snd.raw("block.wood.place", 0.5f, 1.4f);
				}
			} else dig(i);
		}

		@Override
		void draw(GuiGraphicsExtractor g, int mx, int my) {
			int[] col = {0, 0xFF55AAFF, 0xFF55FF55, 0xFFFF5555, 0xFFCC66FF, 0xFFFFAA00, 0xFF55FFFF, 0xFFFFFFFF, 0xFFAAAAAA};
			int left = BOMBS;
			for (int i = 0; i < CW * CH; i++) {
				int x = OX + i % CW * S, y = OY + i / CW * S;
				boolean show = open[i] || over && bomb[i] && !flag[i];
				if (flag[i]) left--;
				Mc.block(g, !show ? "stone" : bomb[i] ? "tnt_side" : "coarse_dirt", x, y, S, show ? bomb[i] ? open[i] ? 0xFFFF7070 : 0xFFFFFFFF : 0xFF8A8A8A : 0xFFFFFFFF);
				Mc.frame(g, x, y, x + S, y + S, show ? 0x50000000 : 0x70000000);
				if (!show) g.fill(x + 1, y + 1, x + S - 1, y + 2, 0x60FFFFFF);
				if (show && !bomb[i] && near(i) > 0) Mc.text(g, "" + near(i), x + S / 2 + 1, y + 5, col[near(i)], 1, true);
				if (flag[i]) Mc.item(g, "redstone_torch", x + 1, y);
				if (!over && !show && mx >= x && mx < x + S && my >= y && my < y + S) g.fill(x, y, x + S, y + S, 0x40FFFFFF);
			}
			long t = ready ? 0 : ((over ? ended : System.currentTimeMillis()) - began) / 1000;
			g.nextStratum();
			Mc.text(g, flagging ? "[Ставлю флажки]" : "[Копаю]", 5, H - 11, flagging ? 0xFFFF7070 : 0xFFFFFF55, 0, true);
			Mc.text(g, "осталось " + left + ", " + t + " с", W - 6, H - 11, 0xFFFFFFFF, 2, true);
		}

		@Override
		String help() {
			return "Правая кнопка — флажок";
		}
	}

	/** «Четыре в ряд»: с компьютером или с другом по телефону. */
	public static final class Row extends Game {
		/** С кем играю; null — с компьютером. */
		public final String peer;
		public final String id;
		/** Мой цвет: 1 — красные, ходят первыми, 2 — жёлтые. */
		public final int me;
		public String moves = "";
		/** Согласился ли друг. */
		public boolean on;
		String note = "";
		private int[] b = Four.board("");
		private long dropAt, told, botAt;

		public Row(String peer, String id, int me) {
			this.peer = peer;
			this.id = id;
			this.me = me;
			ready = false;
			on = peer == null;
		}

		boolean mine() {
			return on && !over && moves.length() % 2 + 1 == me;
		}

		/** Поставить партию в это состояние; чужую или невозможную строку не принимает. */
		boolean set(String m) {
			if (m.length() <= moves.length() || !m.startsWith(moves)) return false;
			int[] n = Four.board(m);
			if (n == null) return false;
			moves = m;
			b = n;
			dropAt = System.currentTimeMillis();
			Snd.raw("block.stone.place", 0.6f, 1.3f);
			int[] l = Four.line(b);
			if (l != null || m.length() == 42) {
				over = true;
				won = l != null && b[l[0]] == me;
				if (won) score = 1;
				note = l == null ? "Ничья" : won ? "Победа!" : "Проигрыш";
				Snd.raw(won ? "entity.player.levelup" : "block.note_block.bass", 0.5f, 1);
			}
			return true;
		}

		public void put(int c) {
			if (!mine() || c < 0 || c > 6 || !set(moves + c)) return;
			if (peer != null) PhoneState.net().play(peer, "state", id, moves);
			else botAt = System.currentTimeMillis() + 550;
		}

		/** Раз в такт: ход компьютера, а с другом — повтор на случай, если записка потерялась. */
		void tick() {
			long now = System.currentTimeMillis();
			if (peer == null) {
				if (!over && !mine() && now > botAt) set(moves + Four.think(moves, 4));
				return;
			}
			if (now - told < 4000 || note.equals("Друг вышел") || note.equals("Друг не хочет")) return;
			told = now;
			if (!on) PhoneState.net().play(peer, "ask", id, "");
			else if (!over || now - dropAt < 15_000) PhoneState.net().play(peer, "state", id, moves);
		}

		@Override
		void press(int x, int y, boolean right) {
			if (y >= 20) put((x - 5) / 22);
		}

		@Override
		void draw(GuiGraphicsExtractor g, int mx, int my) {
			int s = 22, ox = 5, oy = 42;
			String t = !note.isEmpty() ? note : !on ? "Жду согласия…" : mine() ? "Твой ход" : peer == null ? "Думаю…" : "Ходит " + PhoneState.nameOf(peer);
			Mc.text(g, Mc.fit(t, 150), W / 2, 8, mine() ? 0xFF55FF55 : 0xFFFFFF55, 1, true);
			int c = mx >= ox && mx < ox + 7 * s ? (mx - ox) / s : -1;
			if (mine() && c >= 0 && my >= 0 && my < H) disc(g, me, ox + c * s + 2, oy - 21 + (int) (System.currentTimeMillis() / 300 % 2), 0xB0FFFFFF);
			Mc.tile(g, "lapis_block", ox - 1, oy - 1, ox + 7 * s + 1, oy + 6 * s + 1, 0xFF7088D8);
			int[] win = Four.line(b);
			int lastC = moves.isEmpty() ? -1 : moves.charAt(moves.length() - 1) - '0', lastY = -1;
			for (int y = 0; y < 6 && lastC >= 0; y++) if (b[y * 7 + lastC] != 0) lastY = y;
			float q = Math.min(1, (System.currentTimeMillis() - dropAt) / 260f);
			for (int i = 0; i < 42; i++) {
				int x = ox + i % 7 * s + 2, y = oy + (5 - i / 7) * s + 2;
				g.fill(x, y, x + 18, y + 18, 0xFF14182C);
				if (b[i] == 0 || i % 7 == lastC && i / 7 == lastY && q < 1) continue;
				disc(g, b[i], x, y, 0xFFFFFFFF);
				if (win != null && has(win, i) && System.currentTimeMillis() / 250 % 2 == 0) Mc.frame(g, x - 1, y - 1, x + 19, y + 19, 0xFFFFFFFF);
			}
			if (lastC >= 0 && q < 1) disc(g, b[lastY * 7 + lastC], ox + lastC * s + 2, Math.round(oy - 20 + ((5 - lastY) * s + 22) * q * q), 0xFFFFFFFF);
		}

		private static boolean has(int[] l, int v) {
			for (int i : l) if (i == v) return true;
			return false;
		}

		private static void disc(GuiGraphicsExtractor g, int v, int x, int y, int tint) {
			Mc.block(g, v == 1 ? "redstone_block" : "gold_block", x, y, 18, tint);
		}

		@Override
		String help() {
			return "Собери четыре в ряд";
		}
	}

	// ---------- игра с другом ----------

	/** Приглашение поиграть. */
	public record Invite(String from, String id, long at) {
	}

	public static Row row;
	public static Invite invite;
	private static String refused = "";

	/** Позвать друга; null — играть с компьютером. */
	public static void start(String peer) {
		leave();
		row = new Row(peer, Keys.hex(Keys.random(6), 6), 1);
	}

	public static void accept() {
		Invite i = invite;
		invite = null;
		if (i == null) return;
		leave();
		row = new Row(i.from, i.id, 2);
		row.on = true;
		PhoneState.net().play(i.from, "yes", i.id, "");
	}

	public static void refuse() {
		if (invite == null) return;
		refused = invite.id;
		PhoneState.net().play(invite.from, "no", invite.id, "");
		invite = null;
	}

	public static void leave() {
		if (row != null && row.peer != null && !row.over) {
			refused = row.id;
			PhoneState.net().play(row.peer, "no", row.id, "");
		}
		row = null;
	}

	/** Записка от друга об игре. */
	static void on(String from, String what, String id, String moves) {
		boolean ours = row != null && from.equals(row.peer) && id.equals(row.id);
		switch (what) {
			case "ask" -> {
				if (ours && row.on) PhoneState.net().play(from, "yes", id, "");
				else if (id.equals(refused)) PhoneState.net().play(from, "no", id, "");
				else if (!ours) {
					boolean fresh = invite == null || !invite.id.equals(id);
					if (fresh && invite != null && !invite.from.equals(from)) return;
					invite = new Invite(from, id, System.currentTimeMillis());
					if (fresh) PhoneState.toast(from, PhoneState.nameOf(from), "Зовёт в «Четыре в ряд»", true);
				}
			}
			case "yes" -> {
				if (ours && !row.on) {
					row.on = true;
					Snd.play("connect", 0.6f);
				}
			}
			case "state" -> {
				if (!ours) return;
				row.on = true;
				if (row.set(moves) && !PhoneScreen.playing()) PhoneState.toast(from, PhoneState.nameOf(from), row.over ? "Партия закончена" : "Твой ход", true);
			}
			case "no" -> {
				if (invite != null && invite.id.equals(id)) invite = null;
				if (ours && !row.over) {
					row.note = row.on ? "Друг вышел" : "Друг не хочет";
					row.over = true;
				}
			}
			default -> {
			}
		}
	}

	static void tick() {
		if (row != null) row.tick();
		if (invite != null && System.currentTimeMillis() - invite.at > 12_000) invite = null;
	}
}
