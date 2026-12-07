package com.example.iserveko;

import android.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * RFC 6238 TOTP (Time-based One-Time Password) validator.
 * Validates a 6-digit code against a Base32-encoded TOTP secret.
 * Accepts codes within a ±1 time-step window (90-second validity).
 */
public final class TotpUtil {

    private static final int DIGITS = 6;
    private static final int STEP_SECONDS = 30;
    private static final int WINDOW = 1; // ±1 step tolerance

    private TotpUtil() {}

    /**
     * Returns true if the provided 6-digit code is valid for the given
     * Base32-encoded TOTP secret at the current system time.
     *
     * @param base32Secret Base32-encoded shared secret (from authenticator setup key)
     * @param code         6-digit code entered by the user
     */
    public static boolean isValidTotp(String base32Secret, String code) {
        return isValidTotpAtTime(base32Secret, code, System.currentTimeMillis());
    }

    static boolean isValidTotpAtTime(String base32Secret, String code, long timeMillis) {
        if (base32Secret == null || base32Secret.isEmpty() || code == null || code.length() != DIGITS) {
            return false;
        }
        try {
            byte[] keyBytes = base32Decode(base32Secret.trim().toUpperCase().replace(" ", ""));
            long timeStep = timeMillis / 1000L / STEP_SECONDS;

            for (int i = -WINDOW; i <= WINDOW; i++) {
                String expected = generateTotp(keyBytes, timeStep + i);
                if (expected.equals(code)) {
                    return true;
                }
            }
        } catch (Exception e) {
            android.util.Log.e("TotpUtil", "TOTP validation error", e);
        }
        return false;
    }

    private static String generateTotp(byte[] key, long timeStep) throws Exception {
        byte[] msg = longToBytes(timeStep);
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(key, "HmacSHA1"));
        byte[] hash = mac.doFinal(msg);

        int offset = hash[hash.length - 1] & 0x0F;
        int binary =
                ((hash[offset] & 0x7F) << 24)
                        | ((hash[offset + 1] & 0xFF) << 16)
                        | ((hash[offset + 2] & 0xFF) << 8)
                        | (hash[offset + 3] & 0xFF);

        int otp = binary % (int) Math.pow(10, DIGITS);
        return String.format("%0" + DIGITS + "d", otp);
    }

    private static byte[] longToBytes(long value) {
        byte[] result = new byte[8];
        for (int i = 7; i >= 0; i--) {
            result[i] = (byte) (value & 0xFF);
            value >>= 8;
        }
        return result;
    }

    // Minimal RFC 4648 Base32 decoder (no padding required)
    private static byte[] base32Decode(String input) {
        final String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        // Remove padding
        input = input.replace("=", "");
        int length = input.length();
        int byteCount = length * 5 / 8;
        byte[] result = new byte[byteCount];

        int buffer = 0;
        int bitsLeft = 0;
        int idx = 0;

        for (char c : input.toCharArray()) {
            int value = alphabet.indexOf(c);
            if (value < 0) throw new IllegalArgumentException("Invalid Base32 character: " + c);
            buffer = (buffer << 5) | value;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                result[idx++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return result;
    }
}
