package com.example.iserveko;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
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
import java.util.TimeZone;

/** Lets officials filter, approve, decline, and reschedule resident meeting requests via Firestore. */
public class MeetingOfficialActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private MeetingAdapter adapter;
    private SwipeRefreshLayout refresh;
    private View empty;
    private String filter = "All";
    private ListenerRegistration listenerRegistration;
    private String officialFullName = "Barangay Official";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_meeting_official);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        String requestedStatus = getIntent().getStringExtra("STATUS_FILTER");
        if (requestedStatus != null && !requestedStatus.isEmpty()) filter = requestedStatus;
        loadOfficialProfile();

        findViewById(R.id.meetingBack).setOnClickListener(v -> finish());
        RecyclerView list = findViewById(R.id.meetingRequestsList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MeetingAdapter(true, new MeetingAdapter.Listener() {
            @Override public void onApprove(MeetingRequest request) { showApproveDialog(request); }
            @Override public void onDecline(MeetingRequest request) { showDeclineDialog(request); }
            @Override public void onReschedule(MeetingRequest request) { promptReschedule(request); }
            @Override public void onResidentAccept(MeetingRequest request) {}
            @Override public void onResidentDecline(MeetingRequest request) {}
        });
        list.setAdapter(adapter);
        empty = findViewById(R.id.meetingEmpty);
        refresh = findViewById(R.id.meetingRefresh);
        refresh.setOnRefreshListener(this::startRealtimeListener);
        ChipGroup chips = findViewById(R.id.meetingStatusChips);
        chips.check("Pending".equals(filter) ? R.id.meetingChipPending : R.id.meetingChipAll);
        chips.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.contains(R.id.meetingChipPending)) filter = "Pending";
            else if (ids.contains(R.id.meetingChipApproved)) filter = "Approved";
            else if (ids.contains(R.id.meetingChipDeclined)) filter = "Rejected";
            else if (ids.contains(R.id.meetingChipReschedule)) filter = "Pending";
            else if (ids.contains(R.id.meetingChipCancelled)) filter = "Cancelled";
            else filter = "All";
            adapter.filterByStatus(filter);
            empty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
        });
    }

    private void loadOfficialProfile() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            db.collection("users").document(currentUser.getUid()).get().addOnSuccessListener(doc -> {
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

    private void showApproveDialog(MeetingRequest request) {
        EditText input = new EditText(this);
        input.setHint(R.string.meeting_remark_optional);
        input.setMinLines(2);
        FrameLayout frame = new FrameLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(input, new FrameLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.meeting_confirm_status, "Approve"))
                .setView(frame)
                .setPositiveButton("Approve", (dialog, which) -> updateStatus(request, "Approved",
                        input.getText() == null ? "" : input.getText().toString().trim()))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDeclineDialog(MeetingRequest request) {
        EditText input = new EditText(this);
        input.setHint("Reason for decline (required)");
        input.setMinLines(2);
        FrameLayout frame = new FrameLayout(this);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(input, new FrameLayout.LayoutParams(-1, -2));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Decline Meeting Request")
                .setView(frame)
                .setPositiveButton("Decline", null)
                .setNegativeButton(R.string.cancel, null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String reason = input.getText() == null ? "" : input.getText().toString().trim();
            if (reason.isEmpty()) {
                input.setError("Reason for decline is required");
                return;
            }
            dialog.dismiss();
            updateStatus(request, "Declined", reason);
        });
    }

    private void updateStatus(MeetingRequest request, String status, String remarks) {
        if (request.getDocumentId() == null) return;
        String nowStr = new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(new Date());

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Declined".equals(status) ? "Rejected" : status);
        updates.put("officialRemarks", remarks);
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

        db.collection("meeting_requests").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    AuditLogHelper.write("Rejected".equals(status) ? "reject" : "approve",
                            "meeting_requests", request.getDocumentId());
                    Toast.makeText(this, R.string.meeting_status_updated, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Status update failed", e);
                    Toast.makeText(this, R.string.meeting_status_update_error, Toast.LENGTH_SHORT).show();
                });
    }

    private void promptReschedule(MeetingRequest request) {
        CalendarConstraints.Builder constraintsBuilder = new CalendarConstraints.Builder()
                .setValidator(DateValidatorPointForward.now());

        MaterialDatePicker<Long> datePicker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Select Proposed Meeting Date")
                .setCalendarConstraints(constraintsBuilder.build())
                .build();

        datePicker.addOnPositiveButtonClickListener(selection -> {
            Calendar utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utcCalendar.setTimeInMillis(selection);
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
            String proposedDate = sdf.format(utcCalendar.getTime());

            MaterialTimePicker timePicker = new MaterialTimePicker.Builder()
                    .setTimeFormat(TimeFormat.CLOCK_12H)
                    .setHour(9)
                    .setMinute(0)
                    .setTitleText("Select Proposed Meeting Time")
                    .build();

            timePicker.addOnPositiveButtonClickListener(v -> {
                int hour = timePicker.getHour();
                int minute = timePicker.getMinute();
                Calendar timeCal = Calendar.getInstance();
                timeCal.set(Calendar.HOUR_OF_DAY, hour);
                timeCal.set(Calendar.MINUTE, minute);
                String proposedTime = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(timeCal.getTime());

                executeReschedule(request, proposedDate, proposedTime);
            });

            timePicker.show(getSupportFragmentManager(), "PROPOSED_TIME_PICKER");
        });

        datePicker.show(getSupportFragmentManager(), "PROPOSED_DATE_PICKER");
    }

    private void executeReschedule(MeetingRequest request, String proposedDate, String proposedTime) {
        if (request.getDocumentId() == null) return;
        String nowStr = new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(new Date());

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Pending");
        updates.put("proposedDate", proposedDate);
        updates.put("proposedTime", proposedTime);
        updates.put("rescheduleCount", request.getRescheduleCount() + 1);
        updates.put("updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

        db.collection("meeting_requests").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    AuditLogHelper.write("update", "meeting_requests", request.getDocumentId());
                    Toast.makeText(this, "Reschedule proposed to resident!", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Reschedule failed", e);
                    Toast.makeText(this, "Could not propose reschedule.", Toast.LENGTH_SHORT).show();
                });
    }

    private void startRealtimeListener() {
        if (isFinishing() || isDestroyed()) return;
        refresh.setRefreshing(true);
        if (listenerRegistration != null) listenerRegistration.remove();

        listenerRegistration = db.collection("meeting_requests")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    refresh.setRefreshing(false);
                    if (error != null) {
                        Log.e("Firestore", "Meeting requests listener error", error);
                        Toast.makeText(this, "Could not load meeting requests.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<MeetingRequest> requests = new ArrayList<>();
                    if (snapshot != null) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            MeetingRequest req = MeetingRequest.fromDocument(doc);
                            if (req != null) {
                                requests.add(req);
                            }
                        }
                    }
                    adapter.submitList(requests);
                    adapter.filterByStatus(filter);
                    empty.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                });
    }
}
