package com.example.iserveko;

import android.Manifest;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.LayoutInflater;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.bumptech.glide.Glide;
import com.example.iserveko.utils.ImageUtils;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Resident entry screen for submitting complaints and reports,
 * and reviewing previous submissions via Firestore.
 */
public class ComplaintsReportActivity extends AppCompatActivity {

    private static final String TAG = "ComplaintsReport";

    private static final String[] TYPES = {"Report", "Complaint"};

    private static final String[] REPORT_CATEGORIES = {
            "Accident / Vehicular Incident",
            "Crime / Theft / Suspicious Activity",
            "Fire / Electrical Hazard",
            "Flooding / Natural Disaster",
            "Road Obstruction / Fallen Tree",
            "Medical Emergency",
            "Lost & Found",
            "Other"
    };

    private static final String[] COMPLAINT_CATEGORIES = {
            "Complaint (General / formal neighbor or community dispute)",
            "Noise & Disturbance (loud music, karaoke past curfew, rowdy behavior, parties)",
            "Stray & Pet Issues (unleashed/stray dogs or livestock, animal nuisance, pet waste)",
            "Waste & Sanitation (illegal dumping, uncollected garbage, clogged canals/drainage, stagnant water)",
            "Public Safety & Order (suspicious activity, street fights, curfew violations, illegal vendors/obstructions)",
            "Infrastructure & Streetlights (broken streetlights, damaged roads/sidewalks, fallen branches, drainage damage)",
            "Neighbor / Property Dispute (boundary issues, encroaching structures, parking disputes, property damage)",
            "Barangay Service / Official Concern (feedback about barangay operations, facilities, or personnel)",
            "Other"
    };

    private String residentEmail = "";
    private String residentUid = "";
    private String residentName = "Resident";
    private String residentPhone = "";
    private String residentAddress = "";

    private Spinner spinnerType, spinnerCategory;
    private TextInputLayout layoutOtherCategory;
    private TextInputEditText inputOtherCategory, inputSubject, inputDescription, inputLocation;
    private Button btnSubmit, btnAddEvidence;
    private ProgressBar evidenceUploadProgress;
    private LinearLayout evidencePhotosContainer;
    private final List<Uri> evidenceUris = new ArrayList<>();
    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<Uri> cameraLauncher;
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private Uri pendingCameraUri;
    private final ExecutorService evidenceExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private SwipeRefreshLayout refreshLayout;
    private TextView emptyView;
    private RecyclerView recyclerView;
    private ComplaintAdapter adapter;

    private ListenerRegistration complaintsListener;
    private ListenerRegistration reportsListener;
    private final List<Complaint> complaintsList = new ArrayList<>();
    private final List<Complaint> reportsList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_complaints_reports);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
            residentEmail = currentUser.getEmail();
        }

        if (getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null) {
            residentEmail = getIntent().getStringExtra("EMAIL");
        }
        if (residentEmail == null || residentEmail.trim().isEmpty()) {
            residentEmail = SessionManager.getEmail(this, currentUser != null ? currentUser.getEmail() : "resident@iserveko.com");
        }

        findViewById(R.id.complaintsBack).setOnClickListener(v -> finish());

        spinnerType = findViewById(R.id.spinnerSubmissionType);
        spinnerCategory = findViewById(R.id.spinnerComplaintCategory);
        layoutOtherCategory = findViewById(R.id.layoutOtherCategory);
        inputOtherCategory = findViewById(R.id.inputOtherCategory);
        inputSubject = findViewById(R.id.inputComplaintSubject);
        inputDescription = findViewById(R.id.inputComplaintDescription);
        inputLocation = findViewById(R.id.inputComplaintLocation);
        btnSubmit = findViewById(R.id.btnSubmitComplaint);
        btnAddEvidence = findViewById(R.id.btnAddEvidence);
        evidencePhotosContainer = findViewById(R.id.evidencePhotosContainer);
        evidenceUploadProgress = findViewById(R.id.evidenceUploadProgress);
        setupEvidencePicker();
        refreshLayout = findViewById(R.id.complaintsRefresh);
        emptyView = findViewById(R.id.complaintsEmpty);
        recyclerView = findViewById(R.id.recyclerMyComplaints);

        setupSpinners();
        setupRecyclerView();
        loadUserProfile();

        btnSubmit.setOnClickListener(v -> submitComplaint());
        refreshLayout.setOnRefreshListener(this::startRealtimeListeners);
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

    private void loadUserProfile() {
        if (residentUid.isEmpty()) return;
        UserProfileRepository.fetchResidentProfileForRequest(residentUid, data -> {
            if (isFinishing() || isDestroyed()) return;
            String name = UserProfileRepository.getString(data, "fullName");
            if (!name.isEmpty()) residentName = name;
            String email = UserProfileRepository.getString(data, "email");
            if (!email.isEmpty()) residentEmail = email;
            residentPhone = UserProfileRepository.getString(data, "mobileNumber");
            residentAddress = UserProfileRepository.getString(data, "address");
        });
    }

    private void setupSpinners() {
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, TYPES);
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(typeAdapter);

        spinnerType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateCategorySpinner(position == 0); // 0 = Report, 1 = Complaint
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                updateCategorySpinner(true);
            }
        });

        updateCategorySpinner(true);
    }

    private void updateCategorySpinner(boolean isReport) {
        String[] categories = isReport ? REPORT_CATEGORIES : COMPLAINT_CATEGORIES;
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, categories);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCategory.setAdapter(categoryAdapter);

        spinnerCategory.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = categories[position];
                if (selected.startsWith("Other")) {
                    layoutOtherCategory.setVisibility(View.VISIBLE);
                } else {
                    layoutOtherCategory.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                layoutOtherCategory.setVisibility(View.GONE);
            }
        });
    }

    private void setupRecyclerView() {
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ComplaintAdapter(false, this::showComplaintDetailDialog);
        recyclerView.setAdapter(adapter);
    }

    private void setupEvidencePicker() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted && pendingCameraUri != null) cameraLauncher.launch(pendingCameraUri);
                    else pendingCameraUri = null;
                });
        galleryLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) addEvidenceUri(uri);
        });
        cameraLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (success && pendingCameraUri != null) addEvidenceUri(pendingCameraUri);
            else if (pendingCameraUri != null) getContentResolver().delete(pendingCameraUri, null, null);
            pendingCameraUri = null;
        });
        btnAddEvidence.setOnClickListener(v -> {
            if (evidenceUris.size() >= 3) {
                Toast.makeText(this, "Maximum 3 photos allowed.", Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setItems(new String[]{"Camera", "Gallery"}, (dialog, which) -> {
                        if (which == 0) {
                            try {
                                File photoFile = File.createTempFile("complaint_evidence_", ".jpg", getCacheDir());
                                pendingCameraUri = FileProvider.getUriForFile(this,
                                        getPackageName() + ".fileprovider", photoFile);
                                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                                        == PackageManager.PERMISSION_GRANTED) {
                                    cameraLauncher.launch(pendingCameraUri);
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                                }
                            } catch (IOException e) {
                                Toast.makeText(this, "Unable to open camera.", Toast.LENGTH_SHORT).show();
                            }
                        } else {
                            galleryLauncher.launch("image/*");
                        }
                    }).show();
        });
    }

    private void addEvidenceUri(Uri uri) {
        if (evidenceUris.size() >= 3) {
            Toast.makeText(this, "Maximum 3 photos allowed.", Toast.LENGTH_SHORT).show();
            return;
        }
        evidenceUris.add(uri);
        renderEvidencePhotos();
    }

    private void renderEvidencePhotos() {
        evidencePhotosContainer.removeAllViews();
        for (int i = 0; i < evidenceUris.size(); i++) {
            final Uri uri = evidenceUris.get(i);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(4, 4, 4, 4);
            ImageView image = new ImageView(this);
            image.setLayoutParams(new LinearLayout.LayoutParams(96, 96));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setTag(uri);
            evidenceExecutor.execute(() -> {
                try {
                    Bitmap preview = ImageUtils.decodeUpright(this, uri, 512);
                    mainHandler.post(() -> {
                        if (!isFinishing() && !isDestroyed() && uri.equals(image.getTag()) && preview != null) {
                            image.setImageBitmap(preview);
                        }
                    });
                } catch (IOException e) {
                    Log.w(TAG, "Failed to decode evidence thumbnail", e);
                }
            });
            image.setOnClickListener(v -> showEvidencePreview(uri));
            Button remove = new Button(this);
            remove.setText("×");
            remove.setMinHeight(0);
            remove.setOnClickListener(v -> {
                evidenceUris.remove(uri);
                renderEvidencePhotos();
            });
            item.addView(image);
            item.addView(remove, new LinearLayout.LayoutParams(96, 40));
            evidencePhotosContainer.addView(item);
        }
    }

    private void showEvidencePreview(Uri uri) {
        ImageView image = new ImageView(this);
        image.setAdjustViewBounds(true);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(image)
                .setPositiveButton("Close", null)
                .create();
        dialog.show();
        evidenceExecutor.execute(() -> {
            try {
                Bitmap preview = ImageUtils.decodeUpright(this, uri, ImageUtils.EVIDENCE_MAX_DIM);
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed() && dialog.isShowing() && preview != null) {
                        image.setImageBitmap(preview);
                    }
                });
            } catch (IOException e) {
                Log.w(TAG, "Failed to decode full evidence preview", e);
            }
        });
    }

    private void submitComplaint() {
        String selectedType = spinnerType.getSelectedItem() != null
                ? spinnerType.getSelectedItem().toString() : "Report";
        boolean isReport = "Report".equalsIgnoreCase(selectedType);

        String selectedCategory = spinnerCategory.getSelectedItem() != null
                ? spinnerCategory.getSelectedItem().toString() : "Other";
        String finalCategory = selectedCategory;

        if (selectedCategory.startsWith("Other")) {
            String customCat = inputOtherCategory.getText() != null ? inputOtherCategory.getText().toString().trim() : "";
            if (customCat.isEmpty()) {
                inputOtherCategory.setError("Please specify category");
                inputOtherCategory.requestFocus();
                return;
            }
            finalCategory = customCat;
        }

        String subject = inputSubject.getText() != null ? inputSubject.getText().toString().trim() : "";
        String description = inputDescription.getText() != null ? inputDescription.getText().toString().trim() : "";
        String location = inputLocation.getText() != null ? inputLocation.getText().toString().trim() : "";

        if (subject.isEmpty() || subject.length() > 200) {
            Toast.makeText(this, R.string.complaints_validation_subject, Toast.LENGTH_SHORT).show();
            inputSubject.requestFocus();
            return;
        }

        if (description.isEmpty()) {
            Toast.makeText(this, R.string.complaints_validation_desc, Toast.LENGTH_SHORT).show();
            inputDescription.requestFocus();
            return;
        }

        setSubmitting(true);
        String collectionName = isReport ? "Reports" : "Complaints";

        Map<String, Object> data = new HashMap<>();
        data.put("Category", finalCategory);
        data.put("Subject", subject);
        data.put("Description", description);
        data.put("Location", location);
        data.put("status", "Pending");
        data.put("uid", residentUid);
        data.put("residentEmail", residentEmail);
        data.put("residentName", residentName);
        data.put("residentPhone", residentPhone);
        data.put("mobileNumber", residentPhone);
        data.put("residentAddress", residentAddress);
        data.put("address", residentAddress);
        data.put("officialRemarks", "");
        data.put("updatedBy", residentUid);
        data.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        data.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

        uploadEvidencePhotos(collectionName, evidenceUris, urls -> {
            data.put("photoUrls", urls);
            FirebaseFirestore.getInstance().collection(collectionName).add(data)
                    .addOnSuccessListener(documentReference -> {
                        if (isFinishing() || isDestroyed()) return;
                        setSubmitting(false);
                        Toast.makeText(ComplaintsReportActivity.this,
                                R.string.complaints_submit_success, Toast.LENGTH_SHORT).show();
                        inputSubject.setText("");
                        inputDescription.setText("");
                        inputLocation.setText("");
                        inputOtherCategory.setText("");
                        evidenceUris.clear();
                        renderEvidencePhotos();
                        spinnerType.setSelection(0);
                        startRealtimeListeners();
                    })
                    .addOnFailureListener(e -> {
                        if (isFinishing() || isDestroyed()) return;
                        setSubmitting(false);
                        Log.e(TAG, "Failed to submit complaint", e);
                        Toast.makeText(ComplaintsReportActivity.this,
                                R.string.complaints_submit_error, Toast.LENGTH_SHORT).show();
                    });
        }, message -> {
            setSubmitting(false);
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    private void showComplaintDetailDialog(Complaint complaint) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_complaint_detail, null);
        TextView category = dialogView.findViewById(R.id.dialogCategory);
        TextView status = dialogView.findViewById(R.id.dialogStatusBadge);
        TextView subject = dialogView.findViewById(R.id.dialogSubject);
        TextView resident = dialogView.findViewById(R.id.dialogResidentInfo);
        TextView submitted = dialogView.findViewById(R.id.dialogSubmittedAt);
        TextView location = dialogView.findViewById(R.id.dialogLocation);
        TextView description = dialogView.findViewById(R.id.dialogDescription);
        LinearLayout photos = dialogView.findViewById(R.id.dialogEvidencePhotos);
        category.setText(complaint.getCategory());
        StatusColorUtil.applyBadge(status, complaint.getStatus());
        subject.setText(complaint.getSubject());
        resident.setText("Submitted by you");
        submitted.setText("Submitted: " + complaint.getSubmittedAt());
        location.setText("📍 Location: " + complaint.getLocation());
        location.setVisibility(complaint.getLocation().isEmpty() ? View.GONE : View.VISIBLE);
        description.setText(complaint.getDescription());
        dialogView.findViewById(R.id.dialogSpinnerStatus).setVisibility(View.GONE);
        dialogView.findViewById(R.id.dialogInputRemarks).setVisibility(View.GONE);
        loadEvidencePhotos(complaint, photos);
        new AlertDialog.Builder(this).setTitle(R.string.complaints_update_title)
                .setView(dialogView).setPositiveButton(R.string.cancel, null).show();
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

    private interface PhotoUploadCallback { void onSuccess(List<String> urls); }
    private interface PhotoFailureCallback { void onFailure(String message); }

    private void uploadEvidencePhotos(String collectionName, List<Uri> photos,
                                      PhotoUploadCallback success, PhotoFailureCallback failure) {
        if (photos == null || photos.isEmpty()) { success.onSuccess(new ArrayList<>()); return; }
        String bucket = "Reports".equals(collectionName) ? "Report" : "Complaint";
        List<String> urls = new ArrayList<>();
        uploadNextPhoto(bucket, new ArrayList<>(photos), 0, urls, success, failure);
    }

    private void uploadNextPhoto(String bucket, List<Uri> photos, int index, List<String> urls,
                                 PhotoUploadCallback success, PhotoFailureCallback failure) {
        if (index >= photos.size()) { success.onSuccess(urls); return; }
        String path = residentUid + "/" + System.currentTimeMillis() + "_" + index + ".jpg";
        SupabaseStorage.uploadImage(this, photos.get(index), bucket, path, new SupabaseStorage.Callback() {
            @Override public void onSuccess(String publicUrl) {
                urls.add(publicUrl);
                uploadNextPhoto(bucket, photos, index + 1, urls, success, failure);
            }
            @Override public void onFailure(String message, Exception cause) { failure.onFailure(message); }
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

    private void startRealtimeListeners() {
        if (isFinishing() || isDestroyed()) return;
        if (residentUid.isEmpty()) {
            complaintsList.clear();
            reportsList.clear();
            combineAndDisplay();
            return;
        }
        refreshLayout.setRefreshing(true);
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if (complaintsListener != null) complaintsListener.remove();
        if (reportsListener != null) reportsListener.remove();

        Query complaintsQuery = db.collection("Complaints");
        if (!residentUid.isEmpty()) complaintsQuery = complaintsQuery.whereEqualTo("uid", residentUid);
        else complaintsQuery = complaintsQuery.whereEqualTo("uid", residentUid);

        complaintsListener = complaintsQuery.addSnapshotListener((snapshot, error) -> {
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

        Query reportsQuery = db.collection("Reports");
        if (!residentUid.isEmpty()) reportsQuery = reportsQuery.whereEqualTo("uid", residentUid);
        else reportsQuery = reportsQuery.whereEqualTo("uid", residentUid);

        reportsListener = reportsQuery.addSnapshotListener((snapshot, error) -> {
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
        emptyView.setVisibility(combinedList.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void setSubmitting(boolean submitting) {
        btnSubmit.setEnabled(!submitting);
        btnAddEvidence.setEnabled(!submitting);
        if (evidenceUploadProgress != null) {
            evidenceUploadProgress.setVisibility(submitting ? View.VISIBLE : View.GONE);
        }
        btnSubmit.setText(submitting ? R.string.complaints_submitting : R.string.complaints_submit);
    }

    @Override
    protected void onDestroy() {
        evidenceExecutor.shutdown();
        super.onDestroy();
    }
}
