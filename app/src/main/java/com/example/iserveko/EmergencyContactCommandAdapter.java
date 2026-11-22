package com.example.iserveko;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class EmergencyContactCommandAdapter extends RecyclerView.Adapter<EmergencyContactCommandAdapter.Holder> {

    private final List<EmergencyContactEntity> contacts = new ArrayList<>();

    public void setContacts(List<EmergencyContactEntity> list) {
        contacts.clear();
        if (list != null) {
            contacts.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_command_emergency_contact, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        EmergencyContactEntity item = contacts.get(position);
        Context context = holder.itemView.getContext();

        holder.txtName.setText(item.getName());
        holder.txtPhone.setText(item.getPhone());

        if (item.getCategory() != null && !item.getCategory().trim().isEmpty()) {
            holder.txtCategory.setVisibility(View.VISIBLE);
            holder.txtCategory.setText(item.getCategory().trim().toUpperCase(java.util.Locale.ROOT));
        } else {
            holder.txtCategory.setVisibility(View.GONE);
        }

        View.OnClickListener dialAction = v -> {
            if (item.getPhone() == null || item.getPhone().trim().isEmpty()) {
                Toast.makeText(context, "No phone number available.", Toast.LENGTH_SHORT).show();
                return;
            }
            String cleanNumber = item.getPhone().replaceAll("[^0-9+]", "");
            Intent intent = new Intent(Intent.ACTION_DIAL);
            intent.setData(Uri.parse("tel:" + cleanNumber));
            try {
                context.startActivity(intent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(context, "No dialer application found.", Toast.LENGTH_SHORT).show();
            }
        };

        holder.itemView.setOnClickListener(dialAction);
        holder.btnDial.setOnClickListener(dialAction);
    }

    @Override
    public int getItemCount() {
        return contacts.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView txtName, txtCategory, txtPhone;
        final ImageView btnDial;

        Holder(@NonNull View v) {
            super(v);
            txtName = v.findViewById(R.id.txtContactName);
            txtCategory = v.findViewById(R.id.txtContactCategory);
            txtPhone = v.findViewById(R.id.txtContactPhone);
            btnDial = v.findViewById(R.id.btnDial);
        }
    }
}
