package com.example.iserveko;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class EmergencyManageAdapter extends RecyclerView.Adapter<EmergencyManageAdapter.ViewHolder> {

    public interface OnManageActionListener {
        void onEditContact(EmergencyContact contact);
        void onToggleActiveContact(EmergencyContact contact);
        void onAddNumber(EmergencyContact contact);
        void onEditNumber(EmergencyContact contact, EmergencyNumber number);
        void onDeleteNumber(EmergencyContact contact, EmergencyNumber number);
    }

    private final List<EmergencyContact> fullList = new ArrayList<>();
    private final List<EmergencyContact> displayedList = new ArrayList<>();
    private final OnManageActionListener actionListener;
    private String currentFilter = "All";

    public EmergencyManageAdapter(List<EmergencyContact> contacts, OnManageActionListener listener) {
        this.actionListener = listener;
        setContacts(contacts);
    }

    public void setContacts(List<EmergencyContact> contacts) {
        fullList.clear();
        if (contacts != null) {
            fullList.addAll(contacts);
        }
        applyFilter(currentFilter);
    }

    public void applyFilter(String filter) {
        this.currentFilter = filter != null ? filter : "All";
        displayedList.clear();
        for (EmergencyContact c : fullList) {
            if ("Active".equalsIgnoreCase(currentFilter)) {
                if (c.isActive()) displayedList.add(c);
            } else if ("Inactive".equalsIgnoreCase(currentFilter)) {
                if (!c.isActive()) displayedList.add(c);
            } else {
                displayedList.add(c);
            }
        }
        notifyDataSetChanged();
    }

    public int getActiveCount() {
        int count = 0;
        for (EmergencyContact c : fullList) {
            if (c.isActive()) count++;
        }
        return count;
    }

    public int getInactiveCount() {
        int count = 0;
        for (EmergencyContact c : fullList) {
            if (!c.isActive()) count++;
        }
        return count;
    }

    public int getTotalCount() {
        return fullList.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_emergency_manage, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        EmergencyContact contact = displayedList.get(position);
        Context context = holder.itemView.getContext();

        holder.txtAgencyName.setText(contact.getName());
        holder.txtCategory.setText(contact.getCategory());
        holder.txtSortOrder.setText(context.getString(R.string.emergency_order_prefix, contact.getSortOrder()));

        if (contact.isActive()) {
            holder.txtStatus.setText(R.string.emergency_status_active);
            holder.txtStatus.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E8F5E9")));
            holder.txtStatus.setTextColor(Color.parseColor("#2E7D32"));
            holder.btnToggleActive.setText(R.string.emergency_deactivate_action);
            holder.btnToggleActive.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.dash_red)));
        } else {
            holder.txtStatus.setText(R.string.emergency_status_inactive);
            holder.txtStatus.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#EEEEEE")));
            holder.txtStatus.setTextColor(Color.parseColor("#757575"));
            holder.btnToggleActive.setText(R.string.emergency_activate_action);
            holder.btnToggleActive.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#2E7D32")));
        }

        holder.layoutNumbers.removeAllViews();
        List<EmergencyNumber> numbers = contact.getDetailedNumbers();

        if (numbers == null || numbers.isEmpty()) {
            TextView emptyNumbers = new TextView(context);
            emptyNumbers.setText(R.string.emergency_no_numbers);
            emptyNumbers.setTextSize(13);
            emptyNumbers.setTextColor(androidx.core.content.ContextCompat.getColor(context, R.color.text_secondary));
            emptyNumbers.setPadding(0, 8, 0, 8);
            holder.layoutNumbers.addView(emptyNumbers);
        } else {
            int dpUnit = (int) (context.getResources().getDisplayMetrics().density * 8);

            for (EmergencyNumber num : numbers) {
                LinearLayout row = new LinearLayout(context);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dpUnit / 2, 0, dpUnit / 2);

                ImageView phoneIcon = new ImageView(context);
                phoneIcon.setImageResource(R.drawable.ic_emergency_call);
                phoneIcon.setColorFilter(ContextCompat.getColor(context, R.color.dash_red));
                int iconSize = (int) (context.getResources().getDisplayMetrics().density * 16);
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSize, iconSize);
                iconParams.setMarginEnd(dpUnit);
                phoneIcon.setLayoutParams(iconParams);

                TextView phoneText = new TextView(context);
                String display = num.getPhone();
                if (num.getLabel() != null && !num.getLabel().trim().isEmpty()) {
                    display += " (" + num.getLabel().trim() + ")";
                }
                phoneText.setText(display);
                phoneText.setTextSize(14);
                phoneText.setTextColor(ContextCompat.getColor(context, R.color.onSurface));
                phoneText.setTypeface(null, android.graphics.Typeface.BOLD);
                LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                phoneText.setLayoutParams(textParams);

                MaterialButton callBtn = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                callBtn.setText(R.string.emergency_call_action);
                callBtn.setTextSize(11);
                callBtn.setPadding(dpUnit, 0, dpUnit, 0);
                callBtn.setMinHeight(0);
                callBtn.setMinimumHeight(0);
                callBtn.setInsetTop(0);
                callBtn.setInsetBottom(0);
                int btnHeight = (int) (context.getResources().getDisplayMetrics().density * 30);
                LinearLayout.LayoutParams callParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnHeight);
                callParams.setMarginEnd(dpUnit);
                callBtn.setLayoutParams(callParams);
                callBtn.setOnClickListener(v -> dial(context, num.getPhone()));

                MaterialButton editNumBtn = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                editNumBtn.setText(R.string.emergency_edit_action);
                editNumBtn.setTextSize(11);
                editNumBtn.setPadding(dpUnit, 0, dpUnit, 0);
                editNumBtn.setMinHeight(0);
                editNumBtn.setMinimumHeight(0);
                editNumBtn.setInsetTop(0);
                editNumBtn.setInsetBottom(0);
                LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnHeight);
                editParams.setMarginEnd(dpUnit / 2);
                editNumBtn.setLayoutParams(editParams);
                editNumBtn.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onEditNumber(contact, num);
                });

                MaterialButton delNumBtn = new MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
                delNumBtn.setText(R.string.emergency_delete_button);
                delNumBtn.setTextSize(11);
                delNumBtn.setPadding(dpUnit, 0, dpUnit, 0);
                delNumBtn.setMinHeight(0);
                delNumBtn.setMinimumHeight(0);
                delNumBtn.setInsetTop(0);
                delNumBtn.setInsetBottom(0);
                delNumBtn.setTextColor(ContextCompat.getColor(context, R.color.dash_red));
                LinearLayout.LayoutParams delParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnHeight);
                delNumBtn.setLayoutParams(delParams);
                delNumBtn.setOnClickListener(v -> {
                    if (actionListener != null) actionListener.onDeleteNumber(contact, num);
                });

                row.addView(phoneIcon);
                row.addView(phoneText);
                row.addView(callBtn);
                row.addView(editNumBtn);
                row.addView(delNumBtn);

                holder.layoutNumbers.addView(row);
            }
        }

        holder.btnAddNumber.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onAddNumber(contact);
        });

        holder.btnEditContact.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onEditContact(contact);
        });

        holder.btnToggleActive.setOnClickListener(v -> {
            if (actionListener != null) actionListener.onToggleActiveContact(contact);
        });
    }

    private void dial(Context context, String phone) {
        String digitsOnly = phone != null ? phone.replaceAll("[^0-9]", "") : "";
        if (digitsOnly.isEmpty()) {
            Toast.makeText(context, R.string.emergency_dialer_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digitsOnly));
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.emergency_dialer_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public int getItemCount() {
        return displayedList.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView txtAgencyName, txtCategory, txtSortOrder, txtStatus;
        final LinearLayout layoutNumbers;
        final MaterialButton btnAddNumber, btnEditContact, btnToggleActive;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtAgencyName = itemView.findViewById(R.id.txtAgencyName);
            txtCategory = itemView.findViewById(R.id.txtCategory);
            txtSortOrder = itemView.findViewById(R.id.txtSortOrder);
            txtStatus = itemView.findViewById(R.id.txtStatus);
            layoutNumbers = itemView.findViewById(R.id.layoutManageNumbers);
            btnAddNumber = itemView.findViewById(R.id.btnAddNumber);
            btnEditContact = itemView.findViewById(R.id.btnEditContact);
            btnToggleActive = itemView.findViewById(R.id.btnToggleActive);
        }
    }
}
