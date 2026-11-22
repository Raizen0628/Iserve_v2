package com.example.iserveko;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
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
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;

/**
 * Official screen to view, add, edit, and deactivate emergency agency contacts and phone numbers.
 * Restricted to users with the Barangay Official role.
 */
public class EmergencyManageActivity extends AppCompatActivity implements EmergencyManageAdapter.OnManageActionListener {

    private static final String[] DEFAULT_CATEGORIES = {
            "Barangay Hotline", "911", "RESCUE", "BFP", "PNP", "TMD", "POWER", "WATER", "MEDICAL"
    };

    private SwipeRefreshLayout swipeRefresh;
    private RecyclerView recyclerView;
    private TextView txtCount;
    private TextView txtEmpty;
    private ChipGroup chipGroupFilter;
    private Chip chipAll, chipActive, chipInactive;
    private EmergencyManageAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_emergency_manage);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Security check: Only officials can access this screen
        boolean isOfficial = getIntent().getBooleanExtra("IS_OFFICIAL", SessionManager.isOfficial(this, false));
        if (!isOfficial) {
            Toast.makeText(this, R.string.emergency_official_only, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        txtCount = findViewById(R.id.txtCount);
        txtEmpty = findViewById(R.id.txtEmptyManage);
        swipeRefresh = findViewById(R.id.swipeRefresh);
        recyclerView = findViewById(R.id.recyclerEmergencyManage);
        chipGroupFilter = findViewById(R.id.chipGroupFilter);
        chipAll = findViewById(R.id.chipAll);
        chipActive = findViewById(R.id.chipActive);
        chipInactive = findViewById(R.id.chipInactive);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new EmergencyManageAdapter(new ArrayList<>(), this);
        recyclerView.setAdapter(adapter);

        findViewById(R.id.btnAddContact).setOnClickListener(v -> showAddContactDialog());

        swipeRefresh.setOnRefreshListener(this::loadContacts);

        chipGroupFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                chipAll.setChecked(true);
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chipActive) {
                adapter.applyFilter("Active");
            } else if (id == R.id.chipInactive) {
                adapter.applyFilter("Inactive");
            } else {
                adapter.applyFilter("All");
            }
            updateEmptyState();
        });

        loadContacts();
    }

    private void loadContacts() {
        swipeRefresh.setRefreshing(true);
        EmergencyRepository.loadAllContactsAsync(contacts -> {
            if (isFinishing() || isDestroyed()) return;
            swipeRefresh.setRefreshing(false);
            adapter.setContacts(contacts);
            updateFilterCounts();
            updateEmptyState();
        });
    }

    private void updateFilterCounts() {
        int total = adapter.getTotalCount();
        int active = adapter.getActiveCount();
        int inactive = adapter.getInactiveCount();

        txtCount.setText(getString(R.string.emergency_filter_all, total));
        chipAll.setText(getString(R.string.emergency_filter_all, total));
        chipActive.setText(getString(R.string.emergency_filter_active, active));
        chipInactive.setText(getString(R.string.emergency_filter_inactive, inactive));
    }

    private void updateEmptyState() {
        if (adapter.getItemCount() == 0) {
            txtEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            txtEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private void showAddContactDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_emergency_contact, null);
        EditText inputName = dialogView.findViewById(R.id.inputAgencyName);
        AutoCompleteTextView inputCategory = dialogView.findViewById(R.id.inputCategory);
        EditText inputSortOrder = dialogView.findViewById(R.id.inputSortOrder);
        EditText inputPhone = dialogView.findViewById(R.id.inputInitialPhone);
        EditText inputPhoneLabel = dialogView.findViewById(R.id.inputInitialPhoneLabel);
        CheckBox checkIsActive = dialogView.findViewById(R.id.checkIsActive);

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, DEFAULT_CATEGORIES);
        inputCategory.setAdapter(catAdapter);

        // For adding, default sort order is next
        inputSortOrder.setText(String.valueOf(adapter.getTotalCount() + 1));
        checkIsActive.setVisibility(View.GONE); // Default newly added is active

        new AlertDialog.Builder(this)
                .setTitle(R.string.emergency_dialog_add_title)
                .setView(dialogView)
                .setNegativeButton(R.string.emergency_cancel_button, null)
                .setPositiveButton(R.string.emergency_save_button, (dialog, which) -> {
                    String name = inputName.getText().toString().trim();
                    String category = inputCategory.getText().toString().trim();
                    String sortStr = inputSortOrder.getText().toString().trim();
                    String phone = inputPhone.getText().toString().trim();
                    String phoneLabel = inputPhoneLabel.getText().toString().trim();

                    if (name.isEmpty()) {
                        Toast.makeText(this, R.string.emergency_validation_agency, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (category.isEmpty()) {
                        category = "Other";
                    }
                    int sortOrder = 0;
                    try {
                        sortOrder = Integer.parseInt(sortStr);
                    } catch (NumberFormatException ignored) {}

                    EmergencyRepository.createContactWithNumberAsync(
                            this, name, category, sortOrder, phone, phoneLabel,
                            success -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (success) {
                                    Toast.makeText(this, R.string.emergency_saved_success, Toast.LENGTH_SHORT).show();
                                    loadContacts();
                                } else {
                                    Toast.makeText(this, R.string.emergency_save_error, Toast.LENGTH_SHORT).show();
                                }
                            }
                    );
                })
                .show();
    }

    private void showEditContactDialog(EmergencyContact contact) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_emergency_contact, null);
        EditText inputName = dialogView.findViewById(R.id.inputAgencyName);
        AutoCompleteTextView inputCategory = dialogView.findViewById(R.id.inputCategory);
        EditText inputSortOrder = dialogView.findViewById(R.id.inputSortOrder);
        View layoutInitialNumber = dialogView.findViewById(R.id.layoutInitialNumber);
        CheckBox checkIsActive = dialogView.findViewById(R.id.checkIsActive);

        layoutInitialNumber.setVisibility(View.GONE); // Numbers are managed individually

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, DEFAULT_CATEGORIES);
        inputCategory.setAdapter(catAdapter);

        inputName.setText(contact.getName());
        inputCategory.setText(contact.getCategory(), false);
        inputSortOrder.setText(String.valueOf(contact.getSortOrder()));
        checkIsActive.setChecked(contact.isActive());

        new AlertDialog.Builder(this)
                .setTitle(R.string.emergency_dialog_edit_title)
                .setView(dialogView)
                .setNegativeButton(R.string.emergency_cancel_button, null)
                .setPositiveButton(R.string.emergency_save_button, (dialog, which) -> {
                    String name = inputName.getText().toString().trim();
                    String category = inputCategory.getText().toString().trim();
                    String sortStr = inputSortOrder.getText().toString().trim();
                    boolean isActive = checkIsActive.isChecked();

                    if (name.isEmpty()) {
                        Toast.makeText(this, R.string.emergency_validation_agency, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (category.isEmpty()) {
                        category = "Other";
                    }
                    int sortOrder = 0;
                    try {
                        sortOrder = Integer.parseInt(sortStr);
                    } catch (NumberFormatException ignored) {}

                    EmergencyRepository.updateContactAsync(
                            this, contact.getId(), name, category, sortOrder, isActive,
                            success -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (success) {
                                    Toast.makeText(this, R.string.emergency_saved_success, Toast.LENGTH_SHORT).show();
                                    loadContacts();
                                } else {
                                    Toast.makeText(this, R.string.emergency_save_error, Toast.LENGTH_SHORT).show();
                                }
                            }
                    );
                })
                .show();
    }

    @Override
    public void onEditContact(EmergencyContact contact) {
        showEditContactDialog(contact);
    }

    @Override
    public void onToggleActiveContact(EmergencyContact contact) {
        if (contact.isActive()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.emergency_deactivate_confirm_title)
                    .setMessage(getString(R.string.emergency_deactivate_confirm_message, contact.getName()))
                    .setNegativeButton(R.string.emergency_cancel_button, null)
                    .setPositiveButton(R.string.emergency_deactivate_action, (dialog, which) -> {
                        EmergencyRepository.setContactActiveStatusAsync(this, contact.getId(), false, success -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (success) {
                                Toast.makeText(this, R.string.emergency_status_updated, Toast.LENGTH_SHORT).show();
                                loadContacts();
                            } else {
                                Toast.makeText(this, R.string.emergency_status_error, Toast.LENGTH_SHORT).show();
                            }
                        });
                    })
                    .show();
        } else {
            EmergencyRepository.setContactActiveStatusAsync(this, contact.getId(), true, success -> {
                if (isFinishing() || isDestroyed()) return;
                if (success) {
                    Toast.makeText(this, R.string.emergency_status_updated, Toast.LENGTH_SHORT).show();
                    loadContacts();
                } else {
                    Toast.makeText(this, R.string.emergency_status_error, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    public void onAddNumber(EmergencyContact contact) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_emergency_number, null);
        EditText inputPhone = dialogView.findViewById(R.id.inputNumberPhone);
        EditText inputLabel = dialogView.findViewById(R.id.inputNumberLabel);

        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.emergency_dialog_add_number_title) + " - " + contact.getName())
                .setView(dialogView)
                .setNegativeButton(R.string.emergency_cancel_button, null)
                .setPositiveButton(R.string.emergency_save_button, (dialog, which) -> {
                    String phone = inputPhone.getText().toString().trim();
                    String label = inputLabel.getText().toString().trim();
                    if (phone.isEmpty()) {
                        Toast.makeText(this, R.string.emergency_validation_phone, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    EmergencyRepository.addNumberAsync(this, contact.getId(), phone, label, success -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (success) {
                            Toast.makeText(this, R.string.emergency_saved_success, Toast.LENGTH_SHORT).show();
                            loadContacts();
                        } else {
                            Toast.makeText(this, R.string.emergency_save_error, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    @Override
    public void onEditNumber(EmergencyContact contact, EmergencyNumber number) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_emergency_number, null);
        EditText inputPhone = dialogView.findViewById(R.id.inputNumberPhone);
        EditText inputLabel = dialogView.findViewById(R.id.inputNumberLabel);

        inputPhone.setText(number.getPhone());
        inputLabel.setText(number.getLabel());

        new AlertDialog.Builder(this)
                .setTitle(R.string.emergency_dialog_edit_number_title)
                .setView(dialogView)
                .setNegativeButton(R.string.emergency_cancel_button, null)
                .setPositiveButton(R.string.emergency_save_button, (dialog, which) -> {
                    String phone = inputPhone.getText().toString().trim();
                    String label = inputLabel.getText().toString().trim();
                    if (phone.isEmpty()) {
                        Toast.makeText(this, R.string.emergency_validation_phone, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    EmergencyRepository.updateNumberAsync(this, number.getNumberId(), phone, label, success -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (success) {
                            Toast.makeText(this, R.string.emergency_saved_success, Toast.LENGTH_SHORT).show();
                            loadContacts();
                        } else {
                            Toast.makeText(this, R.string.emergency_save_error, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }

    @Override
    public void onDeleteNumber(EmergencyContact contact, EmergencyNumber number) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.emergency_delete_number_confirm_title)
                .setMessage(getString(R.string.emergency_delete_number_confirm_message, number.getPhone(), contact.getName()))
                .setNegativeButton(R.string.emergency_cancel_button, null)
                .setPositiveButton(R.string.emergency_delete_button, (dialog, which) -> {
                    EmergencyRepository.deleteNumberAsync(this, number.getNumberId(), success -> {
                        if (isFinishing() || isDestroyed()) return;
                        if (success) {
                            Toast.makeText(this, R.string.emergency_number_deleted, Toast.LENGTH_SHORT).show();
                            loadContacts();
                        } else {
                            Toast.makeText(this, R.string.emergency_number_delete_error, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .show();
    }
}
