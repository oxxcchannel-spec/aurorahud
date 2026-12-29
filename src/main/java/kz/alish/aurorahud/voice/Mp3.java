package kz.alish.aurorahud.voice;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import java.io.IOException;
import java.io.InputStream;

/** MP3 любого вида (в том числе 16–24 кГц, как у многих мемов) как поток 16-битных сэмплов. */
final class Mp3 extends InputStream {
	private final Bitstream in;
	private final Decoder dec = new Decoder();
	private byte[] buf = new byte[0];
	private int at, bad;
	int rate, channels;

	Mp3(InputStream src) throws IOException {
		in = new Bitstream(src);
		if (!next()) throw new IOException("в файле нет звука MP3");
	}

	private boolean next() throws IOException {
		while (true) {
			try {
				Header h = in.readFrame();
				if (h == null) return false;
				SampleBuffer s = (SampleBuffer) dec.decodeFrame(h, in);
				in.closeFrame();
				if (rate == 0) {
					rate = s.getSampleFrequency();
					channels = s.getChannelCount();
				}
				short[] a = s.getBuffer();
				int n = s.getBufferLength();
				if (n == 0) continue;
				byte[] b = new byte[n * 2];
				for (int i = 0; i < n; i++) {
					b[i * 2] = (byte) a[i];
					b[i * 2 + 1] = (byte) (a[i] >> 8);
				}
				buf = b;
				at = 0;
				return true;
			} catch (BitstreamException | javazoom.jl.decoder.DecoderException | RuntimeException e) {
				// испорченный кусочек пропускаем, но не бесконечно
				if (++bad > 60) return false;
				in.closeFrame();
			}
		}
	}

	@Override
	public int read() throws IOException {
		byte[] b = new byte[1];
		return read(b, 0, 1) < 0 ? -1 : b[0] & 255;
	}

	@Override
	public int read(byte[] b, int off, int len) throws IOException {
		if (at >= buf.length && !next()) return -1;
		int n = Math.min(len, buf.length - at);
		System.arraycopy(buf, at, b, off, n);
		at += n;
		return n;
	}

	@Override
	public void close() throws IOException {
		try {
			in.close();
		} catch (BitstreamException e) {
			throw new IOException(e);
		}
	}
}
