package com.example.iserveko;

import android.app.Application;
import android.preference.PreferenceManager;
import java.io.File;
import android.util.Log;
import androidx.appcompat.app.AppCompatDelegate;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import org.osmdroid.config.Configuration;

/**
 * Custom Application class for initializing global theme preferences, osmdroid, and Firebase App Check.
 */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);

        try {
            Configuration.getInstance().load(getApplicationContext(),
                    PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
            Configuration.getInstance().setUserAgentValue("IServeKo/1.0 (christan.dev@example.com)");
            Configuration.getInstance().setOsmdroidBasePath(new File(getCacheDir(), "osmdroid"));
            Configuration.getInstance().setOsmdroidTileCache(new File(getCacheDir(), "osmdroid/tiles"));
            Log.d("OSM_UA", "UA = " + Configuration.getInstance().getUserAgentValue());
        } catch (Exception e) {
            Log.e("OSMConfig", "Failed initializing osmdroid configuration", e);
        }

        FirebaseApp.initializeApp(this);
        FirebaseAppCheck firebaseAppCheck = FirebaseAppCheck.getInstance();
        AppCheckInstaller.install(firebaseAppCheck);
    }
}
