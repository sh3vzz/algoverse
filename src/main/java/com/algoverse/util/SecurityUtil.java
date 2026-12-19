package com.algoverse.util;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

/**
 * Cryptographic password hashing (PBKDF2WithHmacSHA256) and secure token/code generation.
 */
public final class SecurityUtil {
    private static final SecureRandom RNG = new SecureRandom();
    private static final int PBKDF2_ITERATIONS = 65_536;
    private static final int KEY_LENGTH_BITS = 256;
    private static final String ROOM_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private SecurityUtil() {}

    /** Generates a 16-byte random salt encoded in Base64. */
    public static String generateSalt() {
        byte[] salt = new byte[16];
        RNG.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    /** Hashes a password with PBKDF2WithHmacSHA256 using the given Base64 salt. */
    public static String hashPassword(String password, String base64Salt) {
        try {
            byte[] salt = Base64.getDecoder().decode(base64Salt);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            byte[] hash = skf.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing unavailable", e);
        }
    }

    /** Constant-time password verification against stored Base64 hash and salt. */
    public static boolean verifyPassword(String password, String base64Salt, String expectedBase64Hash) {
        if (password == null || base64Salt == null || expectedBase64Hash == null) {
            return false;
        }
        String computed = hashPassword(password, base64Salt);
        byte[] a = Base64.getDecoder().decode(computed);
        byte[] b = Base64.getDecoder().decode(expectedBase64Hash);
        return MessageDigest.isEqual(a, b);
    }

    /** Generates a 256-bit URL-safe session token. */
    public static String generateToken() {
        byte[] bytes = new byte[32];
        RNG.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Generates a 6-character unambiguous room code. */
    public static String generateRoomCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(ROOM_ALPHABET.charAt(RNG.nextInt(ROOM_ALPHABET.length())));
        }
        return sb.toString();
    }
}
