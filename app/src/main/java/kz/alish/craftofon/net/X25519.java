package kz.alish.craftofon.net;

/** Умножение на кривой Curve25519 (RFC 7748). Перенос известной открытой реализации TweetNaCl: время работы не зависит от ключа. */
final class X25519 {
	private static final long[] A24 = {0xDB41, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};

	private X25519() {
	}

	private static void carry(long[] o) {
		for (int i = 0; i < 16; i++) {
			o[i] += 1L << 16;
			long c = o[i] >> 16;
			o[(i + 1) * (i < 15 ? 1 : 0)] += c - 1 + 37 * (c - 1) * (i == 15 ? 1 : 0);
			o[i] -= c << 16;
		}
	}

	private static void swap(long[] p, long[] q, int b) {
		long c = ~(b - 1L);
		for (int i = 0; i < 16; i++) {
			long t = c & (p[i] ^ q[i]);
			p[i] ^= t;
			q[i] ^= t;
		}
	}

	private static void add(long[] o, long[] a, long[] b) {
		for (int i = 0; i < 16; i++) o[i] = a[i] + b[i];
	}

	private static void sub(long[] o, long[] a, long[] b) {
		for (int i = 0; i < 16; i++) o[i] = a[i] - b[i];
	}

	private static void mul(long[] o, long[] a, long[] b) {
		long[] t = new long[31];
		for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) t[i + j] += a[i] * b[j];
		for (int i = 0; i < 15; i++) t[i] += 38 * t[i + 16];
		System.arraycopy(t, 0, o, 0, 16);
		carry(o);
		carry(o);
	}

	private static byte[] pack(long[] n) {
		long[] m = new long[16], t = n.clone();
		carry(t);
		carry(t);
		carry(t);
		for (int j = 0; j < 2; j++) {
			m[0] = t[0] - 0xffed;
			for (int i = 1; i < 15; i++) {
				m[i] = t[i] - 0xffff - (m[i - 1] >> 16 & 1);
				m[i - 1] &= 0xffff;
			}
			m[15] = t[15] - 0x7fff - (m[14] >> 16 & 1);
			int b = (int) (m[15] >> 16 & 1);
			m[14] &= 0xffff;
			swap(t, m, 1 - b);
		}
		byte[] o = new byte[32];
		for (int i = 0; i < 16; i++) {
			o[2 * i] = (byte) t[i];
			o[2 * i + 1] = (byte) (t[i] >> 8);
		}
		return o;
	}

	static byte[] base(byte[] k) {
		byte[] nine = new byte[32];
		nine[0] = 9;
		return mult(k, nine);
	}

	static byte[] mult(byte[] key, byte[] point) {
		byte[] z = key.clone();
		z[31] = (byte) (z[31] & 127 | 64);
		z[0] &= (byte) 248;
		long[] x = new long[16], a = new long[16], b, c = new long[16], d = new long[16], e = new long[16], f = new long[16];
		for (int i = 0; i < 16; i++) x[i] = (point[2 * i] & 255) + ((long) (point[2 * i + 1] & 255) << 8);
		x[15] &= 0x7fff;
		b = x.clone();
		a[0] = d[0] = 1;
		for (int i = 254; i >= 0; i--) {
			int r = z[i >>> 3] >>> (i & 7) & 1;
			swap(a, b, r);
			swap(c, d, r);
			add(e, a, c);
			sub(a, a, c);
			add(c, b, d);
			sub(b, b, d);
			mul(d, e, e);
			mul(f, a, a);
			mul(a, c, a);
			mul(c, b, e);
			add(e, a, c);
			sub(a, a, c);
			mul(b, a, a);
			sub(c, d, f);
			mul(a, c, A24);
			add(a, a, d);
			mul(c, c, a);
			mul(a, d, f);
			mul(d, b, x);
			mul(b, e, e);
			swap(a, b, r);
			swap(c, d, r);
		}
		// обратный элемент
		long[] inv = c.clone();
		for (int i = 253; i >= 0; i--) {
			mul(inv, inv, inv);
			if (i != 2 && i != 4) mul(inv, inv, c);
		}
		mul(a, a, inv);
		return pack(a);
	}
}
