package com.example.iserveko;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public final class AuditLogHelper {
    private AuditLogHelper() { }

    public static void write(String action, String collection, String docId) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("uid", FirebaseAuth.getInstance().getCurrentUser().getUid());
        data.put("action", action);
        data.put("collection", collection);
        data.put("docId", docId);
        data.put("createdAt", FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection(FirestoreCollections.AUDIT_LOGS)
                .add(data);
    }
}
