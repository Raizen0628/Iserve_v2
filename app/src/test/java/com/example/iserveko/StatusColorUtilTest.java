package com.example.iserveko;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class StatusColorUtilTest {
    @Test public void formatsIsoDate() {
        assertEquals("Jan 15, 2025", StatusColorUtil.formatRequestDate("2025-01-15"));
    }
    @Test public void preservesUnknownDateText() {
        assertEquals("Not", StatusColorUtil.formatRequestDate("Not available"));
    }
    @Test public void emptyDateReturnsEmptyText() {
        assertEquals("", StatusColorUtil.formatRequestDate(""));
    }
}
