package com.example.iserveko;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.HashMap;
import java.util.Map;

/**
 * Live status screen for a submitted Ronda request.
 * Displays current status, scoped tracking state, incident pin on osmdroid map, and allows resident cancellation.
 */
public class RondaStatusActivity extends AppCompatActivity {
    private static final String TAG = "RondaStatusActivity";

    private String requestId;
    private FirebaseFirestore db;
    private ListenerRegistration statusListener;

    private TextView txtStatusBadge, txtStatusDescription, txtReason, txtUrgency, txtAddress, txtAssigned, txtRemarks;
    private LinearLayout layoutTrackingIndicator;
    private MaterialButton btnCancelRequest;
    private MapView mapView;
    private Marker incidentMarker;
    private Marker residentMarker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        MapConfig.configureMap(this, null);

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ronda_status);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        requestId = getIntent().getStringExtra("REQUEST_ID");
        if (requestId == null || requestId.isEmpty()) {
            Toast.makeText(this, "Invalid request.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        txtStatusBadge = findViewById(R.id.txtStatusBadge);
        txtStatusDescription = findViewById(R.id.txtStatusDescription);
        txtReason = findViewById(R.id.txtReason);
        txtUrgency = findViewById(R.id.txtUrgency);
        txtAddress = findViewById(R.id.txtAddress);
        txtAssigned = findViewById(R.id.txtAssigned);
        txtRemarks = findViewById(R.id.txtRemarks);
        layoutTrackingIndicator = findViewById(R.id.layoutTrackingIndicator);
        btnCancelRequest = findViewById(R.id.btnCancelRequest);
        mapView = findViewById(R.id.mapViewStatus);

        setupMap();

        btnCancelRequest.setOnClickListener(v -> confirmCancelRequest());
    }

    private void setupMap() {
        MapConfig.configureMap(this, mapView);
        mapView.getController().setZoom(16.5);
        mapView.getController().setCenter(new GeoPoint(BarangayGeofence.DEFAULT_LAT, BarangayGeofence.DEFAULT_LNG));
    }

    @Override
    protected void onStart() {
        super.onStart();
        listenToRequest();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (statusListener != null) {
            statusListener.remove();
            statusListener = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }

    private void listenToRequest() {
        if (requestId == null || requestId.isEmpty()) return;

        if (statusListener != null) statusListener.remove();

        statusListener = db.collection("ronda_request").document(requestId)
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e(TAG, "Status listener error: " + error.getMessage());
                        return;
                    }
                    if (snapshot != null && snapshot.exists()) {
                        updateUI(snapshot);
                    }
                });
    }

    private void updateUI(DocumentSnapshot doc) {
        String status = doc.getString("status");
        if (status == null || status.isEmpty()) status = "Pending";

        StatusColorUtil.applyBadge(txtStatusBadge, status);

        boolean isActive = "Pending".equalsIgnoreCase(status) ||
                "Approved".equalsIgnoreCase(status);

        if (isActive) {
            layoutTrackingIndicator.setVisibility(View.VISIBLE);
            btnCancelRequest.setVisibility(View.VISIBLE);
            RondaTrackingService.start(this, requestId);
        } else {
            layoutTrackingIndicator.setVisibility(View.GONE);
            btnCancelRequest.setVisibility(View.GONE);
            RondaTrackingService.stop(this);
        }

        if ("Pending".equalsIgnoreCase(status)) {
            txtStatusDescription.setText("Your patrol request has been received and is waiting for patrol unit dispatch.");
        } else if ("Approved".equalsIgnoreCase(status)) {
            txtStatusDescription.setText("A patrol security unit has been dispatched and is currently en route to your location!");
        } else if ("Rejected".equalsIgnoreCase(status)) {
            txtStatusDescription.setText("This patrol request was rejected by the official.");
        } else if ("Completed".equalsIgnoreCase(status)) {
            txtStatusDescription.setText("Patrol completed and resolved. Stay safe!");
        } else if ("Cancelled".equalsIgnoreCase(status)) {
            txtStatusDescription.setText("This patrol request was cancelled.");
        } else {
            txtStatusDescription.setText("Status: " + status);
        }

        String reason = doc.getString("reason");
        String urgency = doc.getString("urgency");
        String address = doc.getString("incident_address");
        if (address == null || address.isEmpty()) address = doc.getString("landmark");
        if (address == null || address.isEmpty()) address = doc.getString("location");

        txtReason.setText("Reason: " + (reason != null ? reason : "Patrol Assistance"));
        txtUrgency.setText("Urgency: " + (urgency != null ? urgency : "Medium"));
        txtAddress.setText("Incident Spot: " + (address != null ? address : "Not specified"));

        String assigned = doc.getString("assigned_to");
        if (assigned != null && !assigned.isEmpty()) {
            txtAssigned.setVisibility(View.VISIBLE);
            txtAssigned.setText("Assigned Unit: " + assigned);
        } else {
            txtAssigned.setVisibility(View.GONE);
        }

        String remarks = doc.getString("officialRemarks");
        if (remarks != null && !remarks.isEmpty()) {
            txtRemarks.setVisibility(View.VISIBLE);
            txtRemarks.setText("Official Remarks: " + remarks);
        } else {
            txtRemarks.setVisibility(View.GONE);
        }

        Double incLat = doc.getDouble("incident_lat");
        Double incLng = doc.getDouble("incident_lng");
        Double resLat = doc.getDouble("resident_lat");
        Double resLng = doc.getDouble("resident_lng");

        if (incLat != null && incLng != null && incLat != 0.0 && incLng != 0.0) {
            GeoPoint incPt = new GeoPoint(incLat, incLng);
            if (incidentMarker == null) {
                incidentMarker = new Marker(mapView);
                incidentMarker.setTitle("Incident Spot");
                incidentMarker.setSnippet(address);
                mapView.getOverlays().add(incidentMarker);
            }
            incidentMarker.setPosition(incPt);
            mapView.getController().animateTo(incPt);
        }

        if (resLat != null && resLng != null && resLat != 0.0 && resLng != 0.0) {
            GeoPoint resPt = new GeoPoint(resLat, resLng);
            if (residentMarker == null) {
                residentMarker = new Marker(mapView);
                residentMarker.setTitle("Your Location");
                mapView.getOverlays().add(residentMarker);
            }
            residentMarker.setPosition(resPt);
        }
        mapView.invalidate();
    }

    private void confirmCancelRequest() {
        new AlertDialog.Builder(this)
                .setTitle("Cancel Ronda Request")
                .setMessage("Are you sure you want to cancel this patrol request?")
                .setPositiveButton("Yes, Cancel", (dialog, which) -> executeCancel())
                .setNegativeButton("No", null)
                .show();
    }

    private void executeCancel() {
        btnCancelRequest.setEnabled(false);
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Cancelled");
        updates.put("updatedAt", FieldValue.serverTimestamp());
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");

        db.collection("ronda_request").document(requestId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    RondaTrackingService.stop(this);
                    Toast.makeText(this, "Request has been cancelled.", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnCancelRequest.setEnabled(true);
                    Toast.makeText(this, "Failed to cancel: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}
