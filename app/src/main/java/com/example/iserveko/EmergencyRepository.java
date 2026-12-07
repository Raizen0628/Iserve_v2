package com.example.iserveko;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository for emergency contacts and numbers using Cloud Firestore.
 * Provides caching in SharedPreferences as JSON and falls back to EmergencyContacts.getAll() when offline.
 */
public final class EmergencyRepository {

    private static final String TAG = "EmergencyRepository";
    private static final String PREF_NAME = "EmergencyCachePrefs";
    private static final String KEY_CONTACTS_JSON = "cached_emergency_contacts_json";

    public interface RepositoryCallback<T> {
        void onComplete(T result);
    }

    private EmergencyRepository() { }

    public static List<EmergencyContact> getCachedOrFallback(Context context) {
        if (context == null) {
            return EmergencyContacts.getAll();
        }
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            String json = prefs.getString(KEY_CONTACTS_JSON, null);
            if (json != null && !json.trim().isEmpty()) {
                List<EmergencyContact> parsed = deserializeContacts(json);
                if (parsed != null && !parsed.isEmpty()) {
                    return parsed;
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Error reading cached emergency contacts: " + e.getMessage(), e);
        }
        return EmergencyContacts.getAll();
    }

    public static void saveToCache(Context context, List<EmergencyContact> contacts) {
        if (context == null || contacts == null) return;
        try {
            String json = serializeContacts(contacts);
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_CONTACTS_JSON, json).apply();
        } catch (Exception e) {
            Log.e(TAG, "Failed to serialize emergency contacts: " + e.getMessage(), e);
        }
    }

    public static void loadActiveContactsAsync(Context context, RepositoryCallback<List<EmergencyContact>> callback) {
        loadActiveContactsAsync(context, callback, null);
    }

    public static void loadActiveContactsAsync(Context context,
                                               RepositoryCallback<List<EmergencyContact>> callback,
                                               RepositoryCallback<Exception> failureCallback) {
        FirebaseFirestore.getInstance().collection(FirestoreCollections.EMERGENCY_CONTACTS)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<EmergencyContact> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot) {
                        Boolean isActive = doc.getBoolean("is_active");
                        if (isActive == null || isActive) {
                            EmergencyContact c = parseContactFromDoc(doc);
                            if (c != null) list.add(c);
                        }
                    }
                    list.sort((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()));
                    if (!list.isEmpty()) {
                        saveToCache(context, list);
                        if (callback != null) callback.onComplete(list);
                    } else {
                        List<EmergencyContact> fallback = getCachedOrFallback(context);
                        if (callback != null) callback.onComplete(fallback);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Error loading active contacts from Firestore: " + e.getMessage(), e);
                    List<EmergencyContact> fallback = getCachedOrFallback(context);
                    if (callback != null) callback.onComplete(fallback);
                    if (failureCallback != null) {
                        failureCallback.onComplete(e);
                    }
                });
    }

    public static void loadAllContactsAsync(RepositoryCallback<List<EmergencyContact>> callback) {
        FirebaseFirestore.getInstance().collection(FirestoreCollections.EMERGENCY_CONTACTS)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<EmergencyContact> list = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot) {
                        EmergencyContact c = parseContactFromDoc(doc);
                        if (c != null) list.add(c);
                    }
                    list.sort((a, b) -> Integer.compare(a.getSortOrder(), b.getSortOrder()));
                    if (callback != null) callback.onComplete(list);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading all contacts from Firestore: " + e.getMessage(), e);
                    if (callback != null) callback.onComplete(new ArrayList<>());
                });
    }

    public static void createContactWithNumberAsync(Context context, String agencyName, String category,
                                                    int sortOrder, String phone, String label,
                                                    RepositoryCallback<Boolean> callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Map<String, Object> data = new HashMap<>();
        data.put("agency_name", agencyName);
        data.put("category", category);
        data.put("sort_order", sortOrder);
        data.put("is_active", true);

        List<Map<String, String>> numbersList = new ArrayList<>();
        if (phone != null && !phone.trim().isEmpty()) {
            Map<String, String> numMap = new HashMap<>();
            numMap.put("phone", phone.trim());
            numMap.put("label", label != null ? label.trim() : "");
            numbersList.add(numMap);
        }
        data.put("numbers", numbersList);

        db.collection("emergency_contacts").add(data)
                .addOnSuccessListener(docRef -> {
                    if (callback != null) callback.onComplete(true);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create emergency contact", e);
                    if (callback != null) callback.onComplete(false);
                });
    }

    public static void updateContactAsync(Context context, int contactId, String agencyName, String category,
                                          int sortOrder, boolean isActive, RepositoryCallback<Boolean> callback) {
        findDocByContactId(contactId, doc -> {
            if (doc != null) {
                Map<String, Object> updates = new HashMap<>();
                updates.put("agency_name", agencyName);
                updates.put("category", category);
                updates.put("sort_order", sortOrder);
                updates.put("is_active", isActive);
                doc.getReference().update(updates)
                        .addOnSuccessListener(aVoid -> {
                            if (callback != null) callback.onComplete(true);
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Failed to update contact", e);
                            if (callback != null) callback.onComplete(false);
                        });
            } else {
                if (callback != null) callback.onComplete(false);
            }
        });
    }

    public static void setContactActiveStatusAsync(Context context, int contactId, boolean isActive,
                                                   RepositoryCallback<Boolean> callback) {
        findDocByContactId(contactId, doc -> {
            if (doc != null) {
                doc.getReference().update("is_active", isActive)
                        .addOnSuccessListener(aVoid -> {
                            if (callback != null) callback.onComplete(true);
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Failed to set contact status", e);
                            if (callback != null) callback.onComplete(false);
                        });
            } else {
                if (callback != null) callback.onComplete(false);
            }
        });
    }

    public static void addNumberAsync(Context context, int contactId, String phone, String label,
                                      RepositoryCallback<Boolean> callback) {
        findDocByContactId(contactId, doc -> {
            if (doc != null) {
                List<Map<String, Object>> numbers = (List<Map<String, Object>>) doc.get("numbers");
                if (numbers == null) numbers = new ArrayList<>();
                Map<String, Object> numMap = new HashMap<>();
                numMap.put("phone", phone != null ? phone.trim() : "");
                numMap.put("label", label != null ? label.trim() : "");
                numbers.add(numMap);

                doc.getReference().update("numbers", numbers)
                        .addOnSuccessListener(aVoid -> {
                            if (callback != null) callback.onComplete(true);
                        })
                        .addOnFailureListener(e -> {
                            if (callback != null) callback.onComplete(false);
                        });
            } else {
                if (callback != null) callback.onComplete(false);
            }
        });
    }

    public static void updateNumberAsync(Context context, int numberId, String phone, String label,
                                         RepositoryCallback<Boolean> callback) {
        FirebaseFirestore.getInstance().collection(FirestoreCollections.EMERGENCY_CONTACTS).get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot doc : snapshot) {
                        List<Map<String, Object>> numbers = (List<Map<String, Object>>) doc.get("numbers");
                        if (numbers != null) {
                            boolean found = false;
                            for (int i = 0; i < numbers.size(); i++) {
                                Map<String, Object> num = numbers.get(i);
                                int idx = num.containsKey("id") ? ((Long) num.get("id")).intValue() : i;
                                if (idx == numberId || i == numberId) {
                                    num.put("phone", phone != null ? phone.trim() : "");
                                    num.put("label", label != null ? label.trim() : "");
                                    num.put("id", numberId);
                                    found = true;
                                    break;
                                }
                            }
                            if (found) {
                                doc.getReference().update("numbers", numbers)
                                        .addOnSuccessListener(aVoid -> {
                                            if (callback != null) callback.onComplete(true);
                                        })
                                        .addOnFailureListener(e -> {
                                            if (callback != null) callback.onComplete(false);
                                        });
                                return;
                            }
                        }
                    }
                    if (callback != null) callback.onComplete(false);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onComplete(false);
                });
    }

    public static void deleteNumberAsync(Context context, int numberId, RepositoryCallback<Boolean> callback) {
        FirebaseFirestore.getInstance().collection(FirestoreCollections.EMERGENCY_CONTACTS).get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot doc : snapshot) {
                        List<Map<String, Object>> numbers = (List<Map<String, Object>>) doc.get("numbers");
                        if (numbers != null) {
                            boolean found = false;
                            for (int i = 0; i < numbers.size(); i++) {
                                Map<String, Object> num = numbers.get(i);
                                int idx = num.containsKey("id") ? ((Long) num.get("id")).intValue() : i;
                                if (idx == numberId || i == numberId) {
                                    numbers.remove(i);
                                    found = true;
                                    break;
                                }
                            }
                            if (found) {
                                doc.getReference().update("numbers", numbers)
                                        .addOnSuccessListener(aVoid -> {
                                            if (callback != null) callback.onComplete(true);
                                        })
                                        .addOnFailureListener(e -> {
                                            if (callback != null) callback.onComplete(false);
                                        });
                                return;
                            }
                        }
                    }
                    if (callback != null) callback.onComplete(false);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onComplete(false);
                });
    }

    private static void findDocByContactId(int contactId, RepositoryCallback<DocumentSnapshot> callback) {
        FirebaseFirestore.getInstance().collection(FirestoreCollections.EMERGENCY_CONTACTS).get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot doc : snapshot) {
                        int id = doc.getId().hashCode();
                        if (id == contactId || (doc.getLong("sort_order") != null && doc.getLong("sort_order").intValue() == contactId)) {
                            callback.onComplete(doc);
                            return;
                        }
                    }
                    if (!snapshot.isEmpty()) {
                        callback.onComplete(snapshot.getDocuments().get(0));
                    } else {
                        callback.onComplete(null);
                    }
                })
                .addOnFailureListener(e -> callback.onComplete(null));
    }

    private static EmergencyContact parseContactFromDoc(DocumentSnapshot doc) {
        try {
            String name = doc.getString("agency_name");
            if (name == null) name = doc.getString("name");
            String category = doc.getString("category");
            Long sortOrderL = doc.getLong("sort_order");
            int sortOrder = sortOrderL != null ? sortOrderL.intValue() : 0;
            Boolean activeB = doc.getBoolean("is_active");
            boolean isActive = activeB != null ? activeB : true;
            int contactId = doc.getId().hashCode();

            List<EmergencyNumber> numbers = new ArrayList<>();
            List<Map<String, Object>> numList = (List<Map<String, Object>>) doc.get("numbers");
            if (numList != null) {
                int j = 0;
                for (Map<String, Object> numMap : numList) {
                    String phone = (String) numMap.get("phone");
                    String label = (String) numMap.get("label");
                    int numId = numMap.containsKey("id") && numMap.get("id") != null ? ((Long) numMap.get("id")).intValue() : j;
                    numbers.add(new EmergencyNumber(numId, contactId, phone, label));
                    j++;
                }
            }
            return new EmergencyContact(contactId, name, category, sortOrder, isActive, numbers);
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse contact doc", e);
            return null;
        }
    }

    private static String serializeContacts(List<EmergencyContact> contacts) throws Exception {
        JSONArray array = new JSONArray();
        for (EmergencyContact contact : contacts) {
            JSONObject obj = new JSONObject();
            obj.put("id", contact.getId());
            obj.put("agency_name", contact.getName());
            obj.put("category", contact.getCategory());
            obj.put("sort_order", contact.getSortOrder());
            obj.put("is_active", contact.isActive());

            JSONArray numArr = new JSONArray();
            if (contact.getDetailedNumbers() != null && !contact.getDetailedNumbers().isEmpty()) {
                for (EmergencyNumber num : contact.getDetailedNumbers()) {
                    JSONObject nObj = new JSONObject();
                    nObj.put("id", num.getNumberId());
                    nObj.put("phone", num.getPhone());
                    nObj.put("label", num.getLabel());
                    numArr.put(nObj);
                }
            }
            obj.put("numbers", numArr);
            array.put(obj);
        }
        return array.toString();
    }

    private static List<EmergencyContact> deserializeContacts(String json) throws Exception {
        List<EmergencyContact> list = new ArrayList<>();
        JSONArray array = new JSONArray(json);
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.getJSONObject(i);
            int id = obj.optInt("id", -1);
            String name = obj.optString("agency_name", obj.optString("name", ""));
            String category = obj.optString("category", "");
            int sortOrder = obj.optInt("sort_order", 0);
            boolean isActive = obj.optBoolean("is_active", true);

            List<EmergencyNumber> numbers = new ArrayList<>();
            JSONArray numArr = obj.optJSONArray("numbers");
            if (numArr != null) {
                for (int j = 0; j < numArr.length(); j++) {
                    JSONObject nObj = numArr.getJSONObject(j);
                    numbers.add(new EmergencyNumber(
                            nObj.optInt("id", j),
                            id,
                            nObj.optString("phone", ""),
                            nObj.optString("label", "")
                    ));
                }
            }
            list.add(new EmergencyContact(id, name, category, sortOrder, isActive, numbers));
        }
        return list;
    }
}
