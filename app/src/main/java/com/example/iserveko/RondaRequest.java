package com.example.iserveko;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.PropertyName;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class RondaRequest {
    @DocumentId
    private String documentId;
    private Object patrol_date;
    private String patrol_time;
    private String location;
    private String reason;
    private String notes;
    private String status;
    private String officialRemarks;
    private String decline_reason;
    private String resident_name;
    private String resident_phone;
    private String resident_address;
    private String resident_email;
    private String resident_uid;
    private String assigned_to;
    private Object request_date;
    private String request_time;
    private Object updated_at;

    public RondaRequest() {
        // Required for Firestore
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getRondaId() { return documentId != null ? documentId.hashCode() : 0; }

    @PropertyName("patrol_date")
    public String getRequestDate() {
        return parseDateObj(patrol_date != null ? patrol_date : request_date);
    }
    @PropertyName("patrol_date")
    public void setPatrolDate(Object patrol_date) { this.patrol_date = patrol_date; }

    @PropertyName("request_date")
    public void setRequestDate(Object request_date) { this.request_date = request_date; }

    public Object getRequestDateObject() { return request_date != null ? request_date : patrol_date; }

    @PropertyName("request_time")
    public String getRequestTimeOnly() { return request_time != null ? request_time : ""; }
    @PropertyName("request_time")
    public void setRequestTimeOnly(String request_time) { this.request_time = request_time; }

    @PropertyName("patrol_time")
    public String getRequestTime() { return patrol_time != null ? patrol_time : ""; }
    @PropertyName("patrol_time")
    public void setPatrolTime(String patrol_time) { this.patrol_time = patrol_time; }

    public String getLocation() { return location != null ? location : ""; }
    public void setLocation(String location) { this.location = location; }

    public String getReason() { return reason != null ? reason : ""; }
    public void setReason(String reason) { this.reason = reason; }

    public String getNotes() { return notes != null ? notes : ""; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getStatus() { return status != null ? status : "Pending"; }
    public void setStatus(String status) { this.status = status; }

    @PropertyName("officialRemarks")
    public String getOfficialRemarks() {
        return officialRemarks != null && !officialRemarks.isEmpty() ? officialRemarks : (decline_reason != null ? decline_reason : "");
    }
    @PropertyName("officialRemarks")
    public void setOfficialRemarks(String officialRemarks) { this.officialRemarks = officialRemarks; }

    @PropertyName("decline_reason")
    public String getDeclineReason() { return decline_reason != null ? decline_reason : ""; }
    @PropertyName("decline_reason")
    public void setDeclineReason(String decline_reason) { this.decline_reason = decline_reason; }

    @PropertyName("resident_name")
    public String getResidentName() { return resident_name != null ? resident_name : ""; }
    @PropertyName("resident_name")
    public void setResidentName(String resident_name) { this.resident_name = resident_name; }

    @PropertyName("resident_phone")
    public String getResidentMobile() { return resident_phone != null ? resident_phone : ""; }
    @PropertyName("resident_phone")
    public void setResidentMobile(String resident_phone) { this.resident_phone = resident_phone; }

    @PropertyName("resident_address")
    public String getResidentAddress() { return resident_address != null ? resident_address : ""; }
    @PropertyName("resident_address")
    public void setResidentAddress(String resident_address) { this.resident_address = resident_address; }

    @PropertyName("resident_email")
    public String getResidentEmail() { return resident_email != null ? resident_email : ""; }
    @PropertyName("resident_email")
    public void setResidentEmail(String resident_email) { this.resident_email = resident_email; }

    @PropertyName("resident_uid")
    public String getResidentUid() { return resident_uid != null ? resident_uid : ""; }
    @PropertyName("resident_uid")
    public void setResidentUid(String resident_uid) { this.resident_uid = resident_uid; }

    @PropertyName("assigned_to")
    public String getAssignedTanodName() { return assigned_to != null ? assigned_to : ""; }
    @PropertyName("assigned_to")
    public void setAssignedTo(String assigned_to) { this.assigned_to = assigned_to; }

    public String getAssignedTanodMobile() { return ""; }
    public int getAssignedTanodId() { return 0; }
    public String getNewDate() { return ""; }
    public String getNewTime() { return ""; }
    public double getLatitude() { return 0.0; }
    public double getLongitude() { return 0.0; }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        return obj.toString();
    }
}
