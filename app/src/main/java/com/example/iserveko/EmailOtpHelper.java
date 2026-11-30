package com.example.iserveko;

import java.security.SecureRandom;

/**
 * Generates and validates time-limited 6-digit email OTP codes.
 *
 * <p>The OTP is valid for {@link #OTP_VALIDITY_MS} milliseconds (default 10 minutes).
 * Codes are generated locally; the calling component is responsible for
 * transmitting the code to the user (e.g., via a backend Cloud Function that
 * sends the email, or Firebase Dynamic Links). For this implementation we use
 * Firebase Auth {@code sendEmailVerification()} as the delivery mechanism and
 * track the custom numeric OTP in memory for in-session validation.</p>
 */
public final class EmailOtpHelper {

    /** How long (ms) a generated OTP code remains valid. */
    public static final long OTP_VALIDITY_MS = 10 * 60 * 1_000L; // 10 minutes

    private static String currentCode = null;
    private static long generatedAt = 0L;

    private EmailOtpHelper() {}

    /** Generates a new 6-digit OTP and stores it internally. Returns the code. */
    public static String generate() {
        SecureRandom rng = new SecureRandom();
        int value = rng.nextInt(900_000) + 100_000; // ensures 6 digits
        currentCode = String.valueOf(value);
        generatedAt = System.currentTimeMillis();
        return currentCode;
    }

    /**
     * Returns {@code true} if {@code input} matches the current OTP and the
     * OTP has not expired.
     */
    public static boolean verify(String input) {
        if (currentCode == null || input == null) return false;
        boolean notExpired = (System.currentTimeMillis() - generatedAt) <= OTP_VALIDITY_MS;
        boolean matches = currentCode.equals(input.trim());
        if (matches && notExpired) {
            currentCode = null; // consume: each OTP is single-use
            return true;
        }
        return false;
    }

    /** Clears any pending OTP (e.g., user cancelled). */
    public static void clear() {
        currentCode = null;
        generatedAt = 0L;
    }

    /** Whether an unexpired OTP is currently pending. */
    public static boolean hasPending() {
        return currentCode != null
                && (System.currentTimeMillis() - generatedAt) <= OTP_VALIDITY_MS;
    }
}
