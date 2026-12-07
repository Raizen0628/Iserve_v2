package com.example.iserveko;

import org.junit.Test;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TotpUtilTest {
    @Test public void validatesRfc6238VectorAtFixedTime() {
        String secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        assertTrue(TotpUtil.isValidTotpAtTime(secret, "287082", 59_000L));
    }
    @Test public void rejectsWrongCode() {
        String secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
        assertFalse(TotpUtil.isValidTotpAtTime(secret, "000000", 59_000L));
    }
    @Test public void rejectsMalformedInput() {
        assertFalse(TotpUtil.isValidTotpAtTime("", "123456", 59_000L));
        assertFalse(TotpUtil.isValidTotpAtTime("JBSWY3DPEHPK3PXP", "12345", 59_000L));
    }
}
