package com.example.iserveko;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

public class profile extends AppCompatActivity {

    private TextView txtProfileName, txtProfileEmail, txtProfileAddress, txtProfileMobile;
    private EditText inputBio;
    private ImageView imgProfilePicture;
    private String residentEmail = "";
    private String residentUid = "";
    private boolean isOfficial = false;
    private static final int PICK_IMAGE_REQUEST = 1001;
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

        imgProfilePicture.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(Intent.createChooser(intent, "Select Profile Picture"), PICK_IMAGE_REQUEST);
        });

        txtProfileName.setOnClickListener(v -> showEditNameDialog());
        txtProfileAddress.setOnClickListener(v -> showEditProfileValueDialog(true));
        txtProfileMobile.setOnClickListener(v -> showEditProfileValueDialog(false));
        inputBio = findViewById(R.id.inputBio);

        String savedDisplayName = SessionManager.getDisplayName(this, "").trim();
        txtProfileName.setText(savedDisplayName.isEmpty() ? "Resident" : savedDisplayName);
        txtProfileEmail.setText(residentEmail);
        String savedAddress = SessionManager.getAddress(this, "");
        String savedMobile = SessionManager.getMobile(this, "");
        txtProfileAddress.setText(profileValueOrFallback(savedAddress));
        txtProfileMobile.setText(profileValueOrFallback(savedMobile));

        findViewById(R.id.btnSaveBio).setOnClickListener(v -> saveBio());
        findViewById(R.id.btnSecureAccount).setOnClickListener(v -> {
            startActivity(new Intent(this, TotpSetupActivity.class));
        });
        findViewById(R.id.btnChangePassword).setOnClickListener(v -> showChangePasswordDialog());

        findViewById(R.id.btnLogOut).setOnClickListener(v -> {
            auth.signOut();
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

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            uploadProfilePicture(uri);
        }
    }

    private void uploadProfilePicture(Uri uri) {
        if (residentUid.isEmpty()) return;
        byte[] jpegBytes = compressUriToJpeg(uri);
        if (jpegBytes == null) {
            Toast.makeText(this, "Could not process image.", Toast.LENGTH_SHORT).show();
            return;
        }

        String base64Image = Base64.encodeToString(jpegBytes, Base64.DEFAULT);
        db.collection("users").document(residentUid)
                .update("profilePicture", base64Image)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Profile picture updated successfully!", Toast.LENGTH_SHORT).show();
                    Bitmap bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.length);
                    if (bmp != null) imgProfilePicture.setImageBitmap(bmp);
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e("Firestore", "Failed to upload profile picture", e);
                    Toast.makeText(this, "Could not save profile picture.", Toast.LENGTH_SHORT).show();
                });
    }

    private byte[] compressUriToJpeg(Uri uri) {
        try {
            Bitmap bitmap;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), uri);
                bitmap = ImageDecoder.decodeBitmap(source);
            } else {
                bitmap = MediaStore.Images.Media.getBitmap(getContentResolver(), uri);
            }
            if (bitmap == null) return null;
            int w = bitmap.getWidth();
            int h = bitmap.getHeight();
            int max = Math.max(w, h);
            if (max > 800) {
                float scale = 800f / max;
                int nw = Math.round(w * scale);
                int nh = Math.round(h * scale);
                bitmap = Bitmap.createScaledBitmap(bitmap, nw, nh, true);
            }
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, stream);
            return stream.toByteArray();
        } catch (Exception e) {
            Log.e("COMPRESS", "Error compressing image", e);
            return null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUserProfile();
    }

    private void loadUserProfile() {
        if (residentUid.isEmpty() && (residentEmail == null || residentEmail.trim().isEmpty())) return;

        if (!residentUid.isEmpty()) {
            db.collection("users").document(residentUid).get()
                    .addOnSuccessListener(doc -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (doc.exists()) {
                            String fullName = doc.getString("fullName");
                            if (fullName == null || fullName.isEmpty()) fullName = doc.getString("first_name");
                            String email = doc.getString("email");
                            if (email == null || email.isEmpty()) email = residentEmail;
                            String address = doc.getString("address");
                            String phone = doc.getString("phone");
                            if (phone == null || phone.isEmpty()) phone = doc.getString("mobile");
                            String bio = doc.getString("bio");
                            String picBase64 = doc.getString("profilePicture");

                            txtProfileName.setText(fullName != null && !fullName.isEmpty() ? fullName : "Resident");
                            txtProfileEmail.setText(email);
                            txtProfileAddress.setText(profileValueOrFallback(address));
                            txtProfileMobile.setText(profileValueOrFallback(phone));
                            if (bio != null) inputBio.setText(bio);

                            if (picBase64 != null && !picBase64.isEmpty()) {
                                try {
                                    byte[] bytes = Base64.decode(picBase64, Base64.DEFAULT);
                                    Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                                    if (bmp != null) imgProfilePicture.setImageBitmap(bmp);
                                } catch (Exception ignored) {}
                            }

                            SessionManager.saveUserSession(this, residentUid, fullName, email, address, phone, isOfficial);
                        }
                    })
                    .addOnFailureListener(e -> Log.e("Firestore", "Failed to load user profile", e));
        }
    }

    private void showEditProfileValueDialog(boolean addressField) {
        EditText valueInput = new EditText(this);
        valueInput.setSingleLine(true);
        valueInput.setInputType(addressField
                ? android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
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
        String fieldKey = addressField ? "address" : "phone";

        Map<String, Object> updates = new HashMap<>();
        updates.put(fieldKey, value);
        if (!addressField) {
            updates.put("mobile", value); // support both
        }

        db.collection("users").document(residentUid)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    String address = addressField ? value : txtProfileAddress.getText().toString();
                    String mobile = addressField ? txtProfileMobile.getText().toString() : value;
                    if ("Not set".equals(address)) address = "";
                    if ("Not set".equals(mobile)) mobile = "";
                    (addressField ? txtProfileAddress : txtProfileMobile)
                            .setText(profileValueOrFallback(value));
                    SessionManager.saveUserSession(
                            this,
                            residentUid,
                            txtProfileName.getText().toString(),
                            residentEmail,
                            address,
                            mobile,
                            isOfficial);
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
        nameInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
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

        db.collection("users").document(residentUid)
                .update("fullName", fullName)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    txtProfileName.setText(fullName);
                    SessionManager.saveUserSession(
                            this,
                            residentUid,
                            fullName,
                            residentEmail,
                            txtProfileAddress.getText().toString(),
                            txtProfileMobile.getText().toString(),
                            isOfficial);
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
