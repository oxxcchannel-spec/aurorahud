package kz.alish.auroraphone.net;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.interfaces.XECPublicKey;
import java.security.spec.NamedParameterSpec;
import java.security.spec.XECPublicKeySpec;
import java.util.Arrays;
import java.util.HexFormat;

/** Ключи и шифрование: X25519 для общего секрета, AES-256-GCM для данных. Всё из стандартной Java. */
public final class Keys {
	public static final SecureRandom RND = new SecureRandom();

	public final PrivateKey priv;
	public final byte[] pub;

	private Keys(PrivateKey priv, byte[] pub) {
		this.priv = priv;
		this.pub = pub;
	}

	public static Keys fresh() {
		try {
			KeyPair k = KeyPairGenerator.getInstance("X25519").generateKeyPair();
			return new Keys(k.getPrivate(), raw((XECPublicKey) k.getPublic()));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	public static Keys load(byte[] pkcs8, byte[] pub) throws GeneralSecurityException {
		Keys k = new Keys(KeyFactory.getInstance("X25519").generatePrivate(new java.security.spec.PKCS8EncodedKeySpec(pkcs8)), pub);
		// проверка, что половинки подходят друг к другу
		Keys t = fresh();
		if (pub.length != 32 || !Arrays.equals(k.agree(t.pub), t.agree(pub))) throw new GeneralSecurityException("ключи не совпадают");
		return k;
	}

	private static byte[] raw(XECPublicKey p) {
		byte[] be = p.getU().toByteArray(), r = new byte[32];
		for (int i = 0; i < be.length && i < 32; i++) r[i] = be[be.length - 1 - i];
		return r;
	}

	public byte[] agree(byte[] other) throws GeneralSecurityException {
		if (other.length != 32) throw new GeneralSecurityException("длина ключа");
		byte[] be = new byte[32];
		for (int i = 0; i < 32; i++) be[i] = other[31 - i];
		be[0] &= 0x7F;
		KeyAgreement a = KeyAgreement.getInstance("X25519");
		a.init(priv);
		a.doPhase(KeyFactory.getInstance("X25519").generatePublic(new XECPublicKeySpec(NamedParameterSpec.X25519, new BigInteger(1, be))), true);
		return a.generateSecret();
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
		return HexFormat.of().formatHex(b, 0, n);
	}

	/**
	 * Номер телефона из ключа: 12 цифр. Хеш повторяется много раз, чтобы подобрать ключ
	 * под чужой номер было слишком долго.
	 */
	public static String number(byte[] pub) {
		byte[] h = sha(utf("aurora-phone-number"), pub);
		for (int i = 0; i < 20000; i++) h = sha(h, pub);
		long v = 0;
		for (int i = 0; i < 8; i++) v = v << 8 | h[i] & 255;
		return String.format("%012d", Long.remainderUnsigned(v, 1_000_000_000_000L));
	}

	/** 123456789012 → 123-456-789-012. */
	public static String pretty(String n) {
		return n.length() != 12 ? n : n.substring(0, 3) + "-" + n.substring(3, 6) + "-" + n.substring(6, 9) + "-" + n.substring(9);
	}
}
