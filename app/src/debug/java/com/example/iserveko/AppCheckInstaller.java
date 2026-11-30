package com.example.iserveko;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;

/**
 * Installs the Firebase App Check Debug provider for debug builds.
 */
final class AppCheckInstaller {

    private AppCheckInstaller() {}

    static void install(FirebaseAppCheck firebaseAppCheck) {
        firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
        );
    }
}
