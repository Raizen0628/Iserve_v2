package com.example.iserveko;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RondaRequestOfficialActivity extends AppCompatActivity {
    private static final String TAG = "RondaOfficialAct";

    private FirebaseFirestore db;
    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView recyclerRequests;
    private TextView txtEmptyView;
    private ChipGroup chipGroupStatus;
    private RondaRequestAdapter adapter;

    private ListenerRegistration listenerRegistration;
    private String officialName = "Official";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ronda_request_official);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (!SessionManager.isOfficial(this, false)) {
            Toast.makeText(this, "Access restricted to Barangay Officials only.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db = FirebaseFirestore.getInstance();
        officialName = SessionManager.getDisplayName(this, "Official");
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null && currentUser.getEmail() != null) {
            if (officialName.isEmpty() || "Resident".equals(officialName)) {
                officialName = currentUser.getEmail();
            }
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        swipeRefresh = findViewById(R.id.swipeRefresh);
        recyclerRequests = findViewById(R.id.recyclerRequests);
        txtEmptyView = findViewById(R.id.txtEmptyView);
        chipGroupStatus = findViewById(R.id.chipGroupStatus);

        setupFilterChips();
        setupRecyclerView();

        swipeRefresh.setOnRefreshListener(this::startRealtimeListener);
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRealtimeListener();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listenerRegistration != null) {
            listenerRegistration.remove();
            listenerRegistration = null;
        }
    }

    private void setupFilterChips() {
        chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            String filter = "All";
            if (id == R.id.chipPending) filter = "Pending";
            else if (id == R.id.chipApproved) filter = "Approved";
            else if (id == R.id.chipRescheduled) filter = "Rescheduled";
            else if (id == R.id.chipDeclined) filter = "Declined";
            else if (id == R.id.chipCompleted) filter = "Completed";

            adapter.filterByStatus(filter);
            txtEmptyView.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        });
    }

    private void setupRecyclerView() {
        adapter = new RondaRequestAdapter(true, this::showRequestDetailDialog);
        recyclerRequests.setLayoutManager(new LinearLayoutManager(this));
        recyclerRequests.setAdapter(adapter);
        String requestedStatus = getIntent().getStringExtra("STATUS_FILTER");
        adapter.filterByStatus(requestedStatus == null || requestedStatus.isEmpty() ? "All" : requestedStatus);
    }

    private void startRealtimeListener() {
        if (isFinishing() || isDestroyed()) return;
        swipeRefresh.setRefreshing(true);
        if (listenerRegistration != null) listenerRegistration.remove();

        listenerRegistration = db.collection("ronda_request")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    swipeRefresh.setRefreshing(false);
                    if (error != null) {
                        Log.e(TAG, "Ronda requests listener error", error);
                        Toast.makeText(this, "Could not load ronda requests.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<RondaRequest> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            RondaRequest req = doc.toObject(RondaRequest.class);
                            req.setDocumentId(doc.getId());
                            list.add(req);
                        }
                    }
                    list.sort((a, b) -> {
                        Object dtA = a.getRequestDateObject();
                        Object dtB = b.getRequestDateObject();
                        if (dtA instanceof Timestamp && dtB instanceof Timestamp) {
                            return ((Timestamp) dtB).compareTo((Timestamp) dtA);
                        }
                        return 0;
                    });
                    adapter.setRequests(list);
                    txtEmptyView.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                });
    }

    private void showRequestDetailDialog(RondaRequest request) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Ronda Request #" + request.getRondaId());

        View layout = LayoutInflater.from(this).inflate(android.R.layout.select_dialog_item, null);

        StringBuilder msg = new StringBuilder();
        msg.append("Resident: ").append(request.getResidentName()).append("\n");
        msg.append("Contact: ").append(request.getResidentMobile().isEmpty() ? "N/A" : request.getResidentMobile()).append("\n");
        msg.append("Address: ").append(request.getResidentAddress().isEmpty() ? "N/A" : request.getResidentAddress()).append("\n");
        msg.append("Location: ").append(request.getLocation()).append("\n");
        msg.append("Reason: ").append(request.getReason()).append("\n");
        if (!request.getNotes().isEmpty()) {
            msg.append("Notes: ").append(request.getNotes()).append("\n");
        }
        msg.append("Patrol Date: ").append(request.getRequestDate()).append(" at ").append(request.getRequestTime()).append("\n");
        if (!request.getRequestTimeOnly().isEmpty()) {
            msg.append("Submitted: ").append(request.getRequestTimeOnly()).append("\n");
        }
        msg.append("Status: ").append(request.getStatus()).append("\n");

        builder.setMessage(msg.toString());

        final String phone = request.getResidentMobile();
        if (!phone.isEmpty() && !"N/A".equalsIgnoreCase(phone)) {
            builder.setNeutralButton("Call Resident", (dialog, which) -> {
                Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone));
                startActivity(dialIntent);
            });
        }

        String status = request.getStatus();
        if ("Pending".equalsIgnoreCase(status)) {
            builder.setPositiveButton("Accept", (dialog, which) -> showAcceptWithRemarksDialog(request));
            builder.setNegativeButton("Decline", (dialog, which) -> showDeclineDialog(request));
        } else if ("Approved".equalsIgnoreCase(status)) {
            builder.setPositiveButton("Mark Completed", (dialog, which) -> executeComplete(request));
            builder.setNegativeButton("Edit Remarks", (dialog, which) -> showEditRemarksDialog(request));
        } else {
            builder.setPositiveButton("Close", null);
        }

        builder.show();
    }

    private void showAcceptWithRemarksDialog(RondaRequest request) {
        final EditText inputRemarks = new EditText(this);
        inputRemarks.setHint("Official Remarks (optional)");

        new AlertDialog.Builder(this)
                .setTitle("Accept Request")
                .setMessage("Accept request for " + request.getResidentName() + "?")
                .setView(inputRemarks)
                .setPositiveButton("Accept", (dialog, which) -> {
                    String remarks = inputRemarks.getText() != null ? inputRemarks.getText().toString().trim() : "";
                    executeAccept(request, remarks);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void executeAccept(RondaRequest request, String remarks) {
        if (request.getDocumentId() == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Approved");
        updates.put("assigned_to", officialName);
        updates.put("officialRemarks", remarks);
        updates.put("rescheduledDate", com.google.firebase.firestore.FieldValue.delete());
        updates.put("rescheduledTime", com.google.firebase.firestore.FieldValue.delete());
        updates.put("rescheduleReason", com.google.firebase.firestore.FieldValue.delete());
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");

        db.collection("ronda_request").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    AuditLogHelper.write("approve", "ronda_request", request.getDocumentId());
                    Toast.makeText(this, "Request accepted.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Failed to accept request.", Toast.LENGTH_SHORT).show());
    }

    private void showEditRemarksDialog(RondaRequest request) {
        final EditText inputRemarks = new EditText(this);
        inputRemarks.setText(request.getOfficialRemarks());
        inputRemarks.setHint("Official Remarks");

        new AlertDialog.Builder(this)
                .setTitle("Edit Official Remarks")
                .setView(inputRemarks)
                .setPositiveButton("Save", (dialog, which) -> {
                    String remarks = inputRemarks.getText() != null ? inputRemarks.getText().toString().trim() : "";
                    if (request.getDocumentId() != null) {
                        db.collection("ronda_request").document(request.getDocumentId())
                                .update("officialRemarks", remarks,
                                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                                        "updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                                                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "")
                                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Remarks updated.", Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(e -> Toast.makeText(this, "Failed to update remarks.", Toast.LENGTH_SHORT).show());
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDeclineDialog(RondaRequest request) {
        final EditText inputRemarks = new EditText(this);
        inputRemarks.setHint("Reason for declining");
        inputRemarks.setMinLines(2);

        new AlertDialog.Builder(this)
                .setTitle("Decline Ronda Request")
                .setMessage("Please state reason for declining request:")
                .setView(inputRemarks)
                .setPositiveButton("Decline", (dialog, which) -> {
                    String reason = inputRemarks.getText() != null ? inputRemarks.getText().toString().trim() : "";
                    if (reason.isEmpty()) reason = "Declined by Official";
                    executeDecline(request, reason);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void executeDecline(RondaRequest request, String reason) {
        if (request.getDocumentId() == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Rejected");
        updates.put("officialRemarks", reason);
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");

        db.collection("ronda_request").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    AuditLogHelper.write("reject", "ronda_request", request.getDocumentId());
                    Toast.makeText(this, "Request marked as Declined.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Failed to decline request.", Toast.LENGTH_SHORT).show());
    }

    private void executeComplete(RondaRequest request) {
        if (request.getDocumentId() == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Completed");
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");

        db.collection("ronda_request").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    AuditLogHelper.write("complete", "ronda_request", request.getDocumentId());
                    Toast.makeText(this, "Request marked as Completed.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Failed to complete request.", Toast.LENGTH_SHORT).show());
    }
}
