package com.example.iserveko;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewParent;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class BorrowResidentActivity extends AppCompatActivity {

    private static final String TAG = "BorrowResident";
    private FirebaseFirestore db;
    private RecyclerView recyclerView;
    private BorrowAdapter adapter;
    private TextView txtInventoryStatus;

    private String residentEmail = "";
    private String residentUid = "";
    private String residentName = "Resident";
    private String residentMobile = "";
    private String residentAddress = "";

    private long availableTables = 0;
    private long availableChairs = 0;
    private ListenerRegistration stockListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_borrow_resident);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            residentUid = currentUser.getUid();
            residentEmail = currentUser.getEmail();
        }

        if (getIntent().hasExtra("EMAIL") && getIntent().getStringExtra("EMAIL") != null) {
            residentEmail = getIntent().getStringExtra("EMAIL");
        }
        if (residentEmail == null || residentEmail.isEmpty()) {
            residentEmail = SessionManager.getEmail(this, "resident@iserveko.com");
        }

        residentName = SessionManager.getDisplayName(this, "Resident");
        UserProfileRepository.loadCurrentUserProfile(this, data -> {
            residentName = UserProfileRepository.getString(data, "fullName");
            residentEmail = UserProfileRepository.getString(data, "email");
            residentMobile = UserProfileRepository.getString(data, "mobileNumber");
            residentAddress = UserProfileRepository.getString(data, "address");
        });

        txtInventoryStatus = findViewById(R.id.txtInventoryStatus);
        recyclerView = findViewById(R.id.recyclerViewBorrowRequests);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnNewBorrowRequest).setOnClickListener(v -> showCreateRequestDialog());

        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_services);

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_services) {
                return true;
            }
            Intent intent = null;
            if (itemId == R.id.nav_home) {
                intent = new Intent(this, ResidentDashboardActivity.class);
            } else if (itemId == R.id.nav_announcements) {
                intent = new Intent(this, AnnouncementResidentActivity.class);
            } else if (itemId == R.id.nav_notifications) {
                intent = new Intent(this, NotificationsActivity.class);
            } else if (itemId == R.id.nav_profile) {
                intent = new Intent(this, profile.class);
            }

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                if (getIntent().hasExtra("EMAIL")) intent.putExtra("EMAIL", getIntent().getStringExtra("EMAIL"));
                startActivity(intent);
                return true;
            }
            return false;
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        startStockListener();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (stockListener != null) {
            stockListener.remove();
            stockListener = null;
        }
    }

    private void startStockListener() {
        if (isFinishing() || isDestroyed()) return;
        if (stockListener != null) stockListener.remove();

        stockListener = db.collection("borrow_stock").document("main")
                .addSnapshotListener((stockDoc, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null || stockDoc == null || !stockDoc.exists()) {
                        db.collection("borrow_stock").limit(1).get().addOnSuccessListener(snap -> {
                            if (!snap.isEmpty()) {
                                parseStockDocAndLoadRequests(snap.getDocuments().get(0));
                            } else {
                                parseStockDocAndLoadRequests(null);
                            }
                        }).addOnFailureListener(e -> parseStockDocAndLoadRequests(null));
                        return;
                    }
                    parseStockDocAndLoadRequests(stockDoc);
                });
    }

    private void parseStockDocAndLoadRequests(DocumentSnapshot stockDoc) {
        long totalTables = 20;
        long totalChairs = 100;
        if (stockDoc != null && stockDoc.exists()) {
            Long t = stockDoc.getLong("tables");
            if (t == null) t = stockDoc.getLong("Tables");
            if (t == null) t = stockDoc.getLong("table");
            if (t == null) t = stockDoc.getLong("Table");
            if (t != null) totalTables = t;

            Long c = stockDoc.getLong("chairs");
            if (c == null) c = stockDoc.getLong("Chairs");
            if (c == null) c = stockDoc.getLong("chair");
            if (c == null) c = stockDoc.getLong("Chair");
            if (c != null) totalChairs = c;
        }

        final long fTotalTables = totalTables;
        final long fTotalChairs = totalChairs;

        db.collection("borrow_requests")
                .whereEqualTo("status", "Approved")
                .get()
                .addOnSuccessListener(snap -> {
                    long usedTables = 0, usedChairs = 0;
                    for (DocumentSnapshot d : snap) {
                        Long t = d.getLong("tables_requested");
                        Long c = d.getLong("chairs_requested");
                        usedTables += t != null ? t : 0;
                        usedChairs += c != null ? c : 0;
                    }
                    availableTables = BorrowStockCalculator.remaining(fTotalTables, usedTables);
                    availableChairs = BorrowStockCalculator.remaining(fTotalChairs, usedChairs);
                    if (txtInventoryStatus != null) {
                        txtInventoryStatus.setText("Tables: " + availableTables + " | Chairs: " + availableChairs);
                    }
                    loadMyRequests();
                })
                .addOnFailureListener(e -> {
                    availableTables = fTotalTables;
                    availableChairs = fTotalChairs;
                    if (txtInventoryStatus != null) {
                        txtInventoryStatus.setText("Tables: " + fTotalTables + " | Chairs: " + fTotalChairs);
                    }
                    loadMyRequests();
                });
    }

    private void loadMyRequests() {
        if (residentEmail == null || residentEmail.isEmpty()) return;
        db.collection("borrow_requests")
                .whereEqualTo("uid", residentUid)
                .get()
                .addOnSuccessListener(snap -> {
                    if (isFinishing() || isDestroyed()) return;
                    List<BorrowRequest> list = new ArrayList<>();
                    for (DocumentSnapshot d : snap) {
                        BorrowRequest req = d.toObject(BorrowRequest.class);
                        if (req != null) {
                            req.setDocumentId(d.getId());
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
                    bindAdapter(list);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load borrow requests", e);
                    Toast.makeText(this, "Could not load your requests.", Toast.LENGTH_SHORT).show();
                });
    }

    private void bindAdapter(List<BorrowRequest> list) {
        adapter = new BorrowAdapter(list, false, new BorrowAdapter.OnBorrowActionListener() {
            @Override public void onApprove(BorrowRequest request) {}
            @Override public void onDecline(BorrowRequest request) {}
            @Override public void onMarkReturned(BorrowRequest request) {}
            @Override public void onCancel(BorrowRequest request) { showCancelDialog(request); }
            @Override public void onReturnEquipment(BorrowRequest request) { showReturnEquipmentDialog(request); }
        });
        recyclerView.setAdapter(adapter);
    }

    private TextInputLayout findInputLayout(View editText) {
        ViewParent parent = editText.getParent();
        while (parent != null) {
            if (parent instanceof TextInputLayout) {
                return (TextInputLayout) parent;
            }
            parent = parent.getParent();
        }
        return null;
    }

    private Date selectedBorrowDate = new Date();

    private void openDatePicker(EditText target) {
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText("Select date needed")
                .build();

        picker.addOnPositiveButtonClickListener(selection -> {
            selectedBorrowDate = new Date(selection);
            SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
            target.setText(sdf.format(selectedBorrowDate));
        });

        picker.show(getSupportFragmentManager(), "BORROW_DATE_PICKER");
    }

    private void showCreateRequestDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_borrow_request, null);
        TextView txtStock = view.findViewById(R.id.txtDialogAvailableStock);
        EditText inputBorrowerName = view.findViewById(R.id.inputBorrowerName);
        EditText inputBorrowerEmail = view.findViewById(R.id.inputBorrowerEmail);
        EditText inputBorrowerMobile = view.findViewById(R.id.inputBorrowerMobile);
        EditText inputBorrowerAddress = view.findViewById(R.id.inputBorrowerAddress);
        EditText inputTables = view.findViewById(R.id.inputTablesCount);
        EditText inputChairs = view.findViewById(R.id.inputChairsCount);
        EditText inputBorrowDate = view.findViewById(R.id.inputBorrowDate);
        EditText inputPurpose = view.findViewById(R.id.inputPurpose);

        inputBorrowerName.setText(residentName);
        inputBorrowerEmail.setText(residentEmail);
        inputBorrowerMobile.setText(residentMobile);
        inputBorrowerAddress.setText(residentAddress);

        txtStock.setText("Available: 🪑 " + availableTables + " Tables | 🪑 " + availableChairs + " Chairs");

        if (txtStock.getParent() instanceof MaterialCardView) {
            MaterialCardView cardStock = (MaterialCardView) txtStock.getParent();
            boolean lowStock = availableTables < 5 || availableChairs < 20;
            cardStock.setCardBackgroundColor(Color.parseColor(lowStock ? "#BA1A1A" : "#2E7D32"));
        }

        TextInputLayout tablesLayout = findInputLayout(inputTables);
        if (tablesLayout != null) tablesLayout.setHint("Tables (Max: " + availableTables + ")");
        TextInputLayout chairsLayout = findInputLayout(inputChairs);
        if (chairsLayout != null) chairsLayout.setHint("Chairs (Max: " + availableChairs + ")");

        selectedBorrowDate = new Date();
        String defaultDate = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(selectedBorrowDate);
        inputBorrowDate.setText(defaultDate);

        inputBorrowDate.setFocusable(false);
        inputBorrowDate.setClickable(true);
        inputBorrowDate.setOnClickListener(v -> openDatePicker(inputBorrowDate));
        TextInputLayout dateLayout = findInputLayout(inputBorrowDate);
        if (dateLayout != null) {
            dateLayout.setEndIconOnClickListener(v -> openDatePicker(inputBorrowDate));
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(view)
                .setPositiveButton("Submit Request", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(btnView -> {
            String nameStr = inputBorrowerName.getText().toString().trim();
            String emailStr = inputBorrowerEmail.getText().toString().trim();
            String mobileStr = inputBorrowerMobile.getText().toString().trim();
            String addressStr = inputBorrowerAddress.getText().toString().trim();
            String tablesStr = inputTables.getText().toString().trim();
            String chairsStr = inputChairs.getText().toString().trim();
            String purpose = inputPurpose.getText().toString().trim();

            if (nameStr.isEmpty() || emailStr.isEmpty()) {
                Toast.makeText(this, "Please enter your name and email.", Toast.LENGTH_SHORT).show();
                return;
            }

            residentName = nameStr;
            residentEmail = emailStr;
            residentMobile = mobileStr;
            residentAddress = addressStr;

            int tables;
            int chairs;
            try {
                tables = tablesStr.isEmpty() ? 0 : Integer.parseInt(tablesStr);
                chairs = chairsStr.isEmpty() ? 0 : Integer.parseInt(chairsStr);
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Please enter valid numbers.", Toast.LENGTH_SHORT).show();
                return;
            }

            if (tables <= 0 && chairs <= 0) {
                Toast.makeText(this, "Please request at least 1 table or chair.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (tables > availableTables) {
                Toast.makeText(this, "Requested tables (" + tables + ") exceeds available stock (" + availableTables + ").", Toast.LENGTH_LONG).show();
                return;
            }
            if (chairs > availableChairs) {
                Toast.makeText(this, "Requested chairs (" + chairs + ") exceeds available stock (" + availableChairs + ").", Toast.LENGTH_LONG).show();
                return;
            }
            if (purpose.isEmpty()) {
                Toast.makeText(this, "Please enter purpose.", Toast.LENGTH_SHORT).show();
                return;
            }

            btnView.setEnabled(false);
            dialog.dismiss();
            submitRequest(residentName, residentEmail, tables, chairs, purpose, "", selectedBorrowDate);
        });
    }

    private void submitRequest(String name, String email, int tables, int chairs, String purpose, String remarks, Date borrowDate) {
        Map<String, Object> req = new HashMap<>();
        req.put("resident_name", name);
        req.put("resident_email", email);
        req.put("mobileNumber", residentMobile);
        req.put("address", residentAddress);
        req.put("uid", residentUid);
        req.put("tables_requested", tables);
        req.put("chairs_requested", chairs);
        req.put("purpose", purpose);
        req.put("officialRemarks", remarks != null ? remarks : "");
        req.put("borrow_date", new Timestamp(borrowDate));
        req.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        req.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        req.put("updatedBy", residentUid);
        req.put("status", "Pending");

        db.collection("borrow_requests").add(req)
                .addOnSuccessListener(r -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Request sent", Toast.LENGTH_SHORT).show();
                    startStockListener();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Log.e(TAG, "Failed to send request", e);
                    Toast.makeText(this, "Failed to send request", Toast.LENGTH_SHORT).show();
                });
    }

    private void showCancelDialog(BorrowRequest request) {
        new AlertDialog.Builder(this)
                .setTitle("Cancel Borrow Request")
                .setMessage("Are you sure you want to cancel this pending borrowing request?")
                .setPositiveButton("Yes, Cancel", (dialog, which) -> cancelRequest(request))
                .setNegativeButton("No", null)
                .show();
    }

    private void cancelRequest(BorrowRequest request) {
        if (request.getDocumentId() == null) return;
        db.collection("borrow_requests").document(request.getDocumentId())
                .update("status", "Cancelled",
                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "updatedBy", residentUid)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Request cancelled", Toast.LENGTH_SHORT).show();
                    startStockListener();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to cancel request", e);
                    Toast.makeText(this, "Failed to cancel request", Toast.LENGTH_SHORT).show();
                });
    }

    private void showReturnEquipmentDialog(BorrowRequest request) {
        new AlertDialog.Builder(this)
                .setTitle("Return Equipment")
                .setMessage("Confirm return of " + request.getTablesRequested() + " table(s) and "
                        + request.getChairsRequested() + " chair(s) to the barangay?")
                .setPositiveButton("Confirm Return", (dialog, which) -> returnEquipment(request))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void returnEquipment(BorrowRequest request) {
        if (request.getDocumentId() == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Completed");
        updates.put("officialRemarks", "Returned by Resident");
        updates.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        updates.put("updatedBy", residentUid);

        db.collection("borrow_requests").document(request.getDocumentId())
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Equipment marked as returned", Toast.LENGTH_SHORT).show();
                    startStockListener();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to return equipment", e);
                    Toast.makeText(this, "Failed to return equipment", Toast.LENGTH_SHORT).show();
                });
    }
}
