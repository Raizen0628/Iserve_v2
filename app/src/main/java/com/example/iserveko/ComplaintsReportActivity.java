package com.example.iserveko;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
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
import java.util.Map;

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
    private Button btnSubmit;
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
        if (!residentUid.isEmpty()) {
            FirebaseFirestore.getInstance().collection("users").document(residentUid).get()
                    .addOnSuccessListener(doc -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (doc.exists()) {
                            String name = doc.getString("fullName");
                            if (name == null || name.isEmpty()) name = doc.getString("first_name");
                            if (name != null && !name.isEmpty()) residentName = name;

                            String email = doc.getString("email");
                            if (email != null && !email.isEmpty()) residentEmail = email;

                            String phone = doc.getString("phone");
                            if (phone == null || phone.isEmpty()) phone = doc.getString("mobile");
                            residentPhone = phone != null ? phone : "";

                            String address = doc.getString("address");
                            if (address == null || address.isEmpty()) address = doc.getString("Address");
                            residentAddress = address != null ? address : "";
                        }
                    });
        }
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
        adapter = new ComplaintAdapter(false, null);
        recyclerView.setAdapter(adapter);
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
        data.put("Status", "Pending");
        data.put("ResidentEmail", residentEmail);
        data.put("ResidentUid", residentUid);
        data.put("ResidentName", residentName);
        data.put("ResidentPhone", residentPhone);
        data.put("ResidentAddress", residentAddress);
        data.put("OfficialRemarks", "");
        data.put("decidedAt", "");
        data.put("decidedBy", "");
        data.put("SubmittedAt", Timestamp.now());

        FirebaseFirestore.getInstance().collection(collectionName)
                .add(data)
                .addOnSuccessListener(documentReference -> {
                    if (isFinishing() || isDestroyed()) return;
                    setSubmitting(false);
                    Toast.makeText(ComplaintsReportActivity.this,
                            R.string.complaints_submit_success, Toast.LENGTH_SHORT).show();
                    inputSubject.setText("");
                    inputDescription.setText("");
                    inputLocation.setText("");
                    inputOtherCategory.setText("");
                    spinnerType.setSelection(0);
                    startRealtimeListeners();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    setSubmitting(false);
                    Log.e(TAG, "Failed to submit complaint: " + e.getMessage(), e);
                    Toast.makeText(ComplaintsReportActivity.this,
                            R.string.complaints_submit_error, Toast.LENGTH_SHORT).show();
                });
    }

    private void startRealtimeListeners() {
        if (isFinishing() || isDestroyed()) return;
        refreshLayout.setRefreshing(true);
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if (complaintsListener != null) complaintsListener.remove();
        if (reportsListener != null) reportsListener.remove();

        Query complaintsQuery = db.collection("Complaints");
        if (!residentUid.isEmpty()) complaintsQuery = complaintsQuery.whereEqualTo("ResidentUid", residentUid);
        else complaintsQuery = complaintsQuery.whereEqualTo("ResidentEmail", residentEmail);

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
        if (!residentUid.isEmpty()) reportsQuery = reportsQuery.whereEqualTo("ResidentUid", residentUid);
        else reportsQuery = reportsQuery.whereEqualTo("ResidentEmail", residentEmail);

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
        btnSubmit.setText(submitting ? R.string.complaints_submitting : R.string.complaints_submit);
    }
}
