package com.example.iserveko;

import android.content.Context;
import android.text.InputType;
import android.util.Log;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared repository helper for loading, caching, normalizing, and updating user profile data
 * from users/{uid} with fallbacks for mobileNumber, address, civilStatus, and birthdate.
 */
public final class UserProfileRepository {
    private static final String TAG = "UserProfileRepo";
    private static final long CACHE_TTL_MS = 60_000L;

    public interface ProfileCallback {
        void onProfileLoaded(Map<String, Object> profileData);
    }

    public interface SaveCallback {
        void onSuccess();
        void onFailure(Exception e);
    }

    private static final class CachedProfile {
        final Map<String, Object> data;
        final long timestampMs;

        CachedProfile(Map<String, Object> data) {
            this.data = data;
            this.timestampMs = System.currentTimeMillis();
        }
    }

    private static final Map<String, CachedProfile> residentCache = new ConcurrentHashMap<>();

    private UserProfileRepository() {}

    public static String getString(Map<String, Object> data, String key) {
        if (data == null || key == null) return "";
        Object val = data.get(key);
        return val != null ? val.toString().trim() : "";
    }

    public static boolean getBoolean(Map<String, Object> data, String key) {
        if (data == null || key == null) return false;
        Object val = data.get(key);
        return val instanceof Boolean && (Boolean) val;
    }

    /**
     * Normalizes Philippine mobile numbers to +639XXXXXXXXX format.
     * Returns null if the input is not a valid 10-digit PH mobile number (after +63).
     */
    public static String normalizeMobileNumber(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().replaceAll("[\\s\\-()]", "");
        if (cleaned.isEmpty()) return null;
        String phone = cleaned.startsWith("0") ? "+63" + cleaned.substring(1) : cleaned;
        if (!phone.startsWith("+")) {
            if (phone.startsWith("63")) {
                phone = "+" + phone;
            } else {
                phone = "+63" + phone;
            }
        }
        if (phone.matches("\\+639\\d{9}")) {
            return phone;
        }
        return null;
    }

    public static String extractMobileNumber(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) return "";
        String[] keys = {"mobileNumber", "phone", "mobile", "contactNumber", "residentPhone", "resident_phone"};
        for (String key : keys) {
            String val = doc.getString(key);
            if (val != null && !val.trim().isEmpty()) {
                return val.trim();
            }
        }
        return "";
    }

    public static String extractAddress(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) return "";
        String[] keys = {"address", "Address", "residentAddress", "resident_address"};
        for (String key : keys) {
            String val = doc.getString(key);
            if (val != null && !val.trim().isEmpty()) {
                return val.trim();
            }
        }
        return "";
    }

    public static String extractFullName(DocumentSnapshot doc) {
        if (doc == null || !doc.exists()) return "";
        String name = doc.getString("fullName");
        if (name != null && !name.trim().isEmpty()) return name.trim();
        name = doc.getString("first_name");
        if (name != null && !name.trim().isEmpty()) return name.trim();
        name = doc.getString("name");
        return name != null ? name.trim() : "";
    }

    public static void loadCurrentUserProfile(Context context, ProfileCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onProfileLoaded(new HashMap<>());
            return;
        }
        String uid = user.getUid();
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    Map<String, Object> data = new HashMap<>();
                    data.put("uid", uid);
                    if (doc.exists()) {
                        String fullName = extractFullName(doc);
                        if (fullName.isEmpty()) fullName = SessionManager.getDisplayName(context, "");
                        data.put("fullName", fullName);

                        String email = doc.getString("email");
                        if (email == null || email.trim().isEmpty()) {
                            email = user.getEmail() != null ? user.getEmail() : SessionManager.getEmail(context, "");
                        }
                        data.put("email", email != null ? email.trim() : "");

                        String mobile = extractMobileNumber(doc);
                        if (mobile.isEmpty()) mobile = SessionManager.getMobile(context, "");
                        data.put("mobileNumber", mobile != null ? mobile : "");

                        String address = extractAddress(doc);
                        if (address.isEmpty()) address = SessionManager.getAddress(context, "");
                        data.put("address", address != null ? address : "");

                        String civilStatus = doc.getString("civilStatus");
                        if (civilStatus == null || civilStatus.trim().isEmpty()) {
                            civilStatus = doc.getString("civil_status");
                        }
                        data.put("civilStatus", civilStatus != null ? civilStatus.trim() : "");

                        String birthdate = doc.getString("birthdate");
                        if (birthdate == null || birthdate.trim().isEmpty()) birthdate = doc.getString("birthDate");
                        data.put("birthdate", birthdate != null ? birthdate.trim() : "");
                        String profilePhotoUrl = doc.getString("profilePhotoUrl");
                        data.put("profilePhotoUrl", profilePhotoUrl != null ? profilePhotoUrl.trim() : "");
                        Object photoUpdatedAt = doc.get("photoUpdatedAt");
                        data.put("photoUpdatedAt", photoUpdatedAt != null ? photoUpdatedAt.toString() : "");

                        String bio = doc.getString("bio");
                        data.put("bio", bio != null ? bio : "");

                        String role = doc.getString("role");
                        if (role == null || role.isEmpty()) role = doc.getString("Role");
                        data.put("role", role != null ? role : "resident");

                        Boolean emailVerified = doc.getBoolean("emailVerified");
                        data.put("emailVerified", emailVerified != null && emailVerified);

                        Boolean twoFactorEnabled = doc.getBoolean("twoFactorEnabled");
                        if (twoFactorEnabled == null) twoFactorEnabled = doc.getBoolean("totpEnabled");
                        data.put("twoFactorEnabled", twoFactorEnabled != null && twoFactorEnabled);

                        Boolean hasProfilePhoto = doc.getBoolean("hasProfilePhoto");
                        data.put("hasProfilePhoto", hasProfilePhoto != null && hasProfilePhoto);

                        Boolean phoneVerified = doc.getBoolean("phoneVerified");
                        data.put("phoneVerified", phoneVerified != null ? phoneVerified : !mobile.isEmpty());

                        residentCache.put(uid, new CachedProfile(new HashMap<>(data)));
                        boolean isOfficial = SessionManager.isOfficial(context, false);
                        SessionManager.saveUserSession(context, uid, fullName,
                                getString(data, "email"), getString(data, "address"),
                                getString(data, "mobileNumber"), isOfficial);
                    } else {
                        data.put("fullName", SessionManager.getDisplayName(context, ""));
                        data.put("email", user.getEmail() != null ? user.getEmail() : "");
                        data.put("mobileNumber", SessionManager.getMobile(context, ""));
                        data.put("address", SessionManager.getAddress(context, ""));
                        data.put("civilStatus", "");
                        data.put("birthdate", "");
                        data.put("bio", "");
                        data.put("role", "resident");
                        data.put("emailVerified", false);
                        data.put("twoFactorEnabled", false);
                        data.put("hasProfilePhoto", false);
                        data.put("phoneVerified", !SessionManager.getMobile(context, "").isEmpty());
                    }
                    callback.onProfileLoaded(data);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load user profile", e);
                    Map<String, Object> data = new HashMap<>();
                    data.put("uid", uid);
                    data.put("fullName", SessionManager.getDisplayName(context, ""));
                    data.put("email", user.getEmail() != null ? user.getEmail() : "");
                    data.put("mobileNumber", SessionManager.getMobile(context, ""));
                    data.put("address", SessionManager.getAddress(context, ""));
                    data.put("civilStatus", "");
                    data.put("birthdate", "");
                    data.put("bio", "");
                    data.put("role", "resident");
                    data.put("emailVerified", false);
                    data.put("twoFactorEnabled", false);
                    data.put("hasProfilePhoto", false);
                    data.put("phoneVerified", !SessionManager.getMobile(context, "").isEmpty());
                    callback.onProfileLoaded(data);
                });
    }

    /**
     * Merges editable profile fields into users/{uid} without overwriting
     * role, isApprovedOfficial, uid, or createdAt.
     */
    public static void updateCurrentUserProfile(Context context, Map<String, Object> updates, SaveCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onFailure(new IllegalStateException("User not signed in"));
            return;
        }
        String uid = user.getUid();
        Map<String, Object> safeUpdates = new HashMap<>(updates);
        safeUpdates.remove("role");
        safeUpdates.remove("Role");
        safeUpdates.remove("isApprovedOfficial");
        safeUpdates.remove("uid");
        safeUpdates.remove("createdAt");
        safeUpdates.put("updatedAt", FieldValue.serverTimestamp());

        FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(safeUpdates, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    residentCache.remove(uid);
                    if (callback != null) callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to update user profile", e);
                    if (callback != null) callback.onFailure(e);
                });
    }

    public static void invalidateCache(String uid) {
        if (uid != null && !uid.isEmpty()) {
            residentCache.remove(uid);
        }
    }

    /**
     * Checks users/{uid} for a missing address and shows a one-time prompt dialog per login session
     * if address is empty, then merges the entered address into users/{uid}.
     */
    public static void promptForMissingAddressIfNeeded(AppCompatActivity activity, ProfileCallback onAddressSaved) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        String uid = user.getUid();
        if (SessionManager.hasPromptedAddress(activity, uid)) return;

        loadCurrentUserProfile(activity, data -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            String address = getString(data, "address");
            if (!address.isEmpty()) {
                return;
            }
            if (SessionManager.hasPromptedAddress(activity, uid)) return;
            SessionManager.markAddressPrompted(activity, uid);

            EditText input = new EditText(activity);
            input.setHint("House No., Purok/Street, Barangay, City");
            input.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            input.setMaxLines(2);

            int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
            FrameLayout container = new FrameLayout(activity);
            container.setPadding(pad, pad / 2, pad, 0);
            container.addView(input, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT));

            AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setTitle("Enter Your Address")
                    .setMessage("Your profile does not have an address yet. Please add it so barangay forms auto-fill automatically.")
                    .setView(container)
                    .setCancelable(true)
                    .setPositiveButton("Save", null)
                    .setNegativeButton("Later", null)
                    .create();

            dialog.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String entered = input.getText() != null ? input.getText().toString().trim() : "";
                if (entered.length() < 8) {
                    input.setError("Address is required and must be at least 8 characters");
                    return;
                }
                Map<String, Object> updates = new HashMap<>();
                updates.put("address", entered);
                updateCurrentUserProfile(activity, updates, new SaveCallback() {
                    @Override
                    public void onSuccess() {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        SessionManager.saveAddress(activity, entered);
                        data.put("address", entered);
                        dialog.dismiss();
                        Toast.makeText(activity, "Address saved to your profile.", Toast.LENGTH_SHORT).show();
                        if (onAddressSaved != null) onAddressSaved.onProfileLoaded(data);
                    }

                    @Override
                    public void onFailure(Exception e) {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        Toast.makeText(activity, "Could not save address: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });
    }

    public static void ensureProfileHasAddressAndMobile(Context context, String address, String mobileNumber) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        String uid = user.getUid();
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    Map<String, Object> updates = new HashMap<>();
                    boolean needsUpdate = false;
                    if (doc.exists()) {
                        String existingAddr = extractAddress(doc);
                        if (existingAddr.isEmpty() && address != null && !address.trim().isEmpty()) {
                            updates.put("address", address.trim());
                            needsUpdate = true;
                        }
                        String existingMob = extractMobileNumber(doc);
                        if (existingMob.isEmpty()) {
                            if (mobileNumber != null && !mobileNumber.trim().isEmpty()) {
                                updates.put("mobileNumber", mobileNumber.trim());
                                needsUpdate = true;
                            } else if (user.getPhoneNumber() != null && !user.getPhoneNumber().trim().isEmpty()) {
                                updates.put("mobileNumber", user.getPhoneNumber().trim());
                                needsUpdate = true;
                            }
                        }
                    } else {
                        updates.put("address", address != null ? address.trim() : "");
                        updates.put("mobileNumber", mobileNumber != null ? mobileNumber.trim() : (user.getPhoneNumber() != null ? user.getPhoneNumber() : ""));
                        updates.put("email", user.getEmail() != null ? user.getEmail() : "");
                        updates.put("fullName", SessionManager.getDisplayName(context, "Resident"));
                        updates.put("role", "resident");
                        updates.put("isApprovedOfficial", false);
                        needsUpdate = true;
                    }
                    if (needsUpdate) {
                        FirebaseFirestore.getInstance().collection("users").document(uid)
                                .set(updates, SetOptions.merge());
                    }
                });
    }

    public static void fetchResidentProfileForRequest(String residentUid, ProfileCallback callback) {
        if (residentUid == null || residentUid.trim().isEmpty()) {
            callback.onProfileLoaded(new HashMap<>());
            return;
        }
        String key = residentUid.trim();
        CachedProfile cached = residentCache.get(key);
        if (cached != null && (System.currentTimeMillis() - cached.timestampMs) < CACHE_TTL_MS) {
            callback.onProfileLoaded(new HashMap<>(cached.data));
            return;
        }
        FirebaseFirestore.getInstance().collection("users").document(key).get()
                .addOnSuccessListener(doc -> {
                    Map<String, Object> data = new HashMap<>();
                    if (doc.exists()) {
                        data.put("uid", key);
                        data.put("fullName", extractFullName(doc));
                        String email = doc.getString("email");
                        data.put("email", email != null ? email.trim() : "");
                        data.put("mobileNumber", extractMobileNumber(doc));
                        data.put("address", extractAddress(doc));

                        String civilStatus = doc.getString("civilStatus");
                        if (civilStatus == null || civilStatus.trim().isEmpty()) {
                            civilStatus = doc.getString("civil_status");
                        }
                        data.put("civilStatus", civilStatus != null ? civilStatus.trim() : "");

                        String birthdate = doc.getString("birthdate");
                        if (birthdate == null || birthdate.trim().isEmpty()) birthdate = doc.getString("birthDate");
                        data.put("birthdate", birthdate != null ? birthdate.trim() : "");
                        String profilePhotoUrl = doc.getString("profilePhotoUrl");
                        data.put("profilePhotoUrl", profilePhotoUrl != null ? profilePhotoUrl.trim() : "");
                        residentCache.put(key, new CachedProfile(new HashMap<>(data)));
                    }
                    callback.onProfileLoaded(data);
                })
                .addOnFailureListener(e -> callback.onProfileLoaded(new HashMap<>()));
    }
}
