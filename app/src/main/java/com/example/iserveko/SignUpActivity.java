package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class SignUpActivity extends AppCompatActivity {

    private static final String TAG = "SignUpActivity";

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private RadioGroup roleRadioGroup;
    private RadioButton radioResident, radioOfficial;
    private EditText fullNameInput, emailInput, phoneInput, addressInput, passwordInput, confirmPasswordInput;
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
        db = FirebaseFirestore.getInstance();

        btnBack = findViewById(R.id.btnBack);
        roleRadioGroup = findViewById(R.id.roleRadioGroup);
        radioResident = findViewById(R.id.radioResident);
        radioOfficial = findViewById(R.id.radioOfficial);
        fullNameInput = findViewById(R.id.fullNameInput);
        emailInput = findViewById(R.id.emailInput);
        phoneInput = findViewById(R.id.phoneInput);
        addressInput = findViewById(R.id.addressInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        btnRegister = findViewById(R.id.btnRegister);
        progressBar = findViewById(R.id.progressBar);

        btnBack.setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> attemptSignUp());
    }

    private void attemptSignUp() {
        String name = fullNameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        String phoneRaw = phoneInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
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

        if (address.isEmpty() || address.length() < 8) {
            addressInput.setError("Address is required and must be at least 8 characters");
            isValid = false;
        } else {
            addressInput.setError(null);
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

        String role = (roleRadioGroup.getCheckedRadioButtonId() == R.id.radioOfficial)
                ? "barangay_official"
                : "resident";

        setLoading(true);

        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = auth.getCurrentUser();
                    if (user == null) {
                        setLoading(false);
                        toast("Registration failed. Please try again.");
                        return;
                    }

                    String uid = user.getUid();
                    Map<String, Object> userData = new HashMap<>();
                    userData.put("uid", uid);
                    userData.put("role", role);
                    userData.put("isApprovedOfficial", false);
                    userData.put("fullName", name);
                    userData.put("email", email);
                    userData.put("mobileNumber", normalizedPhone);
                    userData.put("address", address);
                    userData.put("emailVerified", false);
                    userData.put("twoFactorEnabled", false);
                    userData.put("accountStatus", "active");
                    userData.put("createdAt", FieldValue.serverTimestamp());
                    userData.put("updatedAt", FieldValue.serverTimestamp());
                    userData.put("lastLoginAt", FieldValue.serverTimestamp());

                    db.collection("users").document(uid)
                            .set(userData)
                            .addOnSuccessListener(aVoid -> {
                                setLoading(false);
                                boolean isPendingOfficial = "barangay_official".equals(role);
                                SessionManager.saveUserSession(
                                        this, uid, name, email, address, normalizedPhone, false);
                                SessionManager.setPendingOfficial(this, isPendingOfficial);

                                if (isPendingOfficial) {
                                    toast("Account created! Official account pending Barangay Admin verification.");
                                } else {
                                    toast("Account created! Welcome to IServeKo.");
                                }

                                Intent intent = new Intent(this, ResidentDashboardActivity.class);
                                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                intent.putExtra("EMAIL", email);
                                intent.putExtra("IS_PENDING_OFFICIAL", isPendingOfficial);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                setLoading(false);
                                Log.e(TAG, "Failed to save user profile", e);
                                user.delete().addOnCompleteListener(t -> auth.signOut());
                                toast("Failed to create profile: " + e.getMessage());
                            });
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthUserCollisionException) {
                        emailInput.setError("Email already in use");
                        toast("Email already in use");
                    } else if (e instanceof FirebaseAuthWeakPasswordException) {
                        passwordInput.setError("Password is too weak");
                        toast("Password is too weak");
                    } else if (e instanceof FirebaseNetworkException) {
                        toast("Network error. Please check your connection and try again.");
                    } else {
                        toast("Sign up failed: " + e.getMessage());
                    }
                });
    }

    private String normalizePhone(String raw) {
        return UserProfileRepository.normalizeMobileNumber(raw);
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnRegister.setEnabled(!loading);
        btnRegister.setText(loading ? "Creating Account..." : "Create Account");
        fullNameInput.setEnabled(!loading);
        emailInput.setEnabled(!loading);
        phoneInput.setEnabled(!loading);
        addressInput.setEnabled(!loading);
        passwordInput.setEnabled(!loading);
        confirmPasswordInput.setEnabled(!loading);
        roleRadioGroup.setEnabled(!loading);
        if (radioResident != null) radioResident.setEnabled(!loading);
        if (radioOfficial != null) radioOfficial.setEnabled(!loading);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
