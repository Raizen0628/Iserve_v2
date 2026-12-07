package com.example.iserveko;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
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

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.FieldValue;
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

public class AnnouncementOfficialActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private AnnouncementAdapter adapter;
    private String draftEventDate = "";
    private String draftEventTime = "";
    private ListenerRegistration listenerRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_announcement_official);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        recyclerView = findViewById(R.id.recyclerViewAnnouncements);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnCreateAnnouncement).setOnClickListener(v -> showCreateDialog(null));

        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_announcements);

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_announcements) {
                return true;
            }
            Class<?> targetClass = null;
            if (itemId == R.id.nav_home) {
                targetClass = OfficialDashboardActivity.class;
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

        String selectedEventDate = getIntent().getStringExtra("calendar_selected_date");
        if (selectedEventDate != null && !selectedEventDate.isEmpty()) {
            getIntent().removeExtra("calendar_selected_date");
            showCreateDialog(selectedEventDate);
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

    private void startRealtimeListener() {
        if (isFinishing() || isDestroyed()) return;
        if (listenerRegistration != null) listenerRegistration.remove();

        listenerRegistration = FirebaseFirestore.getInstance().collection("announcements")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e("Firestore", "Announcements official listener error", error);
                        return;
                    }
                    List<Announcement> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            Announcement ann = doc.toObject(Announcement.class);
                            ann.setDocumentId(doc.getId());
                            list.add(ann);
                        }
                    }
                    list.sort((a, b) -> {
                        if (a.isPinned() != b.isPinned()) {
                            return Boolean.compare(b.isPinned(), a.isPinned());
                        }
                        return b.getDocumentId().compareTo(a.getDocumentId());
                    });

                    bindAdapter(list, true);
                });
    }

    private void bindAdapter(List<Announcement> list, boolean canEdit) {
        adapter = new AnnouncementAdapter(list, canEdit, new AnnouncementAdapter.OnAnnouncementClickListener() {
            @Override
            public void onEditClick(Announcement announcement) {
                showEditDialog(announcement);
            }

            @Override
            public void onDeleteClick(Announcement announcement) {
                showDeleteConfirmationDialog(announcement);
            }

            @Override
            public void onItemClick(Announcement announcement) {}
        });
        recyclerView.setAdapter(adapter);
    }

    private AlertDialog showFullScreenDialog(View dialogView) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return dialog;
    }

    private void showCreateDialog(String preselectedEventDate) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_announcement, null);
        TextView txtDialogTitle = dialogView.findViewById(R.id.dialogTitle);
        EditText inputTitle = dialogView.findViewById(R.id.inputAnnTitle);
        EditText inputDesc = dialogView.findViewById(R.id.inputAnnDesc);
        CheckBox chkPinned = dialogView.findViewById(R.id.chkPinned);
        View btnClose = dialogView.findViewById(R.id.btnClose);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnPost = dialogView.findViewById(R.id.btnPost);

        draftEventDate = preselectedEventDate == null ? "" : preselectedEventDate;
        draftEventTime = "";
        bindEventPickers(dialogView, draftEventDate, draftEventTime);
        txtDialogTitle.setText("Create Announcement");
        btnPost.setText("Post");

        AlertDialog dialog = showFullScreenDialog(dialogView);

        btnClose.setOnClickListener(v -> dialog.dismiss());
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnPost.setOnClickListener(v -> {
            String title = inputTitle.getText().toString().trim();
            String desc = inputDesc.getText().toString().trim();
            boolean isPinned = chkPinned.isChecked();

            if (title.isEmpty() || desc.isEmpty()) {
                Toast.makeText(this, "Please enter both title and description", Toast.LENGTH_SHORT).show();
                return;
            }

            String dateStr = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(new Date());

            btnPost.setEnabled(false);
            addAnnouncementToFirestore(title, desc, dateStr, isPinned, draftEventDate, draftEventTime, dialog, btnPost);
        });
    }

    private void addAnnouncementToFirestore(String title, String desc, String dateStr, boolean isPinned,
                                          String eventDate, String eventTime, AlertDialog dialog, Button submitButton) {
        Map<String, Object> data = new HashMap<>();
        data.put("title", title);
        data.put("description", desc);
        data.put("date", dateStr);
        data.put("isPinned", isPinned);
        data.put("eventDate", eventDate != null ? eventDate : "");
        data.put("eventTime", eventTime != null ? eventTime : "");
        data.put("createdAt", FieldValue.serverTimestamp());

        FirestoreHelper.addDocument("announcements", data,
                docRef -> {
                    if (isFinishing() || isDestroyed()) return;
                    dialog.dismiss();
                    Toast.makeText(this, "Announcement posted!", Toast.LENGTH_SHORT).show();
                },
                e -> {
                    if (isFinishing() || isDestroyed()) return;
                    submitButton.setEnabled(true);
                    Log.e("Firestore", "Failed to add announcement", e);
                    Toast.makeText(this, "Could not post announcement.", Toast.LENGTH_LONG).show();
                });
    }

    private void showEditDialog(Announcement announcement) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_announcement, null);
        TextView txtDialogTitle = dialogView.findViewById(R.id.dialogTitle);
        EditText inputTitle = dialogView.findViewById(R.id.inputAnnTitle);
        EditText inputDesc = dialogView.findViewById(R.id.inputAnnDesc);
        CheckBox chkPinned = dialogView.findViewById(R.id.chkPinned);
        View btnClose = dialogView.findViewById(R.id.btnClose);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnPost = dialogView.findViewById(R.id.btnPost);

        txtDialogTitle.setText("Edit Announcement");
        btnPost.setText("Save");
        inputTitle.setText(announcement.getTitle());
        inputDesc.setText(announcement.getDescription());
        chkPinned.setChecked(announcement.isPinned());
        draftEventDate = announcement.getEventDate() == null ? "" : announcement.getEventDate();
        draftEventTime = announcement.getEventTime() == null ? "" : announcement.getEventTime();
        bindEventPickers(dialogView, draftEventDate, draftEventTime);

        AlertDialog dialog = showFullScreenDialog(dialogView);

        btnClose.setOnClickListener(v -> dialog.dismiss());
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        btnPost.setOnClickListener(v -> {
            String title = inputTitle.getText().toString().trim();
            String desc = inputDesc.getText().toString().trim();
            boolean isPinned = chkPinned.isChecked();

            if (title.isEmpty() || desc.isEmpty()) {
                Toast.makeText(this, "Title and description cannot be empty", Toast.LENGTH_SHORT).show();
                return;
            }

            btnPost.setEnabled(false);
            updateAnnouncementOnFirestore(announcement.getDocumentId(), title, desc, isPinned,
                    draftEventDate, draftEventTime, dialog, btnPost);
        });
    }

    private void updateAnnouncementOnFirestore(String documentId, String title, String desc, boolean isPinned,
                                              String eventDate, String eventTime, AlertDialog dialog, Button submitButton) {
        if (documentId == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("title", title);
        updates.put("description", desc);
        updates.put("isPinned", isPinned);
        updates.put("eventDate", eventDate != null ? eventDate : "");
        updates.put("eventTime", eventTime != null ? eventTime : "");

        FirestoreHelper.updateDocument("announcements", documentId, updates,
                aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    dialog.dismiss();
                    Toast.makeText(this, "Announcement updated!", Toast.LENGTH_SHORT).show();
                },
                e -> {
                    if (isFinishing() || isDestroyed()) return;
                    submitButton.setEnabled(true);
                    Log.e("Firestore", "Failed to update announcement", e);
                    Toast.makeText(this, "Could not update announcement.", Toast.LENGTH_LONG).show();
                });
    }

    private void bindEventPickers(View dialogView, String initialDate, String initialTime) {
        TextView dateValue = dialogView.findViewById(R.id.txtEventDate);
        TextView timeValue = dialogView.findViewById(R.id.txtEventTime);
        dateValue.setText(initialDate == null || initialDate.isEmpty()
                ? getString(R.string.calendar_event_date_optional) : initialDate);
        timeValue.setText(initialTime == null || initialTime.isEmpty()
                ? getString(R.string.calendar_event_time_optional) : displayTime(initialTime));

        dialogView.findViewById(R.id.btnEventDate).setOnClickListener(v -> {
            Calendar initial = Calendar.getInstance();
            if (draftEventDate != null && !draftEventDate.isEmpty()) {
                try {
                    Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(draftEventDate);
                    if (parsed != null) initial.setTime(parsed);
                } catch (Exception ignored) { }
            }
            new DatePickerDialog(this, (picker, year, month, day) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, day);
                draftEventDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(chosen.getTime());
                dateValue.setText(draftEventDate);
            }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                    initial.get(Calendar.DAY_OF_MONTH)).show();
        });

        dialogView.findViewById(R.id.btnEventTime).setOnClickListener(v -> {
            Calendar initial = Calendar.getInstance();
            if (draftEventTime != null && !draftEventTime.isEmpty()) {
                try {
                    String[] parts = draftEventTime.split(":");
                    initial.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
                    initial.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
                } catch (Exception ignored) { }
            }
            new TimePickerDialog(this, (picker, hour, minute) -> {
                draftEventTime = String.format(Locale.US, "%02d:%02d:00", hour, minute);
                timeValue.setText(displayTime(draftEventTime));
            }, initial.get(Calendar.HOUR_OF_DAY), initial.get(Calendar.MINUTE), false).show();
        });
    }

    private String displayTime(String value) {
        if (value == null || value.isEmpty()) return "";
        try {
            Date parsed = new SimpleDateFormat("HH:mm:ss", Locale.US).parse(value);
            return parsed == null ? value : new SimpleDateFormat("h:mm a", Locale.getDefault()).format(parsed);
        } catch (Exception ignored) {
            return value;
        }
    }

    private void showDeleteConfirmationDialog(Announcement announcement) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Announcement")
                .setMessage("Are you sure you want to delete \"" + announcement.getTitle() + "\"?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    deleteAnnouncementFromFirestore(announcement.getDocumentId());
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteAnnouncementFromFirestore(String documentId) {
        if (documentId == null) return;
        FirestoreHelper.deleteDocument("announcements", documentId,
                aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Announcement deleted!", Toast.LENGTH_SHORT).show();
                },
                e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Failed to delete announcement", e);
                    Toast.makeText(this, "Could not delete announcement.", Toast.LENGTH_SHORT).show();
                });
    }
}
