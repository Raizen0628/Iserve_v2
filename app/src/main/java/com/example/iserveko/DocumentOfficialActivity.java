package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DocumentOfficialActivity extends AppCompatActivity {

    private static final String STATUS_ALL = "All";
    private static final String STATUS_PENDING = "Pending";
    private static final String STATUS_APPROVED = "Approved";
    private static final String STATUS_READY = "Ready";
    private static final String STATUS_DECLINED = "Rejected";

    private RecyclerView recyclerView;
    private DocumentAdapter adapter;
    private ChipGroup chipGroupDocStatus;

    private String currentSelectedStatus = STATUS_ALL;
    private ListenerRegistration listenerRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_document_official);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        chipGroupDocStatus = findViewById(R.id.chipGroupDocStatus);
        recyclerView = findViewById(R.id.recyclerViewDocumentRequests);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        setupChipFilter();
        setupBottomNavigation();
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

    // ---------------------------------------------------------------- UI setup

    private void setupChipFilter() {
        currentSelectedStatus = getIntent().getStringExtra("STATUS_FILTER");
        if (currentSelectedStatus == null || currentSelectedStatus.isEmpty()) currentSelectedStatus = STATUS_ALL;
        chipGroupDocStatus.check(STATUS_PENDING.equals(currentSelectedStatus) ? R.id.chipPending : R.id.chipAll);
        chipGroupDocStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            currentSelectedStatus = statusFromChips(checkedIds);
            if (adapter != null) {
                adapter.filterByStatus(currentSelectedStatus);
            }
        });
    }

    private String statusFromChips(List<Integer> checkedIds) {
        if (checkedIds.contains(R.id.chipPending)) return STATUS_PENDING;
        if (checkedIds.contains(R.id.chipApproved)) return STATUS_APPROVED;
        if (checkedIds.contains(R.id.chipReadyForPickup)) return STATUS_READY;
        if (checkedIds.contains(R.id.chipDeclined)) return STATUS_DECLINED;
        return STATUS_ALL;
    }

    private void setupBottomNavigation() {
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_services);

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            Class<?> targetClass = null;
            if (itemId == R.id.nav_home) {
                targetClass = OfficialDashboardActivity.class;
            } else if (itemId == R.id.nav_announcements) {
                targetClass = AnnouncementOfficialActivity.class;
            } else if (itemId == R.id.nav_services) {
                targetClass = Service.class;
            } else if (itemId == R.id.nav_notifications) {
                targetClass = NotificationsActivity.class;
            } else if (itemId == R.id.nav_profile) {
                targetClass = profile.class;
            }

            if (targetClass != null) {
                Intent intent = new Intent(this, targetClass);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                intent.putExtra("IS_OFFICIAL", true);
                if (getIntent().hasExtra("EMAIL")) intent.putExtra("EMAIL", getIntent().getStringExtra("EMAIL"));
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }

    // ------------------------------------------------------------ Data loading

    private void startRealtimeListener() {
        listenerRegistration = FirestoreHelper.addRealtimeListener("document_requests",
                snapshot -> {
                    if (isFinishing() || isDestroyed()) return;
                    List<DocumentRequest> list = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : snapshot) {
                        DocumentRequest req = doc.toObject(DocumentRequest.class);
                        req.setDocumentId(doc.getId());
                        list.add(req);
                    }
                    bindAdapter(list);
                },
                e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Failed to load document requests", e);
                    Toast.makeText(this, "Failed to load document requests.", Toast.LENGTH_SHORT).show();
                });
    }

    private void bindAdapter(List<DocumentRequest> list) {
        adapter = new DocumentAdapter(list, true, new DocumentAdapter.OnDocumentActionListener() {
            @Override
            public void onApprove(DocumentRequest request) {
                handleApproveRequest(request);
            }

            @Override
            public void onDecline(DocumentRequest request) {
                handleDeclineRequest(request);
            }

            @Override
            public void onReadyForPickup(DocumentRequest request) {
                handleReadyForPickupRequest(request);
            }

            @Override
            public void onDelete(DocumentRequest request) {
                handleDeleteRequest(request);
            }
        });
        recyclerView.setAdapter(adapter);
        adapter.filterByStatus(currentSelectedStatus);
    }

    // ----------------------------------------------------------------- Actions

    private void handleApproveRequest(DocumentRequest request) {
        new AlertDialog.Builder(this)
                .setTitle("Approve Document Request")
                .setMessage("Approve " + request.getDocumentType() + " for " + request.getFullName() + "?")
                .setPositiveButton("Approve", (dialog, which) ->
                        applyStatus(request.getDocumentId(), STATUS_APPROVED, "Approved by Official"))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void handleDeclineRequest(DocumentRequest request) {
        final EditText inputRemarks = new EditText(this);
        inputRemarks.setHint("Reason for declining (optional)");
        inputRemarks.setMinLines(2);

        new AlertDialog.Builder(this)
                .setTitle("Decline Document Request")
                .setMessage("Decline " + request.getDocumentType() + " for " + request.getFullName() + "?")
                .setView(wrapWithPadding(inputRemarks))
                .setPositiveButton("Decline", (dialog, which) -> {
                    String remarks = inputRemarks.getText().toString().trim();
                    if (remarks.isEmpty()) remarks = "Declined by Official";
                    applyStatus(request.getDocumentId(), STATUS_DECLINED, remarks);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void handleReadyForPickupRequest(DocumentRequest request) {
        final EditText inputInstructions = new EditText(this);
        inputInstructions.setText("Ready for pickup at Barangay Hall during office hours.");
        inputInstructions.setMinLines(2);

        new AlertDialog.Builder(this)
                .setTitle("Mark as Ready for Pickup")
                .setMessage("Set " + request.getDocumentType() + " for " + request.getFullName() + " as Ready for Pickup?")
                .setView(wrapWithPadding(inputInstructions))
                .setPositiveButton("Set Ready for Pickup", (dialog, which) -> {
                    String remarks = inputInstructions.getText().toString().trim();
                    if (remarks.isEmpty()) remarks = "Ready for pickup at Barangay Hall";
                    applyStatus(request.getDocumentId(), STATUS_READY, remarks);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void handleDeleteRequest(DocumentRequest request) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Document Request")
                .setMessage("Are you sure you want to delete the document request (" + request.getDocumentType() + ") for " + request.getFullName() + "?")
                .setPositiveButton("Delete", (dialog, which) -> deleteDocumentRequest(request.getDocumentId()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteDocumentRequest(String documentId) {
        FirestoreHelper.deleteDocument("document_requests", documentId,
                v -> {
                    AuditLogHelper.write("delete", "document_requests", documentId);
                    Toast.makeText(this, "Document request deleted!", Toast.LENGTH_SHORT).show();
                },
                e -> {
                    Log.e("Firestore", "Failed to delete document request", e);
                    Toast.makeText(this, "Could not delete document request.", Toast.LENGTH_SHORT).show();
                });
    }

    private void applyStatus(String documentId, String status, String remarks) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", status);
        updates.put("officialRemarks", remarks);
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");

        FirestoreHelper.updateDocument("document_requests", documentId, updates,
                v -> {
                    String action = "Approved".equals(status) ? "approve"
                            : "Rejected".equals(status) ? "reject" : "update";
                    AuditLogHelper.write(action, "document_requests", documentId);
                    Toast.makeText(this, "Status updated to " + status + "!", Toast.LENGTH_SHORT).show();
                },
                e -> {
                    Log.e("Firestore", "Failed to update document request status", e);
                    Toast.makeText(this, "Could not update the request status.", Toast.LENGTH_SHORT).show();
                });
    }

    // ----------------------------------------------------------------- Helpers

    private FrameLayout wrapWithPadding(EditText editText) {
        int pad = dpToPx(20);
        FrameLayout container = new FrameLayout(this);
        container.setPadding(pad, dpToPx(8), pad, 0);
        container.addView(editText, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        return container;
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
