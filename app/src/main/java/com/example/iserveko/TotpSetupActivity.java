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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

public class TotpSetupActivity extends AppCompatActivity {

    private static final String TAG = "TotpSetupActivity";
    private static final int SECRET_BYTES = 20; // 160-bit = standard for TOTP

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private FirebaseUser user;

    private TextView txtSetupKey;
    private EditText inputTotpCode;
    private Button btnOpenOtpApp, btnConfirmTotp;
    private ProgressBar progressBar;

    /** The raw Base32-encoded TOTP secret generated for this session. */
    private String generatedSecret;

    /** Whether this activity was launched from Profile (true) vs post-login flow (false). */
    private boolean launchedFromProfile = false;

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

        launchedFromProfile = getIntent().getBooleanExtra("FROM_PROFILE", false);

        txtSetupKey = findViewById(R.id.txtSetupKey);
        inputTotpCode = findViewById(R.id.inputTotpCode);
        btnOpenOtpApp = findViewById(R.id.btnOpenOtpApp);
        btnConfirmTotp = findViewById(R.id.btnConfirmTotp);
        progressBar = findViewById(R.id.progressBar);

        // Back-press handling
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (launchedFromProfile) {
                            finish(); // return to Profile
                        } else {
                            Toast.makeText(TotpSetupActivity.this,
                                    "Please complete 2FA setup or use the app menu.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });

        btnOpenOtpApp.setOnClickListener(v -> openInOtpApp());
        btnConfirmTotp.setOnClickListener(v -> confirmAndSave());

        // Wire AppBar back button (visible only when launched from Profile)
        View btnTotpBack = findViewById(R.id.btnTotpBack);
        if (btnTotpBack != null) {
            btnTotpBack.setVisibility(launchedFromProfile ? View.VISIBLE : View.GONE);
            btnTotpBack.setOnClickListener(v -> finish());
        }

        generateAndDisplaySecret();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Secret generation
    // ─────────────────────────────────────────────────────────────────────────

    private void generateAndDisplaySecret() {
        // Generate a cryptographically-random Base32 TOTP secret on-device
        generatedSecret = generateBase32Secret(SECRET_BYTES);
        if (txtSetupKey != null) {
            txtSetupKey.setText(generatedSecret);
        }
    }

    /** Generates a random Base32-encoded string of {@code numBytes} random bytes. */
    private static String generateBase32Secret(int numBytes) {
        final String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        byte[] random = new byte[numBytes];
        new SecureRandom().nextBytes(random);

        StringBuilder sb = new StringBuilder();
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : random) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                sb.append(alphabet.charAt((buffer >> (bitsLeft - 5)) & 31));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            sb.append(alphabet.charAt((buffer << (5 - bitsLeft)) & 31));
        }
        return sb.toString();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Open authenticator app
    // ─────────────────────────────────────────────────────────────────────────

    private void openInOtpApp() {
        if (generatedSecret == null || user == null) {
            Toast.makeText(this, "Secret not ready. Please wait.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String email = user.getEmail() != null ? user.getEmail() : "user@iserveko.com";
            // Build the otpauth:// URI that authenticator apps understand
            String otpauthUri = "otpauth://totp/IServeKo%3A"
                    + android.net.Uri.encode(email)
                    + "?secret=" + generatedSecret
                    + "&issuer=IServeKo"
                    + "&algorithm=SHA1"
                    + "&digits=6"
                    + "&period=30";

            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(otpauthUri));
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Could not open authenticator app", e);
            Toast.makeText(this,
                    "Could not open OTP app automatically.\nPlease copy the Setup Key and enter it manually in your Authenticator app.",
                    Toast.LENGTH_LONG).show();
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Confirm and save to Firestore
    // ─────────────────────────────────────────────────────────────────────────

    private void confirmAndSave() {
        if (generatedSecret == null || user == null) {
            Toast.makeText(this, "Secret not initialized.", Toast.LENGTH_SHORT).show();
            return;
        }

        String code = inputTotpCode.getText() != null ? inputTotpCode.getText().toString().trim() : "";
        if (code.length() != 6 || !code.matches("\\d{6}")) {
            inputTotpCode.setError("Enter the 6-digit code from your Authenticator app");
            return;
        }

        // Validate that the code matches the generated secret before saving
        if (!TotpUtil.isValidTotp(generatedSecret, code)) {
            inputTotpCode.setError("Code does not match. Check your Authenticator app and try again.");
            Toast.makeText(this, "Invalid code. Make sure you scanned / entered the Setup Key correctly.", Toast.LENGTH_LONG).show();
            return;
        }

        setLoading(true);

        // Save totpSecret inside private subcollection users/{uid}/private/security
        // and set twoFactorEnabled = true on users/{uid} (never store totpSecret on users/{uid})
        Map<String, Object> securityData = new HashMap<>();
        securityData.put("totpSecret", generatedSecret);
        securityData.put("updatedAt", FieldValue.serverTimestamp());

        Map<String, Object> userUpdates = new HashMap<>();
        userUpdates.put("twoFactorEnabled", true);
        userUpdates.put("updatedAt", FieldValue.serverTimestamp());

        com.google.firebase.firestore.WriteBatch batch = db.batch();
        batch.set(
                db.collection("users").document(user.getUid())
                        .collection("private").document("security"),
                securityData
        );
        batch.update(
                db.collection("users").document(user.getUid()),
                userUpdates
        );

        batch.commit()
                .addOnSuccessListener(aVoid -> {
                    setLoading(false);
                    Toast.makeText(this, "Two-Factor Authentication enabled successfully!", Toast.LENGTH_LONG).show();
                    if (launchedFromProfile) {
                        // Return to Profile so user can see updated status
                        finish();
                    } else {
                        navigateToDashboardAfterSetup();
                    }
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Log.e(TAG, "Failed to save 2FA settings", e);
                    Toast.makeText(this, "Failed to save 2FA settings: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void navigateToDashboardAfterSetup() {
        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    String role = doc.getString("role");
                    Boolean approved = doc.getBoolean("isApprovedOfficial");
                    boolean isApprovedOfficial = approved != null && approved;

                    boolean isOfficialRole = role != null && (
                            role.equalsIgnoreCase("official")
                                    || role.equalsIgnoreCase("barangay_official")
                                    || role.equalsIgnoreCase("Barangay Official"));

                    boolean isEffectiveOfficial = isOfficialRole && isApprovedOfficial;
                    boolean isPendingOfficial = isOfficialRole && !isApprovedOfficial;
                    SessionManager.setPendingOfficial(this, isPendingOfficial);

                    Intent intent = new Intent(
                            this,
                            isEffectiveOfficial ? OfficialDashboardActivity.class : ResidentDashboardActivity.class
                    );
                    if (!isEffectiveOfficial) {
                        intent.putExtra("IS_PENDING_OFFICIAL", isPendingOfficial);
                    }
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    // Fallback: go to resident dashboard
                    Intent intent = new Intent(this, ResidentDashboardActivity.class);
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
