package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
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

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class OtpVerificationActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText codeInput;
    private Button verifyButton;
    private TextView resendText, cancelText, txtSubtitle;
    private ProgressBar progressBar;

    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private String phone, role, fullName, email;

    private int wrongAttempts = 0;
    private static final int MAX_WRONG_ATTEMPTS = 3;
    private CountDownTimer resendTimer;
    private CountDownTimer lockTimer;
    private boolean isLocked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_otp_verification);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        verificationId = getIntent().getStringExtra("VERIFICATION_ID");
        phone = getIntent().getStringExtra("PHONE");
        role = getIntent().getStringExtra("ROLE");
        fullName = getIntent().getStringExtra("FULL_NAME");
        email = getIntent().getStringExtra("EMAIL");
        String autoCode = getIntent().getStringExtra("AUTO_CODE");

        codeInput = findViewById(R.id.codeInput);
        verifyButton = findViewById(R.id.verifyButton);
        resendText = findViewById(R.id.resendText);
        cancelText = findViewById(R.id.cancelText);
        txtSubtitle = findViewById(R.id.txtSubtitle);
        progressBar = findViewById(R.id.progressBar);

        if (phone != null && !phone.isEmpty()) {
            txtSubtitle.setText("Enter the 6-digit code sent to " + phone);
        }

        if (autoCode != null && !autoCode.isEmpty()) {
            codeInput.setText(autoCode);
            verifyCode(autoCode);
        }

        verifyButton.setOnClickListener(v -> {
            String code = codeInput.getText().toString().trim();
            if (code.length() != 6) {
                codeInput.setError("Enter the 6-digit verification code");
                return;
            }
            verifyCode(code);
        });

        resendText.setOnClickListener(v -> resendOtpCode());
        cancelText.setOnClickListener(v -> abandonVerificationAndCleanup());

        startResendTimer();
    }

    private void verifyCode(String code) {
        if (isLocked) {
            toast("Account verification temporarily locked due to too many failed attempts.");
            return;
        }
        if (verificationId == null || verificationId.isEmpty()) {
            toast("Verification ID missing. Please request a new code.");
            return;
        }

        setLoading(true);
        PhoneAuthCredential credential = PhoneAuthProvider.getCredential(verificationId, code);
        linkAndCompleteRegistration(credential);
    }

    private void linkAndCompleteRegistration(PhoneAuthCredential credential) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            setLoading(false);
            toast("Session expired. Please sign up again.");
            finishToLogin();
            return;
        }

        user.linkWithCredential(credential)
                .addOnSuccessListener(authResult -> {
                    // Successfully linked phone credential!
                    saveUserToFirestore(user.getUid());
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    wrongAttempts++;
                    if (wrongAttempts >= MAX_WRONG_ATTEMPTS) {
                        lockForFiveMinutes();
                    } else {
                        toast("Incorrect code (" + wrongAttempts + "/" + MAX_WRONG_ATTEMPTS + "): " + e.getMessage());
                        codeInput.setError("Invalid verification code");
                    }
                });
    }

    private void saveUserToFirestore(String uid) {
        boolean isOfficialRole = "official".equalsIgnoreCase(role) || "Official".equalsIgnoreCase(role) || "Barangay Official".equalsIgnoreCase(role);
        String roleStr = isOfficialRole ? "Official" : "Resident";

        Map<String, Object> userData = new HashMap<>();
        userData.put("uid", uid);
        userData.put("fullName", fullName != null ? fullName : "");
        userData.put("email", email != null ? email : "");
        userData.put("phone", phone != null ? phone : "");
        userData.put("mobileNumber", phone != null ? phone : "");
        userData.put("role", roleStr);
        userData.put("address", "");
        userData.put("emailVerified", false);
        userData.put("isApprovedOfficial", false);
        userData.put("twoFactorEnabled", false);
        userData.put("createdAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid)
                .set(userData)
                .addOnSuccessListener(aVoid -> {
                    setLoading(false);
                    SessionManager.saveUserSession(this, uid, fullName, email, "", phone, isOfficialRole);
                    toast("Registration successful!");

                    Intent intent;
                    if (isOfficialRole) {
                        intent = new Intent(this, OfficialDashboardActivity.class);
                    } else {
                        intent = new Intent(this, ResidentDashboardActivity.class);
                    }
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    Log.e("OtpVerification", "Failed to save user profile", e);
                    toast("Failed to save user profile: " + e.getMessage());
                });
    }

    private void resendOtpCode() {
        if (phone == null || phone.isEmpty()) return;
        setLoading(true);

        PhoneAuthOptions.Builder builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(phone)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(PhoneAuthCredential credential) {
                        setLoading(false);
                        linkAndCompleteRegistration(credential);
                    }

                    @Override
                    public void onVerificationFailed(FirebaseException e) {
                        setLoading(false);
                        toast("Resend failed: " + e.getMessage());
                    }

                    @Override
                    public void onCodeSent(String newVerificationId, PhoneAuthProvider.ForceResendingToken token) {
                        setLoading(false);
                        verificationId = newVerificationId;
                        resendToken = token;
                        toast("New verification code sent");
                        startResendTimer();
                    }
                });
        if (resendToken != null) {
            builder.setForceResendingToken(resendToken);
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build());
    }

    private void startResendTimer() {
        if (resendTimer != null) resendTimer.cancel();
        resendText.setEnabled(false);
        resendTimer = new CountDownTimer(60000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                resendText.setText("Resend code in " + (millisUntilFinished / 1000) + "s");
            }

            @Override
            public void onFinish() {
                resendText.setText("Resend Code");
                resendText.setEnabled(true);
            }
        }.start();
    }

    private void lockForFiveMinutes() {
        isLocked = true;
        verifyButton.setEnabled(false);
        if (lockTimer != null) lockTimer.cancel();

        lockTimer = new CountDownTimer(300000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                long mins = millisUntilFinished / 60000;
                long secs = (millisUntilFinished % 60000) / 1000;
                verifyButton.setText(String.format("Locked (%d:%02d)", mins, secs));
            }

            @Override
            public void onFinish() {
                isLocked = false;
                wrongAttempts = 0;
                verifyButton.setEnabled(true);
                verifyButton.setText("Verify Code");
            }
        }.start();
        toast("Too many incorrect attempts. Locked for 5 minutes.");
    }

    private void abandonVerificationAndCleanup() {
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            user.delete().addOnCompleteListener(task -> {
                auth.signOut();
                finishToLogin();
            });
        } else {
            auth.signOut();
            finishToLogin();
        }
    }

    private void finishToLogin() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        verifyButton.setEnabled(!loading && !isLocked);
        codeInput.setEnabled(!loading);
        cancelText.setEnabled(!loading);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        if (resendTimer != null) resendTimer.cancel();
        if (lockTimer != null) lockTimer.cancel();
        super.onDestroy();
    }
}
