package com.example.iserveko;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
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

import com.bumptech.glide.Glide;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Official screen to review, filter, and update resident complaints and reports via Firestore.
 */
public class ComplaintsOfficialActivity extends AppCompatActivity {

    private static final String TAG = "ComplaintsOfficial";
    private static final String[] STATUS_OPTIONS = {"Pending", "Approved", "Rejected", "Completed"};

    private SwipeRefreshLayout refreshLayout;
    private RecyclerView recyclerView;
    private TextView emptyView;
    private ChipGroup chipGroupStatus;
    private ComplaintAdapter adapter;
    private String currentFilter = "All";

    private ListenerRegistration complaintsListener;
    private ListenerRegistration reportsListener;
    private final List<Complaint> complaintsList = new ArrayList<>();
    private final List<Complaint> reportsList = new ArrayList<>();

    private String officialFullName = "Barangay Official";
    private final ExecutorService evidenceExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_complaints_official);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.complaintsBack).setOnClickListener(v -> finish());

        refreshLayout = findViewById(R.id.complaintsRefresh);
        recyclerView = findViewById(R.id.recyclerComplaints);
        emptyView = findViewById(R.id.complaintsEmpty);
        chipGroupStatus = findViewById(R.id.chipGroupStatus);

        setupRecyclerView();
        String requestedStatus = getIntent().getStringExtra("STATUS_FILTER");
        if (requestedStatus != null && !requestedStatus.isEmpty()) currentFilter = requestedStatus;
        setupFilterChips();
        loadOfficialProfile();

        refreshLayout.setOnRefreshListener(this::startRealtimeListeners);
    }

    private void loadOfficialProfile() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            FirebaseFirestore.getInstance().collection("users").document(currentUser.getUid()).get()
                    .addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String name = doc.getString("fullName");
                            if (name != null && !name.trim().isEmpty()) {
                                officialFullName = name.trim();
                            } else {
                                officialFullName = SessionManager.getDisplayName(this, "Barangay Official");
                            }
                        }
                    });
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRealtimeListeners();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (complaintsListener != null) {
            complaintsListener.remove();
            complaintsListener = null;
        }
        if (reportsListener != null) {
            reportsListener.remove();
            reportsListener = null;
        }
    }

    private void setupRecyclerView() {
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ComplaintAdapter(true, this::showComplaintDetailDialog);
        recyclerView.setAdapter(adapter);
    }

    private void setupFilterChips() {
        chipGroupStatus.check(R.id.chipAll);
        chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipPending)) {
                currentFilter = "Pending";
            } else if (checkedIds.contains(R.id.chipInReview)) {
                currentFilter = "In Review";
            } else if (checkedIds.contains(R.id.chipResolved)) {
                currentFilter = "Resolved";
            } else if (checkedIds.contains(R.id.chipDismissed)) {
                currentFilter = "Rejected";
            } else {
                currentFilter = "All";
            }
            adapter.filterByStatus(currentFilter);
            emptyView.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        });
    }

    private void startRealtimeListeners() {
        if (isFinishing() || isDestroyed()) return;
        refreshLayout.setRefreshing(true);
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if (complaintsListener != null) complaintsListener.remove();
        if (reportsListener != null) reportsListener.remove();

        complaintsListener = db.collection("Complaints")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e(TAG, "Complaints listener error", error);
                        return;
                    }
                    complaintsList.clear();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Complaint c = doc.toObject(Complaint.class);
                            if (c != null) {
                                c.setReport(false);
                                complaintsList.add(c);
                            }
                        }
                    }
                    combineAndDisplay();
                });

        reportsListener = db.collection("Reports")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e(TAG, "Reports listener error", error);
                        return;
                    }
                    reportsList.clear();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            Complaint r = doc.toObject(Complaint.class);
                            if (r != null) {
                                r.setReport(true);
                                reportsList.add(r);
                            }
                        }
                    }
                    combineAndDisplay();
                });
    }

    private void combineAndDisplay() {
        if (isFinishing() || isDestroyed()) return;
        refreshLayout.setRefreshing(false);
        List<Complaint> combinedList = new ArrayList<>();
        combinedList.addAll(complaintsList);
        combinedList.addAll(reportsList);

        combinedList.sort((o1, o2) -> {
            Timestamp t1 = o1.getSubmittedAtTimestamp();
            Timestamp t2 = o2.getSubmittedAtTimestamp();
            if (t1 != null && t2 != null) {
                return t2.compareTo(t1);
            }
            return 0;
        });

        adapter.submitList(combinedList);
        adapter.filterByStatus(currentFilter);
        emptyView.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private void showComplaintDetailDialog(Complaint complaint) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_complaint_detail, null);

        TextView txtCategory = dialogView.findViewById(R.id.dialogCategory);
        TextView txtStatus = dialogView.findViewById(R.id.dialogStatusBadge);
        TextView txtSubject = dialogView.findViewById(R.id.dialogSubject);
        TextView txtResident = dialogView.findViewById(R.id.dialogResidentInfo);
        TextView txtSubmittedAt = dialogView.findViewById(R.id.dialogSubmittedAt);
        TextView txtLocation = dialogView.findViewById(R.id.dialogLocation);
        TextView txtDescription = dialogView.findViewById(R.id.dialogDescription);
        LinearLayout evidencePhotos = dialogView.findViewById(R.id.dialogEvidencePhotos);
        Spinner spinnerStatus = dialogView.findViewById(R.id.dialogSpinnerStatus);
        EditText inputRemarks = dialogView.findViewById(R.id.dialogInputRemarks);

        txtCategory.setText(complaint.getCategory());
        StatusColorUtil.applyBadge(txtStatus, complaint.getStatus());
        txtSubject.setText(complaint.getSubject());
        txtDescription.setText(complaint.getDescription());
        loadEvidencePhotos(complaint, evidencePhotos);

        String name = complaint.getResidentName();
        String email = complaint.getResidentEmail();
        txtResident.setText(name.isEmpty() ? "Resident: " + email : "Resident: " + name + " (" + email + ")");

        txtSubmittedAt.setText("Submitted: " + complaint.getSubmittedAt());

        String location = complaint.getLocation();
        if (location != null && !location.trim().isEmpty()) {
            txtLocation.setVisibility(View.VISIBLE);
            txtLocation.setText("📍 Location: " + location.trim());
        } else {
            txtLocation.setVisibility(View.GONE);
        }

        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, STATUS_OPTIONS);
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStatus.setAdapter(statusAdapter);

        int selectedIndex = 0;
        for (int i = 0; i < STATUS_OPTIONS.length; i++) {
            if (STATUS_OPTIONS[i].equalsIgnoreCase(complaint.getStatus())) {
                selectedIndex = i;
                break;
            }
        }
        spinnerStatus.setSelection(selectedIndex);

        inputRemarks.setText(complaint.getOfficialRemarks());

        new AlertDialog.Builder(this)
                .setTitle(R.string.complaints_update_title)
                .setView(dialogView)
                .setPositiveButton("Update", (dialog, which) -> {
                    String newStatus = spinnerStatus.getSelectedItem() != null
                            ? spinnerStatus.getSelectedItem().toString() : "Pending";
                    String newRemarks = inputRemarks.getText() != null
                            ? inputRemarks.getText().toString().trim() : "";
                    updateComplaintStatus(complaint, newStatus, newRemarks);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void loadEvidencePhotos(Complaint complaint, LinearLayout container) {
        if (!complaint.getPhotoUrls().isEmpty()) {
            for (String url : complaint.getPhotoUrls()) addRemotePhoto(container, url);
            return;
        }
        String collection = complaint.isReport() ? "Reports" : "Complaints";
        FirebaseFirestore.getInstance().collection(collection).document(complaint.getId())
                .collection("media").get().addOnSuccessListener(snapshot -> {
                    List<String> encoded = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String value = doc.getString("base64");
                        if (value != null) encoded.add(value);
                    }
                    evidenceExecutor.execute(() -> {
                        List<Bitmap> bitmaps = new ArrayList<>();
                        for (String value : encoded) {
                            Bitmap bitmap = ImageCompressUtil.decodeBase64ToBitmap(value);
                            if (bitmap != null) bitmaps.add(bitmap);
                        }
                        mainHandler.post(() -> {
                            for (Bitmap bitmap : bitmaps) {
                                ImageView image = new ImageView(this);
                                image.setLayoutParams(new LinearLayout.LayoutParams(120, 120));
                                image.setPadding(4, 4, 4, 4);
                                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                                image.setImageBitmap(bitmap);
                                image.setOnClickListener(v -> {
                                    ImageView preview = new ImageView(this);
                                    preview.setImageBitmap(bitmap);
                                    preview.setAdjustViewBounds(true);
                                    new AlertDialog.Builder(this).setView(preview)
                                            .setPositiveButton(R.string.cancel, null).show();
                                });
                                container.addView(image);
                            }
                        });
                    });
                });
    }



    private void addRemotePhoto(LinearLayout container, String url) {
        ImageView image = new ImageView(this);
        image.setLayoutParams(new LinearLayout.LayoutParams(120, 120));
        image.setPadding(4, 4, 4, 4);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Glide.with(this).load(url).placeholder(R.drawable.ic_profile).into(image);
        image.setOnClickListener(v -> {
            ImageView preview = new ImageView(this);
            preview.setAdjustViewBounds(true);
            Glide.with(this).load(url).into(preview);
            new AlertDialog.Builder(this).setView(preview).setPositiveButton(R.string.cancel, null).show();
        });
        container.addView(image);
    }

    private void updateComplaintStatus(Complaint complaint, String newStatus, String remarks) {
        String collectionName = complaint.isReport() ? "Reports" : "Complaints";
        String nowStr = new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(new Date());

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", newStatus);
        updates.put("officialRemarks", remarks);
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

        FirebaseFirestore.getInstance().collection(collectionName)
                .document(complaint.getId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    String action = "Approved".equals(newStatus) ? "approve"
                            : "Rejected".equals(newStatus) ? "reject" : "update";
                    AuditLogHelper.write(action, collectionName, complaint.getId());
                    Toast.makeText(ComplaintsOfficialActivity.this,
                            R.string.complaints_status_updated, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e(TAG, "Failed to update complaint status: " + e.getMessage(), e);
                    Toast.makeText(ComplaintsOfficialActivity.this,
                            R.string.complaints_status_update_error, Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    protected void onDestroy() {
        evidenceExecutor.shutdown();
        super.onDestroy();
    }
}
