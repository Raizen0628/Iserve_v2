package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DocumentRequestActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    private Spinner spinnerDocumentType, spinnerClearanceCivilStatus;
    private TextView txtOfficialRequirements;

    private EditText inputFullName, inputEmail, inputAddress, inputContactNumber, inputPurpose;
    private ProgressBar progressBar;

    // Dynamic Specific Field Layouts
    private LinearLayout layoutClearanceFields, layoutResidencyFields, layoutIndigencyFields,
            layoutBusinessFields, layoutGoodMoralFields, layoutFirstTimeJobSeekerFields;

    // Specific Field Views
    private EditText inputClearanceYearsResidency;
    private EditText inputResidencyYears, inputResidencyHouseholdHead;
    private EditText inputIndigencyIncome, inputIndigencyDependents, inputIndigencyReason;
    private EditText inputBusinessName, inputBusinessType, inputBusinessAddress;
    private EditText inputGoodMoralYears, inputGoodMoralReference;
    private EditText inputJobSeekerEducation;
    private CheckBox chkFirstTimeUndertaking;

    private String residentEmail = "";
    private String residentUid = "";

    private RecyclerView recyclerViewMyDocRequests;
    private DocumentAdapter adapter;

    private static final String[] DOCUMENT_TYPES = {
            "Barangay Clearance",
            "Certificate of Residency",
            "Certificate of Indigency",
            "Barangay Business Clearance",
            "Certificate of Good Moral Character",
            "First-Time Job Seeker Certification"
    };

    private static final String[] CIVIL_STATUSES = {
            "Single", "Married", "Widowed", "Separated", "Annulled"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_document_request);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
        }

        if (getIntent().hasExtra("EMAIL")) {
            residentEmail = getIntent().getStringExtra("EMAIL");
        } else {
            residentEmail = SessionManager.getEmail(this, currentUser != null ? currentUser.getEmail() : "");
        }

        initViews();
        setupSpinner();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnSubmitDocumentRequest).setOnClickListener(v -> submitRequest());

        loadUserProfile();
        loadMyDocumentRequests();
    }

    private void initViews() {
        spinnerDocumentType = findViewById(R.id.spinnerDocumentType);
        spinnerClearanceCivilStatus = findViewById(R.id.spinnerClearanceCivilStatus);
        txtOfficialRequirements = findViewById(R.id.txtOfficialRequirements);

        inputFullName = findViewById(R.id.inputFullName);
        inputEmail = findViewById(R.id.inputEmail);
        inputAddress = findViewById(R.id.inputAddress);
        inputContactNumber = findViewById(R.id.inputContactNumber);
        inputPurpose = findViewById(R.id.inputPurpose);
        progressBar = findViewById(R.id.progressBar);

        recyclerViewMyDocRequests = findViewById(R.id.recyclerViewMyDocRequests);
        if (recyclerViewMyDocRequests != null) {
            recyclerViewMyDocRequests.setLayoutManager(new LinearLayoutManager(this));
        }

        layoutClearanceFields = findViewById(R.id.layoutClearanceFields);
        layoutResidencyFields = findViewById(R.id.layoutResidencyFields);
        layoutIndigencyFields = findViewById(R.id.layoutIndigencyFields);
        layoutBusinessFields = findViewById(R.id.layoutBusinessFields);
        layoutGoodMoralFields = findViewById(R.id.layoutGoodMoralFields);
        layoutFirstTimeJobSeekerFields = findViewById(R.id.layoutFirstTimeJobSeekerFields);

        inputClearanceYearsResidency = findViewById(R.id.inputClearanceYearsResidency);

        inputResidencyYears = findViewById(R.id.inputResidencyYears);
        inputResidencyHouseholdHead = findViewById(R.id.inputResidencyHouseholdHead);

        inputIndigencyIncome = findViewById(R.id.inputIndigencyIncome);
        inputIndigencyDependents = findViewById(R.id.inputIndigencyDependents);
        inputIndigencyReason = findViewById(R.id.inputIndigencyReason);

        inputBusinessName = findViewById(R.id.inputBusinessName);
        inputBusinessType = findViewById(R.id.inputBusinessType);
        inputBusinessAddress = findViewById(R.id.inputBusinessAddress);

        inputGoodMoralYears = findViewById(R.id.inputGoodMoralYears);
        inputGoodMoralReference = findViewById(R.id.inputGoodMoralReference);

        inputJobSeekerEducation = findViewById(R.id.inputJobSeekerEducation);
        chkFirstTimeUndertaking = findViewById(R.id.chkFirstTimeUndertaking);
    }

    private void setupSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, DOCUMENT_TYPES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDocumentType.setAdapter(adapter);

        ArrayAdapter<String> civilAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, CIVIL_STATUSES);
        civilAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spinnerClearanceCivilStatus != null) {
            spinnerClearanceCivilStatus.setAdapter(civilAdapter);
        }

        if (getIntent().hasExtra("DOC_TYPE")) {
            String preSelectedType = getIntent().getStringExtra("DOC_TYPE");
            for (int i = 0; i < DOCUMENT_TYPES.length; i++) {
                if (DOCUMENT_TYPES[i].equalsIgnoreCase(preSelectedType)) {
                    spinnerDocumentType.setSelection(i);
                    break;
                }
            }
        }

        spinnerDocumentType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateFormForDocumentType(DOCUMENT_TYPES[position]);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void updateFormForDocumentType(String docType) {
        layoutClearanceFields.setVisibility(View.GONE);
        layoutResidencyFields.setVisibility(View.GONE);
        layoutIndigencyFields.setVisibility(View.GONE);
        layoutBusinessFields.setVisibility(View.GONE);
        layoutGoodMoralFields.setVisibility(View.GONE);
        layoutFirstTimeJobSeekerFields.setVisibility(View.GONE);

        switch (docType) {
            case "Barangay Clearance":
                layoutClearanceFields.setVisibility(View.VISIBLE);
                txtOfficialRequirements.setText("1. Valid Government-Issued ID\n2. Proof of Barangay Residency / Purok Clearance\n3. Cedula (Community Tax Certificate)\n4. Processing Fee: PHP 50.00");
                break;
            case "Certificate of Residency":
                layoutResidencyFields.setVisibility(View.VISIBLE);
                txtOfficialRequirements.setText("1. Valid Government ID / Student ID\n2. Barangay Records Verification\n3. Processing Fee: FREE");
                break;
            case "Certificate of Indigency":
                layoutIndigencyFields.setVisibility(View.VISIBLE);
                txtOfficialRequirements.setText("1. Valid Government ID / Student ID\n2. DSWD / Case Study Recommendation (if applicable)\n3. Barangay Verification\n4. Processing Fee: FREE");
                break;
            case "Barangay Business Clearance":
                layoutBusinessFields.setVisibility(View.VISIBLE);
                txtOfficialRequirements.setText("1. DTI / SEC Registration Certificate\n2. Tax Declaration or Lease Contract for Location\n3. Barangay Inspection Approval\n4. Processing Fee: PHP 150.00");
                break;
            case "Certificate of Good Moral Character":
                layoutGoodMoralFields.setVisibility(View.VISIBLE);
                txtOfficialRequirements.setText("1. Valid Government ID\n2. Barangay Police / Tanod Record Clearance\n3. Minimum 6 Months Residency\n4. Processing Fee: PHP 30.00");
                break;
            case "First-Time Job Seeker Certification":
                layoutFirstTimeJobSeekerFields.setVisibility(View.VISIBLE);
                txtOfficialRequirements.setText("1. Valid ID / Birth Certificate\n2. School Diploma or Transcript of Records\n3. Signed Undertaking under RA 11261\n4. Processing Fee: FREE (RA 11261 First-Time Job Seekers Act)");
                break;
        }
    }

    private void loadUserProfile() {
        if (residentUid.isEmpty()) {
            inputEmail.setText(residentEmail);
            inputFullName.setText(SessionManager.getDisplayName(this, ""));
            inputAddress.setText(SessionManager.getAddress(this, ""));
            inputContactNumber.setText(SessionManager.getMobile(this, ""));
            return;
        }

        db.collection("users").document(residentUid).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String name = doc.getString("fullName");
                        if (name == null || name.isEmpty()) {
                            name = SessionManager.getDisplayName(this, "");
                        }
                        String email = doc.getString("email");
                        if (email == null || email.isEmpty()) email = residentEmail;
                        String address = doc.getString("address");
                        if (address == null || address.isEmpty()) address = SessionManager.getAddress(this, "");
                        String phone = doc.getString("phone");
                        if (phone == null || phone.isEmpty()) phone = SessionManager.getMobile(this, "");

                        inputFullName.setText(name);
                        inputEmail.setText(email);
                        inputAddress.setText(address);
                        inputContactNumber.setText(phone);
                    } else {
                        inputEmail.setText(residentEmail);
                        inputFullName.setText(SessionManager.getDisplayName(this, ""));
                        inputAddress.setText(SessionManager.getAddress(this, ""));
                        inputContactNumber.setText(SessionManager.getMobile(this, ""));
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("Firestore", "Failed to load user profile", e);
                    inputEmail.setText(residentEmail);
                });
    }

    private void submitRequest() {
        String docType = spinnerDocumentType.getSelectedItem().toString();
        String fullName = inputFullName.getText().toString().trim();
        String email = inputEmail.getText().toString().trim();
        String address = inputAddress.getText().toString().trim();
        String contact = inputContactNumber.getText().toString().trim();
        String purpose = inputPurpose.getText().toString().trim();

        if (fullName.isEmpty() || email.isEmpty() || address.isEmpty() || contact.isEmpty() || purpose.isEmpty()) {
            Toast.makeText(this, "Please fill in all common required fields.", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder specificBuilder = new StringBuilder();
        String civilStatus = "";

        switch (docType) {
            case "Barangay Clearance":
                civilStatus = spinnerClearanceCivilStatus.getSelectedItem() != null ? spinnerClearanceCivilStatus.getSelectedItem().toString() : "Single";
                String years = inputClearanceYearsResidency.getText().toString().trim();
                specificBuilder.append("Civil Status: ").append(civilStatus)
                        .append(", Years Residency: ").append(years.isEmpty() ? "N/A" : years);
                break;
            case "Certificate of Residency":
                String resYears = inputResidencyYears.getText().toString().trim();
                String head = inputResidencyHouseholdHead.getText().toString().trim();
                specificBuilder.append("Years Living in Barangay: ").append(resYears.isEmpty() ? "N/A" : resYears)
                        .append(", Household Head: ").append(head.isEmpty() ? "N/A" : head);
                break;
            case "Certificate of Indigency":
                String inc = inputIndigencyIncome.getText().toString().trim();
                String dep = inputIndigencyDependents.getText().toString().trim();
                String reason = inputIndigencyReason.getText().toString().trim();
                specificBuilder.append("Monthly Income: ").append(inc.isEmpty() ? "N/A" : inc)
                        .append(", Dependents: ").append(dep.isEmpty() ? "N/A" : dep)
                        .append(", Reason: ").append(reason.isEmpty() ? "N/A" : reason);
                break;
            case "Barangay Business Clearance":
                String busName = inputBusinessName.getText().toString().trim();
                String busType = inputBusinessType.getText().toString().trim();
                String busAddr = inputBusinessAddress.getText().toString().trim();

                if (busName.isEmpty() || busType.isEmpty()) {
                    Toast.makeText(this, "Please enter Business Name and Business Type.", Toast.LENGTH_SHORT).show();
                    return;
                }
                specificBuilder.append("Business Name: ").append(busName)
                        .append(", Type: ").append(busType)
                        .append(", Business Address: ").append(busAddr.isEmpty() ? address : busAddr);
                break;
            case "Certificate of Good Moral Character":
                String gmYears = inputGoodMoralYears.getText().toString().trim();
                String ref = inputGoodMoralReference.getText().toString().trim();
                specificBuilder.append("Years Resident: ").append(gmYears.isEmpty() ? "N/A" : gmYears)
                        .append(", Character Reference: ").append(ref.isEmpty() ? "N/A" : ref);
                break;
            case "First-Time Job Seeker Certification":
                if (!chkFirstTimeUndertaking.isChecked()) {
                    Toast.makeText(this, "Please check the RA 11261 undertaking checkbox to proceed.", Toast.LENGTH_LONG).show();
                    return;
                }
                String edu = inputJobSeekerEducation.getText().toString().trim();
                specificBuilder.append("Education: ").append(edu.isEmpty() ? "N/A" : edu)
                        .append(", Undertaking Acknowledged: Yes (RA 11261)");
                break;
        }

        String specificDetails = specificBuilder.toString();
        String reqDate = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(new Date());

        Map<String, Object> data = new HashMap<>();
        data.put("residentEmail", email);
        data.put("residentUid", residentUid);
        data.put("fullName", fullName);
        data.put("documentType", docType);
        data.put("address", address);
        data.put("contactNumber", contact);
        data.put("purpose", purpose);
        data.put("specificDetails", specificDetails);
        data.put("status", "Pending");
        data.put("requestDate", reqDate);
        data.put("remarks", "");
        data.put("civilStatus", civilStatus);
        data.put("createdAt", FieldValue.serverTimestamp());

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        Button submitButton = findViewById(R.id.btnSubmitDocumentRequest);
        submitButton.setEnabled(false);

        FirestoreHelper.addDocument("document_requests", data,
                docRef -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    submitButton.setEnabled(true);
                    Toast.makeText(this, "Document request submitted successfully.", Toast.LENGTH_LONG).show();
                    loadMyDocumentRequests();
                },
                e -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    submitButton.setEnabled(true);
                    Log.e("Firestore", "Failed to submit document request", e);
                    Toast.makeText(this, "Could not submit the request. Please try again.", Toast.LENGTH_LONG).show();
                });
    }

    private void loadMyDocumentRequests() {
        if (residentUid.isEmpty() && (residentEmail == null || residentEmail.isEmpty())) return;

        Query query = db.collection("document_requests");
        if (!residentUid.isEmpty()) {
            query = query.whereEqualTo("residentUid", residentUid);
        } else {
            query = query.whereEqualTo("residentEmail", residentEmail);
        }

        query.get().addOnSuccessListener(snapshot -> {
            List<DocumentRequest> list = new ArrayList<>();
            for (QueryDocumentSnapshot doc : snapshot) {
                DocumentRequest req = doc.toObject(DocumentRequest.class);
                req.setDocumentId(doc.getId());
                list.add(req);
            }
            // Sort in memory by createdAt descending
            list.sort((a, b) -> {
                // If needed, basic order
                return 0;
            });

            adapter = new DocumentAdapter(list, false, null);
            if (recyclerViewMyDocRequests != null) {
                recyclerViewMyDocRequests.setAdapter(adapter);
            }
        }).addOnFailureListener(e -> {
            Log.e("Firestore", "Failed to load document requests", e);
            Toast.makeText(this, "Failed to load your requests.", Toast.LENGTH_SHORT).show();
        });
    }
}
