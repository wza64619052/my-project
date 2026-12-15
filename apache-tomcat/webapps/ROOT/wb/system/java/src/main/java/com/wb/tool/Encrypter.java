package com.wb.tool;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.DESKeySpec;

import com.wb.util.StringUtil;

/**
 * Provides common encryption/decryption methods.
 */
public class Encrypter {
	/**
	 * DES character constant.
	 */
	private static final String DES = "DES";
	/**
	 * SHA-256 character constant.
	 */
	private static final String SHA_256 = "SHA-256";

	/**
	 * Encrypt the specified text by the DES algorithm.
	 * @param text The text to encrypt.
	 * @param key 8 characters key.
	 * @return The encrypted text.
	 */
	public static String encrypt(String text, String key) throws Exception {
		return StringUtil.encodeBase64(encrypt(text.getBytes(StandardCharsets.UTF_8), key));
	}

	/**
	 * Decrypt the specified text by the DES algorithm.
	 * @param text The text to decrypt.
	 * @param key 8 characters key.
	 * @return The decrypted text.
	 */
	public static String decrypt(String text, String key) throws Exception {
		return new String(decrypt(StringUtil.decodeBase64(text), key), StandardCharsets.UTF_8);
	}

	/**
	 * Encrypt the specified bytes by the DES algorithm.
	 * @param bytes The bytes to encrypt.
	 * @param key 8 characters key.
	 * @return The encrypted bytes.
	 */
	public static byte[] encrypt(byte[] bytes, String key) throws Exception {
		byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
		SecureRandom sr = new SecureRandom();
		DESKeySpec dks = new DESKeySpec(keyBytes);
		SecretKeyFactory keyFactory = SecretKeyFactory.getInstance(DES);
		SecretKey securekey = keyFactory.generateSecret(dks);
		Cipher cipher = Cipher.getInstance(DES);
		cipher.init(Cipher.ENCRYPT_MODE, securekey, sr);
		return cipher.doFinal(bytes);
	}

	/**
	 * Decrypt the specified bytes by the DES algorithm.
	 * @param bytes The bytes to decrypt.
	 * @param key 8 characters key.
	 * @return The decrypted bytes.
	 */
	public static byte[] decrypt(byte[] bytes, String key) throws Exception {
		byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
		SecureRandom sr = new SecureRandom();
		DESKeySpec dks = new DESKeySpec(keyBytes);
		SecretKeyFactory keyFactory = SecretKeyFactory.getInstance(DES);
		SecretKey securekey = keyFactory.generateSecret(dks);
		Cipher cipher = Cipher.getInstance(DES);
		cipher.init(Cipher.DECRYPT_MODE, securekey, sr);
		return cipher.doFinal(bytes);
	}

	/**
	 * Encrypt the specified text by the SHA-256 algorithm.
	 * @param text The text to encrypt.
	 * @return The encrypted text.
	 */
	public static String getSHA(String text) throws Exception {
		return getSHA(text, SHA_256);
	}

	/**
	 * Encrypt the specified text by the specified algorithm.
	 * @param text The text to encrypt.
	 * @param algorithm Encrypt algorithm, includes SHA-1, SHA-2224, SHA-256, SHA-384 and SHA-512.
	 * @return The encrypted text.
	 */
	public static String getSHA(String text, String algorithm) throws Exception {
		MessageDigest messageDigest;

		messageDigest = MessageDigest.getInstance(algorithm);
		messageDigest.update(text.getBytes(StandardCharsets.UTF_8));
		return StringUtil.toHex(messageDigest.digest());
	}

	/**
	 * Encrypt the specified text by the MD5 algorithm.
	 * @param text The text to encrypt.
	 * @return The encrypted text.
	 */
	public static String getMD5(String text) throws Exception {
		MessageDigest md = MessageDigest.getInstance("MD5");
		md.update(text.getBytes(StandardCharsets.UTF_8));
		return StringUtil.toHex(md.digest());
	}
}