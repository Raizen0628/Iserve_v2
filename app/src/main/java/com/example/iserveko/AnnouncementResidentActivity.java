package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;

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

public class AnnouncementResidentActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private AnnouncementAdapter adapter;
    private EditText inputSearch;
    private ListenerRegistration listenerRegistration;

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
        setContentView(R.layout.activity_announcement_resident);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        recyclerView = findViewById(R.id.recyclerViewAnnouncements);
        inputSearch = findViewById(R.id.inputSearch);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        inputSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (adapter != null) {
                    adapter.filter(s.toString());
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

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
                targetClass = ResidentDashboardActivity.class;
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
                intent.putExtra("EMAIL", getCurrentEmail());
                startActivity(intent);
                return true;
            }
            return false;
        });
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
                        Log.e("Firestore", "Announcements listener error", error);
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
                    // Sort in memory by isPinned descending, then documentId/id descending
                    list.sort((a, b) -> {
                        if (a.isPinned() != b.isPinned()) {
                            return Boolean.compare(b.isPinned(), a.isPinned());
                        }
                        return b.getDocumentId().compareTo(a.getDocumentId());
                    });

                    adapter = new AnnouncementAdapter(list, false, null);
                    recyclerView.setAdapter(adapter);
                    String filterText = inputSearch.getText() != null ? inputSearch.getText().toString() : "";
                    if (!filterText.isEmpty() && adapter != null) {
                        adapter.filter(filterText);
                    }
                });
    }
}
