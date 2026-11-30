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

public class VerifyEmailActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseUser user;

    private Button btnCheckVerified, btnResendEmail, btnBackToLogin;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_verify_email);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        user = auth.getCurrentUser();

        btnCheckVerified = findViewById(R.id.btnCheckVerified);
        btnResendEmail = findViewById(R.id.btnResendEmail);
        btnBackToLogin = findViewById(R.id.btnBackToLogin);
        progressBar = findViewById(R.id.progressBar);

        if (user == null) {
            Toast.makeText(this, "Session expired. Please log in.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        btnCheckVerified.setOnClickListener(v -> checkVerificationStatus());
        btnResendEmail.setOnClickListener(v -> resendEmailVerification());
        btnBackToLogin.setOnClickListener(v -> {
            auth.signOut();
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private void checkVerificationStatus() {
        if (user == null) return;
        setLoading(true);

        user.reload().addOnCompleteListener(task -> {
            if (user.isEmailVerified()) {
                user.getIdToken(true).addOnCompleteListener(tokenTask -> {
                    java.util.Map<String, Object> update = new java.util.HashMap<>();
                    update.put("emailVerified", true);
                    update.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection("users")
                            .document(user.getUid())
                            .update(update)
                            .addOnCompleteListener(dbTask -> {
                                setLoading(false);
                                Toast.makeText(this, "Email verified!", Toast.LENGTH_SHORT).show();
                                finish();
                            });
                });
            } else {
                setLoading(false);
                Toast.makeText(this, "Email not verified yet. Please check your inbox.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void resendEmailVerification() {
        if (user == null) return;
        setLoading(true);

        user.sendEmailVerification()
                .addOnSuccessListener(aVoid -> {
                    setLoading(false);
                    Toast.makeText(this, "Verification email resent. Check your inbox.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Toast.makeText(this, "Failed to resend email: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnCheckVerified.setEnabled(!loading);
        btnResendEmail.setEnabled(!loading);
        btnBackToLogin.setEnabled(!loading);
    }
}
