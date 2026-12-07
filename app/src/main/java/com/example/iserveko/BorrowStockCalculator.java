package com.example.iserveko;

public final class BorrowStockCalculator {
    private BorrowStockCalculator() { }

    public static long remaining(long total, long reserved) {
        return Math.max(0L, total - reserved);
    }

    public static boolean canApprove(long available, long requested) {
        return requested >= 0L && available >= requested;
    }

    public static long afterApproval(long available, long requested) {
        if (!canApprove(available, requested)) {
            throw new IllegalArgumentException("Requested stock exceeds available stock");
        }
        return available - requested;
    }

    public static long afterReturn(long available, long returned) {
        if (returned < 0L) {
            throw new IllegalArgumentException("Returned stock cannot be negative");
        }
        return available + returned;
    }
}
