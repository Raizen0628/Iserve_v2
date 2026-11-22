package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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

import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class CommandCenterActivity extends AppCompatActivity {
    private static final String TAG = "CommandCenterAct";

    private FirebaseFirestore db;
    private SwipeRefreshLayout swipeRefresh;
    private MaterialCardView cardError;
    private TextView txtErrorMessage;

    // Counts
    private TextView txtCountRonda, txtCountComplaints, txtCountDocuments;
    private TextView txtCountBorrow, txtCountMeeting, txtCountResidents, txtCountTanods;

    // Recent Activity
    private RecyclerView recyclerRecentActivity;
    private TextView txtEmptyActivity;

    // Emergency Contacts
    private RecyclerView recyclerEmergencyContacts;
    private TextView txtEmptyContacts;
    private EmergencyContactCommandAdapter emergencyContactAdapter;

    private String currentEmail = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_command_center);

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

        if (getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null) {
            currentEmail = getIntent().getStringExtra("EMAIL");
        } else {
            currentEmail = SessionManager.getEmail(this, "");
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnRefresh).setOnClickListener(v -> reloadData());

        swipeRefresh = findViewById(R.id.swipeRefresh);
        cardError = findViewById(R.id.cardError);
        txtErrorMessage = findViewById(R.id.txtErrorMessage);

        txtCountRonda = findViewById(R.id.txtCountRonda);
        txtCountComplaints = findViewById(R.id.txtCountComplaints);
        txtCountDocuments = findViewById(R.id.txtCountDocuments);
        txtCountBorrow = findViewById(R.id.txtCountBorrow);
        txtCountMeeting = findViewById(R.id.txtCountMeeting);
        txtCountResidents = findViewById(R.id.txtCountResidents);
        txtCountTanods = findViewById(R.id.txtCountTanods);

        recyclerRecentActivity = findViewById(R.id.recyclerRecentActivity);
        txtEmptyActivity = findViewById(R.id.txtEmptyActivity);

        recyclerEmergencyContacts = findViewById(R.id.recyclerEmergencyContacts);
        txtEmptyContacts = findViewById(R.id.txtEmptyContacts);

        setupCardClicks();
        setupRecyclerViews();

        swipeRefresh.setOnRefreshListener(this::reloadData);
        reloadData();
    }

    private void setupCardClicks() {
        findViewById(R.id.cardCountRonda).setOnClickListener(v -> openScreen(RondaRequestOfficialActivity.class));
        findViewById(R.id.cardCountComplaints).setOnClickListener(v -> openScreen(ComplaintsOfficialActivity.class));
        findViewById(R.id.cardCountDocuments).setOnClickListener(v -> openScreen(DocumentOfficialActivity.class));
        findViewById(R.id.cardCountBorrow).setOnClickListener(v -> openScreen(BorrowOfficialActivity.class));
        findViewById(R.id.cardCountMeeting).setOnClickListener(v -> openScreen(MeetingOfficialActivity.class));
        findViewById(R.id.cardCountResidents).setOnClickListener(v -> openScreen(ResidentDirectoryActivity.class));
        findViewById(R.id.cardCountTanods).setOnClickListener(v -> openScreen(RondaRequestOfficialActivity.class));
    }

    private void openScreen(Class<?> target) {
        Intent intent = new Intent(this, target);
        intent.putExtra("EMAIL", currentEmail);
        intent.putExtra("IS_OFFICIAL", true);
        startActivity(intent);
    }

    private void setupRecyclerViews() {
        recyclerRecentActivity.setLayoutManager(new LinearLayoutManager(this));

        emergencyContactAdapter = new EmergencyContactCommandAdapter();
        recyclerEmergencyContacts.setLayoutManager(new LinearLayoutManager(this));
        recyclerEmergencyContacts.setAdapter(emergencyContactAdapter);
    }

    private void reloadData() {
        swipeRefresh.setRefreshing(true);
        cardError.setVisibility(View.GONE);

        // Fetch counts from Firestore collections
        db.collection("ronda_requests").whereEqualTo("status", "Pending").get().addOnSuccessListener(rondaSnap -> {
            int countRonda = rondaSnap.size();

            db.collection("Complaints").whereEqualTo("Status", "Pending").get().addOnSuccessListener(compSnap -> {
                int countComplaints = compSnap.size();

                db.collection("Reports").whereEqualTo("Status", "Pending").get().addOnSuccessListener(repSnap -> {
                    int countReports = repSnap.size();
                    int totalComplaints = countComplaints + countReports;

                    db.collection("document_requests").whereEqualTo("status", "Pending").get().addOnSuccessListener(docSnap -> {
                        int countDocuments = docSnap.size();

                        db.collection("borrow_requests").whereEqualTo("status", "Pending").get().addOnSuccessListener(borrowSnap -> {
                            int countBorrow = borrowSnap.size();

                            db.collection("meeting_requests").whereEqualTo("status", "Pending").get().addOnSuccessListener(meetSnap -> {
                                int countMeeting = meetSnap.size();

                                db.collection("users").whereEqualTo("role", "resident").get().addOnSuccessListener(resSnap -> {
                                    int countResidents = resSnap.size();

                                    db.collection("Tanods").whereEqualTo("status", "Available").get().addOnSuccessListener(tanodSnap -> {
                                        int countTanods = tanodSnap.size();

                                        if (isFinishing() || isDestroyed()) return;
                                        swipeRefresh.setRefreshing(false);
                                        cardError.setVisibility(View.GONE);

                                        txtCountRonda.setText(String.valueOf(countRonda));
                                        txtCountComplaints.setText(String.valueOf(totalComplaints));
                                        txtCountDocuments.setText(String.valueOf(countDocuments));
                                        txtCountBorrow.setText(String.valueOf(countBorrow));
                                        txtCountMeeting.setText(String.valueOf(countMeeting));
                                        txtCountResidents.setText(String.valueOf(countResidents));
                                        txtCountTanods.setText(String.valueOf(countTanods));

                                        // Load Emergency contacts for Command Center
                                        EmergencyRepository.loadActiveContactsAsync(this, contacts -> {
                                            if (isFinishing() || isDestroyed()) return;
                                            List<EmergencyContactEntity> entities = new ArrayList<>();
                                            for (EmergencyContact c : contacts) {
                                                for (String num : c.getNumbers()) {
                                                    entities.add(new EmergencyContactEntity(c.getId(), c.getName(), c.getCategory(), num));
                                                }
                                            }
                                            emergencyContactAdapter.setContacts(entities);
                                            txtEmptyContacts.setVisibility(entities.isEmpty() ? View.VISIBLE : View.GONE);
                                        });

                                    }).addOnFailureListener(e -> handleCommandError(e));
                                }).addOnFailureListener(e -> handleCommandError(e));
                            }).addOnFailureListener(e -> handleCommandError(e));
                        }).addOnFailureListener(e -> handleCommandError(e));
                    }).addOnFailureListener(e -> handleCommandError(e));
                }).addOnFailureListener(e -> handleCommandError(e));
            }).addOnFailureListener(e -> handleCommandError(e));
        }).addOnFailureListener(e -> handleCommandError(e));
    }

    private void handleCommandError(Exception e) {
        if (isFinishing() || isDestroyed()) return;
        swipeRefresh.setRefreshing(false);
        cardError.setVisibility(View.VISIBLE);
        txtErrorMessage.setText("Error loading command center: " + e.getMessage());
        Log.e(TAG, "Command center error", e);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadData();
    }
}
