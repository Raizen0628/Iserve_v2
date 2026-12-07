package com.example.iserveko;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.LinkedHashMap;
import java.util.Map;

/** Debug-only Firestore connectivity and rules smoke test. Never used in release builds. */
public final class FirebaseHealthCheck {
    private static final String TAG = "HealthCheck";

    private FirebaseHealthCheck() {}

    public static void run() {
        if (!BuildConfig.DEBUG) return;

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Log.w(TAG, "FAIL signed-in user is missing");
            return;
        }

        String uid = user.getUid();
        Log.d(TAG, "signed-in uid=" + uid);
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users").document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    String role = snapshot.getString("role");
                    Boolean approved = snapshot.getBoolean("isApprovedOfficial");
                    Log.d(TAG, "user role=" + (role == null ? "<missing>" : role)
                            + ", isApprovedOfficial=" + approved);
                    runCollectionChecks(db, uid);
                })
                .addOnFailureListener(error -> {
                    Log.e(TAG, "FAIL users/{uid}", error);
                    runCollectionChecks(db, uid);
                });
    }

    private static void runCollectionChecks(FirebaseFirestore db, String uid) {
        Map<String, String> collections = new LinkedHashMap<>();
        collections.put("users", "users");
        collections.put("Complaints", "Complaints");
        collections.put("Reports", "Reports");
        collections.put("announcements", "announcements");
        collections.put("audit_logs", "audit_logs");
        collections.put("borrow_inventory", "borrow_inventory");
        collections.put("borrow_requests", "borrow_requests");
        collections.put("borrow_stock", "borrow_stock");
        collections.put("document_requests", "document_requests");
        collections.put("meeting_requests", "meeting_requests");
        collections.put("ronda_request", "ronda_request");
        collections.put("emergency_contacts", "emergency_contacts");
        collections.put("email_otps", "email_otps");

        for (Map.Entry<String, String> entry : collections.entrySet()) {
            db.collection(entry.getValue()).limit(1).get()
                    .addOnSuccessListener(snapshot -> Log.d(TAG, "PASS " + entry.getKey()))
                    .addOnFailureListener(error -> Log.e(TAG, "FAIL " + entry.getKey(), error));
        }

        db.collection("users").document(uid).collection("private").limit(1).get()
                .addOnSuccessListener(snapshot -> Log.d(TAG, "PASS users/{uid}/private"))
                .addOnFailureListener(error -> Log.e(TAG, "FAIL users/{uid}/private", error));
    }
}
