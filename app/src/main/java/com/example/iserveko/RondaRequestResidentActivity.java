package com.example.iserveko;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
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

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class RondaRequestResidentActivity extends AppCompatActivity {
    private static final String TAG = "RondaResidentAct";

    private FirebaseFirestore db;
    private TextInputEditText inputRequestDate, inputRequestTime, inputLocation, inputNotes, inputOtherReason;
    private TextInputLayout layoutOtherReason;
    private Spinner spinnerReason;
    private Button btnSubmit;
    private RecyclerView recyclerMyRequests;
    private TextView txtEmptyRequests;
    private TextView txtResidentName, txtResidentMobile, txtResidentAddress;

    private RondaRequestAdapter adapter;

    private Date selectedPatrolDate = null;
    private String patrolTimeStr = "";

    private String residentUid = "";
    private String currentEmail = "";
    private String residentName = "Resident";
    private String residentMobile = "";
    private String residentAddress = "";

    private ListenerRegistration listenerRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ronda_request_resident);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
            currentEmail = currentUser.getEmail();
        }

        if (getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null) {
            currentEmail = getIntent().getStringExtra("EMAIL");
        }
        if (currentEmail == null || currentEmail.isEmpty()) {
            currentEmail = SessionManager.getEmail(this, "");
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        txtResidentName = findViewById(R.id.txtResidentName);
        txtResidentMobile = findViewById(R.id.txtResidentMobile);
        txtResidentAddress = findViewById(R.id.txtResidentAddress);

        inputRequestDate = findViewById(R.id.inputRequestDate);
        inputRequestTime = findViewById(R.id.inputRequestTime);
        inputLocation = findViewById(R.id.inputLocation);
        inputNotes = findViewById(R.id.inputNotes);
        layoutOtherReason = findViewById(R.id.layoutOtherReason);
        inputOtherReason = findViewById(R.id.inputOtherReason);
        spinnerReason = findViewById(R.id.spinnerReason);
        btnSubmit = findViewById(R.id.btnSubmitRonda);
        recyclerMyRequests = findViewById(R.id.recyclerMyRequests);
        txtEmptyRequests = findViewById(R.id.txtEmptyRequests);

        setupForm();
        setupRecyclerView();

        loadResidentProfileAndRequests();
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

    private void setupForm() {
        String[] reasons = {
                "Leaving house for several days",
                "Suspicious activity",
                "Theft / break-in concerns",
                "Noise / rowdy behavior",
                "Curfew violation by minors",
                "Poorly lit area",
                "Late-night commuters / safety escort",
                "Elderly or person living alone",
                "Special event / gathering",
                "Faster emergency response needed",
                "Other"
        };
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, reasons);
        spinnerReason.setAdapter(spinnerAdapter);

        spinnerReason.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = reasons[position];
                if ("Other".equalsIgnoreCase(selected)) {
                    layoutOtherReason.setVisibility(View.VISIBLE);
                } else {
                    layoutOtherReason.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                layoutOtherReason.setVisibility(View.GONE);
            }
        });

        inputRequestDate.setOnClickListener(v -> showDatePicker());
        inputRequestTime.setOnClickListener(v -> showTimePicker());

        btnSubmit.setOnClickListener(v -> submitRequest());
    }

    private void showDatePicker() {
        Calendar now = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth, 0, 0, 0);
                    picked.set(Calendar.MILLISECOND, 0);

                    Calendar todayStart = Calendar.getInstance();
                    todayStart.set(Calendar.HOUR_OF_DAY, 0);
                    todayStart.set(Calendar.MINUTE, 0);
                    todayStart.set(Calendar.SECOND, 0);
                    todayStart.set(Calendar.MILLISECOND, 0);

                    if (picked.before(todayStart)) {
                        Toast.makeText(this, "Cannot select a past date for patrol.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    selectedPatrolDate = picked.getTime();
                    SimpleDateFormat displayFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
                    inputRequestDate.setText(displayFormat.format(selectedPatrolDate));
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH));

        picker.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        picker.show();
    }

    private void showTimePicker() {
        Calendar now = Calendar.getInstance();
        TimePickerDialog picker = new TimePickerDialog(this,
                (view, hourOfDay, minute) -> {
                    Calendar cal = Calendar.getInstance();
                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    cal.set(Calendar.MINUTE, minute);
                    cal.set(Calendar.SECOND, 0);

                    SimpleDateFormat displayFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());
                    patrolTimeStr = displayFormat.format(cal.getTime());
                    inputRequestTime.setText(patrolTimeStr);
                },
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE),
                false);
        picker.show();
    }

    private void setupRecyclerView() {
        adapter = new RondaRequestAdapter(false, null);
        recyclerMyRequests.setLayoutManager(new LinearLayoutManager(this));
        recyclerMyRequests.setAdapter(adapter);
    }

    private void submitRequest() {
        if (selectedPatrolDate == null) {
            Toast.makeText(this, "Please select a patrol date.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (patrolTimeStr.isEmpty()) {
            Toast.makeText(this, "Please select a patrol time.", Toast.LENGTH_SHORT).show();
            return;
        }

        String location = inputLocation.getText() != null ? inputLocation.getText().toString().trim() : "";
        if (location.isEmpty()) {
            inputLocation.setError("Please specify landmark / location");
            inputLocation.requestFocus();
            return;
        }

        String selectedSpinner = spinnerReason.getSelectedItem() != null ? spinnerReason.getSelectedItem().toString() : "Other";
        String finalReason = selectedSpinner;
        if ("Other".equalsIgnoreCase(selectedSpinner)) {
            String customReason = inputOtherReason.getText() != null ? inputOtherReason.getText().toString().trim() : "";
            if (customReason.isEmpty()) {
                inputOtherReason.setError("Please specify your reason");
                inputOtherReason.requestFocus();
                return;
            }
            finalReason = customReason;
        }

        String notes = inputNotes.getText() != null ? inputNotes.getText().toString().trim() : "";

        btnSubmit.setEnabled(false);
        btnSubmit.setText("Submitting...");

        String nowTimeStr = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date());

        Map<String, Object> data = new HashMap<>();
        data.put("resident_uid", residentUid);
        data.put("resident_name", residentName);
        data.put("resident_phone", residentMobile);
        data.put("resident_address", residentAddress);
        data.put("resident_email", currentEmail);
        data.put("patrol_date", new Timestamp(selectedPatrolDate));
        data.put("patrol_time", patrolTimeStr);
        data.put("reason", finalReason);
        data.put("location", location);
        data.put("notes", notes);
        data.put("status", "Pending");
        data.put("request_date", Timestamp.now());
        data.put("request_time", nowTimeStr);
        data.put("officialRemarks", "");

        db.collection("ronda_request").add(data)
                .addOnSuccessListener(documentReference -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("Submit Ronda Request");
                    Toast.makeText(this, "Ronda patrol request submitted successfully!", Toast.LENGTH_SHORT).show();
                    selectedPatrolDate = null;
                    patrolTimeStr = "";
                    inputRequestDate.setText("");
                    inputRequestTime.setText("");
                    inputLocation.setText("");
                    inputNotes.setText("");
                    inputOtherReason.setText("");
                    spinnerReason.setSelection(0);
                    startRealtimeListener();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("Submit Ronda Request");
                    Log.e(TAG, "Submission failed", e);
                    Toast.makeText(this, "Failed to submit ronda request. Please try again.", Toast.LENGTH_LONG).show();
                });
    }

    private void loadResidentProfileAndRequests() {
        if (!residentUid.isEmpty()) {
            db.collection("users").document(residentUid).get()
                    .addOnSuccessListener(doc -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (doc.exists()) {
                            String name = doc.getString("fullName");
                            if (name == null || name.isEmpty()) name = doc.getString("first_name");
                            if (name != null && !name.isEmpty()) residentName = name;

                            String email = doc.getString("email");
                            if (email != null && !email.isEmpty()) currentEmail = email;

                            String mobile = doc.getString("phone");
                            if (mobile == null || mobile.isEmpty()) mobile = doc.getString("mobile");
                            residentMobile = mobile != null ? mobile : "";

                            String address = doc.getString("address");
                            if (address == null || address.isEmpty()) address = doc.getString("Address");
                            residentAddress = address != null ? address : "";

                            txtResidentName.setText(residentName);
                            txtResidentMobile.setText(String.format("Mobile: %s", residentMobile.isEmpty() ? "N/A" : residentMobile));
                            txtResidentAddress.setText(String.format("Address: %s", residentAddress.isEmpty() ? "N/A" : residentAddress));
                        }
                    })
                    .addOnFailureListener(e -> Log.e(TAG, "Failed to load user profile", e));
        }
    }

    private void startRealtimeListener() {
        if (isFinishing() || isDestroyed() || residentUid.isEmpty()) return;

        if (listenerRegistration != null) listenerRegistration.remove();

        listenerRegistration = db.collection("ronda_request")
                .whereEqualTo("resident_uid", residentUid)
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e(TAG, "Error loading requests", error);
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
                    txtEmptyRequests.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
