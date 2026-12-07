package com.example.iserveko;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.iserveko.utils.ImageUtils;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Resident screen for submitting hybrid Ronda Patrol Requests with GPS map pin,
 * anti-prank safeguards, phone verification check, and compressed Base64 photo evidence.
 */
public class RondaRequestResidentActivity extends AppCompatActivity {
    private static final String TAG = "RondaResidentAct";
    private static final int PERMISSION_REQ_LOCATION = 1001;

    private FirebaseFirestore db;
    private FusedLocationProviderClient fusedLocationClient;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TextInputEditText inputLandmark, inputNotes, inputOtherReason;
    private TextInputLayout layoutOtherReason;
    private Spinner spinnerReason;
    private RadioGroup radioGroupUrgency;
    private Button btnSubmit, btnAddPhoto, btnRecenterGps;
    private RecyclerView recyclerMyRequests;
    private TextView txtEmptyRequests;
    private TextView txtResidentName, txtResidentMobile, txtResidentAddress;
    private TextView txtGeocodedAddress;
    private MaterialCardView cardPhoneWarning;
    private TextView txtPhoneWarningMsg;
    private LinearLayout layoutPhotosContainer;
    private MapView mapView;
    private Marker incidentMarker;

    private RondaRequestAdapter adapter;

    private String residentUid = "";
    private String currentEmail = "";
    private String residentName = "Resident";
    private String residentMobile = "";
    private String residentAddress = "";
    private boolean isPhoneVerified = false;

    // Location
    private double deviceLat = 0.0;
    private double deviceLng = 0.0;
    private double incidentLat = 0.0;
    private double incidentLng = 0.0;
    private String incidentAddress = "";

    // Photos (up to 3)
    private final List<Uri> selectedPhotoUris = new ArrayList<>();

    private ListenerRegistration listenerRegistration;
    private ActivityResultLauncher<String> photoPickerLauncher;
    private ActivityResultLauncher<Uri> cameraLauncher;
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private Uri pendingCameraUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            Configuration.getInstance().load(getApplicationContext(),
                    android.preference.PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
            Configuration.getInstance().setUserAgentValue("IServeKo/1.0 (christan.dev@example.com)");
            Log.d("OSM_UA", "UA = " + Configuration.getInstance().getUserAgentValue());
            Log.d("OSM_KEY", "MapTiler key present = " + !BuildConfig.MAPTILER_KEY.isEmpty());
            // Remove cached tiles once; this can be removed later.
            deleteRecursively(new File(getCacheDir(), "osmdroid"));
        } catch (Exception ignored) { }

        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ronda_request_resident);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
            currentEmail = currentUser.getEmail();
        }

        if (getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null) {
            currentEmail = getIntent().getStringExtra("EMAIL");
        }
        if (currentEmail == null || currentEmail.isEmpty()) {
            currentEmail = SessionManager.getEmail(this, "");
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        txtResidentName = findViewById(R.id.txtResidentName);
        txtResidentMobile = findViewById(R.id.txtResidentMobile);
        txtResidentAddress = findViewById(R.id.txtResidentAddress);
        cardPhoneWarning = findViewById(R.id.cardPhoneWarning);
        txtPhoneWarningMsg = findViewById(R.id.txtPhoneWarningMsg);

        mapView = findViewById(R.id.mapRonda);
        txtGeocodedAddress = findViewById(R.id.txtGeocodedAddress);
        btnRecenterGps = findViewById(R.id.btnRecenterGps);

        inputLandmark = findViewById(R.id.inputLandmark);
        inputNotes = findViewById(R.id.inputNotes);
        layoutOtherReason = findViewById(R.id.layoutOtherReason);
        inputOtherReason = findViewById(R.id.inputOtherReason);
        spinnerReason = findViewById(R.id.spinnerReason);
        radioGroupUrgency = findViewById(R.id.radioGroupUrgency);
        btnAddPhoto = findViewById(R.id.btnAddPhoto);
        layoutPhotosContainer = findViewById(R.id.layoutPhotosContainer);

        btnSubmit = findViewById(R.id.btnSubmitRonda);
        recyclerMyRequests = findViewById(R.id.recyclerMyRequests);
        txtEmptyRequests = findViewById(R.id.txtEmptyRequests);

        setupPhotoPicker();
        setupMap();
        setupForm();
        setupRecyclerView();

        loadResidentProfile();
        checkAndRequestLocationPermission();
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRealtimeListener();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (listenerRegistration != null) {
            listenerRegistration.remove();
            listenerRegistration = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    private void setupPhotoPicker() {
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted && pendingCameraUri != null) {
                        cameraLauncher.launch(pendingCameraUri);
                    } else {
                        if (pendingCameraUri != null) {
                            getContentResolver().delete(pendingCameraUri, null, null);
                        }
                        pendingCameraUri = null;
                    }
                }
        );

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && pendingCameraUri != null) {
                        if (selectedPhotoUris.size() < 3) {
                            selectedPhotoUris.add(pendingCameraUri);
                            renderPhotoPreviews();
                        }
                    } else if (pendingCameraUri != null) {
                        getContentResolver().delete(pendingCameraUri, null, null);
                    }
                    pendingCameraUri = null;
                }
        );

        photoPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> {
                    if (uris != null) {
                        for (Uri uri : uris) {
                            if (selectedPhotoUris.size() < 3) {
                                selectedPhotoUris.add(uri);
                            }
                        }
                        renderPhotoPreviews();
                    }
                }
        );

        btnAddPhoto.setOnClickListener(v -> {
            if (selectedPhotoUris.size() >= 3) {
                Toast.makeText(this, "Maximum 3 photos allowed.", Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setItems(new String[]{"Camera", "Gallery"}, (dialog, which) -> {
                        if (which == 0) {
                            openCameraForRondaPhoto();
                        } else {
                            photoPickerLauncher.launch("image/*");
                        }
                    })
                    .show();
        });
    }

    private void openCameraForRondaPhoto() {
        try {
            File photoFile = File.createTempFile("ronda_photo_", ".jpg", getCacheDir());
            pendingCameraUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", photoFile);
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                cameraLauncher.launch(pendingCameraUri);
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        } catch (IOException e) {
            Toast.makeText(this, "Unable to open camera.", Toast.LENGTH_SHORT).show();
        }
    }

    private void renderPhotoPreviews() {
        layoutPhotosContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < selectedPhotoUris.size(); i++) {
            Uri uri = selectedPhotoUris.get(i);
            View view = inflater.inflate(R.layout.item_selected_photo, layoutPhotosContainer, false);
            ImageView img = view.findViewById(R.id.imgThumb);
            View btnRemove = view.findViewById(R.id.btnRemovePhoto);

            img.setTag(uri);
            executor.execute(() -> {
                try {
                    Bitmap preview = ImageUtils.decodeUpright(this, uri, 512);
                    mainHandler.post(() -> {
                        if (!isFinishing() && !isDestroyed() && uri.equals(img.getTag()) && preview != null) {
                            img.setImageBitmap(preview);
                        }
                    });
                } catch (IOException e) {
                    Log.w(TAG, "Failed to decode ronda photo preview", e);
                }
            });
            img.setOnClickListener(v -> showRondaPhotoPreview(uri));

            final int index = i;
            btnRemove.setOnClickListener(v -> {
                selectedPhotoUris.remove(index);
                renderPhotoPreviews();
            });
            layoutPhotosContainer.addView(view);
        }
    }

    private void showRondaPhotoPreview(Uri uri) {
        ImageView preview = new ImageView(this);
        preview.setAdjustViewBounds(true);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(preview)
                .setPositiveButton("Close", null)
                .create();
        dialog.show();
        executor.execute(() -> {
            try {
                Bitmap bmp = ImageUtils.decodeUpright(this, uri, ImageUtils.EVIDENCE_MAX_DIM);
                mainHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed() && dialog.isShowing() && bmp != null) {
                        preview.setImageBitmap(bmp);
                    }
                });
            } catch (IOException e) {
                Log.w(TAG, "Failed to decode full ronda preview", e);
            }
        });
    }

    private void deleteRecursively(File file) {
        if (!file.exists()) return;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                deleteRecursively(child);
            }
        }
        file.delete();
    }

    private void setupMap() {
        MapConfig.configureMap(this, mapView);
        mapView.getController().setZoom(16.5);
        
        // Default to Lipa City Batangas (BarangayGeofence.DEFAULT_LAT/LNG) instead of emulator default (Mountain View, CA)
        incidentLat = BarangayGeofence.DEFAULT_LAT;
        incidentLng = BarangayGeofence.DEFAULT_LNG;
        GeoPoint defaultCenter = new GeoPoint(incidentLat, incidentLng);
        mapView.getController().setCenter(defaultCenter);

        incidentMarker = new Marker(mapView);
        incidentMarker.setTitle("Incident Location");
        incidentMarker.setSnippet("Drag pin to refine exact incident spot");
        incidentMarker.setDraggable(true);
        incidentMarker.setPosition(defaultCenter);
        
        // Reverse geocode default center initially
        reverseGeocode(incidentLat, incidentLng);
        incidentMarker.setOnMarkerDragListener(new Marker.OnMarkerDragListener() {
            @Override
            public void onMarkerDrag(Marker marker) {}

            @Override
            public void onMarkerDragEnd(Marker marker) {
                GeoPoint pos = marker.getPosition();
                incidentLat = pos.getLatitude();
                incidentLng = pos.getLongitude();
                reverseGeocode(incidentLat, incidentLng);
            }

            @Override
            public void onMarkerDragStart(Marker marker) {}
        });
        mapView.getOverlays().add(incidentMarker);

        // Also allow tapping on the map to place the incident pin
        MapEventsOverlay overlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                incidentLat = p.getLatitude();
                incidentLng = p.getLongitude();
                incidentMarker.setPosition(p);
                mapView.invalidate();
                reverseGeocode(incidentLat, incidentLng);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        });
        mapView.getOverlays().add(0, overlay);

        btnRecenterGps.setOnClickListener(v -> fetchDeviceLocation(true));
    }

    private void checkAndRequestLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fetchDeviceLocation(false);
        } else {
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION)) {
                new AlertDialog.Builder(this)
                        .setTitle("Location Permission Needed")
                        .setMessage("IServeKo needs your precise GPS location to dispatch patrol unit to the exact incident spot.")
                        .setPositiveButton("Grant", (dialog, which) -> {
                            ActivityCompat.requestPermissions(this,
                                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                                    PERMISSION_REQ_LOCATION);
                        })
                        .setNegativeButton("Cancel", (dialog, which) -> {
                            Toast.makeText(this, "Location permission denied. Please enter your landmark manually.", Toast.LENGTH_LONG).show();
                        })
                        .show();
            } else {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                        PERMISSION_REQ_LOCATION);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQ_LOCATION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                fetchDeviceLocation(false);
            } else {
                Toast.makeText(this, "Location access denied. Please specify your location using landmark/address.", Toast.LENGTH_LONG).show();
            }
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchDeviceLocation(boolean forceAnimate) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Location permission not granted", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            android.location.LocationManager locationManager = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
            android.location.Location loc = null;
            if (locationManager != null) {
                if (locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
                    loc = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                }
                if (loc == null && locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)) {
                    loc = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                }
            }

            if (loc != null) {
                double lat = loc.getLatitude();
                double lng = loc.getLongitude();

                // Check if emulator default Mountain View location (~37.42, -122.08)
                if (Math.abs(lat - 37.42) < 0.1 && Math.abs(lng - (-122.08)) < 0.1) {
                    Toast.makeText(this, "Emulator default location detected, set a mock location in Extended Controls", Toast.LENGTH_LONG).show();
                    return;
                }

                deviceLat = lat;
                deviceLng = lng;
                incidentLat = lat;
                incidentLng = lng;

                GeoPoint pt = new GeoPoint(incidentLat, incidentLng);
                incidentMarker.setPosition(pt);
                mapView.getController().animateTo(pt);
                reverseGeocode(incidentLat, incidentLng);
            } else {
                Toast.makeText(this, "Unable to get device location. Using Lipa default.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error fetching location", e);
            Toast.makeText(this, "Location error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private long lastGeocodeTime = 0;

    private void reverseGeocode(double lat, double lng) {
        long now = System.currentTimeMillis();
        if (now - lastGeocodeTime < 1000) {
            return; // Throttle to max 1 request per second
        }
        lastGeocodeTime = now;

        txtGeocodedAddress.setText("Resolving address...");
        executor.execute(() -> {
            String resolved = "";
            try {
                // Use HttpURLConnection with Nominatim API and custom User-Agent to satisfy policy
                String urlString = String.format(Locale.US, "https://nominatim.openstreetmap.org/reverse?format=json&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1", lat, lng);
                java.net.URL url = new java.net.URL(urlString);
                java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "IServeKo/1.0 (christan.dev@example.com)");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);

                if (conn.getResponseCode() == 200) {
                    java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    reader.close();

                    org.json.JSONObject json = new org.json.JSONObject(sb.toString());
                    if (json.has("display_name")) {
                        resolved = json.getString("display_name");
                    }
                }
                conn.disconnect();
            } catch (Exception e) {
                Log.w(TAG, "Nominatim geocoding failed: " + e.getMessage());
            }

            final String finalAddress = resolved;
            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (finalAddress.isEmpty()) {
                    incidentAddress = "";
                    txtGeocodedAddress.setText(String.format(Locale.getDefault(), "Lat: %.5f, Lng: %.5f", lat, lng));
                } else {
                    incidentAddress = finalAddress;
                    txtGeocodedAddress.setText("📍 " + finalAddress);
                    if (inputLandmark.getText() == null || inputLandmark.getText().toString().trim().isEmpty()) {
                        inputLandmark.setText(finalAddress);
                    }
                }
            });
        });
    }

    private void setupForm() {
        String[] reasons = {
                "Theft/Break-ins",
                "Noise Disturbance",
                "Curfew for Minors",
                "Poorly Lit Area",
                "Late-Night Commuter Safety",
                "Faster Emergency Response",
                "Other"
        };
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, reasons);
        spinnerReason.setAdapter(spinnerAdapter);

        spinnerReason.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = reasons[position];
                if ("Other".equalsIgnoreCase(selected)) {
                    layoutOtherReason.setVisibility(View.VISIBLE);
                } else {
                    layoutOtherReason.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                layoutOtherReason.setVisibility(View.GONE);
            }
        });

        btnSubmit.setOnClickListener(v -> validateAndConfirmSubmission());
    }

    private void setupRecyclerView() {
        adapter = new RondaRequestAdapter(false, request -> {
            Intent intent = new Intent(this, RondaStatusActivity.class);
            intent.putExtra("REQUEST_ID", request.getDocumentId());
            startActivity(intent);
        });
        recyclerMyRequests.setLayoutManager(new LinearLayoutManager(this));
        recyclerMyRequests.setAdapter(adapter);
    }

    private void validateAndConfirmSubmission() {
        // Block if phone not verified or empty
        if (!isPhoneVerified || residentMobile == null || residentMobile.trim().isEmpty()) {
            cardPhoneWarning.setVisibility(View.VISIBLE);
            new AlertDialog.Builder(this)
                    .setTitle("Phone Verification Required")
                    .setMessage("You cannot submit a Ronda Patrol Request without a verified mobile number. Please update and verify your phone number in Profile.")
                    .setPositiveButton("Go to Profile", (d, w) -> {
                        Intent intent = new Intent(this, profile.class);
                        startActivity(intent);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        // Location Check
        if (incidentLat == 0.0 && incidentLng == 0.0) {
            Toast.makeText(this, "Please select an incident location on the map.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Geofencing Check
        if (!BarangayGeofence.isInsideBarangay(incidentLat, incidentLng)) {
            BarangayGeofence.showOutOfJurisdictionAlert(this);
            return;
        }

        String landmark = inputLandmark.getText() != null ? inputLandmark.getText().toString().trim() : "";
        if (incidentAddress.isEmpty() && landmark.isEmpty()) {
            inputLandmark.setError("Please specify nearest landmark / purok");
            inputLandmark.requestFocus();
            return;
        }

        String selectedSpinner = spinnerReason.getSelectedItem() != null ? spinnerReason.getSelectedItem().toString() : "Other";
        String finalReason = selectedSpinner;
        if ("Other".equalsIgnoreCase(selectedSpinner)) {
            String customReason = inputOtherReason.getText() != null ? inputOtherReason.getText().toString().trim() : "";
            if (customReason.isEmpty()) {
                inputOtherReason.setError("Please specify your reason");
                inputOtherReason.requestFocus();
                return;
            }
            finalReason = customReason;
        }

        String urgency = "Medium";
        int checkedId = radioGroupUrgency.getCheckedRadioButtonId();
        if (checkedId == R.id.radioLow) urgency = "Low";
        else if (checkedId == R.id.radioHigh) urgency = "High";

        String notes = inputNotes.getText() != null ? inputNotes.getText().toString().trim() : "";

        // Check Anti-Prank Cooldown
        checkCooldownAndShowDialog(finalReason, urgency, landmark, notes);
    }

    private void checkCooldownAndShowDialog(String reason, String urgency, String landmark, String notes) {
        btnSubmit.setEnabled(false);

        // Check if there's an active request (Pending, Dispatched, On-Site) or submitted within 5 mins
        long fiveMinutesAgoMillis = System.currentTimeMillis() - (5 * 60 * 1000);
        Date fiveMinsAgo = new Date(fiveMinutesAgoMillis);

        db.collection("ronda_request")
                .whereEqualTo("uid", residentUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    btnSubmit.setEnabled(true);
                    boolean hasActive = false;
                    boolean withinCooldown = false;

                    for (QueryDocumentSnapshot doc : snapshot) {
                        String st = doc.getString("status");
                        if ("Pending".equalsIgnoreCase(st) || "Approved".equalsIgnoreCase(st)) {
                            hasActive = true;
                            break;
                        }

                        Timestamp createdAt = doc.getTimestamp("createdAt");
                        if (createdAt != null && createdAt.toDate().after(fiveMinsAgo)) {
                            withinCooldown = true;
                        }
                    }

                    if (hasActive) {
                        new AlertDialog.Builder(this)
                                .setTitle("Active Request Ongoing")
                                .setMessage("You already have an active patrol request in progress. Please track or cancel it before creating another.")
                                .setPositiveButton("OK", null)
                                .show();
                        return;
                    }

                    if (withinCooldown) {
                        new AlertDialog.Builder(this)
                                .setTitle("Cooldown Active")
                                .setMessage("To prevent prank reports, patrol requests have a 5-minute cooldown between submissions. Please wait before submitting another.")
                                .setPositiveButton("OK", null)
                                .show();
                        return;
                    }

                    showAntiPrankConfirmation(reason, urgency, landmark, notes);
                })
                .addOnFailureListener(e -> {
                    btnSubmit.setEnabled(true);
                    showAntiPrankConfirmation(reason, urgency, landmark, notes);
                });
    }

    private void showAntiPrankConfirmation(String reason, String urgency, String landmark, String notes) {
        String displayAddr = !incidentAddress.isEmpty() ? incidentAddress : landmark;

        String message = "Please review your Ronda Patrol Request details:\n\n" +
                "• Incident Spot: " + displayAddr + "\n" +
                "• Urgency: " + urgency + "\n" +
                "• Reason: " + reason + "\n" +
                "• Contact Number: " + residentMobile + "\n" +
                "• Photos Attached: " + selectedPhotoUris.size() + "\n\n" +
                "⚠️ Submitting false emergency reports may result in account suspension or barangay sanctions.";

        new AlertDialog.Builder(this)
                .setTitle("Confirm Ronda Patrol Request")
                .setMessage(message)
                .setPositiveButton("Confirm & Send", (dialog, which) -> executeSubmission(reason, urgency, landmark, notes))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void executeSubmission(String reason, String urgency, String landmark, String notes) {
        btnSubmit.setEnabled(false);
        btnSubmit.setText("Submitting...");

        String nowTimeStr = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date());

        Map<String, Object> data = new HashMap<>();
        data.put("uid", residentUid);
        data.put("residentName", residentName);
        data.put("mobileNumber", residentMobile);
        data.put("phone", residentMobile);
        data.put("address", residentAddress);
        data.put("resident_email", currentEmail);

        data.put("reason", reason);
        data.put("urgency", urgency);
        data.put("landmark", landmark);
        data.put("incident_address", incidentAddress);
        data.put("location", !incidentAddress.isEmpty() ? incidentAddress : landmark);
        data.put("incident_lat", incidentLat);
        data.put("incident_lng", incidentLng);
        data.put("resident_lat", deviceLat != 0.0 ? deviceLat : incidentLat);
        data.put("resident_lng", deviceLng != 0.0 ? deviceLng : incidentLng);

        data.put("notes", notes);
        data.put("status", "Pending");
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());
        data.put("updatedBy", residentUid);
        data.put("lastLocationUpdate", FieldValue.serverTimestamp());
        data.put("request_time", nowTimeStr);
        data.put("officialRemarks", "");

        uploadRondaPhotos(selectedPhotoUris, urls -> {
            data.put("photoUrls", urls);
            db.collection("ronda_request").add(data)
                    .addOnSuccessListener(documentReference -> {
                        String reqId = documentReference.getId();
                        RondaTrackingService.start(this, reqId);
                        Toast.makeText(this, "Ronda patrol request dispatched!", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(this, RondaStatusActivity.class);
                        intent.putExtra("REQUEST_ID", reqId);
                        startActivity(intent);
                        finish();
                    })
                    .addOnFailureListener(e -> {
                        btnSubmit.setEnabled(true);
                        btnSubmit.setText("Submit Ronda Request");
                        Log.e(TAG, "Submission failed", e);
                        Toast.makeText(this, "Failed to submit ronda request.", Toast.LENGTH_LONG).show();
                    });
        }, message -> {
            btnSubmit.setEnabled(true);
            btnSubmit.setText("Submit Ronda Request");
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        });
    }

    private interface PhotoUploadCallback { void onSuccess(List<String> urls); }
    private interface PhotoFailureCallback { void onFailure(String message); }

    private void uploadRondaPhotos(List<Uri> photoUris, PhotoUploadCallback success,
                                   PhotoFailureCallback failure) {
        if (photoUris == null || photoUris.isEmpty()) { success.onSuccess(new ArrayList<>()); return; }
        uploadNextRondaPhoto(new ArrayList<>(photoUris), 0, new ArrayList<>(), success, failure);
    }

    private void uploadNextRondaPhoto(List<Uri> photos, int index, List<String> urls,
                                      PhotoUploadCallback success, PhotoFailureCallback failure) {
        if (index >= photos.size()) { success.onSuccess(urls); return; }
        String path = residentUid + "/" + System.currentTimeMillis() + "_" + index + ".jpg";
        SupabaseStorage.uploadImage(this, photos.get(index), "ronda_request", path,
                new SupabaseStorage.Callback() {
                    @Override public void onSuccess(String publicUrl) {
                        urls.add(publicUrl);
                        uploadNextRondaPhoto(photos, index + 1, urls, success, failure);
                    }
                    @Override public void onFailure(String message, Exception cause) { failure.onFailure(message); }
                });
    }

    private void loadResidentProfile() {
        if (!residentUid.isEmpty()) {
            db.collection("users").document(residentUid).get()
                    .addOnSuccessListener(doc -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (doc.exists()) {
                            String name = UserProfileRepository.extractFullName(doc);
                            if (!name.isEmpty()) residentName = name;

                            String email = doc.getString("email");
                            if (email != null && !email.isEmpty()) currentEmail = email;

                            residentMobile = UserProfileRepository.extractMobileNumber(doc);
                            residentAddress = UserProfileRepository.extractAddress(doc);

                            Boolean verified = doc.getBoolean("phoneVerified");
                            if (verified != null) {
                                isPhoneVerified = verified;
                            } else {
                                isPhoneVerified = !residentMobile.trim().isEmpty();
                            }

                            txtResidentName.setText(residentName);
                            txtResidentMobile.setText(String.format("Mobile: %s", residentMobile.isEmpty() ? "N/A" : residentMobile));
                            txtResidentAddress.setText(String.format("Address: %s", residentAddress.isEmpty() ? "N/A" : residentAddress));

                            if (!isPhoneVerified || residentMobile.isEmpty()) {
                                cardPhoneWarning.setVisibility(View.VISIBLE);
                                txtPhoneWarningMsg.setText("Mobile number unverified or missing. Verified phone is required for Ronda Patrol.");
                            } else {
                                cardPhoneWarning.setVisibility(View.GONE);
                            }
                        }
                    })
                    .addOnFailureListener(e -> Log.e(TAG, "Failed to load user profile", e));
        }
    }

    private void startRealtimeListener() {
        if (isFinishing() || isDestroyed() || residentUid.isEmpty()) return;

        if (listenerRegistration != null) listenerRegistration.remove();

        listenerRegistration = db.collection("ronda_request")
                .whereEqualTo("uid", residentUid)
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e(TAG, "Error loading requests", error);
                        return;
                    }
                    List<RondaRequest> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            RondaRequest req = doc.toObject(RondaRequest.class);
                            req.setDocumentId(doc.getId());
                            list.add(req);
                        }
                    }
                    list.sort((a, b) -> {
                        Object dtA = a.getRequestDateObject();
                        Object dtB = b.getRequestDateObject();
                        if (dtA instanceof Timestamp && dtB instanceof Timestamp) {
                            return ((Timestamp) dtB).compareTo((Timestamp) dtA);
                        }
                        return 0;
                    });
                    adapter.setRequests(list);
                    txtEmptyRequests.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                });
    }
}
