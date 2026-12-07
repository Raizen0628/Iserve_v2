package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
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
import com.google.firebase.firestore.AggregateSource;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CommandCenterActivity extends AppCompatActivity {
    private static final String TAG = "IServeKo";

    private FirebaseFirestore db;
    private SwipeRefreshLayout swipeRefresh;
    private MaterialCardView cardError;
    private TextView txtErrorMessage;

    private TextView txtCountRonda, txtCountComplaints, txtCountDocuments;
    private TextView txtCountBorrow, txtCountMeeting, txtCountResidents;
    private TextView txtSummaryError;

    private RecyclerView recyclerRecentActivity;
    private TextView txtEmptyActivity, txtActivityError;
    private ActivityLogAdapter activityLogAdapter;

    private RecyclerView recyclerEmergencyContacts;
    private TextView txtEmptyContacts, txtContactsError;
    private EmergencyContactCommandAdapter emergencyContactAdapter;

    private String currentEmail = "";
    private int pendingLoads;
    private long pendingComplaints = -1L;
    private long pendingReports = -1L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_command_center);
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
        currentEmail = getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null
                ? getIntent().getStringExtra("EMAIL")
                : SessionManager.getEmail(this, "");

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
        txtSummaryError = findViewById(R.id.txtSummaryError);

        recyclerRecentActivity = findViewById(R.id.recyclerRecentActivity);
        txtEmptyActivity = findViewById(R.id.txtEmptyActivity);
        txtActivityError = findViewById(R.id.txtActivityError);

        recyclerEmergencyContacts = findViewById(R.id.recyclerEmergencyContacts);
        txtEmptyContacts = findViewById(R.id.txtEmptyContacts);
        txtContactsError = findViewById(R.id.txtContactsError);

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
    }

    private void openScreen(Class<?> target) {
        Intent intent = new Intent(this, target);
        intent.putExtra("EMAIL", currentEmail);
        intent.putExtra("IS_OFFICIAL", true);
        intent.putExtra("STATUS_FILTER", "Pending");
        startActivity(intent);
    }

    private void setupRecyclerViews() {
        recyclerRecentActivity.setLayoutManager(new LinearLayoutManager(this));
        activityLogAdapter = new ActivityLogAdapter();
        recyclerRecentActivity.setAdapter(activityLogAdapter);

        emergencyContactAdapter = new EmergencyContactCommandAdapter();
        recyclerEmergencyContacts.setLayoutManager(new LinearLayoutManager(this));
        recyclerEmergencyContacts.setAdapter(emergencyContactAdapter);
    }

    private void reloadData() {
        swipeRefresh.setRefreshing(true);
        cardError.setVisibility(View.GONE);
        txtSummaryError.setVisibility(View.GONE);
        txtActivityError.setVisibility(View.GONE);
        txtContactsError.setVisibility(View.GONE);
        pendingLoads = 9;
        pendingComplaints = -1L;
        pendingReports = -1L;

        loadPendingCount(FirestoreCollections.RONDA_REQUEST, "status", "Pending", txtCountRonda, "Ronda Patrol");
        loadPendingCount(FirestoreCollections.COMPLAINTS, "status", "Pending", txtCountComplaints, "Complaints");
        loadPendingCount(FirestoreCollections.REPORTS, "status", "Pending", null, "Reports");
        loadPendingCount(FirestoreCollections.DOCUMENT_REQUESTS, "status", "Pending", txtCountDocuments, "Documents");
        loadPendingCount(FirestoreCollections.BORROW_REQUESTS, "status", "Pending", txtCountBorrow, "Borrowing");
        loadPendingCount(FirestoreCollections.MEETING_REQUESTS, "status", "Pending", txtCountMeeting, "Meetings");
        loadPendingCount(FirestoreCollections.USERS, "role", "resident", txtCountResidents, "Residents");
        loadRecentActivity();
        loadEmergencyContacts();
    }

    private void loadPendingCount(String collection, String field, String value,
                                  TextView target, String section) {
        db.collection(collection)
                .whereEqualTo(field, value)
                .count()
                .get(AggregateSource.SERVER)
                .addOnSuccessListener(snapshot -> {
                    if ("Complaints".equals(collection)) {
                        pendingComplaints = snapshot.getCount();
                        updateComplaintTotal();
                    } else if ("Reports".equals(collection)) {
                        pendingReports = snapshot.getCount();
                        updateComplaintTotal();
                    } else if (target != null) {
                        target.setText(String.valueOf(snapshot.getCount()));
                    }
                    markLoadFinished();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "CommandCenter " + section + " failed", e);
                    if (target != null) target.setText("-");
                    markLoadFinished();
                });
    }

    private void updateComplaintTotal() {
        if (pendingComplaints >= 0L && pendingReports >= 0L) {
            txtCountComplaints.setText(String.valueOf(pendingComplaints + pendingReports));
        }
    }

    private void loadRecentActivity() {
        db.collection(FirestoreCollections.AUDIT_LOGS)
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<String> rows = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String action = doc.getString("action");
                        if (action == null || action.trim().isEmpty()) action = doc.getString("description");
                        if (action == null || action.trim().isEmpty()) action = doc.getString("message");
                        if (action == null || action.trim().isEmpty()) action = "Activity recorded";
                        String time = "";
                        com.google.firebase.Timestamp timestamp = doc.getTimestamp("createdAt");
                        if (timestamp != null) {
                            time = DateFormat.format("MMM d, yyyy h:mm a", timestamp.toDate()).toString();
                        }
                        rows.add(time.isEmpty() ? action : action + " • " + time);
                    }
                    activityLogAdapter.setItems(rows);
                    txtEmptyActivity.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
                    markLoadFinished();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "CommandCenter Recent Activity Log failed", e);
                    txtEmptyActivity.setVisibility(View.VISIBLE);
                    markLoadFinished();
                });
    }

    private void loadEmergencyContacts() {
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
            markLoadFinished();
        }, e -> {
            Log.e(TAG, "CommandCenter Emergency Hotlines failed", e);
            txtEmptyContacts.setVisibility(View.VISIBLE);
            markLoadFinished();
        });
    }


    private void markLoadFinished() {
        pendingLoads--;
        if (pendingLoads <= 0 && !isFinishing() && !isDestroyed()) {
            swipeRefresh.setRefreshing(false);
        }
    }

    private static class ActivityLogAdapter extends RecyclerView.Adapter<ActivityLogAdapter.Holder> {
        private final List<String> items = new ArrayList<>();

        void setItems(List<String> values) {
            items.clear();
            items.addAll(values);
            notifyDataSetChanged();
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            TextView view = new TextView(parent.getContext());
            view.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
            view.setTextColor(parent.getContext().getColor(com.example.iserveko.R.color.onSurface));
            view.setPadding(12, 12, 12, 12);
            return new Holder(view);
        }

        @Override
        public void onBindViewHolder(Holder holder, int position) {
            holder.text.setText(items.get(position));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class Holder extends RecyclerView.ViewHolder {
            final TextView text;

            Holder(TextView itemView) {
                super(itemView);
                text = itemView;
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadData();
    }
}
