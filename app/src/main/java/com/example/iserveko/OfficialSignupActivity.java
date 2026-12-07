package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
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
import java.util.Map;

public class OfficialSignupActivity extends AppCompatActivity {

    private static final String TAG = "OfficialSignupActivity";
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText firstName, middleName, lastName, emailInput, mobileInput, addressInput, passwordInput, confirmInput;
    private Spinner positionSpinner;
    private Button registerButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_official_signup);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        TextView backButton = findViewById(R.id.btnBack);
        firstName = findViewById(R.id.first_name_input);
        middleName = findViewById(R.id.middle_name_input);
        lastName = findViewById(R.id.last_name_input);
        emailInput = findViewById(R.id.email_input);
        mobileInput = findViewById(R.id.mobile_input);
        addressInput = findViewById(R.id.address_input);
        positionSpinner = findViewById(R.id.position_spinner);
        passwordInput = findViewById(R.id.password_input);
        confirmInput = findViewById(R.id.confirm_password_input);
        registerButton = findViewById(R.id.btnRegister);

        String[] positions = {"Barangay Captain", "Kagawad", "Secretary", "Treasurer"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, positions);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        positionSpinner.setAdapter(adapter);

        if (backButton != null) {
            backButton.setOnClickListener(v -> finish());
        }

        registerButton.setOnClickListener(v -> attemptRegister());
    }

    private void attemptRegister() {
        String first = firstName.getText().toString().trim();
        String middle = middleName.getText().toString().trim();
        String last = lastName.getText().toString().trim();
        String email = emailInput.getText().toString().trim().toLowerCase();
        String mobileRaw = mobileInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String position = positionSpinner.getSelectedItem() != null
                ? positionSpinner.getSelectedItem().toString() : "";
        String pass = passwordInput.getText().toString();
        String confirm = confirmInput.getText().toString();

        if (first.isEmpty() || last.isEmpty() || email.isEmpty() || mobileRaw.isEmpty() || address.isEmpty() || pass.isEmpty() || confirm.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show();
            if (address.isEmpty()) addressInput.setError("Address is required");
            return;
        }

        if (address.length() < 8) {
            addressInput.setError("Address is required and must be at least 8 characters");
            addressInput.requestFocus();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email address");
            emailInput.requestFocus();
            return;
        }

        String mobile = normalizePhone(mobileRaw);
        if (mobile == null) {
            mobileInput.setError("Enter a valid PH mobile number (e.g. 09XXXXXXXXX or +639XXXXXXXXX)");
            mobileInput.requestFocus();
            return;
        }

        if (pass.length() < 8 || !pass.matches("^(?=.*[A-Za-z])(?=.*\\d).{8,}$")) {
            passwordInput.setError("Password must be at least 8 characters with 1 letter and 1 number");
            passwordInput.requestFocus();
            return;
        }

        if (!pass.equals(confirm)) {
            confirmInput.setError("Passwords do not match");
            confirmInput.requestFocus();
            return;
        }

        setLoading(true);

        final String finalEmail = email;
        final String finalMobile = mobile;
        final String finalAddress = address;
        final String finalPosition = position;

        auth.createUserWithEmailAndPassword(email, pass)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser user = auth.getCurrentUser();
                    if (user == null) {
                        setLoading(false);
                        Toast.makeText(this, "Registration failed. Please try again.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String uid = user.getUid();
                    String fullName = first + (middle.isEmpty() ? " " : " " + middle + " ") + last;
                    fullName = fullName.trim();

                    Map<String, Object> profile = new HashMap<>();
                    profile.put("uid", uid);
                    profile.put("role", "barangay_official");
                    profile.put("isApprovedOfficial", false);
                    profile.put("fullName", fullName);
                    profile.put("email", finalEmail);
                    profile.put("mobileNumber", finalMobile);
                    profile.put("address", finalAddress);
                    profile.put("position", finalPosition);
                    profile.put("emailVerified", false);
                    profile.put("twoFactorEnabled", false);
                    profile.put("accountStatus", "active");
                    profile.put("createdAt", FieldValue.serverTimestamp());
                    profile.put("updatedAt", FieldValue.serverTimestamp());
                    profile.put("lastLoginAt", FieldValue.serverTimestamp());

                    final String finalFullName = fullName;

                    db.collection("users").document(uid)
                            .set(profile)
                            .addOnSuccessListener(aVoid -> {
                                setLoading(false);
                                SessionManager.saveUserSession(this, uid, finalFullName, finalEmail, finalAddress, finalMobile, false);
                                SessionManager.setPendingOfficial(this, true);
                                Toast.makeText(this, "Account created! Official account pending Barangay Admin verification.", Toast.LENGTH_LONG).show();
                                Intent intent = new Intent(this, ResidentDashboardActivity.class);
                                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                intent.putExtra("EMAIL", finalEmail);
                                intent.putExtra("IS_PENDING_OFFICIAL", true);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                setLoading(false);
                                Log.e(TAG, "Failed to save profile", e);
                                // Roll back Auth user to avoid orphaned account
                                user.delete();
                                Toast.makeText(this, "Failed to create account. Please try again.", Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    showAuthError(e);
                });
    }

    private String normalizePhone(String raw) {
        return UserProfileRepository.normalizeMobileNumber(raw);
    }

    private void setLoading(boolean loading) {
        registerButton.setEnabled(!loading);
        registerButton.setText(loading ? "Creating Account..." : "Create Account");
    }

    private void showAuthError(Exception e) {
        String msg;
        if (e instanceof FirebaseAuthUserCollisionException) {
            msg = "This email is already registered.";
        } else if (e instanceof FirebaseAuthWeakPasswordException) {
            msg = "Password is too weak.";
        } else if (e instanceof FirebaseNetworkException) {
            msg = "Check your connection and try again.";
        } else {
            msg = "Registration failed: " + e.getMessage();
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
