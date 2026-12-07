package com.example.iserveko;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.iserveko.utils.ImageUtils;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class SupabaseStorage {
    private static final String TAG = "SupabaseUpload";
    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onSuccess(String publicUrl);
        void onFailure(String friendlyMessage, Exception cause);
    }

    private SupabaseStorage() {}

    public static void uploadImage(Context context, Uri imageUri, String bucket,
                                   String path, Callback callback) {
        new Thread(() -> {
            String normalizedBase = normalizeBaseUrl(BuildConfig.SUPABASE_URL);
            String requestUrl = buildRequestUrl(normalizedBase, bucket, path);

            try {
                if (context == null || imageUri == null) {
                    IllegalArgumentException error =
                            new IllegalArgumentException("Image Uri is null.");
                    logFailure(requestUrl, bucket, path, "CONFIG", "Image Uri is null.", error);
                    postFailure(callback, "Upload configuration error", error);
                    return;
                }

                String anonKey = BuildConfig.SUPABASE_ANON_KEY;
                if (!isValidConfiguration(normalizedBase, anonKey, bucket, path)) {
                    IllegalStateException error =
                            new IllegalStateException("Supabase upload configuration is missing or invalid.");
                    logFailure(requestUrl, bucket, path, "CONFIG",
                            "SUPABASE_URL or SUPABASE_ANON_KEY is empty or invalid.", error);
                    postFailure(callback, "Upload configuration error", error);
                    return;
                }

                byte[] jpeg = compressImage(context, imageUri, bucket);
                if (jpeg == null || jpeg.length == 0) {
                    IllegalArgumentException error =
                            new IllegalArgumentException("The selected image could not be decoded.");
                    logFailure(requestUrl, bucket, path, "IMAGE", "Image decoded to an empty byte array.", error);
                    postFailure(callback, "Upload configuration error", error);
                    return;
                }

                Request.Builder requestBuilder = new Request.Builder()
                        .url(requestUrl)
                        .post(RequestBody.create(jpeg, MediaType.parse("image/jpeg")))
                        .header("apikey", anonKey)
                        .header("Content-Type", "image/jpeg");
                if ("Profile".equals(bucket)) {
                    requestBuilder.header("x-upsert", "true");
                }

                try (Response response = CLIENT.newCall(requestBuilder.build()).execute()) {
                    String body = response.body() == null ? "" : response.body().string();
                    if (!response.isSuccessful()) {
                        int statusCode = response.code();
                        logFailure(requestUrl, bucket, path, String.valueOf(statusCode), body, null);
                        postFailure(callback, friendlyMessageForStatus(statusCode),
                                new IllegalStateException("HTTP " + statusCode));
                        return;
                    }
                }

                postSuccess(callback, normalizedBase + "/storage/v1/object/public/"
                        + encodePathSegments(bucket + "/" + path));
            } catch (IOException e) {
                logFailure(requestUrl, bucket, path, "IO_EXCEPTION",
                        e.getMessage() == null ? "" : e.getMessage(), e);
                postFailure(callback, isNetworkException(e)
                        ? "No internet connection. Please try again."
                        : "Image upload failed. Please try again.", e);
            } catch (Exception e) {
                logFailure(requestUrl, bucket, path, "EXCEPTION",
                        e.getMessage() == null ? "" : e.getMessage(), e);
                postFailure(callback, "Image upload failed. Please try again.", e);
            }
        }, "supabase-upload").start();
    }

    private static boolean isValidConfiguration(String baseUrl, String anonKey,
                                                String bucket, String path) {
        return baseUrl != null
                && baseUrl.matches("https://[^/\\s]+\\.supabase\\.co")
                && anonKey != null
                && anonKey.startsWith("sb_publishable_")
                && !anonKey.contains(" ")
                && bucket != null
                && !bucket.trim().isEmpty()
                && path != null
                && !path.trim().isEmpty()
                && !path.contains(" ");
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null) return "";
        return baseUrl.trim().replaceAll("/+$", "");
    }

    private static String buildRequestUrl(String baseUrl, String bucket, String path) {
        if (baseUrl == null || baseUrl.isEmpty() || bucket == null || path == null) {
            return "<unavailable>";
        }
        return baseUrl + "/storage/v1/object/" + encodePathSegments(bucket + "/" + path);
    }

    private static String encodePathSegments(String path) {
        String[] segments = path.split("/");
        StringBuilder encoded = new StringBuilder();
        for (String segment : segments) {
            if (encoded.length() > 0) encoded.append('/');
            encoded.append(Uri.encode(segment));
        }
        return encoded.toString();
    }

    private static String friendlyMessageForStatus(int statusCode) {
        switch (statusCode) {
            case 400:
            case 401:
                return "Upload configuration error";
            case 403:
                return "Upload not permitted";
            case 404:
                return "Upload location not found";
            case 413:
                return "Image is too large";
            default:
                return "Image upload failed. Please try again.";
        }
    }

    private static boolean isNetworkException(IOException e) {
        return e instanceof UnknownHostException
                || e instanceof ConnectException
                || e instanceof SocketTimeoutException;
    }

    private static void logFailure(String requestUrl, String bucket, String path,
                                   String statusCode, String responseBody, Exception cause) {
        Log.e(TAG, "Upload failed"
                + " url=" + requestUrl
                + " bucket=" + bucket
                + " path=" + path
                + " statusCode=" + statusCode
                + " responseBody=" + responseBody, cause);
    }

    private static void postSuccess(Callback callback, String url) {
        if (callback != null) MAIN.post(() -> callback.onSuccess(url));
    }

    private static void postFailure(Callback callback, String message, Exception cause) {
        if (callback != null) MAIN.post(() -> callback.onFailure(message, cause));
    }

    private static byte[] compressImage(Context context, Uri uri, String bucket) throws IOException {
        boolean isProfile = "Profile".equals(bucket);
        int maxDim = isProfile ? ImageUtils.PROFILE_MAX_DIM : ImageUtils.EVIDENCE_MAX_DIM;
        int quality = isProfile ? ImageUtils.PROFILE_QUALITY : ImageUtils.EVIDENCE_QUALITY;
        return ImageUtils.uriToJpegBytes(context, uri, maxDim, quality);
    }
}
