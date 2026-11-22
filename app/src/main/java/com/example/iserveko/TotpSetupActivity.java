package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.MultiFactorAssertion;
import com.google.firebase.auth.TotpMultiFactorGenerator;
import com.google.firebase.auth.TotpSecret;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class TotpSetupActivity extends AppCompatActivity {

    private static final String TAG = "TotpSetupActivity";

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseUser user;

    private TextView txtSetupKey;
    private EditText inputTotpCode;
    private Button btnOpenOtpApp, btnConfirmTotp;
    private ProgressBar progressBar;

    private TotpSecret totpSecret;
    private boolean isOfficial = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_totp_setup);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        user = auth.getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        txtSetupKey = findViewById(R.id.txtSetupKey);
        inputTotpCode = findViewById(R.id.inputTotpCode);
        btnOpenOtpApp = findViewById(R.id.btnOpenOtpApp);
        btnConfirmTotp = findViewById(R.id.btnConfirmTotp);
        progressBar = findViewById(R.id.progressBar);

        isOfficial = SessionManager.isOfficial(this, false);

        btnOpenOtpApp.setOnClickListener(v -> openInOtpApp());
        btnConfirmTotp.setOnClickListener(v -> confirmAndEnroll());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isOfficial) {
                    Toast.makeText(TotpSetupActivity.this, "Two-Factor Authentication setup is mandatory for officials.", Toast.LENGTH_SHORT).show();
                } else {
                    finish();
                }
            }
        });

        generateTotpSecret();
    }

    private void generateTotpSecret() {
        if (user == null) return;
        setLoading(true);

        user.getMultiFactor().getSession().addOnSuccessListener(session -> {
            TotpMultiFactorGenerator.generateSecret(session).addOnSuccessListener(secret -> {
                setLoading(false);
                this.totpSecret = secret;
                if (txtSetupKey != null) {
                    txtSetupKey.setText(secret.getSharedSecretKey());
                }
            }).addOnFailureListener(e -> {
                setLoading(false);
                Log.e(TAG, "Failed to generate secret", e);
                if (e.getMessage() != null && e.getMessage().toLowerCase().contains("recent")) {
                    auth.signOut();
                    Toast.makeText(this, "Please log in again to set up 2FA", Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                } else {
                    Toast.makeText(this, "Failed to generate 2FA secret: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }).addOnFailureListener(e -> {
            setLoading(false);
            Log.e(TAG, "Failed to get MFA session", e);
            if (e.getMessage() != null && e.getMessage().toLowerCase().contains("recent")) {
                auth.signOut();
                Toast.makeText(this, "Please log in again to set up 2FA", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(this, MainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "MFA Session Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openInOtpApp() {
        if (totpSecret == null || user == null) {
            Toast.makeText(this, "Secret not ready yet. Please wait.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String email = user.getEmail() != null ? user.getEmail() : "user@iserveko.com";
            String qrUrl = totpSecret.generateQrCodeUrl(email, "IServeKo");
            totpSecret.openInOtpApp(qrUrl);
        } catch (Exception e) {
            Log.e(TAG, "Failed to open OTP app", e);
            Toast.makeText(this, "Could not open OTP app automatically. Please copy the Setup Key manually.", Toast.LENGTH_LONG).show();
        }
    }

    private void confirmAndEnroll() {
        if (totpSecret == null || user == null) {
            Toast.makeText(this, "Secret not initialized.", Toast.LENGTH_SHORT).show();
            return;
        }

        String code = inputTotpCode.getText() != null ? inputTotpCode.getText().toString().trim() : "";
        if (code.length() != 6 || !code.matches("\\d{6}")) {
            inputTotpCode.setError("Enter the 6-digit code from your Authenticator app");
            return;
        }

        setLoading(true);
        MultiFactorAssertion assertion = TotpMultiFactorGenerator.getAssertionForEnrollment(totpSecret, code);

        user.getMultiFactor().enroll(assertion, "Authenticator")
                .addOnSuccessListener(aVoid -> {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("totpEnabled", true);

                    db.collection("users").document(user.getUid())
                            .update(updates)
                            .addOnSuccessListener(v -> completeTotpFlow())
                            .addOnFailureListener(e -> completeTotpFlow());
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Log.e(TAG, "Enrollment failed", e);
                    Toast.makeText(this, "Invalid verification code. Please try again: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void completeTotpFlow() {
        setLoading(false);
        Toast.makeText(this, "Two-Factor Authentication enabled successfully!", Toast.LENGTH_LONG).show();

        if (user == null) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    String role = doc.getString("role");
                    String status = doc.getString("status");
                    boolean officialRole = "official".equalsIgnoreCase(role) || "Official".equalsIgnoreCase(role) || "Barangay Official".equalsIgnoreCase(role);

                    Intent intent;
                    if (officialRole) {
                        if ("active".equalsIgnoreCase(status) || "approved".equalsIgnoreCase(status)) {
                            intent = new Intent(this, OfficialDashboardActivity.class);
                        } else {
                            intent = new Intent(this, PendingApprovalActivity.class);
                        }
                    } else {
                        intent = new Intent(this, ResidentDashboardActivity.class);
                    }
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Intent intent = new Intent(this, isOfficial ? PendingApprovalActivity.class : ResidentDashboardActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnConfirmTotp.setEnabled(!loading);
        btnOpenOtpApp.setEnabled(!loading);
        inputTotpCode.setEnabled(!loading);
    }
}
