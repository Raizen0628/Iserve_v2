package com.example.iserveko.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Shared image decoding and compression helper that normalizes EXIF orientation
 * before resizing/compressing so uploaded photos and previews are always upright.
 */
public final class ImageUtils {

    public static final int EVIDENCE_MAX_DIM = 1024;
    public static final int EVIDENCE_QUALITY = 70;
    public static final int PROFILE_MAX_DIM = 512;
    public static final int PROFILE_QUALITY = 75;

    private ImageUtils() {}

    public static Bitmap decodeUpright(Context ctx, Uri uri, int maxDim) throws IOException {
        if (ctx == null || uri == null) {
            throw new IOException("Context and Uri must not be null");
        }
        if (maxDim <= 0) {
            throw new IllegalArgumentException("maxDim must be > 0");
        }

        // a. Read EXIF TAG_ORIENTATION from the Uri's InputStream BEFORE decoding.
        int orientation = readExifOrientation(ctx, uri);

        // b. Decode with inJustDecodeBounds, then use inSampleSize to downsample (avoid OOM).
        BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
        boundsOpts.inJustDecodeBounds = true;
        try (InputStream boundsStream = ctx.getContentResolver().openInputStream(uri)) {
            if (boundsStream == null) {
                throw new IOException("Unable to open InputStream for bounds: " + uri);
            }
            BitmapFactory.decodeStream(boundsStream, null, boundsOpts);
        }

        int srcWidth = boundsOpts.outWidth;
        int srcHeight = boundsOpts.outHeight;
        if (srcWidth <= 0 || srcHeight <= 0) {
            throw new IOException("Unable to decode image dimensions: " + uri);
        }

        int inSampleSize = 1;
        int longestSide = Math.max(srcWidth, srcHeight);
        while ((longestSide / (inSampleSize * 2)) >= maxDim) {
            inSampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = inSampleSize;
        decodeOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;

        Bitmap decoded;
        try (InputStream decodeStream = ctx.getContentResolver().openInputStream(uri)) {
            if (decodeStream == null) {
                throw new IOException("Unable to open InputStream for decode: " + uri);
            }
            decoded = BitmapFactory.decodeStream(decodeStream, null, decodeOpts);
        }
        if (decoded == null) {
            throw new IOException("Failed to decode bitmap from Uri: " + uri);
        }

        // c. Apply Matrix for EXIF orientation and scale so longest side <= maxDim, in one Bitmap.createBitmap call.
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                matrix.postRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                matrix.postScale(1f, -1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                matrix.postRotate(90f);
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                matrix.postRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                matrix.postRotate(270f);
                matrix.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                matrix.postRotate(270f);
                break;
            case ExifInterface.ORIENTATION_NORMAL:
            case ExifInterface.ORIENTATION_UNDEFINED:
            default:
                break;
        }

        int decodedMax = Math.max(decoded.getWidth(), decoded.getHeight());
        if (decodedMax > maxDim) {
            float scale = (float) maxDim / (float) decodedMax;
            matrix.postScale(scale, scale);
        }

        if (matrix.isIdentity()) {
            return decoded;
        }

        Bitmap transformed = null;
        try {
            transformed = Bitmap.createBitmap(
                    decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), matrix, true
            );
            return transformed;
        } finally {
            // d. Recycle intermediate bitmaps.
            if (transformed != decoded && !decoded.isRecycled()) {
                decoded.recycle();
            }
        }
    }

    public static byte[] uriToJpegBytes(Context ctx, Uri uri, int maxDim, int quality) throws IOException {
        Bitmap bitmap = decodeUpright(ctx, uri, maxDim);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                throw new IOException("Failed to compress bitmap to JPEG");
            }
            return out.toByteArray();
        } finally {
            if (!bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    public static String uriToBase64(Context ctx, Uri uri, int maxDim, int quality) throws IOException {
        Bitmap bitmap = decodeUpright(ctx, uri, maxDim);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                throw new IOException("Failed to compress bitmap to JPEG");
            }
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        } finally {
            if (!bitmap.isRecycled()) {
                bitmap.recycle();
            }
        }
    }

    private static int readExifOrientation(Context ctx, Uri uri) throws IOException {
        try (InputStream exifStream = ctx.getContentResolver().openInputStream(uri)) {
            if (exifStream == null) {
                throw new IOException("Unable to open InputStream for EXIF: " + uri);
            }
            try {
                ExifInterface exif = new ExifInterface(exifStream);
                return exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                );
            } catch (IOException | RuntimeException e) {
                return ExifInterface.ORIENTATION_NORMAL;
            }
        }
    }
}
