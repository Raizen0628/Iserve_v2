package com.example.iserveko;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class profile extends AppCompatActivity {

    private static final String TAG = "ProfileActivity";

    private TextView txtProfileName, txtProfileEmail, txtProfileAddress, txtProfileMobile;
    private TextView txtEmailVerifiedBadge, txt2faStatus;
    private MaterialButton btnVerifyEmail;
    private EditText inputBio;
    private ImageView imgProfilePicture;
    private View profilePhotoProgress;
    private ActivityResultLauncher<String> galleryLauncher;
    private ActivityResultLauncher<Uri> cameraLauncher;
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private Uri pendingCameraUri;
    private final ExecutorService photoExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private String residentEmail = "";
    private String residentUid = "";
    private boolean isOfficial = false;
    private boolean hasProfilePhoto = false;

    private FirebaseFirestore db;
    private FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_profile);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
        }

        if (getIntent().hasExtra("EMAIL")) {
            residentEmail = getIntent().getStringExtra("EMAIL");
        } else {
            residentEmail = SessionManager.getEmail(this, currentUser != null ? currentUser.getEmail() : "resident@iserveko.com");
        }
        isOfficial = getIntent().getBooleanExtra("IS_OFFICIAL",
                SessionManager.isOfficial(this, false));

        txtProfileName = findViewById(R.id.txtProfileName);
        txtProfileEmail = findViewById(R.id.txtProfileEmail);
        txtProfileAddress = findViewById(R.id.txtProfileAddress);
        txtProfileMobile = findViewById(R.id.txtProfileMobile);
        imgProfilePicture = findViewById(R.id.imgProfilePicture);
        txtEmailVerifiedBadge = findViewById(R.id.txtEmailVerifiedBadge);
        txt2faStatus = findViewById(R.id.txt2faStatus);
        btnVerifyEmail = findViewById(R.id.btnVerifyEmail);
        profilePhotoProgress = findViewById(R.id.profilePhotoProgress);
        setupPhotoPickers();
        imgProfilePicture.setOnClickListener(v -> showPhotoOptions());
        findViewById(R.id.btnProfileCamera).setOnClickListener(v -> showPhotoOptions());
        showPlaceholder("Resident");

        txtProfileName.setOnClickListener(v -> showEditNameDialog());
        txtProfileAddress.setOnClickListener(v -> showEditProfileValueDialog(true));
        txtProfileMobile.setOnClickListener(v -> showEditProfileValueDialog(false));
        inputBio = findViewById(R.id.inputBio);

        // Populate from local session while Firestore loads
        String savedDisplayName = SessionManager.getDisplayName(this, "").trim();
        txtProfileName.setText(savedDisplayName.isEmpty() ? "Resident" : savedDisplayName);
        txtProfileEmail.setText(residentEmail);
        txtProfileAddress.setText(profileValueOrFallback(SessionManager.getAddress(this, "")));
        txtProfileMobile.setText(profileValueOrFallback(SessionManager.getMobile(this, "")));

        // Email verification flow
        if (btnVerifyEmail != null) {
            btnVerifyEmail.setOnClickListener(v -> showVerifyEmailDialog());
        }

        // Bio
        findViewById(R.id.btnSaveBio).setOnClickListener(v -> saveBio());

        // 2FA / Security — always go to TotpSetupActivity from Profile
        findViewById(R.id.btnSecureAccount).setOnClickListener(v -> {
            Intent intent = new Intent(this, TotpSetupActivity.class);
            intent.putExtra("FROM_PROFILE", true);
            startActivity(intent);
        });

        findViewById(R.id.btnChangePassword).setOnClickListener(v -> showChangePasswordDialog());

        // Log Out
        findViewById(R.id.btnLogOut).setOnClickListener(v -> {
            auth.signOut();
            ProfilePhotoHelper.clear(this, residentUid);
            SessionManager.clearSession(this);
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_profile);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_profile) {
                return true;
            }
            Class<?> targetClass = null;
            if (itemId == R.id.nav_home) {
                targetClass = isOfficial ? OfficialDashboardActivity.class : ResidentDashboardActivity.class;
            } else if (itemId == R.id.nav_announcements) {
                targetClass = isOfficial ? AnnouncementOfficialActivity.class : AnnouncementResidentActivity.class;
            } else if (itemId == R.id.nav_services) {
                targetClass = Service.class;
            } else if (itemId == R.id.nav_notifications) {
                targetClass = NotificationsActivity.class;
            }

            if (targetClass != null) {
                Intent intent = new Intent(this, targetClass);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                intent.putExtra("EMAIL", residentEmail);
                if (isOfficial) intent.putExtra("IS_OFFICIAL", true);
                startActivity(intent);
                return true;
            }
            return false;
        });
    }

    private void setupPhotoPickers() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted && pendingCameraUri != null) cameraLauncher.launch(pendingCameraUri);
                    else pendingCameraUri = null;
                });
        galleryLauncher = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) uploadProfilePicture(uri);
        });
        cameraLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
            if (success && pendingCameraUri != null) uploadProfilePicture(pendingCameraUri);
            pendingCameraUri = null;
        });
    }

    private void showPhotoOptions() {
        List<String> options = new ArrayList<>();
        options.add("Take Photo");
        options.add("Choose from Gallery");
        if (hasProfilePhoto || ProfilePhotoHelper.getCachedBitmap(this, residentUid) != null) options.add("Remove Photo");
        new AlertDialog.Builder(this).setItems(options.toArray(new String[0]), (dialog, which) -> {
            if (which == 0) openCamera();
            else if (which == 1) galleryLauncher.launch("image/*");
            else removeProfilePhoto();
        }).show();
    }

    private void openCamera() {
        try {
            File file = File.createTempFile("profile_photo_", ".jpg", getCacheDir());
            pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) cameraLauncher.launch(pendingCameraUri);
            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        } catch (IOException e) {
            Toast.makeText(this, "Unable to open camera.", Toast.LENGTH_SHORT).show();
        }
    }

    private void uploadProfilePicture(Uri uri) {
        if (residentUid.isEmpty()) return;
        profilePhotoProgress.setVisibility(View.VISIBLE);
        photoExecutor.execute(() -> {
            try {
                String base64 = ImageCompressUtil.compressProfileUriToBase64(this, uri);
                Bitmap bitmap = ProfilePhotoHelper.decode(base64);
                if (base64 == null || bitmap == null) throw new IllegalStateException("Invalid image");
                Map<String, Object> photo = new HashMap<>();
                photo.put("base64", base64);
                photo.put("updatedAt", FieldValue.serverTimestamp());
                com.google.android.gms.tasks.Tasks.await(db.collection("users").document(residentUid)
                        .collection("media").document("profile").set(photo));
                Map<String, Object> userUpdate = new HashMap<>();
                userUpdate.put("hasProfilePhoto", true);
                userUpdate.put("photoUpdatedAt", FieldValue.serverTimestamp());
                com.google.android.gms.tasks.Tasks.await(db.collection("users").document(residentUid).update(userUpdate));
                mainHandler.post(() -> {
                    ProfilePhotoHelper.cache(this, residentUid, base64, bitmap);
                    hasProfilePhoto = true;
                    imgProfilePicture.setImageBitmap(bitmap);
                    profilePhotoProgress.setVisibility(View.GONE);
                    Toast.makeText(this, "Profile picture updated.", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                Log.e(TAG, "Failed to save profile picture", e);
                mainHandler.post(() -> {
                    profilePhotoProgress.setVisibility(View.GONE);
                    Toast.makeText(this, "Could not save profile picture.", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void removeProfilePhoto() {
        if (residentUid.isEmpty()) return;
        profilePhotoProgress.setVisibility(View.VISIBLE);
        photoExecutor.execute(() -> {
            try {
                com.google.android.gms.tasks.Tasks.await(db.collection("users").document(residentUid)
                        .collection("media").document("profile").delete());
                Map<String, Object> userUpdate = new HashMap<>();
                userUpdate.put("hasProfilePhoto", false);
                userUpdate.put("photoUpdatedAt", FieldValue.serverTimestamp());
                com.google.android.gms.tasks.Tasks.await(db.collection("users").document(residentUid).update(userUpdate));
                mainHandler.post(() -> {
                    ProfilePhotoHelper.clear(this, residentUid);
                    hasProfilePhoto = false;
                    showPlaceholder(txtProfileName.getText().toString());
                    profilePhotoProgress.setVisibility(View.GONE);
                    Toast.makeText(this, "Profile photo removed.", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    profilePhotoProgress.setVisibility(View.GONE);
                    Toast.makeText(this, "Could not remove profile photo.", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showPlaceholder(String name) {
        ProfilePhotoHelper.setPlaceholder(imgProfilePicture, name);
    }

    private void loadProfilePhoto(boolean hasPhoto, String name) {
        ProfilePhotoHelper.loadInto(this, residentUid, db, imgProfilePicture, name);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserProfile();
    }

    @Override
    protected void onDestroy() {
        photoExecutor.shutdown();
        super.onDestroy();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Profile loading
    // ─────────────────────────────────────────────────────────────────────────

    private void loadUserProfile() {
        if (residentUid.isEmpty()) return;

        db.collection("users").document(residentUid).get()
                .addOnSuccessListener(doc -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!doc.exists()) return;

                    String fullName = doc.getString("fullName");
                    if (fullName == null || fullName.isEmpty()) fullName = doc.getString("first_name");

                    String email = doc.getString("email");
                    if (email == null || email.isEmpty()) email = residentEmail;

                    String address = doc.getString("address");
                    String phone = doc.getString("mobileNumber");
                    if (phone == null || phone.isEmpty()) phone = doc.getString("phone");
                    if (phone == null || phone.isEmpty()) phone = doc.getString("mobile");
                    String bio = doc.getString("bio");
                    String picBase64 = doc.getString("profilePicture");

                    // Verification flags
                    Boolean emailVerifiedDoc = doc.getBoolean("emailVerified");
                    boolean emailVerified = emailVerifiedDoc != null && emailVerifiedDoc;

                    Boolean twoFactorEnabled = doc.getBoolean("twoFactorEnabled");
                    if (twoFactorEnabled == null) twoFactorEnabled = doc.getBoolean("totpEnabled");
                    if (twoFactorEnabled == null) twoFactorEnabled = false;

                    txtProfileName.setText(fullName != null && !fullName.isEmpty() ? fullName : "Resident");
                    txtProfileEmail.setText(email);
                    txtProfileAddress.setText(profileValueOrFallback(address));
                    txtProfileMobile.setText(profileValueOrFallback(phone));
                    if (bio != null) inputBio.setText(bio);

                    hasProfilePhoto = Boolean.TRUE.equals(doc.getBoolean("hasProfilePhoto"));
                    showPlaceholder(fullName);
                    loadProfilePhoto(hasProfilePhoto, fullName);

                    // Update email verification badge and sync with Firebase Auth if needed
                    updateEmailVerificationBadge(emailVerified);
                    syncFirebaseEmailVerificationStatus(emailVerified);

                    // Update 2FA status badge
                    update2faStatusBadge(twoFactorEnabled);

                    SessionManager.saveUserSession(this, residentUid, fullName, email, address, phone, isOfficial);
                })
                .addOnFailureListener(e -> Log.e("Firestore", "Failed to load user profile", e));
    }

    private void syncFirebaseEmailVerificationStatus(boolean firestoreEmailVerified) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null || firestoreEmailVerified) return;

        currentUser.reload().addOnSuccessListener(aVoid -> {
            if (isFinishing() || isDestroyed()) return;
            if (currentUser.isEmailVerified()) {
                markEmailVerified(currentUser, false);
            }
        });
    }

    private void updateEmailVerificationBadge(boolean isVerified) {
        if (txtEmailVerifiedBadge == null) return;
        if (isVerified) {
            txtEmailVerifiedBadge.setText("✓ Verified");
            txtEmailVerifiedBadge.setTextColor(0xFF2E7D32); // green
            if (btnVerifyEmail != null) btnVerifyEmail.setVisibility(View.GONE);
        } else {
            txtEmailVerifiedBadge.setText("● Unverified");
            txtEmailVerifiedBadge.setTextColor(0xFFB00020); // red
            if (btnVerifyEmail != null) btnVerifyEmail.setVisibility(View.VISIBLE);
        }
    }

    private void update2faStatusBadge(boolean isEnabled) {
        if (txt2faStatus == null) return;
        if (isEnabled) {
            txt2faStatus.setText("ON");
            txt2faStatus.setTextColor(0xFF2E7D32); // green
        } else {
            txt2faStatus.setText("OFF");
            txt2faStatus.setTextColor(0xFFB00020); // red
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Firebase Auth Email Verification Flow (Spark-plan compatible)
    // ─────────────────────────────────────────────────────────────────────────

    private void showVerifyEmailDialog() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }

        String email = txtProfileEmail.getText().toString().trim();

        new AlertDialog.Builder(this)
                .setTitle("Verify Email")
                .setMessage("We will send a verification link to:\n" + email
                        + "\n\nOpen the link in your inbox, then return here to confirm.")
                .setPositiveButton("Send Verification Email", (d, w) -> sendVerificationEmail(currentUser, email))
                .setNeutralButton("I've Already Verified", (d, w) -> checkEmailVerification(currentUser, null))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void sendVerificationEmail(FirebaseUser user, String email) {
        user.sendEmailVerification()
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this,
                            "Verification email sent to " + email + ".",
                            Toast.LENGTH_LONG).show();
                    showConfirmEmailVerifiedDialog(user, email);
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Failed to send verification email: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void showConfirmEmailVerifiedDialog(FirebaseUser user, String email) {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Confirm Email Verification")
                .setMessage("A verification link has been sent to:\n" + email
                        + "\n\nClick the link in your email, then tap \"Check Verification\" below.")
                .setPositiveButton("Check Verification", null)
                .setNeutralButton("Resend Email", null)
                .setNegativeButton("Close", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                checkEmailVerification(user, dialog));

        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                user.sendEmailVerification()
                        .addOnSuccessListener(aVoid -> Toast.makeText(this, "Verification email resent.", Toast.LENGTH_SHORT).show())
                        .addOnFailureListener(e -> Toast.makeText(this, "Resend failed: " + e.getMessage(), Toast.LENGTH_LONG).show()));
    }

    private void checkEmailVerification(FirebaseUser user, AlertDialog dialogToDismiss) {
        user.reload()
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (user.isEmailVerified()) {
                        if (dialogToDismiss != null && dialogToDismiss.isShowing()) {
                            dialogToDismiss.dismiss();
                        }
                        markEmailVerified(user, true);
                    } else {
                        Toast.makeText(this,
                                "Email is not verified yet. Please click the link in your inbox and try again.",
                                Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Could not refresh verification status: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void markEmailVerified(FirebaseUser user, boolean showSuccessToast) {
        if (residentUid.isEmpty()) return;

        user.getIdToken(true).addOnCompleteListener(tokenTask -> {
            Map<String, Object> update = new HashMap<>();
            update.put("emailVerified", true);
            update.put("updatedAt", FieldValue.serverTimestamp());

            db.collection("users").document(residentUid)
                    .update(update)
                    .addOnSuccessListener(aVoid -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (showSuccessToast) {
                            Toast.makeText(this, "Email verified successfully! ✓", Toast.LENGTH_LONG).show();
                        }
                        updateEmailVerificationBadge(true);
                    })
                    .addOnFailureListener(e -> {
                        if (isFinishing() || isDestroyed()) return;
                        Toast.makeText(this, "Failed to update verification status: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Profile editing helpers
    // ─────────────────────────────────────────────────────────────────────────

    private void showEditProfileValueDialog(boolean addressField) {
        EditText valueInput = new EditText(this);
        valueInput.setSingleLine(true);
        valueInput.setInputType(addressField
                ? android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                : android.text.InputType.TYPE_CLASS_PHONE);
        TextView target = addressField ? txtProfileAddress : txtProfileMobile;
        String currentValue = target.getText().toString();
        valueInput.setText("Not set".equals(currentValue) ? "" : currentValue);

        new AlertDialog.Builder(this)
                .setTitle(addressField ? "Edit address" : "Edit mobile")
                .setView(valueInput)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Save", (dialog, which) ->
                        saveProfileValue(addressField, valueInput.getText().toString().trim()))
                .show();
    }

    private void saveProfileValue(boolean addressField, String value) {
        if (residentUid.isEmpty()) return;
        String fieldKey = addressField ? "address" : "mobileNumber";

        Map<String, Object> updates = new HashMap<>();
        updates.put(fieldKey, value);
        if (!addressField) {
            updates.put("phone", value);   // backward-compat
            updates.put("mobile", value);  // backward-compat
        }
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(residentUid)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    (addressField ? txtProfileAddress : txtProfileMobile)
                            .setText(profileValueOrFallback(value));
                    String address = addressField ? value : txtProfileAddress.getText().toString();
                    String mobile = addressField ? txtProfileMobile.getText().toString() : value;
                    if ("Not set".equals(address)) address = "";
                    if ("Not set".equals(mobile)) mobile = "";
                    SessionManager.saveUserSession(this, residentUid,
                            txtProfileName.getText().toString(), residentEmail, address, mobile, isOfficial);
                    Toast.makeText(this, "Profile details saved.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Could not save the change.", Toast.LENGTH_SHORT).show();
                });
    }

    private void showEditNameDialog() {
        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setText(txtProfileName.getText());

        new AlertDialog.Builder(this)
                .setTitle("Edit name")
                .setView(nameInput)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Save", (dialog, which) ->
                        saveProfileName(nameInput.getText().toString().trim()))
                .show();
    }

    private void saveProfileName(String fullName) {
        if (fullName.isEmpty() || residentUid.isEmpty()) {
            Toast.makeText(this, "Enter a valid name.", Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", fullName);
        updates.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("users").document(residentUid)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    txtProfileName.setText(fullName);
                    SessionManager.saveUserSession(this, residentUid, fullName, residentEmail,
                            txtProfileAddress.getText().toString(), txtProfileMobile.getText().toString(), isOfficial);
                    Toast.makeText(this, "Name saved.", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Could not save the name.", Toast.LENGTH_SHORT).show();
                });
    }

    private void saveBio() {
        if (residentUid.isEmpty()) return;
        String bio = inputBio.getText() == null ? "" : inputBio.getText().toString().trim();
        View saveButton = findViewById(R.id.btnSaveBio);
        saveButton.setEnabled(false);

        db.collection("users").document(residentUid)
                .update("bio", bio)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    saveButton.setEnabled(true);
                    Toast.makeText(this, R.string.profile_bio_saved, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    saveButton.setEnabled(true);
                    Toast.makeText(this, R.string.profile_bio_save_error, Toast.LENGTH_SHORT).show();
                });
    }

    private String profileValueOrFallback(String value) {
        return value == null || value.trim().isEmpty() ? "Not set" : value.trim();
    }

    private void showChangePasswordDialog() {
        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, 0);

        EditText newPassInput = new EditText(this);
        newPassInput.setHint("New Password");
        newPassInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(newPassInput);

        EditText confirmPassInput = new EditText(this);
        confirmPassInput.setHint("Confirm New Password");
        confirmPassInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(confirmPassInput);

        new AlertDialog.Builder(this)
                .setTitle("Change Password")
                .setView(layout)
                .setPositiveButton("Update", (dialog, which) -> {
                    String newPass = newPassInput.getText().toString();
                    String confirmPass = confirmPassInput.getText().toString();

                    if (newPass.isEmpty()) {
                        Toast.makeText(this, "Please enter a new password", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (newPass.length() < 8) {
                        Toast.makeText(this, "Password must be at least 8 characters long", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!newPass.equals(confirmPass)) {
                        Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    updatePassword(newPass);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updatePassword(String newPassword) {
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            user.updatePassword(newPassword)
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Password updated successfully!", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Failed to update password: " + e.getMessage(), Toast.LENGTH_LONG).show());
        } else {
            Toast.makeText(this, "User not signed in.", Toast.LENGTH_SHORT).show();
        }
    }
}
