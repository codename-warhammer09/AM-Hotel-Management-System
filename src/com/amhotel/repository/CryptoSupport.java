package com.amhotel.repository;

import com.amhotel.exception.AccountException;
import com.amhotel.exception.PersistenceException;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * Small JDK-only helpers for password-based keys and authenticated local encryption.
 */
public final class CryptoSupport {
    private static final int SALT_SIZE = 16;
    private static final int IV_SIZE = 12;
    private static final int KEY_SIZE_BYTES = 64;
    private static final int ITERATIONS = 310_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private CryptoSupport() {
    }

    public static byte[] newSalt() {
        byte[] salt = new byte[SALT_SIZE];
        RANDOM.nextBytes(salt);
        return salt;
    }

    public static byte[] newDataKey() {
        byte[] key = new byte[32];
        RANDOM.nextBytes(key);
        return key;
    }

    public static byte[] deriveMaterial(char[] secret, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(secret, salt, ITERATIONS, KEY_SIZE_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new AccountException("Secure password processing is unavailable.", ex);
        } finally {
            spec.clearPassword();
        }
    }

    public static byte[] firstHalf(byte[] material) {
        return Arrays.copyOfRange(material, 0, 32);
    }

    public static byte[] secondHalf(byte[] material) {
        return Arrays.copyOfRange(material, 32, 64);
    }

    public static EncryptedValue encrypt(byte[] key, byte[] plainText) {
        byte[] iv = new byte[IV_SIZE];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            return new EncryptedValue(iv, cipher.doFinal(plainText));
        } catch (GeneralSecurityException ex) {
            throw new PersistenceException("Could not encrypt local hotel data.", ex);
        }
    }

    public static byte[] decrypt(byte[] key, byte[] iv, byte[] cipherText) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            return cipher.doFinal(cipherText);
        } catch (AEADBadTagException ex) {
            throw new PersistenceException("The saved data failed its integrity check.", ex);
        } catch (GeneralSecurityException ex) {
            throw new PersistenceException("Could not decrypt local hotel data.", ex);
        }
    }

    public static boolean matches(byte[] expected, byte[] actual) {
        return MessageDigest.isEqual(expected, actual);
    }

    public static String randomReferralKey() {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder key = new StringBuilder(24);
        for (int i = 0; i < 24; i++) {
            key.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return key.toString();
    }

    public record EncryptedValue(byte[] iv, byte[] cipherText) {
    }
}
