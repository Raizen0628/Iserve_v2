package com.example.iserveko;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.signature.ObjectKey;

import java.util.ArrayList;
import java.util.List;

public class ResidentAdapter extends RecyclerView.Adapter<ResidentAdapter.ResidentViewHolder> {

    private List<ResidentUser> residentList;
    private final List<ResidentUser> originalList;

    public ResidentAdapter(List<ResidentUser> residentList) {
        this.residentList = residentList != null ? residentList : new ArrayList<>();
        this.originalList = new ArrayList<>(this.residentList);
    }

    @NonNull
    @Override
    public ResidentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_resident_directory, parent, false);
        return new ResidentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ResidentViewHolder holder, int position) {
        ResidentUser resident = residentList.get(position);

        String fullName = resident.getFullName();
        if (!resident.getProfilePhotoUrl().isEmpty()) {
            Object updatedAt = resident.getPhotoUpdatedAt();
            String sig = updatedAt != null ? updatedAt.toString() : resident.getProfilePhotoUrl();
            Glide.with(holder.itemView).load(resident.getProfilePhotoUrl())
                    .signature(new ObjectKey(sig))
                    .placeholder(R.drawable.ic_user).circleCrop().into(holder.imgResidentAvatar);
        } else {
            holder.imgResidentAvatar.setImageResource(R.drawable.ic_user);
        }
        holder.txtResidentName.setText(fullName.isEmpty() ? "Unknown Resident" : fullName);

        String email = resident.getEmail();
        holder.txtResidentEmail.setText(email.isEmpty() ? "📧 N/A" : "📧 " + email);

        String address = resident.getAddress();
        holder.txtResidentAddress.setText(address.isEmpty() ? "🏠 Address: N/A" : "🏠 Address: " + address);

        String mobile = resident.getMobile();
        holder.txtResidentMobile.setText(mobile.isEmpty() ? "📞 Mobile: N/A" : "📞 Mobile: " + mobile);

        String civilStatus = resident.getCivilStatus();
        holder.txtResidentCivilStatus.setText(civilStatus.isEmpty() ? "💍 Civil Status: N/A" : "💍 Civil Status: " + civilStatus);

        String birthdate = resident.getBirthdate();
        holder.txtResidentBirthdate.setText(birthdate.isEmpty() ? "🎂 Birthdate: N/A" : "🎂 Birthdate: " + birthdate);

        String role = resident.getRole();
        holder.txtRoleBadge.setText(role.toUpperCase());
    }

    @Override
    public int getItemCount() {
        return residentList.size();
    }

    public void filter(String query) {
        if (query == null || query.trim().isEmpty()) {
            residentList = new ArrayList<>(originalList);
        } else {
            String lower = query.toLowerCase().trim();
            String strippedQuery = lower.replaceAll("[\\s\\-()]", "");
            String altMobileQuery = strippedQuery.startsWith("09")
                    ? "+639" + strippedQuery.substring(2)
                    : (strippedQuery.startsWith("+639") ? "09" + strippedQuery.substring(4) : "");
            List<ResidentUser> filtered = new ArrayList<>();
            for (ResidentUser user : originalList) {
                String mobile = user.getMobile().toLowerCase();
                String strippedMobile = mobile.replaceAll("[\\s\\-()]", "");
                boolean mobileMatches = mobile.contains(lower)
                        || (!strippedQuery.isEmpty() && strippedMobile.contains(strippedQuery))
                        || (!altMobileQuery.isEmpty() && strippedMobile.contains(altMobileQuery));
                if (user.getFullName().toLowerCase().contains(lower)
                        || user.getEmail().toLowerCase().contains(lower)
                        || user.getAddress().toLowerCase().contains(lower)
                        || mobileMatches
                        || user.getCivilStatus().toLowerCase().contains(lower)
                        || user.getBirthdate().toLowerCase().contains(lower)) {
                    filtered.add(user);
                }
            }
            residentList = filtered;
        }
        notifyDataSetChanged();
    }

    public void updateList(List<ResidentUser> newList) {
        this.residentList = newList != null ? newList : new ArrayList<>();
        this.originalList.clear();
        this.originalList.addAll(this.residentList);
        notifyDataSetChanged();
    }

    static class ResidentViewHolder extends RecyclerView.ViewHolder {
        TextView txtResidentName, txtResidentEmail, txtResidentAddress, txtResidentMobile, txtResidentCivilStatus, txtResidentBirthdate, txtRoleBadge;
        ImageView imgResidentAvatar;

        public ResidentViewHolder(@NonNull View itemView) {
            super(itemView);
            imgResidentAvatar = itemView.findViewById(R.id.imgResidentAvatar);
            txtResidentName = itemView.findViewById(R.id.txtResidentName);
            txtResidentEmail = itemView.findViewById(R.id.txtResidentEmail);
            txtResidentAddress = itemView.findViewById(R.id.txtResidentAddress);
            txtResidentMobile = itemView.findViewById(R.id.txtResidentMobile);
            txtResidentCivilStatus = itemView.findViewById(R.id.txtResidentCivilStatus);
            txtResidentBirthdate = itemView.findViewById(R.id.txtResidentBirthdate);
            txtRoleBadge = itemView.findViewById(R.id.txtRoleBadge);
        }
    }
}
