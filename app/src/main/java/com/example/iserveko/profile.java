package com.example.iserveko;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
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

import com.bumptech.glide.Glide;
import com.bumptech.glide.signature.ObjectKey;
import com.example.iserveko.utils.ImageUtils;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class profile extends AppCompatActivity {

    private static final String TAG = "ProfileActivity";
    private static final String[] CIVIL_STATUS_OPTIONS = {"Single", "Married", "Widowed", "Separated"};

    private TextView txtProfileName, txtProfileEmail, txtProfileAddress, txtProfileMobile,
            txtProfileCivilStatus;
    private TextView txtEmailVerifiedBadge, txt2faStatus;
    private MaterialButton btnVerifyEmail;
    private EditText inputBio;
    private TextInputEditText inputProfileBirthdate;
    private boolean suppressBirthdateSave;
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
        txtProfileCivilStatus = findViewById(R.id.txtProfileCivilStatus);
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
        findViewById(R.id.rowProfileAddress).setOnClickListener(v -> showEditProfileValueDialog(true));
        findViewById(R.id.rowProfileMobile).setOnClickListener(v -> showEditProfileValueDialog(false));
        findViewById(R.id.rowProfileCivilStatus).setOnClickListener(v -> showEditCivilStatusDialog());
        TextInputLayout birthdateLayout = findViewById(R.id.rowProfileBirthdate);
        inputProfileBirthdate = findViewById(R.id.inputProfileBirthdate);
        birthdateLayout.setEndIconOnClickListener(v -> showEditBirthdateDialog());
        inputProfileBirthdate.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable editable) {
                if (suppressBirthdateSave) return;
                String formatted = formatBirthdateDigits(editable.toString());
                if (!formatted.equals(editable.toString())) {
                    suppressBirthdateSave = true;
                    inputProfileBirthdate.setText(formatted);
                    inputProfileBirthdate.setSelection(formatted.length());
                    suppressBirthdateSave = false;
                }
                if (formatted.length() == 10) saveTypedBirthdate(formatted);
            }
        });
        inputBio = findViewById(R.id.inputBio);

        // Populate from local session while Firestore loads
        String savedDisplayName = SessionManager.getDisplayName(this, "").trim();
        txtProfileName.setText(savedDisplayName.isEmpty() ? "Resident" : savedDisplayName);
        txtProfileEmail.setText(residentEmail);
        txtProfileAddress.setText(profileValueOrFallback(SessionManager.getAddress(this, "")));
        txtProfileMobile.setText(profileValueOrFallback(SessionManager.getMobile(this, "")));
        txtProfileCivilStatus.setText("Not set");
        inputProfileBirthdate.setText("");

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
            if (success && pendingCameraUri != null) {
                uploadProfilePicture(pendingCameraUri);
            } else if (pendingCameraUri != null) {
                getContentResolver().delete(pendingCameraUri, null, null);
            }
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
                Bitmap previewBitmap = ImageUtils.decodeUpright(this, uri, ImageUtils.PROFILE_MAX_DIM);
                String base64 = ImageUtils.uriToBase64(this, uri, ImageUtils.PROFILE_MAX_DIM, ImageUtils.PROFILE_QUALITY);
                ProfilePhotoHelper.cache(this, residentUid, base64, previewBitmap);
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        imgProfilePicture.setImageBitmap(previewBitmap);
                    }
                });
                Map<String, Object> photoDoc = new HashMap<>();
                photoDoc.put("base64", base64);
                photoDoc.put("updatedAt", FieldValue.serverTimestamp());
                com.google.android.gms.tasks.Tasks.await(
                        db.collection("users").document(residentUid)
                                .collection("media").document("profile").set(photoDoc));
            } catch (Exception e) {
                Log.w(TAG, "Unable to save/decode local Base64 profile photo", e);
            }
        });

        SupabaseStorage.uploadImage(this, uri, "Profile", residentUid + "/avatar.jpg",
                new SupabaseStorage.Callback() {
                    @Override public void onSuccess(String publicUrl) {
                        if (isFinishing() || isDestroyed()) return;
                        ObjectKey signatureKey = new ObjectKey(System.currentTimeMillis());
                        Glide.with(profile.this).load(publicUrl)
                                .signature(signatureKey)
                                .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfilePicture);
                        Map<String, Object> updates = new HashMap<>();
                        updates.put("profilePhotoUrl", publicUrl);
                        updates.put("hasProfilePhoto", true);
                        updates.put("photoUpdatedAt", FieldValue.serverTimestamp());
                        UserProfileRepository.updateCurrentUserProfile(profile.this, updates,
                                new UserProfileRepository.SaveCallback() {
                                    @Override public void onSuccess() {
                                        if (isFinishing() || isDestroyed()) return;
                                        profilePhotoProgress.setVisibility(View.GONE);
                                        hasProfilePhoto = true;
                                        Glide.with(profile.this).load(publicUrl)
                                                .signature(signatureKey)
                                                .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfilePicture);
                                        Toast.makeText(profile.this, "Profile picture updated.", Toast.LENGTH_SHORT).show();
                                    }
                                    @Override public void onFailure(Exception e) {
                                        if (isFinishing() || isDestroyed()) return;
                                        profilePhotoProgress.setVisibility(View.GONE);
                                        Toast.makeText(profile.this, "Could not save profile picture.", Toast.LENGTH_SHORT).show();
                                    }
                                });
                    }
                    @Override public void onFailure(String message, Exception cause) {
                        if (isFinishing() || isDestroyed()) return;
                        profilePhotoProgress.setVisibility(View.GONE);
                        Toast.makeText(profile.this, message, Toast.LENGTH_SHORT).show();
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
                userUpdate.put("profilePhotoUrl", "");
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

    private void loadProfilePhoto(boolean hasPhoto, String name, String publicUrl, String photoUpdatedAt) {
        if (publicUrl != null && !publicUrl.trim().isEmpty()) {
            String sig = (photoUpdatedAt != null && !photoUpdatedAt.isEmpty()) ? photoUpdatedAt : publicUrl.trim();
            Glide.with(this).load(publicUrl.trim())
                    .signature(new ObjectKey(sig))
                    .placeholder(R.drawable.ic_profile).circleCrop().into(imgProfilePicture);
        } else {
            ProfilePhotoHelper.loadInto(this, residentUid, db, imgProfilePicture, name);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserProfile();
        UserProfileRepository.promptForMissingAddressIfNeeded(this, data -> {
            if (!isFinishing() && !isDestroyed()) {
                txtProfileAddress.setText(profileValueOrFallback(UserProfileRepository.getString(data, "address")));
            }
        });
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

        UserProfileRepository.loadCurrentUserProfile(this, data -> {
            if (isFinishing() || isDestroyed()) return;

            String fullName = UserProfileRepository.getString(data, "fullName");
            String email = UserProfileRepository.getString(data, "email");
            if (email.isEmpty()) email = residentEmail;
            String address = UserProfileRepository.getString(data, "address");
            String phone = UserProfileRepository.getString(data, "mobileNumber");
            String civilStatus = UserProfileRepository.getString(data, "civilStatus");
            String birthdate = UserProfileRepository.getString(data, "birthdate");
            String bio = UserProfileRepository.getString(data, "bio");

            boolean emailVerified = UserProfileRepository.getBoolean(data, "emailVerified");
            boolean twoFactorEnabled = UserProfileRepository.getBoolean(data, "twoFactorEnabled");
            hasProfilePhoto = UserProfileRepository.getBoolean(data, "hasProfilePhoto");
            String profilePhotoUrl = UserProfileRepository.getString(data, "profilePhotoUrl");
            String photoUpdatedAt = UserProfileRepository.getString(data, "photoUpdatedAt");

            txtProfileName.setText(!fullName.isEmpty() ? fullName : "Resident");
            txtProfileEmail.setText(email);
            txtProfileAddress.setText(profileValueOrFallback(address));
            txtProfileMobile.setText(profileValueOrFallback(phone));
            txtProfileCivilStatus.setText(profileValueOrFallback(civilStatus));
            suppressBirthdateSave = true;
            inputProfileBirthdate.setText(toDisplayBirthdate(birthdate));
            suppressBirthdateSave = false;
            if (inputBio != null && !bio.isEmpty()) inputBio.setText(bio);

            showPlaceholder(fullName);
            loadProfilePhoto(hasProfilePhoto, fullName, profilePhotoUrl, photoUpdatedAt);

            updateEmailVerificationBadge(emailVerified);
            syncFirebaseEmailVerificationStatus(emailVerified);
            update2faStatusBadge(twoFactorEnabled);
        });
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
        if (addressField) {
            valueInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                    | android.text.InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS
                    | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            valueInput.setMaxLines(2);
            valueInput.setHint("House No., Purok/Street, Barangay, City");
        } else {
            valueInput.setSingleLine(true);
            valueInput.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
            valueInput.setHint("09XX XXX XXXX or +639XXXXXXXXX");
        }
        TextView target = addressField ? txtProfileAddress : txtProfileMobile;
        String currentValue = target.getText().toString();
        valueInput.setText("Not set".equals(currentValue) ? "" : currentValue);

        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(valueInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(addressField ? "Edit Address" : "Edit Mobile Number")
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Save", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = valueInput.getText() != null ? valueInput.getText().toString().trim() : "";
            if (addressField) {
                if (raw.length() < 8) {
                    valueInput.setError("Address must be at least 8 characters");
                    return;
                }
                dialog.dismiss();
                saveProfileValue(true, raw);
            } else {
                String normalized = UserProfileRepository.normalizeMobileNumber(raw);
                if (normalized == null) {
                    valueInput.setError("Enter a valid PH mobile number (e.g. 09XXXXXXXXX or +639XXXXXXXXX)");
                    return;
                }
                dialog.dismiss();
                saveProfileValue(false, normalized);
            }
        });
    }

    private void saveProfileValue(boolean addressField, String value) {
        if (residentUid.isEmpty()) return;
        String fieldKey = addressField ? "address" : "mobileNumber";

        Map<String, Object> updates = new HashMap<>();
        updates.put(fieldKey, value);

        UserProfileRepository.updateCurrentUserProfile(this, updates, new UserProfileRepository.SaveCallback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                (addressField ? txtProfileAddress : txtProfileMobile)
                        .setText(profileValueOrFallback(value));
                if (addressField) {
                    SessionManager.saveAddress(profile.this, value);
                } else {
                    SessionManager.saveMobile(profile.this, value);
                }
                Toast.makeText(profile.this, "Profile details saved.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(profile.this, "Could not save the change.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showEditCivilStatusDialog() {
        String current = txtProfileCivilStatus.getText() != null ? txtProfileCivilStatus.getText().toString().trim() : "";
        int checkedItem = -1;
        for (int i = 0; i < CIVIL_STATUS_OPTIONS.length; i++) {
            if (CIVIL_STATUS_OPTIONS[i].equalsIgnoreCase(current)) {
                checkedItem = i;
                break;
            }
        }
        final int[] selectedIndex = {checkedItem};
        new AlertDialog.Builder(this)
                .setTitle("Select Civil Status")
                .setSingleChoiceItems(CIVIL_STATUS_OPTIONS, checkedItem, (dialog, which) -> selectedIndex[0] = which)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Save", (dialog, which) -> {
                    if (selectedIndex[0] < 0) return;
                    String chosen = CIVIL_STATUS_OPTIONS[selectedIndex[0]];
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("civilStatus", chosen);
                    UserProfileRepository.updateCurrentUserProfile(this, updates, new UserProfileRepository.SaveCallback() {
                        @Override
                        public void onSuccess() {
                            if (isFinishing() || isDestroyed()) return;
                            txtProfileCivilStatus.setText(chosen);
                            Toast.makeText(profile.this, "Civil status saved.", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onFailure(Exception e) {
                            if (isFinishing() || isDestroyed()) return;
                            Toast.makeText(profile.this, "Could not save civil status.", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    private void showEditBirthdateDialog() {
        Calendar cal = Calendar.getInstance();
        cal.set(2005, Calendar.JANUARY, 1, 0, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        android.app.DatePickerDialog picker = new android.app.DatePickerDialog(
                this, android.R.style.Theme_Material_Light_Dialog_Alert,
                (view, year, month, dayOfMonth) -> inputProfileBirthdate.setText(
                        String.format(Locale.US, "%02d/%02d/%04d", month + 1, dayOfMonth, year)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setCalendarViewShown(false);
        picker.getDatePicker().setSpinnersShown(true);
        picker.getDatePicker().setMinDate(createDate(1920, Calendar.JANUARY, 1));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }

    private long createDate(int year, int month, int day) {
        Calendar value = Calendar.getInstance();
        value.set(year, month, day, 0, 0, 0);
        value.set(Calendar.MILLISECOND, 0);
        return value.getTimeInMillis();
    }

    private String formatBirthdateDigits(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("\\D", "");
        if (digits.length() > 8) digits = digits.substring(0, 8);
        if (digits.length() <= 2) return digits;
        if (digits.length() <= 4) return digits.substring(0, 2) + "/" + digits.substring(2);
        return digits.substring(0, 2) + "/" + digits.substring(2, 4) + "/" + digits.substring(4);
    }

    private String toDisplayBirthdate(String stored) {
        if (stored == null || stored.trim().isEmpty()) return "";
        try {
            Date date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(stored.trim());
            return date == null ? "" : new SimpleDateFormat("MM/dd/yyyy", Locale.US).format(date);
        } catch (Exception ignored) {
            try {
                Date date = new SimpleDateFormat("MM/dd/yyyy", Locale.US).parse(stored.trim());
                return date == null ? "" : new SimpleDateFormat("MM/dd/yyyy", Locale.US).format(date);
            } catch (Exception ignoredAgain) { return ""; }
        }
    }

    private void saveTypedBirthdate(String display) {
        try {
            SimpleDateFormat parser = new SimpleDateFormat("MM/dd/yyyy", Locale.US);
            parser.setLenient(false);
            Date date = parser.parse(display);
            Calendar selected = Calendar.getInstance();
            selected.setTime(date);
            Calendar minimumYear = Calendar.getInstance();
            minimumYear.set(1920, Calendar.JANUARY, 1, 0, 0, 0);
            minimumYear.set(Calendar.MILLISECOND, 0);
            if (selected.before(minimumYear)) throw new IllegalArgumentException();
            Calendar today = Calendar.getInstance();
            today.set(Calendar.HOUR_OF_DAY, 0); today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0); today.set(Calendar.MILLISECOND, 0);
            Calendar minimumAge = (Calendar) today.clone();
            minimumAge.add(Calendar.YEAR, -13);
            if (selected.after(minimumAge)) throw new IllegalArgumentException();
            Map<String, Object> updates = new HashMap<>();
            updates.put("birthdate", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date));
            UserProfileRepository.updateCurrentUserProfile(this, updates, new UserProfileRepository.SaveCallback() {
                @Override public void onSuccess() { inputProfileBirthdate.setError(null); }
                @Override public void onFailure(Exception e) { inputProfileBirthdate.setError("Could not save birthdate"); }
            });
        } catch (Exception e) {
            inputProfileBirthdate.setError("Enter a valid date for someone age 13 or older");
        }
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

        UserProfileRepository.updateCurrentUserProfile(this, updates, new UserProfileRepository.SaveCallback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                txtProfileName.setText(fullName);
                SessionManager.saveDisplayName(profile.this, fullName);
                Toast.makeText(profile.this, "Name saved.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(profile.this, "Could not save the name.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveBio() {
        if (residentUid.isEmpty()) return;
        String bio = inputBio.getText() == null ? "" : inputBio.getText().toString().trim();
        View saveButton = findViewById(R.id.btnSaveBio);
        saveButton.setEnabled(false);

        Map<String, Object> updates = new HashMap<>();
        updates.put("bio", bio);

        UserProfileRepository.updateCurrentUserProfile(this, updates, new UserProfileRepository.SaveCallback() {
            @Override
            public void onSuccess() {
                if (isFinishing() || isDestroyed()) return;
                saveButton.setEnabled(true);
                Toast.makeText(profile.this, R.string.profile_bio_saved, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                saveButton.setEnabled(true);
                Toast.makeText(profile.this, R.string.profile_bio_save_error, Toast.LENGTH_SHORT).show();
            }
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
