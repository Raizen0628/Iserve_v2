package com.example.iserveko;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity {

    private static final int PERMISSION_REQUEST_CODE = 101;
    private FirebaseFirestore db;
    private RecyclerView recyclerViewNotifications;
    private TextView txtEmptyNotifications;
    private NotificationAdapter adapter;

    private String residentEmail = "";
    private String residentUid = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_notifications);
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
            residentEmail = currentUser.getEmail();
        }

        if (getIntent().hasExtra("EMAIL")) {
            residentEmail = getIntent().getStringExtra("EMAIL");
        } else {
            residentEmail = SessionManager.getEmail(this, currentUser != null ? currentUser.getEmail() : "resident@iserveko.com");
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        recyclerViewNotifications = findViewById(R.id.recyclerViewNotifications);
        txtEmptyNotifications = findViewById(R.id.txtEmptyNotifications);
        recyclerViewNotifications.setLayoutManager(new LinearLayoutManager(this));

        checkNotificationPermission();

        boolean isOfficial = getIntent().hasExtra("IS_OFFICIAL")
                ? getIntent().getBooleanExtra("IS_OFFICIAL", false)
                : SessionManager.isOfficial(this, false);

        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_notifications);

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_notifications) {
                return true;
            }
            Class<?> targetClass = null;
            if (itemId == R.id.nav_home) {
                targetClass = isOfficial ? OfficialDashboardActivity.class : ResidentDashboardActivity.class;
            } else if (itemId == R.id.nav_announcements) {
                targetClass = isOfficial ? AnnouncementOfficialActivity.class : AnnouncementResidentActivity.class;
            } else if (itemId == R.id.nav_services) {
                targetClass = Service.class;
            } else if (itemId == R.id.nav_profile) {
                targetClass = profile.class;
            }

            if (targetClass != null) {
                Intent intent = new Intent(this, targetClass);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                intent.putExtra("EMAIL", residentEmail);
                intent.putExtra("IS_OFFICIAL", isOfficial);
                startActivity(intent);
                return true;
            }
            return false;
        });

        loadAllNotifications();
    }

    private void checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                        PERMISSION_REQUEST_CODE);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAllNotifications();
    }

    private void loadAllNotifications() {
        List<NotificationItem> notificationItems = new ArrayList<>();

        Query docQuery = db.collection("document_requests");
        if (!residentUid.isEmpty()) docQuery = docQuery.whereEqualTo("residentUid", residentUid);
        else docQuery = docQuery.whereEqualTo("residentEmail", residentEmail);

        docQuery.get().addOnSuccessListener(docSnap -> {
            for (QueryDocumentSnapshot doc : docSnap) {
                String docType = doc.getString("documentType");
                String status = doc.getString("status");
                String date = doc.getString("requestDate");
                String purpose = doc.getString("purpose");
                String remarks = doc.getString("remarks");

                notificationItems.add(new NotificationItem(
                        docType != null ? docType : "Document Request",
                        "DOCUMENT",
                        status != null ? status : "Pending",
                        date != null ? date : "",
                        "Purpose: " + (purpose != null ? purpose : ""),
                        remarks
                ));
            }

            Query borrowQuery = db.collection("borrow_requests");
            if (!residentUid.isEmpty()) borrowQuery = borrowQuery.whereEqualTo("residentUid", residentUid);
            else borrowQuery = borrowQuery.whereEqualTo("resident_email", residentEmail);

            borrowQuery.get().addOnSuccessListener(borrowSnap -> {
                for (QueryDocumentSnapshot doc : borrowSnap) {
                    Long tables = doc.getLong("tables_requested");
                    Long chairs = doc.getLong("chairs_requested");
                    String status = doc.getString("status");
                    String date = doc.getString("request_date");
                    String borrowDate = doc.getString("borrow_date");
                    String remarks = doc.getString("remarks");

                    String details = "Requested: " + (tables != null ? tables : 0) + " Tables, " + (chairs != null ? chairs : 0) + " Chairs\nBorrow Date: " + (borrowDate != null ? borrowDate : "");
                    notificationItems.add(new NotificationItem(
                            "Table & Chairs Borrow Request",
                            "BORROW",
                            status != null ? status : "Pending",
                            date != null ? date : "",
                            details,
                            remarks
                    ));
                }

                Query meetQuery = db.collection("meeting_requests");
                if (!residentUid.isEmpty()) meetQuery = meetQuery.whereEqualTo("residentUid", residentUid);
                else meetQuery = meetQuery.whereEqualTo("residentEmail", residentEmail);

                meetQuery.get().addOnSuccessListener(meetSnap -> {
                    for (QueryDocumentSnapshot doc : meetSnap) {
                        String meetDate = doc.getString("meetingDate");
                        String meetTime = doc.getString("meetingTime");
                        String purpose = doc.getString("purpose");
                        String status = doc.getString("status");
                        String date = doc.getString("requestDate");
                        String remarks = doc.getString("remarks");
                        String proposedDate = doc.getString("proposedDate");
                        String proposedTime = doc.getString("proposedTime");

                        String details;
                        if ("Reschedule Proposed".equalsIgnoreCase(status) && proposedDate != null && !proposedDate.trim().isEmpty()) {
                            details = "Proposed Date: " + StatusColorUtil.formatRequestDate(proposedDate) + " at " + proposedTime + "\nOriginal: " + StatusColorUtil.formatRequestDate(meetDate) + " at " + meetTime + "\nPurpose: " + (purpose != null ? purpose : "");
                        } else {
                            details = "Meeting Date: " + StatusColorUtil.formatRequestDate(meetDate) + " at " + meetTime + "\nPurpose: " + (purpose != null ? purpose : "");
                        }

                        notificationItems.add(new NotificationItem(
                                "Meeting Schedule Request",
                                "MEETING",
                                status != null ? status : "Pending",
                                date != null ? date : "",
                                details,
                                remarks
                        ));
                    }

                    Query rondaQuery = db.collection("ronda_request");
                    if (!residentUid.isEmpty()) rondaQuery = rondaQuery.whereEqualTo("resident_uid", residentUid);
                    else rondaQuery = rondaQuery.whereEqualTo("resident_email", residentEmail);

                    rondaQuery.get().addOnSuccessListener(rondaSnap -> {
                        for (QueryDocumentSnapshot doc : rondaSnap) {
                            String reason = doc.getString("reason");
                            String status = doc.getString("status");
                            String location = doc.getString("location");
                            String remarks = doc.getString("officialRemarks");

                            notificationItems.add(new NotificationItem(
                                    "Ronda Patrol Request",
                                    "RONDA",
                                    status != null ? status : "Pending",
                                    "",
                                    "Reason: " + (reason != null ? reason : "") + "\nLocation: " + (location != null ? location : ""),
                                    remarks
                            ));
                        }

                        Query compQuery = db.collection("Complaints");
                        if (!residentUid.isEmpty()) compQuery = compQuery.whereEqualTo("ResidentUid", residentUid);

                        compQuery.get().addOnSuccessListener(compSnap -> {
                            for (QueryDocumentSnapshot doc : compSnap) {
                                String category = doc.getString("Category");
                                String subject = doc.getString("Subject");
                                String status = doc.getString("Status");
                                String remarks = doc.getString("OfficialRemarks");

                                notificationItems.add(new NotificationItem(
                                        category != null ? category : "Complaint",
                                        "COMPLAINT",
                                        status != null ? status : "Pending",
                                        "",
                                        "Subject: " + (subject != null ? subject : ""),
                                        remarks
                                ));
                            }

                            Query repQuery = db.collection("Reports");
                            if (!residentUid.isEmpty()) repQuery = repQuery.whereEqualTo("ResidentUid", residentUid);

                            repQuery.get().addOnSuccessListener(repSnap -> {
                                for (QueryDocumentSnapshot doc : repSnap) {
                                    String category = doc.getString("Category");
                                    String subject = doc.getString("Subject");
                                    String status = doc.getString("Status");
                                    String remarks = doc.getString("OfficialRemarks");

                                    notificationItems.add(new NotificationItem(
                                            category != null ? category : "Report",
                                            "REPORT",
                                            status != null ? status : "Pending",
                                            "",
                                            "Subject: " + (subject != null ? subject : ""),
                                            remarks
                                    ));
                                }

                                displayNotifications(notificationItems);
                            }).addOnFailureListener(e -> displayNotifications(notificationItems));
                        }).addOnFailureListener(e -> displayNotifications(notificationItems));
                    }).addOnFailureListener(e -> displayNotifications(notificationItems));
                }).addOnFailureListener(e -> displayNotifications(notificationItems));
            }).addOnFailureListener(e -> displayNotifications(notificationItems));
        }).addOnFailureListener(e -> displayNotifications(notificationItems));
    }

    private void displayNotifications(List<NotificationItem> items) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            if (items.isEmpty()) {
                recyclerViewNotifications.setVisibility(View.GONE);
                txtEmptyNotifications.setVisibility(View.VISIBLE);
            } else {
                recyclerViewNotifications.setVisibility(View.VISIBLE);
                txtEmptyNotifications.setVisibility(View.GONE);
                adapter = new NotificationAdapter(items);
                recyclerViewNotifications.setAdapter(adapter);
            }
        });
    }
}
