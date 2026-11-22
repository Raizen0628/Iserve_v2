package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthMultiFactorException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.MultiFactorAssertion;
import com.google.firebase.auth.MultiFactorInfo;
import com.google.firebase.auth.MultiFactorResolver;
import com.google.firebase.auth.TotpMultiFactorGenerator;
import com.google.firebase.auth.TotpMultiFactorInfo;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText usernameInput, passwordInput;
    private CheckBox rememberCheckBox;
    private TextView togglePassword, forgotPasswordText, signupText;
    private Button loginButton;
    private ProgressBar progressBar;

    private boolean passwordVisible = false;
    private int failedLoginAttempts = 0;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private CountDownTimer lockoutTimer;
    private boolean isLocked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        // Check Auto-login: if FirebaseUser is already signed in, route directly
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            routeAfterLogin(currentUser);
            return;
        }

        bindViews();

        if (SessionManager.isRememberMeChecked(this)) {
            String savedEmail = SessionManager.getRememberedEmail(this);
            if (!savedEmail.isEmpty()) {
                usernameInput.setText(savedEmail);
                rememberCheckBox.setChecked(true);
            }
        }

        togglePassword.setOnClickListener(v -> togglePasswordVisibility());
        loginButton.setOnClickListener(v -> attemptEmailLogin());
        forgotPasswordText.setOnClickListener(v -> sendPasswordReset());
        signupText.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, SignUpActivity.class)));
    }

    private void bindViews() {
        usernameInput = findViewById(R.id.username_input);
        passwordInput = findViewById(R.id.password_input);
        togglePassword = findViewById(R.id.togglePassword);
        rememberCheckBox = findViewById(R.id.checkBox);
        forgotPasswordText = findViewById(R.id.forgotPasswordText);
        loginButton = findViewById(R.id.button);
        progressBar = findViewById(R.id.progressBar);
        signupText = findViewById(R.id.signupText);

        View panelMobile = findViewById(R.id.panelMobile);
        if (panelMobile != null) panelMobile.setVisibility(View.GONE);
        View tabEmail = findViewById(R.id.tabEmail);
        if (tabEmail != null) tabEmail.setVisibility(View.GONE);
        View tabMobile = findViewById(R.id.tabMobile);
        if (tabMobile != null) tabMobile.setVisibility(View.GONE);
    }

    private void togglePasswordVisibility() {
        passwordVisible = !passwordVisible;
        passwordInput.setTransformationMethod(passwordVisible
                ? HideReturnsTransformationMethod.getInstance()
                : PasswordTransformationMethod.getInstance());
        passwordInput.setSelection(passwordInput.getText().length());
        togglePassword.setText(passwordVisible ? "HIDE" : "SHOW");
    }

    private void setLoadingState(boolean isLoading) {
        progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        usernameInput.setEnabled(!isLoading && !isLocked);
        passwordInput.setEnabled(!isLoading && !isLocked);
        rememberCheckBox.setEnabled(!isLoading && !isLocked);
        loginButton.setEnabled(!isLoading && !isLocked);
        loginButton.setText(isLoading ? "Signing In..." : getString(R.string.login));
        signupText.setEnabled(!isLoading);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void attemptEmailLogin() {
        if (isLocked) {
            toast("Too many failed attempts. Please wait for the timer to expire.");
            return;
        }

        String email = usernameInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        boolean isValid = true;
        if (email.isEmpty()) {
            usernameInput.setError("Email cannot be empty");
            isValid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            usernameInput.setError("Enter a valid email address");
            isValid = false;
        } else {
            usernameInput.setError(null);
        }

        if (password.isEmpty()) {
            passwordInput.setError("Password cannot be empty");
            isValid = false;
        } else {
            passwordInput.setError(null);
        }

        if (!isValid) return;

        setLoadingState(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    failedLoginAttempts = 0;
                    FirebaseUser user = auth.getCurrentUser();
                    if (user != null) {
                        routeAfterLogin(user);
                    } else {
                        setLoadingState(false);
                        toast("Authentication failed.");
                    }
                })
                .addOnFailureListener(e -> {
                    if (e instanceof FirebaseAuthMultiFactorException) {
                        setLoadingState(false);
                        failedLoginAttempts = 0;
                        handleMfaChallenge((FirebaseAuthMultiFactorException) e);
                    } else {
                        setLoadingState(false);
                        failedLoginAttempts++;
                        if (failedLoginAttempts >= MAX_FAILED_ATTEMPTS) {
                            lockoutLoginButton();
                        } else {
                            showAuthError(e);
                        }
                    }
                });
    }

    private void handleMfaChallenge(FirebaseAuthMultiFactorException mfaException) {
        MultiFactorResolver resolver = mfaException.getResolver();
        if (resolver == null) {
            toast("2FA error. Please try again.");
            return;
        }

        MultiFactorInfo totpHint = null;
        for (MultiFactorInfo info : resolver.getHints()) {
            if (info instanceof TotpMultiFactorInfo) {
                totpHint = info;
                break;
            }
        }

        if (totpHint == null) {
            toast("No TOTP factor found for account.");
            return;
        }

        final MultiFactorInfo finalHint = totpHint;

        EditText inputCode = new EditText(this);
        inputCode.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        inputCode.setHint("6-Digit Code");
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);

        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(inputCode);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Two-Factor Verification")
                .setMessage("Enter the 6-digit code from your Authenticator app:")
                .setView(frame)
                .setPositiveButton("Verify", null)
                .setNegativeButton("Cancel", (d, w) -> auth.signOut())
                .setCancelable(false)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String code = inputCode.getText() != null ? inputCode.getText().toString().trim() : "";
            if (code.length() != 6 || !code.matches("\\d{6}")) {
                inputCode.setError("Enter a valid 6-digit code");
                return;
            }

            dialog.dismiss();
            setLoadingState(true);

            MultiFactorAssertion assertion = TotpMultiFactorGenerator.getAssertionForSignIn(finalHint.getUid(), code);
            resolver.resolveSignIn(assertion)
                    .addOnSuccessListener(authResult -> {
                        FirebaseUser user = authResult.getUser();
                        if (user != null) {
                            routeAfterLogin(user);
                        } else {
                            setLoadingState(false);
                            toast("2FA Sign in failed.");
                        }
                    })
                    .addOnFailureListener(err -> {
                        setLoadingState(false);
                        Log.e(TAG, "TOTP 2FA Verification failed", err);
                        toast("Invalid code. Please try again.");
                    });
        });
    }

    private void routeAfterLogin(FirebaseUser user) {
        if (user == null) {
            setLoadingState(false);
            return;
        }

        setLoadingState(true);

        user.reload().addOnCompleteListener(task -> {
            if (!user.isEmailVerified()) {
                setLoadingState(false);
                toast("Please verify your email before continuing.");
                Intent intent = new Intent(this, VerifyEmailActivity.class);
                startActivity(intent);
                finish();
                return;
            }

            String uid = user.getUid();
            boolean remember = rememberCheckBox != null && rememberCheckBox.isChecked();

            db.collection("users").document(uid).get()
                    .addOnSuccessListener(doc -> {
                        if (!doc.exists()) {
                            createDefaultProfileAndRoute(user, remember);
                            return;
                        }

                        setLoadingState(false);
                        String role = doc.getString("role");
                        if (role == null) role = doc.getString("Role");
                        String status = doc.getString("status");

                        boolean isOfficialRole = "official".equalsIgnoreCase(role) || "Official".equalsIgnoreCase(role) || "Barangay Official".equalsIgnoreCase(role);

                        String fullName = doc.getString("fullName");
                        if (fullName == null || fullName.isEmpty()) fullName = doc.getString("first_name");
                        if (fullName == null || fullName.isEmpty()) fullName = getDefaultName(user);

                        String email = doc.getString("email");
                        if (email == null || email.isEmpty()) email = user.getEmail() != null ? user.getEmail() : "";

                        String address = doc.getString("address");
                        if (address == null) address = "";

                        String phone = doc.getString("phone");
                        if (phone == null || phone.isEmpty()) phone = doc.getString("mobile");
                        if (phone == null) phone = "";

                        SessionManager.saveUserSession(this, uid, fullName, email, address, phone, isOfficialRole);
                        if (remember) {
                            SessionManager.setRememberedCredentials(this, email, true);
                        }

                        // Resuming incomplete sign-up step 7: if no enrolled factor -> TotpSetupActivity for all roles
                        if (user.getMultiFactor().getEnrolledFactors().isEmpty()) {
                            Intent intent = new Intent(this, TotpSetupActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                            return;
                        }

                        if (isOfficialRole) {
                            if (status != null && !"active".equalsIgnoreCase(status) && !"approved".equalsIgnoreCase(status)) {
                                toast("Account pending approval");
                                startActivity(new Intent(this, PendingApprovalActivity.class));
                                finish();
                                return;
                            }

                            startActivity(new Intent(this, OfficialDashboardActivity.class));
                        } else {
                            startActivity(new Intent(this, ResidentDashboardActivity.class));
                        }
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        setLoadingState(false);
                        Log.e(TAG, "Database error", e);
                        toast("Database error: " + e.getMessage());
                    });
        });
    }

    private String getDefaultName(FirebaseUser user) {
        if (user == null) return "Resident";
        String displayName = user.getDisplayName();
        if (displayName != null && !displayName.trim().isEmpty()) {
            return displayName.trim();
        }
        String email = user.getEmail();
        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf("@"));
        }
        return "Resident";
    }

    private void createDefaultProfileAndRoute(FirebaseUser user, boolean rememberMe) {
        String uid = user.getUid();
        String name = getDefaultName(user);
        String email = user.getEmail() != null ? user.getEmail() : "";
        String phone = user.getPhoneNumber() != null ? user.getPhoneNumber() : "";

        Map<String, Object> defaultDoc = new HashMap<>();
        defaultDoc.put("uid", uid);
        defaultDoc.put("fullName", name);
        defaultDoc.put("email", email);
        defaultDoc.put("phone", phone);
        defaultDoc.put("role", "resident");
        defaultDoc.put("status", "active");
        defaultDoc.put("phoneVerified", false);
        defaultDoc.put("totpEnabled", false);
        defaultDoc.put("address", "");
        defaultDoc.put("createdAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).set(defaultDoc)
                .addOnSuccessListener(aVoid -> {
                    setLoadingState(false);
                    SessionManager.saveUserSession(this, uid, name, email, "", phone, false);
                    if (rememberMe) {
                        SessionManager.setRememberedCredentials(this, email, true);
                    }

                    if (user.getMultiFactor().getEnrolledFactors().isEmpty()) {
                        Intent intent = new Intent(this, TotpSetupActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                        return;
                    }

                    startActivity(new Intent(this, ResidentDashboardActivity.class));
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    Log.e(TAG, "Failed to create default profile", e);
                    toast("Failed to create user profile: " + e.getMessage());
                });
    }

    private void lockoutLoginButton() {
        isLocked = true;
        loginButton.setEnabled(false);
        if (lockoutTimer != null) lockoutTimer.cancel();

        lockoutTimer = new CountDownTimer(60000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                loginButton.setText("Locked (" + (millisUntilFinished / 1000) + "s)");
            }

            @Override
            public void onFinish() {
                isLocked = false;
                failedLoginAttempts = 0;
                loginButton.setEnabled(true);
                loginButton.setText(getString(R.string.login));
            }
        }.start();
        toast("Too many failed login attempts. Button disabled for 60 seconds.");
    }

    private void sendPasswordReset() {
        String email = usernameInput.getText().toString().trim();
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            usernameInput.setError("Enter your email first");
            usernameInput.requestFocus();
            return;
        }
        setLoadingState(true);
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(v -> {
                    setLoadingState(false);
                    toast("Password reset link sent to " + email);
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    showAuthError(e);
                });
    }

    private void showAuthError(Exception e) {
        String msg;
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            msg = "Invalid email or password.";
        } else if (e instanceof FirebaseTooManyRequestsException) {
            msg = "Too many requests. Please try again later.";
        } else if (e instanceof FirebaseNetworkException) {
            msg = "Network error. Check your connection.";
        } else {
            msg = "Sign in failed: " + e.getMessage();
        }
        toast(msg);
    }

    @Override
    protected void onDestroy() {
        if (lockoutTimer != null) lockoutTimer.cancel();
        super.onDestroy();
    }
}
