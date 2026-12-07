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
import android.widget.FrameLayout;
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
import com.google.firebase.auth.FirebaseUser;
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
    private boolean screenActive = false;
    private AlertDialog totpDialog;
    private boolean totpDialogShown = false;
    private int totpAttempts = 0;
    private static final int MAX_TOTP_ATTEMPTS = 5;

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

        // A persisted Firebase session is not proof that this device passed 2FA.
        // Bind the normal login screen first; route only after the session policy check.
        FirebaseUser currentUser = auth.getCurrentUser();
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

        if (currentUser != null) {
            routeAfterLogin(currentUser, false, false);
        }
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
        if (progressBar != null) progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        if (usernameInput != null) usernameInput.setEnabled(!isLoading && !isLocked);
        if (passwordInput != null) passwordInput.setEnabled(!isLoading && !isLocked);
        if (rememberCheckBox != null) rememberCheckBox.setEnabled(!isLoading && !isLocked);
        if (loginButton != null) {
            loginButton.setEnabled(!isLoading && !isLocked);
            loginButton.setText(isLoading ? "Signing In..." : getString(R.string.login));
        }
        if (signupText != null) signupText.setEnabled(!isLoading);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void attemptEmailLogin() {
        if (isLocked) {
            toast("Too many failed attempts. Please wait for the timer to expire.");
            return;
        }

        String email = usernameInput.getText().toString().trim().toLowerCase();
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

        boolean remember = rememberCheckBox != null && rememberCheckBox.isChecked();

        setLoadingState(true);
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    failedLoginAttempts = 0;
                    FirebaseUser user = auth.getCurrentUser();
                    if (user != null) {
                        if (remember) {
                            SessionManager.setRememberedCredentials(this, email, true);
                        }
                        routeAfterLogin(user, remember, true);
                    } else {
                        setLoadingState(false);
                        toast("Authentication failed.");
                    }
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    failedLoginAttempts++;
                    if (failedLoginAttempts >= MAX_FAILED_ATTEMPTS) {
                        lockoutLoginButton();
                    } else {
                        showAuthError(e);
                    }
                });
    }

    /**
     * After Firebase Auth sign-in succeeds, fetch Firestore doc to:
     * 1. Check twoFactorEnabled – if true, show TOTP dialog before proceeding
     * 2. Check accountStatus / role to decide which dashboard to open
     * 3. Update lastLoginAt
     */
    private void routeAfterLogin(FirebaseUser user, boolean remember, boolean showTotpAfterPassword) {
        if (user == null) {
            setLoadingState(false);
            return;
        }

        setLoadingState(true);
        String uid = user.getUid();

        db.collection("users").document(uid).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        // No Firestore doc – create a minimal default and go to resident dashboard
                        createDefaultProfileAndRoute(user, remember);
                        return;
                    }

                    String role = doc.getString("role");
                    if (role == null) role = doc.getString("Role");

                    Boolean approvedOfficialFlag = doc.getBoolean("isApprovedOfficial");
                    boolean isApprovedOfficial = approvedOfficialFlag != null && approvedOfficialFlag;

                    Boolean twoFactorEnabled = doc.getBoolean("twoFactorEnabled");
                    if (twoFactorEnabled == null) twoFactorEnabled = doc.getBoolean("totpEnabled");
                    if (twoFactorEnabled == null) twoFactorEnabled = false;

                    String fullName = doc.getString("fullName");
                    if (fullName == null || fullName.isEmpty()) fullName = getDefaultName(user);

                    String email = doc.getString("email");
                    if (email == null || email.isEmpty()) email = user.getEmail() != null ? user.getEmail() : "";

                    String address = UserProfileRepository.extractAddress(doc);
                    String phone = UserProfileRepository.extractMobileNumber(doc);

                    boolean isOfficialRole = isOfficialRole(role);
                    boolean isEffectiveOfficial = isOfficialRole && isApprovedOfficial;
                    boolean isPendingOfficial = isOfficialRole && !isApprovedOfficial;

                    final String finalFullName = fullName;
                    final String finalEmail = email;
                    final String finalAddress = address;
                    final String finalPhone = phone;
                    final boolean finalTwoFactorEnabled = twoFactorEnabled;
                    final String legacySecret = doc.getString("totpSecret");

                    if (finalTwoFactorEnabled && !showTotpAfterPassword) {
                        if (SessionManager.isTotpVerifiedRecently(this, uid)) {
                            updateLastLoginAt(uid);
                            SessionManager.saveUserSession(this, uid, finalFullName, finalEmail, finalAddress, finalPhone, isEffectiveOfficial);
                            SessionManager.setPendingOfficial(this, isPendingOfficial);
                            setLoadingState(false);
                            navigateToDashboard(isEffectiveOfficial, isPendingOfficial, finalEmail);
                        } else {
                            auth.signOut();
                            SessionManager.clearSession(this);
                            setLoadingState(false);
                        }
                        return;
                    }

                    if (finalTwoFactorEnabled) {
                        // Fetch totpSecret from private subcollection users/{uid}/private/security
                        db.collection("users").document(uid)
                                .collection("private").document("security")
                                .get()
                                .addOnSuccessListener(securityDoc -> {
                                    String totpSecret = securityDoc.exists() ? securityDoc.getString("totpSecret") : null;
                                    if ((totpSecret == null || totpSecret.isEmpty()) && legacySecret != null && !legacySecret.isEmpty()) {
                                        totpSecret = legacySecret;
                                    }

                                    if (totpSecret == null || totpSecret.isEmpty()) {
                                        setLoadingState(false);
                                        auth.signOut();
                                        toast("Two-factor configuration missing. Please sign in again or contact support.");
                                        return;
                                    }

                                    setLoadingState(false);
                                    showTotpDialog(totpSecret, () -> {
                                        SessionManager.markTotpVerified(this, uid);
                                        updateLastLoginAt(uid);
                                        SessionManager.saveUserSession(this, uid, finalFullName, finalEmail, finalAddress, finalPhone, isEffectiveOfficial);
                                        SessionManager.setPendingOfficial(this, isPendingOfficial);
                                        if (remember) {
                                            SessionManager.setRememberedCredentials(this, finalEmail, true);
                                        }
                                        navigateToDashboard(isEffectiveOfficial, isPendingOfficial, finalEmail);
                                    });
                                })
                                .addOnFailureListener(e -> {
                                    setLoadingState(false);
                                    Log.e(TAG, "Failed to read private security settings", e);
                                    auth.signOut();
                                    toast("Failed to verify two-factor authentication: " + e.getMessage());
                                });
                    } else {
                        // No 2FA – log straight into dashboard and update lastLoginAt
                        updateLastLoginAt(uid);
                        SessionManager.saveUserSession(this, uid, finalFullName, finalEmail, finalAddress, finalPhone, isEffectiveOfficial);
                        SessionManager.setPendingOfficial(this, isPendingOfficial);
                        if (remember) {
                            SessionManager.setRememberedCredentials(this, finalEmail, true);
                        }
                        setLoadingState(false);
                        navigateToDashboard(isEffectiveOfficial, isPendingOfficial, finalEmail);
                    }
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    Log.e(TAG, "Database error during login", e);
                    toast("Database error: " + e.getMessage());
                });
    }

    /**
     * Shows an AlertDialog asking for the 6-digit TOTP code.
     * Uses software TOTP validation against the stored secret.
     * On success, calls onVerified.
     */
    private void showTotpDialog(String totpSecret, Runnable onVerified) {
        if (totpDialogShown || isFinishing() || isDestroyed()
                || !screenActive || getWindow() == null
                || getWindow().getDecorView() == null
                || !getWindow().getDecorView().isAttachedToWindow()) return;

        if (totpDialog != null && totpDialog.isShowing()) totpDialog.dismiss();
        totpDialogShown = true;
        totpAttempts = 0;

        EditText inputCode = new EditText(this);
        inputCode.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        inputCode.setHint("6-Digit Code");

        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        FrameLayout frame = new FrameLayout(this);
        frame.setPadding(pad, pad / 2, pad, 0);
        frame.addView(inputCode);

        totpDialog = new AlertDialog.Builder(this)
                .setTitle("Two-Factor Verification")
                .setMessage("Enter the 6-digit code from your Authenticator app:")
                .setView(frame)
                .setPositiveButton("Verify", null)
                .setNegativeButton("Cancel", (d, w) -> {
                    totpDialogShown = false;
                    auth.signOut();
                    SessionManager.clearSession(this);
                    toast("Login cancelled.");
                })
                .setCancelable(false)
                .create();
        totpDialog.show();

        totpDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String code = inputCode.getText() == null ? "" : inputCode.getText().toString().trim();
            if (!code.matches("\\d{6}")) {
                inputCode.setError("Enter a valid 6-digit code");
                return;
            }
            if (TotpUtil.isValidTotp(totpSecret, code)) {
                AlertDialog verifiedDialog = totpDialog;
                totpDialog = null;
                verifiedDialog.dismiss();
                onVerified.run();
                return;
            }
            totpAttempts++;
            if (totpAttempts >= MAX_TOTP_ATTEMPTS) {
                AlertDialog failedDialog = totpDialog;
                totpDialog = null;
                failedDialog.dismiss();
                totpDialogShown = false;
                auth.signOut();
                SessionManager.clearSession(this);
                toast("Too many invalid codes. Please sign in again.");
            } else {
                inputCode.setError("Invalid code. Attempt " + totpAttempts + " of " + MAX_TOTP_ATTEMPTS + ".");
            }
        });
    }

    private void navigateToDashboard(boolean isEffectiveOfficial, boolean isPendingOfficial, String email) {
        if (isEffectiveOfficial) {
            Intent intent = new Intent(this, OfficialDashboardActivity.class);
            intent.putExtra("EMAIL", email);
            startActivity(intent);
        } else {
            Intent intent = new Intent(this, ResidentDashboardActivity.class);
            intent.putExtra("EMAIL", email);
            intent.putExtra("IS_PENDING_OFFICIAL", isPendingOfficial);
            startActivity(intent);
        }
        finish();
    }

    private void updateLastLoginAt(String uid) {
        Map<String, Object> update = new HashMap<>();
        update.put("lastLoginAt", FieldValue.serverTimestamp());
        db.collection("users").document(uid).update(update)
                .addOnFailureListener(e -> Log.w(TAG, "lastLoginAt update failed", e));
    }

    private boolean isOfficialRole(String role) {
        if (role == null) return false;
        return role.equalsIgnoreCase("official")
                || role.equalsIgnoreCase("barangay_official")
                || role.equalsIgnoreCase("Barangay Official");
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
        String email = user.getEmail() != null ? user.getEmail().toLowerCase() : "";

        Map<String, Object> defaultDoc = new HashMap<>();
        defaultDoc.put("uid", uid);
        defaultDoc.put("role", "resident");
        defaultDoc.put("isApprovedOfficial", false);
        defaultDoc.put("fullName", name);
        defaultDoc.put("email", email);
        defaultDoc.put("mobileNumber", "");
        defaultDoc.put("address", "");
        defaultDoc.put("emailVerified", false);
        defaultDoc.put("twoFactorEnabled", false);
        defaultDoc.put("accountStatus", "active");
        defaultDoc.put("createdAt", FieldValue.serverTimestamp());
        defaultDoc.put("updatedAt", FieldValue.serverTimestamp());
        defaultDoc.put("lastLoginAt", FieldValue.serverTimestamp());

        db.collection("users").document(uid).set(defaultDoc)
                .addOnSuccessListener(aVoid -> {
                    setLoadingState(false);
                    SessionManager.saveUserSession(this, uid, name, email, "", "", false);
                    SessionManager.setPendingOfficial(this, false);
                    if (rememberMe) {
                        SessionManager.setRememberedCredentials(this, email, true);
                    }
                    startActivity(new Intent(this, ResidentDashboardActivity.class));
                    finish();
                })
                .addOnFailureListener(e -> {
                    setLoadingState(false);
                    Log.e(TAG, "Failed to create default profile", e);
                    toast("Failed to load user profile: " + e.getMessage());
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
    protected void onStart() {
        super.onStart();
        screenActive = true;
    }

    @Override
    protected void onStop() {
        screenActive = false;
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        screenActive = false;
        if (totpDialog != null && totpDialog.isShowing()) totpDialog.dismiss();
        totpDialog = null;
        if (lockoutTimer != null) lockoutTimer.cancel();
        super.onDestroy();
    }
}
