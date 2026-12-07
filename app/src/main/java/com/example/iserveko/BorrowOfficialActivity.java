package com.example.iserveko;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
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
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BorrowOfficialActivity extends AppCompatActivity {

    private static final String TAG = "BorrowOfficial";
    private FirebaseFirestore db;
    private RecyclerView recyclerView;
    private BorrowAdapter adapter;
    private ChipGroup chipGroupStatus;

    private String currentSelectedStatus = "All";

    private ListenerRegistration inventoryListener;
    private ListenerRegistration requestsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_borrow_official);
        ConnectivityBanner.attach(this, findViewById(android.R.id.content));

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (!SessionManager.isOfficial(this, false)) {
            Toast.makeText(this, "Access restricted to Barangay Officials only.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        db = FirebaseFirestore.getInstance();
        String requestedStatus = getIntent().getStringExtra("STATUS_FILTER");
        if (requestedStatus != null && !requestedStatus.isEmpty()) currentSelectedStatus = requestedStatus;

        chipGroupStatus = findViewById(R.id.chipGroupStatus);
        recyclerView = findViewById(R.id.recyclerViewBorrowRequests);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        setupManageStockSection();

        chipGroupStatus.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chipPending)) {
                currentSelectedStatus = "Pending";
            } else if (checkedIds.contains(R.id.chipApproved)) {
                currentSelectedStatus = "Approved";
            } else if (checkedIds.contains(R.id.chipDeclined)) {
                currentSelectedStatus = "Rejected";
            } else if (checkedIds.contains(R.id.chipReturned)) {
                currentSelectedStatus = "Completed";
            } else {
                currentSelectedStatus = "All";
            }

            if (adapter != null) {
                adapter.filterByStatus(currentSelectedStatus);
            }
        });

        BottomNavigationView bottomNavigationView = findViewById(R.id.bottomNavigation);
        bottomNavigationView.setOnItemSelectedListener(null);
        bottomNavigationView.setSelectedItemId(R.id.nav_services);

        bottomNavigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            Class<?> targetClass = null;
            if (itemId == R.id.nav_home) {
                targetClass = OfficialDashboardActivity.class;
            } else if (itemId == R.id.nav_announcements) {
                targetClass = AnnouncementOfficialActivity.class;
            } else if (itemId == R.id.nav_services) {
                targetClass = Service.class;
            } else if (itemId == R.id.nav_notifications) {
                targetClass = NotificationsActivity.class;
            } else if (itemId == R.id.nav_profile) {
                targetClass = profile.class;
            }

            if (targetClass != null) {
                Intent intent = new Intent(this, targetClass);
                intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                intent.putExtra("IS_OFFICIAL", true);
                if (getIntent().hasExtra("EMAIL")) intent.putExtra("EMAIL", getIntent().getStringExtra("EMAIL"));
                startActivity(intent);
                overridePendingTransition(0, 0);
                return true;
            }
            return false;
        });
    }

    private void setupManageStockSection() {
        LinearLayout layoutCards = findViewById(R.id.layoutInventoryCards);
        if (layoutCards == null) return;
        layoutCards.removeAllViews();

        View stockView = LayoutInflater.from(this).inflate(R.layout.item_borrow_inventory, layoutCards, false);
        layoutCards.addView(stockView);

        TextView txtName = stockView.findViewById(R.id.txtInventoryItemName);
        TextView txtAvail = stockView.findViewById(R.id.txtInventoryAvailable);
        txtName.setText("Manage Inventory Stock (Tables & Chairs)");
        txtAvail.setText("Loading stock...");

        Button btnAddStock = stockView.findViewById(R.id.btnAddInventoryStock);
        btnAddStock.setText("Modify Stock");
        btnAddStock.setOnClickListener(v -> showManageStockDialog());
    }

    private void showManageStockDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, pad / 2);

        TextView labelItem = new TextView(this);
        labelItem.setText("Select Item:");
        layout.addView(labelItem);

        Spinner spinnerItem = new Spinner(this);
        ArrayAdapter<String> itemAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"tables", "chairs"});
        spinnerItem.setAdapter(itemAdapter);
        layout.addView(spinnerItem);

        TextView labelAction = new TextView(this);
        labelAction.setText("Action:");
        labelAction.setPadding(0, 16, 0, 0);
        layout.addView(labelAction);

        Spinner spinnerAction = new Spinner(this);
        ArrayAdapter<String> actionAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Add", "Subtract"});
        spinnerAction.setAdapter(actionAdapter);
        layout.addView(spinnerAction);

        TextView labelAmount = new TextView(this);
        labelAmount.setText("Amount:");
        labelAmount.setPadding(0, 16, 0, 0);
        layout.addView(labelAmount);

        EditText inputAmount = new EditText(this);
        inputAmount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        inputAmount.setText("10");
        layout.addView(inputAmount);

        new AlertDialog.Builder(this)
                .setTitle("Manage Stock (Official)")
                .setView(layout)
                .setPositiveButton("Confirm", (dialog, which) -> {
                    String item = spinnerItem.getSelectedItem().toString();
                    boolean isAdd = "Add".equals(spinnerAction.getSelectedItem().toString());
                    String amtStr = inputAmount.getText().toString().trim();
                    long amount = 0;
                    try {
                        amount = Long.parseLong(amtStr);
                    } catch (NumberFormatException ignored) {}

                    if (amount <= 0) {
                        Toast.makeText(this, "Enter a valid amount", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    modifyStock(item, isAdd ? amount : -amount);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void modifyStock(String field, long delta) {
        db.collection("borrow_stock").limit(1).get().addOnSuccessListener(snap -> {
            DocumentReference stockRef;
            if (!snap.isEmpty()) {
                stockRef = snap.getDocuments().get(0).getReference();
            } else {
                stockRef = db.collection("borrow_stock").document("main");
            }

            db.runTransaction(transaction -> {
                DocumentSnapshot stockSnap = transaction.get(stockRef);
                String tKey = "tables";
                String cKey = "chairs";
                if (stockSnap.exists()) {
                    if (stockSnap.contains("Table")) tKey = "Table";
                    else if (stockSnap.contains("TABLES")) tKey = "TABLES";
                    if (stockSnap.contains("Chairs")) cKey = "Chairs";
                    else if (stockSnap.contains("CHAIRS")) cKey = "CHAIRS";
                }

                String targetKey = field.equalsIgnoreCase("tables") ? tKey : cKey;
                Long curVal = stockSnap.exists() ? stockSnap.getLong(targetKey) : null;
                if (curVal == null) {
                    if (targetKey.equals("tables")) curVal = stockSnap.exists() ? stockSnap.getLong("Table") : 20;
                    else curVal = stockSnap.exists() ? stockSnap.getLong("Chairs") : 100;
                }
                long current = curVal != null ? curVal : (targetKey.toLowerCase().contains("table") ? 20 : 100);
                long next = current + delta;
                if (next < 0) {
                    throw new FirebaseFirestoreException("Stock cannot go below 0", FirebaseFirestoreException.Code.ABORTED);
                }

                Map<String, Object> updateMap = new HashMap<>();
                updateMap.put(targetKey, next);
                transaction.set(stockRef, updateMap, com.google.firebase.firestore.SetOptions.merge());
                return null;
            }).addOnSuccessListener(aVoid -> {
                if (isFinishing() || isDestroyed()) return;
                AuditLogHelper.write("stock_change", "borrow_stock", stockRef.getId());
                Toast.makeText(this, "Stock updated successfully", Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(e -> {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(this, "Failed to update stock: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        }).addOnFailureListener(e -> Toast.makeText(this, "Stock document not found.", Toast.LENGTH_SHORT).show());
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRealtimeListeners();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (inventoryListener != null) {
            inventoryListener.remove();
            inventoryListener = null;
        }
        if (requestsListener != null) {
            requestsListener.remove();
            requestsListener = null;
        }
    }

    private void startRealtimeListeners() {
        if (isFinishing() || isDestroyed()) return;
        if (inventoryListener != null) inventoryListener.remove();
        if (requestsListener != null) requestsListener.remove();

        inventoryListener = db.collection("borrow_stock").limit(1)
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null || snapshot == null || snapshot.isEmpty()) {
                        Log.e(TAG, "Stock listener error", error);
                        return;
                    }
                    DocumentSnapshot doc = snapshot.getDocuments().get(0);
                    Long tObj = doc.getLong("tables");
                    if (tObj == null) tObj = doc.getLong("Tables");
                    if (tObj == null) tObj = doc.getLong("Table");
                    if (tObj == null) tObj = doc.getLong("table");

                    Long cObj = doc.getLong("chairs");
                    if (cObj == null) cObj = doc.getLong("Chairs");
                    if (cObj == null) cObj = doc.getLong("Chair");
                    if (cObj == null) cObj = doc.getLong("chair");

                    long tables = tObj != null ? tObj : 20;
                    long chairs = cObj != null ? cObj : 100;

                    LinearLayout layoutCards = findViewById(R.id.layoutInventoryCards);
                    if (layoutCards != null && layoutCards.getChildCount() > 0) {
                        View stockView = layoutCards.getChildAt(0);
                        TextView txtAvail = stockView.findViewById(R.id.txtInventoryAvailable);
                        if (txtAvail != null) {
                            txtAvail.setText("Tables: " + tables + " | Chairs: " + chairs);
                        }
                    }
                });

        requestsListener = db.collection("borrow_requests")
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        Log.e(TAG, "Requests listener error", error);
                        Toast.makeText(this, "Could not load requests.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<BorrowRequest> list = new ArrayList<>();
                    if (snapshot != null) {
                        for (QueryDocumentSnapshot doc : snapshot) {
                            BorrowRequest req = doc.toObject(BorrowRequest.class);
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
                    bindAdapter(list);
                });
    }

    private void bindAdapter(List<BorrowRequest> list) {
        adapter = new BorrowAdapter(list, true, new BorrowAdapter.OnBorrowActionListener() {
            @Override public void onApprove(BorrowRequest request) { handleApproveRequest(request); }
            @Override public void onDecline(BorrowRequest request) { handleDeclineRequest(request); }
            @Override public void onMarkReturned(BorrowRequest request) { handleMarkReturnedRequest(request); }
            @Override public void onCancel(BorrowRequest request) {}
            @Override public void onReturnEquipment(BorrowRequest request) { handleMarkReturnedRequest(request); }
        });
        recyclerView.setAdapter(adapter);
        adapter.filterByStatus(currentSelectedStatus);
    }

    private void handleApproveRequest(BorrowRequest request) {
        if (request.getDocumentId() == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Approve Request")
                .setMessage("Approve borrowing request for " + request.getResidentName() + " ("
                        + request.getTablesRequested() + " tables, " + request.getChairsRequested() + " chairs)?")
                .setPositiveButton("Approve", (dialog, which) -> approveRequest(request))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void approveRequest(BorrowRequest request) {
        db.collection("borrow_stock").limit(1).get().addOnSuccessListener(snap -> {
            if (snap.isEmpty()) {
                Toast.makeText(this, "Stock document not found.", Toast.LENGTH_SHORT).show();
                return;
            }
            DocumentReference stockRef = snap.getDocuments().get(0).getReference();

            db.runTransaction(transaction -> {
                DocumentSnapshot stockSnap = transaction.get(stockRef);
                String tKey = "tables";
                String cKey = "chairs";
                if (stockSnap.exists()) {
                    if (stockSnap.contains("Table")) tKey = "Table";
                    if (stockSnap.contains("Chairs")) cKey = "Chairs";
                }

                Long tObj = stockSnap.exists() ? stockSnap.getLong(tKey) : null;
                Long cObj = stockSnap.exists() ? stockSnap.getLong(cKey) : null;
                long tables = tObj != null ? tObj : 20;
                long chairs = cObj != null ? cObj : 100;

                long reqTables = request.getTablesRequested();
                long reqChairs = request.getChairsRequested();

                if (!BorrowStockCalculator.canApprove(tables, reqTables)
                        || !BorrowStockCalculator.canApprove(chairs, reqChairs)) {
                    throw new FirebaseFirestoreException("Not enough stock", FirebaseFirestoreException.Code.ABORTED);
                }

                Map<String, Object> updateMap = new HashMap<>();
                updateMap.put(tKey, BorrowStockCalculator.afterApproval(tables, reqTables));
                updateMap.put(cKey, BorrowStockCalculator.afterApproval(chairs, reqChairs));
                transaction.set(stockRef, updateMap, com.google.firebase.firestore.SetOptions.merge());
                transaction.update(db.collection("borrow_requests").document(request.getDocumentId()),
                        "status", "Approved",
                        "officialRemarks", "Approved by Official",
                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
                return null;
            }).addOnSuccessListener(aVoid -> {
                if (isFinishing() || isDestroyed()) return;
                AuditLogHelper.write("approve", "borrow_requests", request.getDocumentId());
                Toast.makeText(this, "Request approved", Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(e -> {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(this, "Not enough stock", Toast.LENGTH_SHORT).show();
            });
        }).addOnFailureListener(e -> Toast.makeText(this, "Stock document not found.", Toast.LENGTH_SHORT).show());
    }

    private void handleDeclineRequest(BorrowRequest request) {
        if (request.getDocumentId() == null) return;
        final EditText inputRemarks = new EditText(this);
        inputRemarks.setHint("Enter reason for declining (optional)");

        new AlertDialog.Builder(this)
                .setTitle("Decline Request")
                .setMessage("Decline borrowing request for " + request.getResidentName() + "?")
                .setView(inputRemarks)
                .setPositiveButton("Decline", (dialog, which) -> {
                    String remarks = inputRemarks.getText().toString().trim();
                    if (remarks.isEmpty()) remarks = "Declined by Official";
                    declineRequest(request, remarks);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void declineRequest(BorrowRequest request, String remarks) {
        db.collection("borrow_requests").document(request.getDocumentId())
                .update("status", "Rejected",
                        "officialRemarks", remarks,
                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "")
                .addOnSuccessListener(aVoid -> {
                    if (isFinishing() || isDestroyed()) return;
                    AuditLogHelper.write("reject", "borrow_requests", request.getDocumentId());
                    Toast.makeText(this, "Request declined", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Failed to decline request", Toast.LENGTH_SHORT).show();
                });
    }

    private void handleMarkReturnedRequest(BorrowRequest request) {
        if (request.getDocumentId() == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Mark as Returned")
                .setMessage("Confirm that " + request.getResidentName() + " has returned "
                        + request.getTablesRequested() + " table(s) and " + request.getChairsRequested() + " chair(s)?")
                .setPositiveButton("Confirm Return", (dialog, which) -> markReturned(request))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void markReturned(BorrowRequest request) {
        db.collection("borrow_stock").limit(1).get().addOnSuccessListener(snap -> {
            if (snap.isEmpty()) {
                Toast.makeText(this, "Stock document not found.", Toast.LENGTH_SHORT).show();
                return;
            }
            DocumentReference stockRef = snap.getDocuments().get(0).getReference();

            db.runTransaction(transaction -> {
                DocumentSnapshot stockSnap = transaction.get(stockRef);
                String tKey = "tables";
                String cKey = "chairs";
                if (stockSnap.exists()) {
                    if (stockSnap.contains("Table")) tKey = "Table";
                    if (stockSnap.contains("Chairs")) cKey = "Chairs";
                }

                Long tObj = stockSnap.exists() ? stockSnap.getLong(tKey) : null;
                Long cObj = stockSnap.exists() ? stockSnap.getLong(cKey) : null;
                long tables = tObj != null ? tObj : 20;
                long chairs = cObj != null ? cObj : 100;

                long reqTables = request.getTablesRequested();
                long reqChairs = request.getChairsRequested();

                Map<String, Object> updateMap = new HashMap<>();
                updateMap.put(tKey, BorrowStockCalculator.afterReturn(tables, reqTables));
                updateMap.put(cKey, BorrowStockCalculator.afterReturn(chairs, reqChairs));
                transaction.set(stockRef, updateMap, com.google.firebase.firestore.SetOptions.merge());
                transaction.update(db.collection("borrow_requests").document(request.getDocumentId()),
                        "status", "Completed",
                        "officialRemarks", "Items Returned",
                        "updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "updatedBy", com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null
                                ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : "");
                return null;
            }).addOnSuccessListener(aVoid -> {
                if (isFinishing() || isDestroyed()) return;
                AuditLogHelper.write("stock_change", "borrow_stock", stockRef.getId());
                AuditLogHelper.write("complete", "borrow_requests", request.getDocumentId());
                Toast.makeText(this, "Marked as Returned", Toast.LENGTH_SHORT).show();
            }).addOnFailureListener(e -> {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(this, "Failed to process return", Toast.LENGTH_SHORT).show();
            });
        }).addOnFailureListener(e -> Toast.makeText(this, "Stock document not found.", Toast.LENGTH_SHORT).show());
    }
}
