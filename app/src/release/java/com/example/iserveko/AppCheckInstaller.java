package com.example.iserveko;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/**
 * Installs the Firebase App Check Play Integrity provider for release builds.
 */
final class AppCheckInstaller {

    private AppCheckInstaller() {}

    static void install(FirebaseAppCheck firebaseAppCheck) {
        firebaseAppCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
        );
    }
}
