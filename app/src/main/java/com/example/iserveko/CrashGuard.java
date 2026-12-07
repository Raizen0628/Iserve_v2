package com.example.iserveko;

import android.util.Log;

/** Debug-only uncaught exception logger. Release builds keep the normal crash behavior. */
public final class CrashGuard {
    private static final String TAG = "CrashGuard";

    private CrashGuard() {}

    public static void install() {
        if (!BuildConfig.DEBUG) return;
        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            Log.e(TAG, "Uncaught exception on " + thread.getName(), throwable);
            if (previous != null) previous.uncaughtException(thread, throwable);
        });
    }
}
