package com.example.iserveko;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Map;

/**
 * Helper class for Firestore database operations.
 */
public class FirestoreHelper {
    private static final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public static CollectionReference getCollection(String collectionName) {
        return db.collection(collectionName);
    }

    public static <T> void addDocument(String collectionName, T data,
                                       OnSuccessListener<DocumentReference> onSuccess,
                                       OnFailureListener onFailure) {
        db.collection(collectionName)
                .add(data)
                .addOnSuccessListener(onSuccess::onSuccess)
                .addOnFailureListener(onFailure::onFailure);
    }

    public static void getDocuments(String collectionName,
                                    OnSuccessListener<QuerySnapshot> onSuccess,
                                    OnFailureListener onFailure) {
        db.collection(collectionName)
                .get()
                .addOnSuccessListener(onSuccess::onSuccess)
                .addOnFailureListener(onFailure::onFailure);
    }

    public static void getDocumentsByField(String collectionName, String field, Object value,
                                         OnSuccessListener<QuerySnapshot> onSuccess,
                                         OnFailureListener onFailure) {
        db.collection(collectionName)
                .whereEqualTo(field, value)
                .get()
                .addOnSuccessListener(onSuccess::onSuccess)
                .addOnFailureListener(onFailure::onFailure);
    }

    public static void getDocumentById(String collectionName, String documentId,
                                       OnSuccessListener<DocumentSnapshot> onSuccess,
                                       OnFailureListener onFailure) {
        db.collection(collectionName)
                .document(documentId)
                .get()
                .addOnSuccessListener(onSuccess::onSuccess)
                .addOnFailureListener(onFailure::onFailure);
    }

    public static void updateDocument(String collectionName, String documentId, Map<String, Object> updates,
                                      OnSuccessListener<Void> onSuccess,
                                      OnFailureListener onFailure) {
        db.collection(collectionName)
                .document(documentId)
                .update(updates)
                .addOnSuccessListener(onSuccess::onSuccess)
                .addOnFailureListener(onFailure::onFailure);
    }

    public static void deleteDocument(String collectionName, String documentId,
                                      OnSuccessListener<Void> onSuccess,
                                      OnFailureListener onFailure) {
        db.collection(collectionName)
                .document(documentId)
                .delete()
                .addOnSuccessListener(onSuccess::onSuccess)
                .addOnFailureListener(onFailure::onFailure);
    }

    public static ListenerRegistration addRealtimeListener(String collectionName,
                                                            OnSuccessListener<QuerySnapshot> onSuccess,
                                                            OnFailureListener onFailure) {
        return db.collection(collectionName)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        onFailure.onFailure(error);
                        return;
                    }
                    if (value != null) {
                        onSuccess.onSuccess(value);
                    }
                });
    }

    public static ListenerRegistration addQueryRealtimeListener(String collectionName, String field, Object value,
                                                                OnSuccessListener<QuerySnapshot> onSuccess,
                                                                OnFailureListener onFailure) {
        return db.collection(collectionName)
                .whereEqualTo(field, value)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        onFailure.onFailure(error);
                        return;
                    }
                    if (snapshot != null) {
                        onSuccess.onSuccess(snapshot);
                    }
                });
    }

    public interface OnSuccessListener<T> {
        void onSuccess(T result);
    }

    public interface OnFailureListener {
        void onFailure(Exception e);
    }
}
