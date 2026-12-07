package com.example.iserveko;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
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
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lets residents request meetings, review proposed reschedules, and follow their request status via Firestore. */
public class MeetingResidentActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private MeetingAdapter adapter;
    private SwipeRefreshLayout refresh;
    private TextInputEditText purpose, notes;
    private TextView dateValue, timeValue, empty;
    private String selectedDate = "", selectedTime = "";
    private String email = "";
    private String residentUid = "";
    private String residentName = "Resident";
    private String residentPhone = "";
    private String residentAddress = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_meeting_resident);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
        }

        email = getIntent().getStringExtra("EMAIL");
        if (email == null || email.isEmpty()) {
            email = SessionManager.getEmail(this, currentUser != null ? currentUser.getEmail() : "");
        }

        findViewById(R.id.meetingBack).setOnClickListener(v -> finish());
        purpose = findViewById(R.id.meetingPurposeInput);
        notes = findViewById(R.id.meetingNotesInput);
        dateValue = findViewById(R.id.meetingDateValue);
        timeValue = findViewById(R.id.meetingTimeValue);
        empty = findViewById(R.id.meetingEmpty);
        RecyclerView list = findViewById(R.id.meetingRequestsList);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MeetingAdapter(false, new MeetingAdapter.Listener() {
            @Override public void onApprove(MeetingRequest request) {}
            @Override public void onDecline(MeetingRequest request) {}
            @Override public void onReschedule(MeetingRequest request) {}
            @Override public void onResidentAccept(MeetingRequest request) { acceptRescheduleProposal(request); }
            @Override public void onResidentDecline(MeetingRequest request) { declineRescheduleProposal(request); }
        });
        list.setAdapter(adapter);
        refresh = findViewById(R.id.meetingRefresh);
        refresh.setOnRefreshListener(this::loadRequests);
        findViewById(R.id.meetingChooseDate).setOnClickListener(v -> chooseDate());
        findViewById(R.id.meetingChooseTime).setOnClickListener(v -> chooseTime());
        findViewById(R.id.meetingSubmit).setOnClickListener(v -> submitRequest());

        loadUserProfile();
        ListStateHelper.loading(empty);
        loadRequests();
    }

    private void loadUserProfile() {
        if (residentUid.isEmpty()) return;
        UserProfileRepository.fetchResidentProfileForRequest(residentUid, data -> {
            if (isFinishing() || isDestroyed()) return;
            String name = UserProfileRepository.getString(data, "fullName");
            if (!name.isEmpty()) residentName = name;
            String em = UserProfileRepository.getString(data, "email");
            if (!em.isEmpty()) email = em;
            residentPhone = UserProfileRepository.getString(data, "mobileNumber");
            residentAddress = UserProfileRepository.getString(data, "address");
        });
    }

    private void acceptRescheduleProposal(MeetingRequest request) {
        if (request.getDocumentId() == null) return;
        String nowStr = new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(new Date());
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Approved");
        updates.put("meetingDate", request.getProposedDate());
        updates.put("meetingTime", request.getProposedTime());
        updates.put("updatedBy", residentUid);
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

        db.collection("meeting_requests").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Reschedule proposal accepted!", Toast.LENGTH_SHORT).show();
                    loadRequests();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Accept reschedule failed", e);
                    Toast.makeText(this, "Could not accept proposal.", Toast.LENGTH_SHORT).show();
                });
    }

    private void declineRescheduleProposal(MeetingRequest request) {
        if (request.getDocumentId() == null) return;
        String nowStr = new SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault()).format(new Date());
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Rejected");
        updates.put("updatedBy", residentUid);
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        updates.put("decidedAt", nowStr);

        db.collection("meeting_requests").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Reschedule proposal declined.", Toast.LENGTH_SHORT).show();
                    loadRequests();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Decline reschedule failed", e);
                    Toast.makeText(this, "Could not decline proposal.", Toast.LENGTH_SHORT).show();
                });
    }

    private void chooseDate() {
        Calendar now = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.set(year, month, day, 0, 0, 0);
            chosen.set(Calendar.MILLISECOND, 0);
            selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(chosen.getTime());
            dateValue.setText(selectedDate);
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMinDate(now.getTimeInMillis());
        picker.show();
    }

    private void chooseTime() {
        Calendar now = Calendar.getInstance();
        new TimePickerDialog(this, (view, hour, minute) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.set(Calendar.HOUR_OF_DAY, hour);
            chosen.set(Calendar.MINUTE, minute);
            selectedTime = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(chosen.getTime());
            timeValue.setText(selectedTime);
        }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show();
    }

    private void submitRequest() {
        String title = text(purpose);
        String note = text(notes);
        if (email == null || email.trim().isEmpty() || title.isEmpty() || selectedDate.isEmpty() || selectedTime.isEmpty()) {
            Toast.makeText(this, R.string.meeting_required_fields, Toast.LENGTH_SHORT).show();
            return;
        }
        Calendar selected = Calendar.getInstance();
        try {
            Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(selectedDate);
            if (parsed == null) {
                Toast.makeText(this, R.string.meeting_invalid_date_error, Toast.LENGTH_SHORT).show();
                return;
            }
            selected.setTime(parsed);
            if (selectedDateBeforeToday(selected)) {
                Toast.makeText(this, R.string.meeting_past_date_error, Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.meeting_invalid_date_error, Toast.LENGTH_SHORT).show();
            return;
        }
        String storedPurpose = note.isEmpty() ? title : title + "\n\n" + getString(R.string.meeting_notes_prefix, note);
        String requestDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().getTime());
        setSubmitting(true);

        Map<String, Object> data = new HashMap<>();
        data.put("residentEmail", email);
        data.put("uid", residentUid);
        data.put("residentName", residentName);
        data.put("residentPhone", residentPhone);
        data.put("mobileNumber", residentPhone);
        data.put("residentAddress", residentAddress);
        data.put("address", residentAddress);
        data.put("meetingDate", selectedDate);
        data.put("meetingTime", selectedTime);
        data.put("purpose", storedPurpose);
        data.put("status", "Pending");
        data.put("requestDate", requestDate);
        data.put("officialRemarks", "");
        data.put("proposedDate", "");
        data.put("proposedTime", "");
        data.put("rescheduleCount", 0);
        data.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        data.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        data.put("updatedBy", residentUid);

        db.collection("meeting_requests")
                .add(data)
                .addOnSuccessListener(documentReference -> {
                    if (isFinishing() || isDestroyed()) return;
                    setSubmitting(false);
                    Toast.makeText(this, R.string.meeting_submit_success, Toast.LENGTH_SHORT).show();
                    purpose.setText("");
                    notes.setText("");
                    selectedDate = "";
                    selectedTime = "";
                    dateValue.setText(R.string.meeting_choose_date);
                    timeValue.setText(R.string.meeting_choose_time);
                    loadRequests();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    setSubmitting(false);
                    Log.e("Firestore", "Meeting submission failed", e);
                    Toast.makeText(this, R.string.meeting_submit_error, Toast.LENGTH_SHORT).show();
                });
    }

    private boolean selectedDateBeforeToday(Calendar selected) {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0);
        return selected.before(today);
    }

    private String text(EditText edit) { return edit.getText() == null ? "" : edit.getText().toString().trim(); }

    private void setSubmitting(boolean submitting) {
        Button button = findViewById(R.id.meetingSubmit);
        button.setEnabled(!submitting);
        button.setText(submitting ? R.string.meeting_submitting : R.string.meeting_submit);
    }

    private void loadRequests() {
        refresh.setRefreshing(true);
        Query query = db.collection("meeting_requests");
        if (!residentUid.isEmpty()) {
            query = query.whereEqualTo("uid", residentUid);
        } else {
            query = query.whereEqualTo("residentEmail", email != null ? email : "");
        }

        query.get().addOnSuccessListener(snapshot -> {
            if (isFinishing() || isDestroyed()) return;
            refresh.setRefreshing(false);
            List<MeetingRequest> requests = new ArrayList<>();
            for (QueryDocumentSnapshot doc : snapshot) {
                MeetingRequest req = MeetingRequest.fromDocument(doc);
                if (req != null) {
                    requests.add(req);
                }
            }
            adapter.submitList(requests);
            if (requests.isEmpty()) {
                ListStateHelper.empty(empty, getString(R.string.meeting_empty));
            } else {
                ListStateHelper.hide(empty);
            }
        }).addOnFailureListener(e -> {
            if (isFinishing() || isDestroyed()) return;
            refresh.setRefreshing(false);
            Log.e("Firestore", "Failed to load meeting requests", e);
            ListStateHelper.error(this, empty, e, this::loadRequests);
        });
    }
}
