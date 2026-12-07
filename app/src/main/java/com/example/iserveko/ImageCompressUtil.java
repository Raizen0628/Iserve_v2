package com.example.iserveko;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Base64;
import android.util.Log;

import com.example.iserveko.utils.ImageUtils;

import java.io.ByteArrayOutputStream;

/**
 * Utility for compressing images on-device to upright JPEG Base64 strings.
 */
public final class ImageCompressUtil {
    private static final String TAG = "ImageCompressUtil";
    private static final int MAX_WIDTH = ImageUtils.EVIDENCE_MAX_DIM;
    private static final int TARGET_MAX_BYTES = 150 * 1024; // 150 KB

    private ImageCompressUtil() {}

    /**
     * Decodes image upright using EXIF orientation and compresses to JPEG Base64.
     */
    public static String compressUriToBase64(Context context, Uri uri) {
        try {
            return ImageUtils.uriToBase64(context, uri, ImageUtils.EVIDENCE_MAX_DIM, ImageUtils.EVIDENCE_QUALITY);
        } catch (Exception e) {
            Log.e(TAG, "Error compressing photo: " + e.getMessage(), e);
            return null;
        }
    }

    /**
     * Scales bitmap to max width 1024 and compresses targeting <= 150 KB.
     */
    public static String compressBitmapToBase64(Bitmap bitmap) {
        try {
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            if (width > MAX_WIDTH) {
                float scale = (float) MAX_WIDTH / (float) width;
                int newHeight = Math.round(height * scale);
                bitmap = Bitmap.createScaledBitmap(bitmap, MAX_WIDTH, newHeight, true);
            }

            int quality = 65;
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream);
            byte[] bytes = stream.toByteArray();

            // Re-compress at lower quality if still larger than target 150 KB
            while (bytes.length > TARGET_MAX_BYTES && quality > 20) {
                stream.reset();
                quality -= 10;
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream);
                bytes = stream.toByteArray();
            }

            return Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            Log.e(TAG, "Error compressing bitmap: " + e.getMessage(), e);
            return null;
        }
    }

    public static String compressProfileUriToBase64(Context context, Uri uri) {
        try {
            return ImageUtils.uriToBase64(context, uri, ImageUtils.PROFILE_MAX_DIM, ImageUtils.PROFILE_QUALITY);
        } catch (Exception e) {
            Log.e(TAG, "Error compressing profile photo", e);
            return null;
        }
    }

    public static String compressProfileBitmapToBase64(Bitmap bitmap) {
        int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
        int left = (bitmap.getWidth() - size) / 2;
        int top = (bitmap.getHeight() - size) / 2;
        Bitmap square = Bitmap.createBitmap(bitmap, left, top, size, size);
        if (size != 400) square = Bitmap.createScaledBitmap(square, 400, 400, true);
        int quality = 82;
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        square.compress(Bitmap.CompressFormat.JPEG, quality, stream);
        while (stream.size() > 100 * 1024 && quality > 30) {
            quality -= 10;
            stream.reset();
            square.compress(Bitmap.CompressFormat.JPEG, quality, stream);
        }
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP);
    }

    /**
     * Decodes Base64 string back to Bitmap for viewing.
     */
    public static Bitmap decodeBase64ToBitmap(String base64Str) {
        if (base64Str == null || base64Str.trim().isEmpty()) return null;
        try {
            byte[] decodedBytes = Base64.decode(base64Str, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
        } catch (Exception e) {
            Log.e(TAG, "Error decoding Base64 image: " + e.getMessage(), e);
            return null;
        }
    }
}
