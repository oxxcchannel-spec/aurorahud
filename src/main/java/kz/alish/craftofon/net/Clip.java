package kz.alish.craftofon.net;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Кружок в одном файле: голос и кадры JPEG со временем.
 * У всех кадров одинаковое начало (таблицы сжатия), поэтому хранится оно один раз.
 */
public record Clip(byte[] sound, List<Frame> frames) {
	public static final int MAX = 900_000, SECONDS = 15;

	/** at — миллисекунды от начала. */
	public record Frame(int at, byte[] jpeg) {
	}

	public byte[] write() {
		int size = 9 + sound.length;
		for (Frame f : frames) size += 10 + f.jpeg.length;
		ByteBuffer b = ByteBuffer.allocate(size).put((byte) 'K').put((byte) 1).putInt(sound.length).put(sound).putShort((short) frames.size());
		byte[] first = null;
		for (Frame f : frames) {
			int same = 0;
			if (first == null) first = f.jpeg;
			else while (same < 2000 && same < first.length && same < f.jpeg.length && first[same] == f.jpeg[same]) same++;
			b.putInt(f.at).putShort((short) same).putInt(f.jpeg.length - same).put(f.jpeg, same, f.jpeg.length - same);
		}
		return Arrays.copyOf(b.array(), b.position());
	}

	/** null — файл испорчен или это не кружок. */
	public static Clip read(byte[] d) {
		try {
			if (d == null || d.length > MAX) return null;
			ByteBuffer b = ByteBuffer.wrap(d);
			if (b.get() != 'K' || b.get() != 1) return null;
			int n = b.getInt();
			if (n < 0 || n > b.remaining()) return null;
			byte[] s = new byte[n];
			b.get(s);
			if (n > 0 && !PhoneNet.memo(s)) return null;
			int k = b.getShort(), last = -1;
			if (k < 1 || k > SECONDS * 32) return null;
			List<Frame> l = new ArrayList<>(k);
			byte[] first = null;
			for (int i = 0; i < k; i++) {
				int at = b.getInt(), same = b.getShort(), len = b.getInt();
				if (at < last || at > (SECONDS + 1) * 1000 || same < 0 || same > 2000 || len < 0 || len > b.remaining() || same > 0 && (first == null || same > first.length)) return null;
				last = at;
				byte[] j = new byte[same + len];
				if (same > 0) System.arraycopy(first, 0, j, 0, same);
				b.get(j, same, len);
				if (j.length < 100 || j.length > Link.SMALL * 4 || (j[0] & 255) != 0xFF || (j[1] & 255) != 0xD8) return null;
				if (first == null) first = j;
				l.add(new Frame(at, j));
			}
			return b.hasRemaining() ? null : new Clip(s, l);
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** Какой кадр показывать в этот момент. */
	public int index(long ms) {
		int i = 0;
		while (i + 1 < frames.size() && frames.get(i + 1).at <= ms) i++;
		return i;
	}
}
