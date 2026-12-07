package com.example.iserveko;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.Base64;
import android.util.Log;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.signature.ObjectKey;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ProfilePhotoHelper {
    private static final String TAG = "ProfilePhotoHelper";
    private static final String PREFS = "profile_photo_cache";
    private static final Map<String, Bitmap> MEMORY_CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private ProfilePhotoHelper() {}

    public static void loadInto(Context context, String uid, FirebaseFirestore db,
                                ImageView imageView, String name) {
        Log.d(TAG, "loadInto: uid=" + uid);
        if (imageView == null) return;
        setPlaceholder(imageView, name);
        if (context == null || uid == null || uid.trim().isEmpty() || db == null) {
            Log.d(TAG, "loadInto: missing uid or context, keeping placeholder");
            return;
        }

        Bitmap cached = getCachedBitmap(context, uid);
        if (cached != null) {
            imageView.setImageBitmap(cached);
        }

        db.collection("users").document(uid).get()
                .addOnSuccessListener(user -> {
                    if (isContextInvalid(context)) return;
                    String profilePhotoUrl = user.getString("profilePhotoUrl");
                    String inlineBase64 = firstNonEmpty(
                            user.getString("profilePhoto"),
                            user.getString("profilePicture")
                    );

                    db.collection("users").document(uid).collection("media")
                            .document("profile").get()
                            .addOnSuccessListener(photo -> {
                                if (isContextInvalid(context)) return;
                                String base64 = photo.exists() ? photo.getString("base64") : null;
                                if (isEmpty(base64)) {
                                    base64 = inlineBase64;
                                }

                                boolean empty = isEmpty(base64);
                                int len = base64 != null ? base64.length() : 0;
                                Log.d(TAG, "loadInto: uid=" + uid
                                        + ", fieldEmpty=" + empty
                                        + ", base64Length=" + len);

                                if (!empty) {
                                    final String encoded = base64;
                                    EXECUTOR.execute(() -> {
                                        Bitmap bitmap = decode(encoded);
                                        if (bitmap != null) {
                                            cache(context, uid, encoded, bitmap);
                                            imageView.post(() -> {
                                                if (!isContextInvalid(context)) {
                                                    imageView.setImageBitmap(bitmap);
                                                }
                                            });
                                        } else {
                                            Log.d(TAG, "loadInto: uid=" + uid + " Base64 decode returned null");
                                            imageView.post(() -> {
                                                if (!isContextInvalid(context) && getCachedBitmap(context, uid) == null) {
                                                    setPlaceholder(imageView, name);
                                                }
                                            });
                                        }
                                    });
                                } else if (!isEmpty(profilePhotoUrl)) {
                                    Object updatedAt = user.get("photoUpdatedAt");
                                    String sig = updatedAt != null ? updatedAt.toString() : profilePhotoUrl.trim();
                                    Log.d(TAG, "loadInto: uid=" + uid + ", fallback to profilePhotoUrl");
                                    Glide.with(imageView).load(profilePhotoUrl.trim())
                                            .signature(new ObjectKey(sig))
                                            .placeholder(imageView.getDrawable())
                                            .circleCrop()
                                            .into(imageView);
                                } else if (!Boolean.TRUE.equals(user.getBoolean("hasProfilePhoto"))) {
                                    clear(context, uid);
                                    setPlaceholder(imageView, name);
                                }
                            })
                            .addOnFailureListener(e -> {
                                Log.d(TAG, "loadInto: uid=" + uid + " media/profile read failed: " + e.getMessage());
                                if (!isContextInvalid(context) && !isEmpty(profilePhotoUrl)) {
                                    Object updatedAt = user.get("photoUpdatedAt");
                                    String sig = updatedAt != null ? updatedAt.toString() : profilePhotoUrl.trim();
                                    Glide.with(imageView).load(profilePhotoUrl.trim())
                                            .signature(new ObjectKey(sig))
                                            .placeholder(imageView.getDrawable())
                                            .circleCrop()
                                            .into(imageView);
                                }
                            });
                })
                .addOnFailureListener(e ->
                        Log.d(TAG, "loadInto: uid=" + uid + " users/{uid} read failed: " + e.getMessage()));
    }

    private static boolean isContextInvalid(Context context) {
        if (context instanceof Activity) {
            Activity activity = (Activity) context;
            return activity.isFinishing() || activity.isDestroyed();
        }
        return false;
    }

    private static boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String firstNonEmpty(String a, String b) {
        if (!isEmpty(a)) return a;
        return !isEmpty(b) ? b : null;
    }

    public static Bitmap getCachedBitmap(Context context, String uid) {
        if (uid == null || uid.isEmpty()) return null;
        Bitmap memory = MEMORY_CACHE.get(uid);
        if (memory != null) return memory;
        String base64 = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(uid, null);
        Bitmap bitmap = decode(base64);
        if (bitmap != null) MEMORY_CACHE.put(uid, bitmap);
        return bitmap;
    }

    public static void cache(Context context, String uid, String base64, Bitmap bitmap) {
        if (uid == null || uid.isEmpty() || base64 == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(uid, base64).apply();
        if (bitmap != null) MEMORY_CACHE.put(uid, bitmap);
    }

    public static void clear(Context context, String uid) {
        if (uid == null || uid.isEmpty()) return;
        MEMORY_CACHE.remove(uid);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(uid).apply();
    }

    public static void clearAll(Context context) {
        MEMORY_CACHE.clear();
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().clear().apply();
    }

    public static void setPlaceholder(ImageView imageView, String name) {
        String value = name == null || name.trim().isEmpty() ? "R" : name.trim();
        Bitmap bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFF1B7A3D);
        canvas.drawCircle(50, 50, 50, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(42);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(value.substring(0, 1).toUpperCase(), 50, 65, paint);
        imageView.setImageBitmap(bitmap);
    }

    public static Bitmap decode(String base64) {
        if (base64 == null || base64.trim().isEmpty()) return null;
        try {
            String clean = base64.trim();
            int commaIdx = clean.indexOf(',');
            if (clean.startsWith("data:") && commaIdx >= 0) {
                clean = clean.substring(commaIdx + 1).trim();
            }
            byte[] bytes = Base64.decode(clean, Base64.DEFAULT);
            Bitmap decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (decoded == null) {
                Log.d(TAG, "decode: BitmapFactory.decodeByteArray returned null (bytes=" + bytes.length + ")");
            }
            return decoded;
        } catch (Exception e) {
            Log.d(TAG, "decode: error decoding Base64: " + e.getMessage(), e);
            return null;
        }
    }
}
