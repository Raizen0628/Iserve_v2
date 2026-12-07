package com.example.iserveko;

import android.content.Context;
import android.view.View;
import android.widget.TextView;

import com.google.firebase.firestore.FirebaseFirestoreException;

public final class ListStateHelper {
    private ListStateHelper() {}

    public static void loading(TextView state) {
        if (state == null) return;
        state.setVisibility(View.VISIBLE);
        state.setText("Loading…");
        state.setOnClickListener(null);
    }

    public static void empty(TextView state, String message) {
        if (state == null) return;
        state.setVisibility(View.VISIBLE);
        state.setText(message);
        state.setOnClickListener(null);
    }

    public static void error(Context context, TextView state, Exception error, Runnable retry) {
        if (state == null) return;
        state.setVisibility(View.VISIBLE);
        String message = "Could not load this list. Tap Retry.";
        if (BuildConfig.DEBUG && error instanceof FirebaseFirestoreException) {
            message += "\nCode: " + ((FirebaseFirestoreException) error).getCode().name();
        }
        state.setText(message);
        state.setOnClickListener(v -> {
            if (retry != null) retry.run();
        });
        state.setContentDescription("Could not load this list. Tap Retry.");
    }

    public static void hide(TextView state) {
        if (state == null) return;
        state.setVisibility(View.GONE);
        state.setOnClickListener(null);
    }
}