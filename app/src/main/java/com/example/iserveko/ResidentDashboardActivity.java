package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class ResidentDashboardActivity extends AppCompatActivity {

    private TextView txtDashAnnTitle, txtDashAnnDate, txtDashAnnDesc;

    private String getCurrentEmail() {
        if (getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null) {
            return getIntent().getStringExtra("EMAIL");
        }
        return SessionManager.getEmail(this, "resident@iserveko.com");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_resident_dashboard);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        txtDashAnnTitle = findViewById(R.id.txtDashAnnTitle);
        txtDashAnnDate = findViewById(R.id.txtDashAnnDate);
        txtDashAnnDesc = findViewById(R.id.txtDashAnnDesc);
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            ProfilePhotoHelper.loadInto(this, user.getUid(), FirebaseFirestore.getInstance(),
                    findViewById(R.id.imgHeaderProfile), SessionManager.getDisplayName(this, "Resident"));
        }
        updateResidentGreeting();

        Runnable openAnnouncements = () -> {
            Intent intent = new Intent(this, AnnouncementResidentActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        };

        findViewById(R.id.cardAnnouncement).setOnClickListener(v -> openAnnouncements.run());
        findViewById(R.id.cardDashAnnouncementPreview).setOnClickListener(v -> openAnnouncements.run());
        findViewById(R.id.btnViewAllAnnouncements).setOnClickListener(v -> openAnnouncements.run());

        findViewById(R.id.cardClearance).setOnClickListener(v -> {
            Intent intent = new Intent(this, DocumentRequestActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        });

        findViewById(R.id.cardComplaints).setOnClickListener(v -> {
            Intent intent = new Intent(this, ComplaintsReportActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        });

        findViewById(R.id.cardEmergency).setOnClickListener(v -> {
            Intent intent = new Intent(this, Service.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        });

        findViewById(R.id.cardBorrowTablesChairs).setOnClickListener(v -> {
            Intent intent = new Intent(this, BorrowResidentActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        });

        findViewById(R.id.cardEvents).setOnClickListener(v -> {
            Intent intent = new Intent(this, CalendarActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            intent.putExtra("IS_OFFICIAL", false);
            startActivity(intent);
        });

        findViewById(R.id.cardMeetingRequest).setOnClickListener(v -> {
            Intent intent = new Intent(this, MeetingResidentActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        });

        findViewById(R.id.cardRondaRequest).setOnClickListener(v -> {
            Intent intent = new Intent(this, RondaRequestResidentActivity.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            startActivity(intent);
        });

        setupBottomNavigation();
        updatePendingOfficialBanner();

        loadLatestAnnouncement();
    }

    @Override
    protected void onResume() {
        super.onResume();
        setupBottomNavigation();
        updateResidentGreeting();
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            ProfilePhotoHelper.loadInto(this, user.getUid(), FirebaseFirestore.getInstance(),
                    findViewById(R.id.imgHeaderProfile), SessionManager.getDisplayName(this, "Resident"));
        }
        updatePendingOfficialBanner();
        loadLatestAnnouncement();
        UserProfileRepository.promptForMissingAddressIfNeeded(this, null);
    }

    private void updatePendingOfficialBanner() {
        View banner = findViewById(R.id.cardPendingOfficialBanner);
        if (banner == null) return;

        boolean localPending = getIntent().getBooleanExtra("IS_PENDING_OFFICIAL", false)
                || SessionManager.isPendingOfficial(this);
        banner.setVisibility(localPending ? View.VISIBLE : View.GONE);

        com.google.firebase.auth.FirebaseUser currentUser =
                com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(currentUser.getUid())
                    .get()
                    .addOnSuccessListener(doc -> {
                        if (isFinishing() || isDestroyed() || !doc.exists()) return;
                        String role = doc.getString("role");
                        Boolean approved = doc.getBoolean("isApprovedOfficial");
                        boolean isOfficialRole = "barangay_official".equalsIgnoreCase(role)
                                || "official".equalsIgnoreCase(role)
                                || "Barangay Official".equalsIgnoreCase(role);
                        boolean isApproved = approved != null && approved;
                        boolean isPending = isOfficialRole && !isApproved;

                        SessionManager.setPendingOfficial(this, isPending);
                        banner.setVisibility(isPending ? View.VISIBLE : View.GONE);
                    });
        }
    }

    private void setupBottomNavigation() {
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        if (bottomNavigationView == null) return;
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_home);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_home) {
                return true;
            }
            Intent intent = null;
            if (itemId == R.id.nav_announcements) {
                intent = new Intent(this, AnnouncementResidentActivity.class);
            } else if (itemId == R.id.nav_services) {
                intent = new Intent(this, Service.class);
            } else if (itemId == R.id.nav_notifications) {
                intent = new Intent(this, NotificationsActivity.class);
            } else if (itemId == R.id.nav_profile) {
                intent = new Intent(this, profile.class);
                intent.putExtra("IS_OFFICIAL", false);
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                intent.putExtra("EMAIL", getCurrentEmail());
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }

    private void updateResidentGreeting() {
        TextView greeting = findViewById(R.id.txtResidentGreeting);
        if (greeting != null) {
            String name = SessionManager.getDisplayName(this, "").trim();
            String firstName = name.isEmpty() ? "Resident" : name.split("\\s+")[0];
            greeting.setText("Welcome, " + firstName);
        }
        TextView headerGreeting = findViewById(R.id.txtHeaderGreeting);
        if (headerGreeting != null) {
            String name = SessionManager.getDisplayName(this, "").trim();
            String firstName = name.isEmpty() ? "Resident" : name.split("\\s+")[0];
            headerGreeting.setText("Mabuhay, " + firstName);
        }
        View headerProfile = findViewById(R.id.headerProfileLayout);
        View imgHeaderProfile = findViewById(R.id.imgHeaderProfile);
        View.OnClickListener openProfile = v -> {
            Intent intent = new Intent(this, profile.class);
            intent.putExtra("EMAIL", getCurrentEmail());
            intent.putExtra("IS_OFFICIAL", false);
            startActivity(intent);
        };
        if (headerProfile != null) headerProfile.setOnClickListener(openProfile);
        if (imgHeaderProfile != null) imgHeaderProfile.setOnClickListener(openProfile);
    }

    private void loadLatestAnnouncement() {
        com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("announcements")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Announcement> list = new ArrayList<>();
                    for (com.google.firebase.firestore.QueryDocumentSnapshot doc : snapshot) {
                        Announcement ann = doc.toObject(Announcement.class);
                        ann.setDocumentId(doc.getId());
                        list.add(ann);
                    }
                    list.sort((a, b) -> {
                        if (a.isPinned() != b.isPinned()) {
                            return Boolean.compare(b.isPinned(), a.isPinned());
                        }
                        return b.getDocumentId().compareTo(a.getDocumentId());
                    });
                    if (!list.isEmpty()) {
                        Announcement latest = list.get(0);
                        txtDashAnnTitle.setText(latest.getTitle());
                        txtDashAnnDate.setText(latest.getDate());
                        txtDashAnnDesc.setText(latest.getDescription());
                    } else {
                        txtDashAnnTitle.setText("No announcements available");
                        txtDashAnnDate.setText("");
                        txtDashAnnDesc.setText("Check back later for updates from your barangay.");
                    }
                })
                .addOnFailureListener(e -> {
                    txtDashAnnTitle.setText("No announcements available");
                    txtDashAnnDate.setText("");
                    txtDashAnnDesc.setText("Check back later for updates from your barangay.");
                });
    }
}
