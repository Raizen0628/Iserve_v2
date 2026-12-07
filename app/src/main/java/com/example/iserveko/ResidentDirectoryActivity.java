package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ResidentDirectoryActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ResidentAdapter adapter;
    private TextView txtResidentCount, txtEmptyDirectory;
    private EditText inputSearch;
    private String officialEmail = "";
    private ListenerRegistration listenerRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.resident_directory);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (getIntent().hasExtra("EMAIL")) {
            officialEmail = getIntent().getStringExtra("EMAIL");
        } else {
            officialEmail = SessionManager.getEmail(this, "");
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        txtResidentCount = findViewById(R.id.txtResidentCount);
        txtEmptyDirectory = findViewById(R.id.txtEmptyDirectory);
        inputSearch = findViewById(R.id.inputSearchDirectory);

        recyclerView = findViewById(R.id.recyclerViewResidents);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setClipToPadding(false);
        int bottomPadding = Math.round(72 * getResources().getDisplayMetrics().density);
        recyclerView.setPadding(0, 0, 0, bottomPadding);

        inputSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (adapter != null) {
                    adapter.filter(s.toString());
                    updateCountAndEmptyState();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        setupBottomNavigation();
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

    private void setupBottomNavigation() {
        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_home);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            Intent intent = null;
            if (itemId == R.id.nav_home) {
                intent = new Intent(this, OfficialDashboardActivity.class);
            } else if (itemId == R.id.nav_announcements) {
                intent = new Intent(this, AnnouncementOfficialActivity.class);
            } else if (itemId == R.id.nav_services) {
                intent = new Intent(this, Service.class);
            } else if (itemId == R.id.nav_notifications) {
                intent = new Intent(this, NotificationsActivity.class);
            } else if (itemId == R.id.nav_profile) {
                intent = new Intent(this, profile.class);
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                intent.putExtra("IS_OFFICIAL", true);
                if (!officialEmail.isEmpty()) intent.putExtra("EMAIL", officialEmail);
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }

    private void startRealtimeListener() {
        if (isFinishing() || isDestroyed()) return;
        if (listenerRegistration != null) listenerRegistration.remove();

        listenerRegistration = FirebaseFirestore.getInstance().collection("users")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e("Firestore", "Resident directory listener error", error);
                        return;
                    }
                    List<ResidentUser> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            String role = doc.getString("role");
                            if (role == null) role = doc.getString("Role");
                            if (role == null) role = "resident";

                            if ("resident".equalsIgnoreCase(role)) {
                                ResidentUser user;
                                try {
                                    user = doc.toObject(ResidentUser.class);
                                } catch (Exception e) {
                                    Log.w("Directory", "Fallback mapping for user doc " + doc.getId(), e);
                                    user = new ResidentUser();
                                    user.setFullName(UserProfileRepository.extractFullName(doc));
                                    user.setEmail(doc.getString("email"));
                                    user.setMobileNumber(UserProfileRepository.extractMobileNumber(doc));
                                    user.setRole(role);
                                    user.setProfilePhotoUrl(doc.getString("profilePhotoUrl"));
                                }
                                user.setDocumentId(doc.getId());
                                if (user.getAddress().isEmpty()) {
                                    String fallbackAddress = UserProfileRepository.extractAddress(doc);
                                    if (!fallbackAddress.isEmpty()) {
                                        user.setAddress(fallbackAddress);
                                    }
                                }
                                if (BuildConfig.DEBUG) {
                                    Log.d("Directory", "Loaded resident profile for directory");
                                }
                                list.add(user);
                            }
                        }
                    }
                    list.sort((a, b) -> a.getFullName().compareToIgnoreCase(b.getFullName()));

                    bindResidentsList(list);
                });
    }

    private void bindResidentsList(List<ResidentUser> residentList) {
        adapter = new ResidentAdapter(residentList);
        recyclerView.setAdapter(adapter);
        if (inputSearch != null && inputSearch.getText() != null && !inputSearch.getText().toString().isEmpty()) {
            adapter.filter(inputSearch.getText().toString());
        }
        updateCountAndEmptyState();
    }

    private void updateCountAndEmptyState() {
        if (adapter != null) {
            int count = adapter.getItemCount();
            txtResidentCount.setText("Total Residents: " + count);
            if (count == 0) {
                txtEmptyDirectory.setVisibility(View.VISIBLE);
                recyclerView.setVisibility(View.GONE);
            } else {
                txtEmptyDirectory.setVisibility(View.GONE);
                recyclerView.setVisibility(View.VISIBLE);
            }
        }
    }
}
