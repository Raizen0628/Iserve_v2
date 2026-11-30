package com.example.iserveko;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.widget.ImageView;

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ProfilePhotoHelper {
    private static final String PREFS = "profile_photo_cache";
    private static final Map<String, Bitmap> MEMORY_CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private ProfilePhotoHelper() {}

    public static void loadInto(Context context, String uid, FirebaseFirestore db,
                                ImageView imageView, String name) {
        setPlaceholder(imageView, name);
        Bitmap cached = getCachedBitmap(context, uid);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            return;
        }
        db.collection("users").document(uid).get().addOnSuccessListener(user -> {
            if (!Boolean.TRUE.equals(user.getBoolean("hasProfilePhoto"))) return;
            db.collection("users").document(uid).collection("media")
                    .document("profile").get().addOnSuccessListener(photo -> {
                        String base64 = photo.getString("base64");
                        EXECUTOR.execute(() -> {
                            Bitmap bitmap = decode(base64);
                            if (bitmap != null) {
                                cache(context, uid, base64, bitmap);
                                imageView.post(() -> imageView.setImageBitmap(bitmap));
                            }
                        });
                    });
        });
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
        if (base64 == null || base64.isEmpty()) return null;
        try {
            byte[] bytes = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
            return android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception ignored) {
            return null;
        }
    }
}
