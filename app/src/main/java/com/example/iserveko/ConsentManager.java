package com.example.iserveko;

import android.content.Context;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public final class ConsentManager {
    private static final String PREFS = "PrivacyConsent";
    private static final String ACCEPTED = "consentAccepted";
    private static final String ACCEPTED_AT = "consentAt";
    private static final String LOCATION = "locationTrackingAllowed";

    private ConsentManager() {}

    public static boolean isAccepted(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(ACCEPTED, false);
    }

    public static void save(Context context, boolean locationAllowed) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(ACCEPTED, true)
                .putLong(ACCEPTED_AT, System.currentTimeMillis())
                .putBoolean(LOCATION, locationAllowed)
                .apply();

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            Map<String, Object> data = new HashMap<>();
            data.put("consentAccepted", true);
            data.put("consentAt", FieldValue.serverTimestamp());
            data.put("locationTrackingAllowed", locationAllowed);
            FirebaseFirestore.getInstance()
                    .collection(FirestoreCollections.USERS)
                    .document(FirebaseAuth.getInstance().getCurrentUser().getUid())
                    .update(data);
        }
    }
}