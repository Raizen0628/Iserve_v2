package com.example.iserveko;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import com.google.firebase.firestore.PropertyName;

import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class RondaRequest implements Serializable {
    @DocumentId
    private String documentId;
    private String reason;
    private String urgency; // "Low", "Medium", "High"
    private String notes;
    private String status; // "Pending", "Dispatched", "On-Site", "Resolved", "Cancelled"
    private String officialRemarks;
    private String decline_reason;
    private String resident_name;
    private String resident_phone;
    private String resident_address;
    private String resident_email;
    private String resident_uid;
    private String assigned_to;
    private String handledBy;

    // Location fields
    private double incident_lat;
    private double incident_lng;
    private String incident_address;
    private String landmark;
    private double resident_lat;
    private double resident_lng;
    private Object lastLocationUpdate;

    // Timestamps
    private Object request_date;
    private String request_time;
    private Object createdAt;
    private Object updatedAt;
    private Object patrol_date;
    private String patrol_time;

    public RondaRequest() {
        // Required for Firestore deserialization
    }

    @DocumentId
    public String getDocumentId() { return documentId; }
    public void setDocumentId(String documentId) { this.documentId = documentId; }

    public int getRondaId() { return documentId != null ? Math.abs(documentId.hashCode() % 100000) : 0; }

    public String getReason() { return reason != null ? reason : ""; }
    public void setReason(String reason) { this.reason = reason; }

    public String getUrgency() { return urgency != null ? urgency : "Medium"; }
    public void setUrgency(String urgency) { this.urgency = urgency; }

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

    public String getHandledBy() { return handledBy != null ? handledBy : ""; }
    public void setHandledBy(String handledBy) { this.handledBy = handledBy; }

    // Coordinates and Address
    public double getIncident_lat() { return incident_lat; }
    public void setIncident_lat(double incident_lat) { this.incident_lat = incident_lat; }

    public double getIncident_lng() { return incident_lng; }
    public void setIncident_lng(double incident_lng) { this.incident_lng = incident_lng; }

    public String getIncident_address() { return incident_address != null ? incident_address : ""; }
    public void setIncident_address(String incident_address) { this.incident_address = incident_address; }

    public String getLandmark() { return landmark != null ? landmark : ""; }
    public void setLandmark(String landmark) { this.landmark = landmark; }

    public double getResident_lat() { return resident_lat; }
    public void setResident_lat(double resident_lat) { this.resident_lat = resident_lat; }

    public double getResident_lng() { return resident_lng; }
    public void setResident_lng(double resident_lng) { this.resident_lng = resident_lng; }

    public Object getLastLocationUpdate() { return lastLocationUpdate; }
    public void setLastLocationUpdate(Object lastLocationUpdate) { this.lastLocationUpdate = lastLocationUpdate; }

    public String getLocation() {
        if (incident_address != null && !incident_address.isEmpty()) return incident_address;
        if (landmark != null && !landmark.isEmpty()) return landmark;
        return "";
    }

    public double getLatitude() { return incident_lat != 0 ? incident_lat : resident_lat; }
    public double getLongitude() { return incident_lng != 0 ? incident_lng : resident_lng; }

    // Legacy date / time support
    @PropertyName("patrol_date")
    public String getRequestDate() {
        return parseDateObj(patrol_date != null ? patrol_date : (createdAt != null ? createdAt : request_date));
    }
    @PropertyName("patrol_date")
    public void setPatrolDate(Object patrol_date) { this.patrol_date = patrol_date; }

    @PropertyName("request_date")
    public void setRequestDate(Object request_date) { this.request_date = request_date; }

    public Object getRequestDateObject() {
        return createdAt != null ? createdAt : (request_date != null ? request_date : patrol_date);
    }

    @PropertyName("request_time")
    public String getRequestTimeOnly() { return request_time != null ? request_time : ""; }
    @PropertyName("request_time")
    public void setRequestTimeOnly(String request_time) { this.request_time = request_time; }

    @PropertyName("patrol_time")
    public String getRequestTime() { return patrol_time != null ? patrol_time : ""; }
    @PropertyName("patrol_time")
    public void setPatrolTime(String patrol_time) { this.patrol_time = patrol_time; }

    public Object getCreatedAt() { return createdAt; }
    public void setCreatedAt(Object createdAt) { this.createdAt = createdAt; }

    public Object getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Object updatedAt) { this.updatedAt = updatedAt; }

    private String parseDateObj(Object obj) {
        if (obj == null) return "";
        if (obj instanceof Timestamp) {
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(((Timestamp) obj).toDate());
        }
        return obj.toString();
    }
}
