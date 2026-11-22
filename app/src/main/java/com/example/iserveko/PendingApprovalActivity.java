package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class PendingApprovalActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private Button btnCheckStatus, btnLogout;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_pending_approval);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        btnCheckStatus = findViewById(R.id.btnCheckStatus);
        btnLogout = findViewById(R.id.btnLogout);
        progressBar = findViewById(R.id.progressBar);

        btnCheckStatus.setOnClickListener(v -> checkApprovalStatus());
        btnLogout.setOnClickListener(v -> logout());
    }

    private void checkApprovalStatus() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            logout();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnCheckStatus.setEnabled(false);

        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    progressBar.setVisibility(View.GONE);
                    btnCheckStatus.setEnabled(true);

                    if (!documentSnapshot.exists()) {
                        Toast.makeText(this, "Account profile not found.", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String status = documentSnapshot.getString("status");
                    if ("approved".equalsIgnoreCase(status)) {
                        Toast.makeText(this, "Your account has been approved!", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(this, OfficialDashboardActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    } else if ("rejected".equalsIgnoreCase(status)) {
                        Toast.makeText(this, "Your account application was rejected.", Toast.LENGTH_LONG).show();
                        logout();
                    } else {
                        Toast.makeText(this, "Still waiting for administrator approval.", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    progressBar.setVisibility(View.GONE);
                    btnCheckStatus.setEnabled(true);
                    Toast.makeText(this, "Error checking status: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void logout() {
        auth.signOut();
        SessionManager.clearSession(this);
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
