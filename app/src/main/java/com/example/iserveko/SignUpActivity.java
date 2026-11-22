package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.FirebaseException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;

import java.util.concurrent.TimeUnit;

public class SignUpActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private RadioGroup roleRadioGroup;
    private EditText fullNameInput, emailInput, phoneInput, passwordInput, confirmPasswordInput;
    private Button btnRegister;
    private ProgressBar progressBar;
    private TextView btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_sign_up);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();

        btnBack = findViewById(R.id.btnBack);
        roleRadioGroup = findViewById(R.id.roleRadioGroup);
        fullNameInput = findViewById(R.id.fullNameInput);
        emailInput = findViewById(R.id.emailInput);
        phoneInput = findViewById(R.id.phoneInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        btnRegister = findViewById(R.id.btnRegister);
        progressBar = findViewById(R.id.progressBar);

        btnBack.setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> attemptSignUp());
    }

    private void attemptSignUp() {
        String name = fullNameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String phoneRaw = phoneInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String confirmPassword = confirmPasswordInput.getText().toString();

        boolean isValid = true;

        if (name.isEmpty()) {
            fullNameInput.setError("Full name cannot be empty");
            isValid = false;
        } else {
            fullNameInput.setError(null);
        }

        if (email.isEmpty()) {
            emailInput.setError("Email cannot be empty");
            isValid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email address");
            isValid = false;
        } else {
            emailInput.setError(null);
        }

        String normalizedPhone = normalizePhone(phoneRaw);
        if (normalizedPhone == null) {
            phoneInput.setError("Enter a valid PH mobile number (e.g. 09XXXXXXXXX or +639XXXXXXXXX)");
            isValid = false;
        } else {
            phoneInput.setError(null);
        }

        if (password.isEmpty()) {
            passwordInput.setError("Password cannot be empty");
            isValid = false;
        } else if (!password.matches("^(?=.*[A-Za-z])(?=.*\\d).{8,}$")) {
            passwordInput.setError("Password must be at least 8 characters with 1 letter and 1 number");
            isValid = false;
        } else {
            passwordInput.setError(null);
        }

        if (confirmPassword.isEmpty()) {
            confirmPasswordInput.setError("Please confirm your password");
            isValid = false;
        } else if (!confirmPassword.equals(password)) {
            confirmPasswordInput.setError("Passwords do not match");
            isValid = false;
        } else {
            confirmPasswordInput.setError(null);
        }

        if (!isValid) return;

        String role = (roleRadioGroup.getCheckedRadioButtonId() == R.id.radioOfficial) ? "official" : "resident";

        setLoading(true);

        // Step 4 & 5: Create account with email & password, then verify phone
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    // Send SMS OTP
                    sendSmsOtp(normalizedPhone, role, name, email);
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthUserCollisionException) {
                        emailInput.setError("Email already in use");
                        toast("Email already in use");
                    } else {
                        toast("Sign up failed: " + e.getMessage());
                    }
                });
    }

    private void sendSmsOtp(String phoneE164, String role, String fullName, String email) {
        PhoneAuthOptions.Builder builder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(phoneE164)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(com.google.firebase.auth.PhoneAuthCredential credential) {
                        // Auto-retrieval / instant verification
                        setLoading(false);
                        proceedToOtpVerification("", phoneE164, role, fullName, email, credential.getSmsCode());
                    }

                    @Override
                    public void onVerificationFailed(FirebaseException e) {
                        setLoading(false);
                        // If phone verification fails, rollback (delete auth user)
                        if (auth.getCurrentUser() != null) {
                            auth.getCurrentUser().delete();
                        }
                        toast("SMS Verification Failed: " + e.getMessage());
                    }

                    @Override
                    public void onCodeSent(String verificationId, PhoneAuthProvider.ForceResendingToken token) {
                        setLoading(false);
                        proceedToOtpVerification(verificationId, phoneE164, role, fullName, email, null);
                    }
                });
        PhoneAuthProvider.verifyPhoneNumber(builder.build());
    }

    private void proceedToOtpVerification(String verificationId, String phone, String role, String fullName, String email, String autoCode) {
        Intent intent = new Intent(this, OtpVerificationActivity.class);
        intent.putExtra("VERIFICATION_ID", verificationId);
        intent.putExtra("PHONE", phone);
        intent.putExtra("ROLE", role);
        intent.putExtra("FULL_NAME", fullName);
        intent.putExtra("EMAIL", email);
        if (autoCode != null) {
            intent.putExtra("AUTO_CODE", autoCode);
        }
        startActivity(intent);
        finish();
    }

    private String normalizePhone(String raw) {
        if (raw == null) return null;
        String rawPhone = raw.trim();
        String phone = rawPhone.startsWith("0") ? "+63" + rawPhone.substring(1) : rawPhone;
        if (!phone.startsWith("+")) {
            if (phone.startsWith("63")) phone = "+" + phone;
            else phone = "+63" + phone;
        }
        if (phone.matches("\\+639\\d{9}")) return phone;
        return null;
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRegister.setEnabled(!loading);
        fullNameInput.setEnabled(!loading);
        emailInput.setEnabled(!loading);
        phoneInput.setEnabled(!loading);
        passwordInput.setEnabled(!loading);
        confirmPasswordInput.setEnabled(!loading);
        roleRadioGroup.setEnabled(!loading);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
