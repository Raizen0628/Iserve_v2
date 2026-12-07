package com.example.iserveko;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BorrowStockCalculatorTest {
    @Test public void remainingStockNeverGoesBelowZero() {
        assertEquals(5L, BorrowStockCalculator.remaining(10L, 5L));
        assertEquals(0L, BorrowStockCalculator.remaining(10L, 15L));
    }
    @Test public void approvalRequiresEnoughStock() {
        assertTrue(BorrowStockCalculator.canApprove(10L, 10L));
        assertFalse(BorrowStockCalculator.canApprove(9L, 10L));
        assertFalse(BorrowStockCalculator.canApprove(10L, -1L));
    }
    @Test public void approvalAndReturnUpdateStock() {
        assertEquals(7L, BorrowStockCalculator.afterApproval(10L, 3L));
        assertEquals(13L, BorrowStockCalculator.afterReturn(10L, 3L));
    }
    @Test(expected = IllegalArgumentException.class)
    public void approvalRejectsInsufficientStock() {
        BorrowStockCalculator.afterApproval(2L, 3L);
    }
}
