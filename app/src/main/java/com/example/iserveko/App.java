package com.example.iserveko;

import android.app.Application;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Custom Application class for initializing global theme preferences (Light Mode only).
 */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
    }
}
