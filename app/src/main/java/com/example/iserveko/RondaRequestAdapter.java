package com.example.iserveko;

import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RondaRequestAdapter extends RecyclerView.Adapter<RondaRequestAdapter.Holder> {

    public interface OnItemClickListener {
        void onItemClick(RondaRequest request);
    }

    private final List<RondaRequest> allRequests = new ArrayList<>();
    private final List<RondaRequest> filteredRequests = new ArrayList<>();
    private final boolean isOfficial;
    private final OnItemClickListener listener;
    private String currentFilter = "All";

    public RondaRequestAdapter(boolean isOfficial, OnItemClickListener listener) {
        this.isOfficial = isOfficial;
        this.listener = listener;
    }

    public void setRequests(List<RondaRequest> list) {
        allRequests.clear();
        if (list != null) {
            allRequests.addAll(list);
        }
        applyFilter();
    }

    public void filterByStatus(String status) {
        this.currentFilter = status == null ? "All" : status;
        applyFilter();
    }

    private void applyFilter() {
        filteredRequests.clear();
        if ("All".equalsIgnoreCase(currentFilter)) {
            filteredRequests.addAll(allRequests);
        } else {
            for (RondaRequest req : allRequests) {
                if (currentFilter.equalsIgnoreCase(req.getStatus())) {
                    filteredRequests.add(req);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_ronda_request, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        RondaRequest item = filteredRequests.get(position);

        holder.txtReason.setText(item.getReason());
        StatusColorUtil.applyBadge(holder.txtStatusBadge, item.getStatus());

        if (isOfficial) {
            holder.txtResidentInfo.setVisibility(View.VISIBLE);
            String residentText = "Resident: " + (item.getResidentName() != null ? item.getResidentName() : "N/A");
            if (item.getResidentMobile() != null && !item.getResidentMobile().trim().isEmpty()) {
                residentText += " (" + item.getResidentMobile().trim() + ")";
            } else {
                residentText += " (Mobile: N/A)";
            }
            holder.txtResidentInfo.setText(residentText);

            if (item.getResidentAddress() != null && !item.getResidentAddress().trim().isEmpty()) {
                holder.txtAddress.setVisibility(View.VISIBLE);
                holder.txtAddress.setText("Address: " + item.getResidentAddress().trim());
            } else {
                holder.txtAddress.setVisibility(View.VISIBLE);
                holder.txtAddress.setText("Address: N/A");
            }
        } else {
            holder.txtResidentInfo.setVisibility(View.GONE);
            holder.txtAddress.setVisibility(View.GONE);
        }

        holder.txtLocation.setText(item.getLocation());

        String patrolDateStr = StatusColorUtil.formatRequestDate(item.getRequestDate());
        if (patrolDateStr.isEmpty()) patrolDateStr = item.getRequestDate();
        String patrolTimeStr = formatDisplayTime(item.getRequestTime());

        String reqTime = item.getRequestTimeOnly();
        String dateTimeDisplay;
        if (reqTime != null && !reqTime.isEmpty()) {
            dateTimeDisplay = String.format(Locale.getDefault(), "Patrol: %s at %s | Submitted: %s", patrolDateStr, patrolTimeStr, reqTime);
        } else {
            dateTimeDisplay = String.format(Locale.getDefault(), "Patrol: %s at %s", patrolDateStr, patrolTimeStr);
        }
        holder.txtDateTime.setText(dateTimeDisplay);

        if (item.getNotes() != null && !item.getNotes().trim().isEmpty()) {
            holder.txtNotes.setVisibility(View.VISIBLE);
            holder.txtNotes.setText("Notes: " + item.getNotes().trim());
        } else {
            holder.txtNotes.setVisibility(View.GONE);
        }

        if (item.getOfficialRemarks() != null && !item.getOfficialRemarks().trim().isEmpty()) {
            holder.txtRemarks.setVisibility(View.VISIBLE);
            holder.txtRemarks.setText("Official Remarks: " + item.getOfficialRemarks().trim());
        } else {
            holder.txtRemarks.setVisibility(View.GONE);
        }

        if (item.getAssignedTanodName() != null && !item.getAssignedTanodName().trim().isEmpty()) {
            holder.txtAssignedTanod.setVisibility(View.VISIBLE);
            holder.txtAssignedTanod.setText("Assigned To: " + item.getAssignedTanodName().trim());
        } else {
            holder.txtAssignedTanod.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onItemClick(item);
            }
        });
    }

    private String formatDisplayTime(String rawTime) {
        if (rawTime == null || rawTime.trim().isEmpty()) return "";
        try {
            java.text.SimpleDateFormat in = new java.text.SimpleDateFormat("HH:mm:ss", Locale.US);
            java.util.Date date = in.parse(rawTime.trim());
            if (date != null) {
                java.text.SimpleDateFormat out = new java.text.SimpleDateFormat("hh:mm a", Locale.getDefault());
                return out.format(date);
            }
        } catch (Exception ignored) {
            try {
                java.text.SimpleDateFormat in2 = new java.text.SimpleDateFormat("HH:mm", Locale.US);
                java.util.Date date2 = in2.parse(rawTime.trim());
                if (date2 != null) {
                    java.text.SimpleDateFormat out2 = new java.text.SimpleDateFormat("hh:mm a", Locale.getDefault());
                    return out2.format(date2);
                }
            } catch (Exception ignored2) {}
        }
        return rawTime;
    }

    @Override
    public int getItemCount() {
        return filteredRequests.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView txtReason, txtStatusBadge, txtResidentInfo, txtAddress, txtLocation, txtDateTime, txtNotes;
        final LinearLayout containerRescheduled;
        final TextView txtRescheduledNotice, txtRemarks, txtAssignedTanod;
        final Button btnViewMap;

        Holder(@NonNull View v) {
            super(v);
            txtReason = v.findViewById(R.id.txtRondaReason);
            txtStatusBadge = v.findViewById(R.id.txtRondaStatusBadge);
            txtResidentInfo = v.findViewById(R.id.txtRondaResidentInfo);
            txtAddress = v.findViewById(R.id.txtRondaAddress);
            txtLocation = v.findViewById(R.id.txtRondaLocation);
            txtDateTime = v.findViewById(R.id.txtRondaDateTime);
            txtNotes = v.findViewById(R.id.txtRondaNotes);
            containerRescheduled = v.findViewById(R.id.containerRescheduled);
            txtRescheduledNotice = v.findViewById(R.id.txtRescheduledNotice);
            txtRemarks = v.findViewById(R.id.txtRondaRemarks);
            txtAssignedTanod = v.findViewById(R.id.txtAssignedTanod);
            btnViewMap = v.findViewById(R.id.btnViewMap);
        }
    }
}
