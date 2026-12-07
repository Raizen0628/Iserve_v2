package com.example.iserveko;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** Displays meeting requests and exposes official & resident actions. */
public class MeetingAdapter extends RecyclerView.Adapter<MeetingAdapter.MeetingViewHolder> {
    public interface Listener {
        void onApprove(MeetingRequest request);
        void onDecline(MeetingRequest request);
        void onReschedule(MeetingRequest request);
        void onResidentAccept(MeetingRequest request);
        void onResidentDecline(MeetingRequest request);
    }

    private final boolean official;
    private final Listener listener;
    private final List<MeetingRequest> allItems = new ArrayList<>();
    private final List<MeetingRequest> visibleItems = new ArrayList<>();
    private String statusFilter = "All";

    public MeetingAdapter(boolean official, Listener listener) {
        this.official = official;
        this.listener = listener;
    }

    public void submitList(List<MeetingRequest> items) {
        allItems.clear();
        if (items != null) allItems.addAll(items);
        applyFilter();
    }

    public void filterByStatus(String status) {
        statusFilter = status == null ? "All" : status;
        applyFilter();
    }

    private void applyFilter() {
        visibleItems.clear();
        for (MeetingRequest item : allItems) {
            if (item == null) continue;
            if ("All".equalsIgnoreCase(statusFilter) || statusFilter.equalsIgnoreCase(item.getStatus())) {
                visibleItems.add(item);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull @Override public MeetingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_meeting_request, parent, false);
        return new MeetingViewHolder(view);
    }

    @Override public void onBindViewHolder(@NonNull MeetingViewHolder holder, int position) {
        MeetingRequest request = visibleItems.get(position);
        String nameStr = request.getResidentName();
        holder.name.setText(nameStr != null && !nameStr.isEmpty() ? nameStr : "Resident");
        holder.email.setText(request.getResidentEmail());
        holder.dateTime.setText(holder.itemView.getContext().getString(
                R.string.meeting_date_time_format, request.getMeetingDate(), request.getMeetingTime()));
        holder.purpose.setText(request.getPurpose());

        StringBuilder remarksText = new StringBuilder();
        if (request.getRemarks() != null && !request.getRemarks().trim().isEmpty()) {
            remarksText.append(holder.itemView.getContext().getString(R.string.meeting_remarks_format, request.getRemarks()));
        }
        if (request.getDecidedBy() != null && !request.getDecidedBy().trim().isEmpty()) {
            if (remarksText.length() > 0) remarksText.append("\n");
            remarksText.append("Decided by ").append(request.getDecidedBy());
            if (request.getDecidedAt() != null && !request.getDecidedAt().trim().isEmpty()) {
                remarksText.append(" on ").append(request.getDecidedAt());
            }
        }

        if (remarksText.length() > 0) {
            holder.remarks.setText(remarksText.toString());
            holder.remarks.setVisibility(View.VISIBLE);
        } else {
            holder.remarks.setVisibility(View.GONE);
        }

        StatusColorUtil.applyBadge(holder.status, request.getStatus());

        String proposedDate = request.getProposedDate();
        String proposedTime = request.getProposedTime();
        boolean hasProposed = proposedDate != null && !proposedDate.trim().isEmpty();
        if (hasProposed) {
            holder.rescheduleNotice.setText("⏰ Proposed New Schedule: " + proposedDate + " at " + proposedTime
                    + " (Reschedule #" + request.getRescheduleCount() + ")");
            holder.rescheduleContainer.setVisibility(View.VISIBLE);
        } else {
            holder.rescheduleContainer.setVisibility(View.GONE);
        }

        String st = request.getStatus();
        boolean canOfficialAction = official && ("Pending".equalsIgnoreCase(st) || "Reschedule Proposed".equalsIgnoreCase(st));
        holder.actions.setVisibility(canOfficialAction ? View.VISIBLE : View.GONE);
        if (canOfficialAction && listener != null) {
            holder.approve.setOnClickListener(v -> listener.onApprove(request));
            holder.decline.setOnClickListener(v -> listener.onDecline(request));
            if (holder.reschedule != null) {
                holder.reschedule.setVisibility(View.VISIBLE);
                holder.reschedule.setOnClickListener(v -> listener.onReschedule(request));
            }
        }

        boolean canResidentAction = !official && ("Reschedule Proposed".equalsIgnoreCase(st)
                || ("Pending".equalsIgnoreCase(st) && hasProposed));
        if (holder.residentActions != null) {
            holder.residentActions.setVisibility(canResidentAction ? View.VISIBLE : View.GONE);
            if (canResidentAction && listener != null) {
                holder.residentAccept.setOnClickListener(v -> listener.onResidentAccept(request));
                holder.residentDecline.setOnClickListener(v -> listener.onResidentDecline(request));
            }
        }
    }

    @Override public int getItemCount() { return visibleItems.size(); }

    static class MeetingViewHolder extends RecyclerView.ViewHolder {
        final TextView name, email, dateTime, purpose, status, remarks, rescheduleNotice;
        final View actions, residentActions, rescheduleContainer;
        final Button approve, decline, reschedule, residentAccept, residentDecline;

        MeetingViewHolder(@NonNull View view) {
            super(view);
            name = view.findViewById(R.id.meetingResidentName);
            email = view.findViewById(R.id.meetingResidentEmail);
            dateTime = view.findViewById(R.id.meetingDateTime);
            purpose = view.findViewById(R.id.meetingPurpose);
            status = view.findViewById(R.id.meetingStatus);
            remarks = view.findViewById(R.id.meetingRemarks);
            rescheduleNotice = view.findViewById(R.id.meetingRescheduleNotice);
            rescheduleContainer = view.findViewById(R.id.meetingRescheduleContainer);
            actions = view.findViewById(R.id.meetingActions);
            approve = view.findViewById(R.id.meetingApprove);
            decline = view.findViewById(R.id.meetingDecline);
            reschedule = view.findViewById(R.id.meetingReschedule);
            residentActions = view.findViewById(R.id.meetingResidentActions);
            residentAccept = view.findViewById(R.id.meetingResidentAccept);
            residentDecline = view.findViewById(R.id.meetingResidentDecline);
        }
    }
}
