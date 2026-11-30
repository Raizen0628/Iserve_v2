package com.example.iserveko;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.HashMap;
import java.util.Map;

/**
 * Scoped Foreground Location Service for active Ronda Requests.
 * Only runs while request status is Pending, Dispatched, or On-Site.
 * Stops automatically when status becomes Resolved or Cancelled.
 */
public class RondaTrackingService extends Service {
    private static final String TAG = "RondaTrackingService";
    public static final String ACTION_START = "com.example.iserveko.ACTION_START_RONDA_TRACKING";
    public static final String ACTION_STOP = "com.example.iserveko.ACTION_STOP_RONDA_TRACKING";
    public static final String EXTRA_REQUEST_ID = "extra_request_id";

    private static final String CHANNEL_ID = "ronda_tracking_channel";
    private static final int NOTIFICATION_ID = 2001;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private FirebaseFirestore db;
    private ListenerRegistration statusListener;
    private String currentRequestId = "";

    @Override
    public void onCreate() {
        super.onCreate();
        db = FirebaseFirestore.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_STOP.equals(action)) {
                stopTracking();
                stopSelf();
                return START_NOT_STICKY;
            } else if (ACTION_START.equals(action)) {
                String reqId = intent.getStringExtra(EXTRA_REQUEST_ID);
                if (reqId != null && !reqId.isEmpty()) {
                    currentRequestId = reqId;
                    startForeground(NOTIFICATION_ID, buildNotification("Active Ronda Request", "Sharing scoped live location for patrol response..."));
                    startLocationUpdates();
                    listenToRequestStatus();
                }
            }
        }
        return START_STICKY;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Ronda Live Tracking",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Shows scoped live location updates during an active Ronda patrol request.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification(String title, String message) {
        Intent intent = new Intent(this, RondaStatusActivity.class);
        intent.putExtra("REQUEST_ID", currentRequestId);
        intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0)
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.iserveko_logo)
                .setContentTitle(title)
                .setContentText(message)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 7000)
                .setMinUpdateIntervalMillis(5000)
                .setMaxUpdateDelayMillis(10000)
                .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null || currentRequestId.isEmpty()) return;
                Location location = locationResult.getLastLocation();
                if (location != null) {
                    updateFirestoreLocation(location.getLatitude(), location.getLongitude());
                }
            }
        };

        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper());
        } catch (SecurityException e) {
            Log.e(TAG, "Missing location permission for tracking", e);
        }
    }

    private void updateFirestoreLocation(double lat, double lng) {
        if (currentRequestId.isEmpty()) return;

        Map<String, Object> updates = new HashMap<>();
        updates.put("resident_lat", lat);
        updates.put("resident_lng", lng);
        updates.put("lastLocationUpdate", FieldValue.serverTimestamp());

        db.collection("ronda_request").document(currentRequestId)
                .update(updates)
                .addOnFailureListener(e -> Log.e(TAG, "Error writing live location: " + e.getMessage()));
    }

    private void listenToRequestStatus() {
        if (currentRequestId.isEmpty()) return;
        if (statusListener != null) statusListener.remove();

        statusListener = db.collection("ronda_request").document(currentRequestId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null || !snapshot.exists()) return;

                    String status = snapshot.getString("status");
                    if (status != null) {
                        if ("Resolved".equalsIgnoreCase(status) ||
                            "Cancelled".equalsIgnoreCase(status) ||
                            "Declined".equalsIgnoreCase(status) ||
                            "Completed".equalsIgnoreCase(status)) {
                            Log.d(TAG, "Request ended with status: " + status + ". Stopping tracking service.");
                            stopTracking();
                            stopSelf();
                        }
                    }
                });
    }

    private void stopTracking() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
            locationCallback = null;
        }
        if (statusListener != null) {
            statusListener.remove();
            statusListener = null;
        }
        stopForeground(true);
    }

    @Override
    public void onDestroy() {
        stopTracking();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    public static void start(Context context, String requestId) {
        Intent intent = new Intent(context, RondaTrackingService.class);
        intent.setAction(ACTION_START);
        intent.putExtra(EXTRA_REQUEST_ID, requestId);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    public static void stop(Context context) {
        Intent intent = new Intent(context, RondaTrackingService.class);
        intent.setAction(ACTION_STOP);
        context.startService(intent);
    }
}
