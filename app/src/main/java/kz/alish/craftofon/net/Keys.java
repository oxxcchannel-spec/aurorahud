package kz.alish.craftofon.net;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/** Ключи и шифрование: X25519 для общего секрета, AES-256-GCM для данных. X25519 свой: в старых Android его нет. */
public final class Keys {
	public static final SecureRandom RND = new SecureRandom();

	/** Закрытая половинка ключа, 32 байта. */
	public static final class Priv {
		private final byte[] raw;

		Priv(byte[] raw) {
			this.raw = raw;
		}

		public byte[] getEncoded() {
			return raw.clone();
		}
	}

	public final Priv priv;
	public final byte[] pub;

	private Keys(Priv priv, byte[] pub) {
		this.priv = priv;
		this.pub = pub;
	}

	public static Keys fresh() {
		byte[] k = random(32);
		return new Keys(new Priv(k), X25519.base(k));
	}

	public static Keys load(byte[] raw, byte[] pub) throws GeneralSecurityException {
		if (raw.length != 32 || !Arrays.equals(X25519.base(raw), pub)) throw new GeneralSecurityException("ключи не совпадают");
		return new Keys(new Priv(raw), pub);
	}

	public byte[] agree(byte[] other) throws GeneralSecurityException {
		if (other.length != 32) throw new GeneralSecurityException("длина ключа");
		byte[] r = X25519.mult(priv.raw, other);
		int any = 0;
		for (byte b : r) any |= b;
		if (any == 0) throw new GeneralSecurityException("плохой ключ");
		return r;
	}

	public static byte[] sha(byte[]... parts) {
		try {
			MessageDigest d = MessageDigest.getInstance("SHA-256");
			for (byte[] p : parts) d.update(p);
			return d.digest();
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	public static byte[] utf(String s) {
		return s.getBytes(StandardCharsets.UTF_8);
	}

	public static byte[] derive(byte[] secret, String label) {
		try {
			Mac m = Mac.getInstance("HmacSHA256");
			m.init(new SecretKeySpec(secret, "HmacSHA256"));
			return m.doFinal(utf(label));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	public static byte[] seal(byte[] key, byte[] nonce, byte[] aad, byte[] data) throws GeneralSecurityException {
		Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
		c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
		c.updateAAD(aad);
		return c.doFinal(data);
	}

	public static byte[] open(byte[] key, byte[] nonce, byte[] aad, byte[] data, int off, int len) throws GeneralSecurityException {
		Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
		c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
		c.updateAAD(aad);
		return c.doFinal(data, off, len);
	}

	public static byte[] random(int n) {
		byte[] b = new byte[n];
		RND.nextBytes(b);
		return b;
	}

	public static String hex(byte[] b, int n) {
		StringBuilder s = new StringBuilder(n * 2);
		for (int i = 0; i < n; i++) s.append(Character.forDigit(b[i] >> 4 & 15, 16)).append(Character.forDigit(b[i] & 15, 16));
		return s.toString();
	}

	/**
	 * Номер телефона из ключа: 12 цифр. Хеш повторяется много раз, чтобы подобрать ключ
	 * под чужой номер было слишком долго.
	 */
	public static String number(byte[] pub) {
		byte[] h = sha(utf("craftofon-number"), pub);
		for (int i = 0; i < 20000; i++) h = sha(h, pub);
		long v = 0;
		for (int i = 0; i < 8; i++) v = v << 8 | h[i] & 255;
		return String.format(java.util.Locale.ROOT, "%012d", Long.remainderUnsigned(v, 1_000_000_000_000L));
	}

	/** 123456789012 → 123-456-789-012. */
	public static String pretty(String n) {
		return n.length() != 12 ? n : n.substring(0, 3) + "-" + n.substring(3, 6) + "-" + n.substring(6, 9) + "-" + n.substring(9);
	}
}
