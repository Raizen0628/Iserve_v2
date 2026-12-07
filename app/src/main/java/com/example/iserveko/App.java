package com.example.iserveko;

import android.app.Application;
import java.io.File;
import android.util.Log;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.preference.PreferenceManager;

import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.PersistentCacheSettings;
import org.osmdroid.config.Configuration;

/**
 * Custom Application class for initializing global theme preferences, osmdroid, and Firebase App Check.
 */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        CrashGuard.install();
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);

        try {
            Configuration.getInstance().load(getApplicationContext(),
                    PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
            Configuration.getInstance().setUserAgentValue("IServeKo/1.0");
            Configuration.getInstance().setOsmdroidBasePath(new File(getCacheDir(), "osmdroid"));
            Configuration.getInstance().setOsmdroidTileCache(new File(getCacheDir(), "osmdroid/tiles"));
        } catch (Exception e) {
            Log.e("OSMConfig", "Failed initializing osmdroid configuration", e);
        }

        FirebaseApp.initializeApp(this);
        String supabaseUrl = BuildConfig.SUPABASE_URL == null ? "" : BuildConfig.SUPABASE_URL.trim();
        String publishableKey = BuildConfig.SUPABASE_ANON_KEY == null
                ? "" : BuildConfig.SUPABASE_ANON_KEY.trim();
        if (BuildConfig.DEBUG) {
            String keyPrefix = publishableKey.length() > 12
                    ? publishableKey.substring(0, 12) : publishableKey;
            Log.d("SupabaseUpload", "url=" + supabaseUrl
                    + " keyPrefix=" + keyPrefix
                    + " keyLength=" + publishableKey.length());
        }
        if (supabaseUrl.isEmpty() || publishableKey.isEmpty()) {
            Log.w("SupabaseUpload", "Supabase configuration is missing; image uploads are disabled.");
        }
        FirebaseFirestoreSettings firestoreSettings = new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build();
        FirebaseFirestore.getInstance().setFirestoreSettings(firestoreSettings);

        FirebaseAppCheck firebaseAppCheck = FirebaseAppCheck.getInstance();
        AppCheckInstaller.install(firebaseAppCheck);
        if (BuildConfig.DEBUG) FirebaseHealthCheck.run();
    }
}
